package com.medicare.appointment.service;

import com.medicare.appointment.client.BillingClient;
import com.medicare.appointment.client.DoctorClient;
import com.medicare.appointment.dto.BookingRequest;
import com.medicare.appointment.dto.InvoiceRequest;
import com.medicare.appointment.dto.InvoiceResponse;
import com.medicare.appointment.dto.SlotResponse;
import com.medicare.appointment.dto.WaitlistRequest;
import com.medicare.appointment.entity.Appointment;
import com.medicare.appointment.entity.AppointmentStatus;
import com.medicare.appointment.entity.ConsultationType;
import com.medicare.appointment.entity.WaitlistEntry;
import com.medicare.appointment.exception.ApiException;
import com.medicare.appointment.repository.AppointmentRepository;
import com.medicare.appointment.repository.WaitlistRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
public class AppointmentService {

    private static final Logger log = LoggerFactory.getLogger(AppointmentService.class);

    private final AppointmentRepository appointmentRepository;
    private final WaitlistRepository waitlistRepository;
    private final DoctorClient doctorClient;
    private final BillingClient billingClient;
    private final PlatformEventPublisher eventPublisher;

    @Autowired
    public AppointmentService(AppointmentRepository appointmentRepository,
                              WaitlistRepository waitlistRepository,
                              DoctorClient doctorClient,
                              BillingClient billingClient,
                              PlatformEventPublisher eventPublisher) {
        this.appointmentRepository = appointmentRepository;
        this.waitlistRepository = waitlistRepository;
        this.doctorClient = doctorClient;
        this.billingClient = billingClient;
        this.eventPublisher = eventPublisher;
    }

    public AppointmentService(AppointmentRepository appointmentRepository, WaitlistRepository waitlistRepository, DoctorClient doctorClient, BillingClient billingClient) {
        this(appointmentRepository, waitlistRepository, doctorClient, billingClient, new PlatformEventPublisher());
    }

    /**
     * THE MAIN INTER-SERVICE FLOW required by the brief:
     *
     *     Appointment  ->  Doctor (reserve the slot)  ->  Billing (create the invoice)
     *
     * Order matters. The slot is reserved FIRST, because that is the step that can
     * legitimately fail when two patients want the same time. Only once the slot is
     * definitely ours do we save the appointment and ask for an invoice.
     */
    @Transactional
    public Appointment book(String patientEmail, BookingRequest request) {

        ConsultationType type = parseConsultationType(request.getConsultationType());

        // Step 1 - reserve the slot in Doctor Service.
        // If two patients click Book at the same instant, the optimistic lock over
        // there lets exactly one through; the other receives 409 Conflict.
        SlotResponse slot = doctorClient.reserveSlot(request.getSlotId());

        if (slot == null || slot.getDate() == null) {
            throw new ApiException("Doctor service returned an unusable slot", HttpStatus.BAD_GATEWAY);
        }

        // Step 2 - record the appointment on our side.
        Appointment appointment = new Appointment();
        appointment.setPatientEmail(patientEmail);
        appointment.setDoctorId(request.getDoctorId());
        appointment.setSlotId(request.getSlotId());
        appointment.setAppointmentDate(slot.getDate());
        appointment.setStartTime(slot.getStartTime());
        appointment.setEndTime(slot.getEndTime());
        appointment.setConsultationType(type);
        appointment.setStatus(AppointmentStatus.BOOKED);
        appointment = appointmentRepository.save(appointment);

        // Step 3 - ask Billing Service for the invoice.
        // If billing is down the fallback returns PENDING and the booking still
        // stands; the patient keeps the slot they already hold.
        attachInvoice(appointment);

        log.info("Booked appointment {} for {} on slot {}",
                appointment.getId(), patientEmail, request.getSlotId());
        eventPublisher.appointmentEvent("APPOINTMENT_BOOKED", patientEmail, "Your appointment #" + appointment.getId() + " has been booked.");

        return appointmentRepository.save(appointment);
    }

    @Transactional(readOnly = true)
    public List<Appointment> findMine(String patientEmail) {
        return appointmentRepository.findByPatientEmailOrderByIdDesc(patientEmail);
    }

    @Transactional(readOnly = true)
    public List<Appointment> findByDoctor(Long doctorId) {
        return appointmentRepository.findByDoctorIdOrderByAppointmentDateAscStartTimeAsc(doctorId);
    }

    @Transactional(readOnly = true)
    public Appointment findById(Long id) {
        return appointmentRepository.findById(id)
                .orElseThrow(() -> new ApiException("No appointment found with id " + id, HttpStatus.NOT_FOUND));
    }

    /**
     * Cancelling, with AUTOMATIC WAITLIST PROMOTION.
     *
     * If somebody is queued for this slot, they are booked in immediately and the
     * slot stays BOOKED in Doctor Service - ownership simply moves. Only when
     * nobody is waiting is the slot released back to AVAILABLE.
     */
    @Transactional
    public Appointment cancel(Long appointmentId, String requesterEmail, String requesterRole) {

        Appointment appointment = findById(appointmentId);

        boolean isOwner = appointment.getPatientEmail().equalsIgnoreCase(requesterEmail);
        boolean isAdmin = "ADMIN".equalsIgnoreCase(requesterRole);
        if (!isOwner && !isAdmin) {
            throw new ApiException("You can only cancel your own appointments", HttpStatus.FORBIDDEN);
        }
        if (appointment.getStatus() != AppointmentStatus.BOOKED) {
            throw new ApiException("Only a BOOKED appointment can be cancelled", HttpStatus.BAD_REQUEST);
        }

        appointment.setStatus(AppointmentStatus.CANCELLED);
        appointmentRepository.save(appointment);

        Optional<WaitlistEntry> next =
                waitlistRepository.findFirstBySlotIdOrderByRequestedAtAsc(appointment.getSlotId());

        if (next.isPresent()) {
            promoteFromWaitlist(next.get(), appointment);
        } else {
            doctorClient.releaseSlot(appointment.getSlotId());
            log.info("Appointment {} cancelled, slot {} released.",
                    appointmentId, appointment.getSlotId());
        }

        eventPublisher.appointmentEvent("APPOINTMENT_CANCELLED", appointment.getPatientEmail(), "Your appointment #" + appointment.getId() + " was cancelled.");
        return appointment;
    }

    /** Turns the first person queued for a freed slot into a real appointment. */
    private void promoteFromWaitlist(WaitlistEntry entry, Appointment cancelled) {

        Appointment promoted = new Appointment();
        promoted.setPatientEmail(entry.getPatientEmail());
        promoted.setDoctorId(cancelled.getDoctorId());
        promoted.setSlotId(cancelled.getSlotId());
        promoted.setAppointmentDate(cancelled.getAppointmentDate());
        promoted.setStartTime(cancelled.getStartTime());
        promoted.setEndTime(cancelled.getEndTime());
        promoted.setConsultationType(ConsultationType.NEW);
        promoted.setStatus(AppointmentStatus.BOOKED);
        promoted = appointmentRepository.save(promoted);

        attachInvoice(promoted);
        appointmentRepository.save(promoted);

        waitlistRepository.delete(entry);

        log.info("Waitlist promotion: slot {} passed from {} to {} (appointment {}).",
                cancelled.getSlotId(), cancelled.getPatientEmail(),
                promoted.getPatientEmail(), promoted.getId());
        eventPublisher.appointmentEvent("WAITLIST_PROMOTED", promoted.getPatientEmail(), "You have been promoted from the waitlist to appointment #" + promoted.getId() + ".");
    }

    /** Join the queue for a slot that somebody else currently holds. */
    @Transactional
    public WaitlistEntry joinWaitlist(String patientEmail, WaitlistRequest request) {

        if (waitlistRepository.existsBySlotIdAndPatientEmail(request.getSlotId(), patientEmail)) {
            throw new ApiException("You are already on the waitlist for that slot", HttpStatus.CONFLICT);
        }

        SlotResponse slot = doctorClient.getSlot(request.getSlotId());
        if (slot != null && "AVAILABLE".equalsIgnoreCase(slot.getStatus())) {
            throw new ApiException("That slot is free - book it directly instead of waiting",
                    HttpStatus.BAD_REQUEST);
        }

        WaitlistEntry entry = new WaitlistEntry();
        entry.setDoctorId(request.getDoctorId());
        entry.setSlotId(request.getSlotId());
        entry.setPatientEmail(patientEmail);
        return waitlistRepository.save(entry);
    }

    @Transactional(readOnly = true)
    public List<WaitlistEntry> findWaitlist(Long slotId) {
        return waitlistRepository.findBySlotIdOrderByRequestedAtAsc(slotId);
    }

    // ---------------- helpers ----------------

    private void attachInvoice(Appointment appointment) {
        InvoiceResponse invoice = billingClient.generateInvoice(new InvoiceRequest(
                appointment.getId(),
                appointment.getDoctorId(),
                appointment.getPatientEmail(),
                appointment.getConsultationType().name()));

        if (invoice != null) {
            appointment.setInvoiceId(invoice.getId());
            appointment.setInvoiceAmount(invoice.getAmount());
        }
    }

    private ConsultationType parseConsultationType(String raw) {
        if (raw == null || raw.isBlank()) {
            return ConsultationType.NEW;
        }
        try {
            return ConsultationType.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new ApiException("consultationType must be NEW or FOLLOWUP", HttpStatus.BAD_REQUEST);
        }
    }
}
