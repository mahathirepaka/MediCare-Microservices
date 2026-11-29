package com.medicare.doctor.service;

import com.medicare.doctor.dto.DoctorRequest;
import com.medicare.doctor.dto.SlotRequest;
import com.medicare.doctor.entity.Doctor;
import com.medicare.doctor.entity.Slot;
import com.medicare.doctor.entity.SlotStatus;
import com.medicare.doctor.exception.ApiException;
import com.medicare.doctor.repository.DoctorRepository;
import com.medicare.doctor.repository.SlotRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
public class DoctorService {

    private final DoctorRepository doctorRepository;
    private final SlotRepository slotRepository;

    public DoctorService(DoctorRepository doctorRepository, SlotRepository slotRepository) {
        this.doctorRepository = doctorRepository;
        this.slotRepository = slotRepository;
    }

    // ---------------- Doctor profiles ----------------

    @Transactional(readOnly = true)
    public List<Doctor> findAll() {
        return doctorRepository.findAll();
    }

    @Transactional(readOnly = true)
    public List<Doctor> findBySpecialization(String specialization) {
        return doctorRepository.findBySpecializationIgnoreCase(specialization);
    }

    @Transactional(readOnly = true)
    public Doctor findById(Long id) {
        return doctorRepository.findById(id)
                .orElseThrow(() -> new ApiException("No doctor found with id " + id, HttpStatus.NOT_FOUND));
    }

    @Transactional
    public Doctor create(DoctorRequest request) {
        if (doctorRepository.existsByEmail(request.getEmail())) {
            throw new ApiException("A doctor with that email already exists", HttpStatus.CONFLICT);
        }
        Doctor doctor = new Doctor();
        apply(doctor, request);
        return doctorRepository.save(doctor);
    }

    @Transactional
    public Doctor update(Long id, DoctorRequest request) {
        Doctor doctor = findById(id);
        apply(doctor, request);
        return doctorRepository.save(doctor);
    }

    @Transactional
    public void delete(Long id) {
        doctorRepository.delete(findById(id));
    }

    private void apply(Doctor doctor, DoctorRequest request) {
        doctor.setFullName(request.getFullName());
        doctor.setSpecialization(request.getSpecialization());
        doctor.setEmail(request.getEmail());
        doctor.setPhone(request.getPhone());
        doctor.setFacility(request.getFacility());
        doctor.setConsultationFee(request.getConsultationFee());
        doctor.setExperienceYears(request.getExperienceYears());
    }

    // ---------------- Availability slots ----------------

    @Transactional
    public Slot addSlot(Long doctorId, SlotRequest request) {
        findById(doctorId); // fails fast if the doctor does not exist

        if (!request.getEndTime().isAfter(request.getStartTime())) {
            throw new ApiException("End time must be after start time", HttpStatus.BAD_REQUEST);
        }
        if (slotRepository.existsByDoctorIdAndDateAndStartTime(doctorId, request.getDate(), request.getStartTime())) {
            throw new ApiException("That doctor already has a slot at that date and time", HttpStatus.CONFLICT);
        }

        Slot slot = new Slot();
        slot.setDoctorId(doctorId);
        slot.setDate(request.getDate());
        slot.setStartTime(request.getStartTime());
        slot.setEndTime(request.getEndTime());
        slot.setStatus(SlotStatus.AVAILABLE);
        return slotRepository.save(slot);
    }

    @Transactional(readOnly = true)
    public List<Slot> findAvailableSlots(Long doctorId) {
        return slotRepository.findByDoctorIdAndStatusOrderByDateAscStartTimeAsc(doctorId, SlotStatus.AVAILABLE);
    }

    @Transactional(readOnly = true)
    public List<Slot> findAllSlots(Long doctorId) {
        return slotRepository.findByDoctorIdOrderByDateAscStartTimeAsc(doctorId);
    }

    @Transactional(readOnly = true)
    public List<Slot> findSlotsByDate(Long doctorId, LocalDate date) {
        return slotRepository.findByDoctorIdAndDateOrderByStartTimeAsc(doctorId, date);
    }

    @Transactional(readOnly = true)
    public Slot findSlot(Long slotId) {
        return slotRepository.findById(slotId)
                .orElseThrow(() -> new ApiException("No slot found with id " + slotId, HttpStatus.NOT_FOUND));
    }

    /**
     * Marks a slot as BOOKED. Called by Appointment Service during booking.
     *
     * Two guards run here:
     *  1. An explicit status check, which handles the ordinary "already booked" case.
     *  2. The @Version optimistic lock on save(), which handles the rare case of two
     *     requests arriving in the same instant. The loser gets an
     *     OptimisticLockingFailureException, translated to HTTP 409 by the exception
     *     handler - so the slot can never be given to two patients.
     */
    @Transactional
    public Slot reserveSlot(Long slotId) {
        Slot slot = findSlot(slotId);
        if (slot.getStatus() != SlotStatus.AVAILABLE) {
            throw new ApiException("That slot is already booked", HttpStatus.CONFLICT);
        }
        slot.setStatus(SlotStatus.BOOKED);
        return slotRepository.save(slot);
    }

    /** Frees a slot again. Called when an appointment is cancelled with nobody waiting. */
    @Transactional
    public Slot releaseSlot(Long slotId) {
        Slot slot = findSlot(slotId);
        slot.setStatus(SlotStatus.AVAILABLE);
        return slotRepository.save(slot);
    }
}
