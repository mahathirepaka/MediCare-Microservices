package com.medicare.appointment.service;

import com.medicare.appointment.client.BillingClient;
import com.medicare.appointment.client.DoctorClient;
import com.medicare.appointment.dto.BookingRequest;
import com.medicare.appointment.dto.InvoiceRequest;
import com.medicare.appointment.dto.InvoiceResponse;
import com.medicare.appointment.dto.SlotResponse;
import com.medicare.appointment.entity.Appointment;
import com.medicare.appointment.entity.AppointmentStatus;
import com.medicare.appointment.entity.WaitlistEntry;
import com.medicare.appointment.exception.ApiException;
import com.medicare.appointment.repository.AppointmentRepository;
import com.medicare.appointment.repository.WaitlistRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

/** UNIT TESTS for the booking flow, cancellation and waitlist promotion. */
class AppointmentServiceTest {

    private AppointmentRepository appointmentRepository;
    private WaitlistRepository waitlistRepository;
    private DoctorClient doctorClient;
    private BillingClient billingClient;
    private AppointmentService appointmentService;

    @BeforeEach
    void setUp() {
        appointmentRepository = mock(AppointmentRepository.class);
        waitlistRepository = mock(WaitlistRepository.class);
        doctorClient = mock(DoctorClient.class);
        billingClient = mock(BillingClient.class);
        appointmentService = new AppointmentService(
                appointmentRepository, waitlistRepository, doctorClient, billingClient);

        when(appointmentRepository.save(any(Appointment.class))).thenAnswer(inv -> {
            Appointment a = inv.getArgument(0);
            if (a.getId() == null) {
                a.setId(100L);
            }
            return a;
        });
        when(doctorClient.reserveSlot(anyLong())).thenReturn(slot("BOOKED"));
        when(billingClient.generateInvoice(any(InvoiceRequest.class)))
                .thenReturn(new InvoiceResponse(55L, 800.0, "GENERATED"));
    }

    @Test
    @DisplayName("Booking reserves the slot FIRST, then asks for the invoice")
    void bookingCallsDoctorThenBilling() {
        appointmentService.book("patient@medicare.com", bookingRequest());

        // The order matters: the slot must be secured before an invoice is raised.
        InOrder order = inOrder(doctorClient, billingClient);
        order.verify(doctorClient).reserveSlot(10L);
        order.verify(billingClient).generateInvoice(any(InvoiceRequest.class));
    }

    @Test
    @DisplayName("A successful booking stores the invoice id and amount")
    void bookingStoresInvoiceDetails() {
        Appointment appointment = appointmentService.book("patient@medicare.com", bookingRequest());

        assertThat(appointment.getStatus()).isEqualTo(AppointmentStatus.BOOKED);
        assertThat(appointment.getInvoiceId()).isEqualTo(55L);
        assertThat(appointment.getInvoiceAmount()).isEqualTo(800.0);
        assertThat(appointment.getPatientEmail()).isEqualTo("patient@medicare.com");
    }

    @Test
    @DisplayName("If billing is down the booking still succeeds, with a pending invoice")
    void bookingSurvivesBillingOutage() {
        // This is what BillingClientFallback returns when the circuit breaker trips.
        when(billingClient.generateInvoice(any(InvoiceRequest.class)))
                .thenReturn(new InvoiceResponse(null, null, "PENDING"));

        Appointment appointment = appointmentService.book("patient@medicare.com", bookingRequest());

        assertThat(appointment.getStatus()).isEqualTo(AppointmentStatus.BOOKED);
        assertThat(appointment.getInvoiceId()).isNull();
    }

    @Test
    @DisplayName("A patient cannot cancel somebody else's appointment")
    void cannotCancelOthersAppointment() {
        when(appointmentRepository.findById(1L)).thenReturn(Optional.of(existingAppointment()));

        assertThatThrownBy(() ->
                appointmentService.cancel(1L, "someone.else@medicare.com", "PATIENT"))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("your own");
    }

    @Test
    @DisplayName("Cancelling with nobody waiting releases the slot")
    void cancelReleasesSlotWhenNobodyWaiting() {
        when(appointmentRepository.findById(1L)).thenReturn(Optional.of(existingAppointment()));
        when(waitlistRepository.findFirstBySlotIdOrderByRequestedAtAsc(10L)).thenReturn(Optional.empty());

        appointmentService.cancel(1L, "patient@medicare.com", "PATIENT");

        verify(doctorClient).releaseSlot(10L);
    }

    @Test
    @DisplayName("Cancelling promotes the first waiting patient instead of freeing the slot")
    void cancelPromotesWaitlistedPatient() {
        when(appointmentRepository.findById(1L)).thenReturn(Optional.of(existingAppointment()));

        WaitlistEntry waiting = new WaitlistEntry();
        waiting.setId(5L);
        waiting.setSlotId(10L);
        waiting.setDoctorId(1L);
        waiting.setPatientEmail("waiting@medicare.com");
        when(waitlistRepository.findFirstBySlotIdOrderByRequestedAtAsc(10L))
                .thenReturn(Optional.of(waiting));

        appointmentService.cancel(1L, "patient@medicare.com", "PATIENT");

        // The slot stays booked - it simply changes hands.
        verify(doctorClient, never()).releaseSlot(anyLong());
        verify(waitlistRepository).delete(waiting);
        verify(appointmentRepository, atLeast(2)).save(any(Appointment.class));
    }

    private SlotResponse slot(String status) {
        SlotResponse slot = new SlotResponse();
        slot.setId(10L);
        slot.setDoctorId(1L);
        slot.setDate(LocalDate.now().plusDays(1));
        slot.setStartTime(LocalTime.of(10, 0));
        slot.setEndTime(LocalTime.of(10, 30));
        slot.setStatus(status);
        return slot;
    }

    private BookingRequest bookingRequest() {
        BookingRequest request = new BookingRequest();
        request.setDoctorId(1L);
        request.setSlotId(10L);
        request.setConsultationType("NEW");
        return request;
    }

    private Appointment existingAppointment() {
        Appointment appointment = new Appointment();
        appointment.setId(1L);
        appointment.setPatientEmail("patient@medicare.com");
        appointment.setDoctorId(1L);
        appointment.setSlotId(10L);
        appointment.setAppointmentDate(LocalDate.now().plusDays(1));
        appointment.setStartTime(LocalTime.of(10, 0));
        appointment.setEndTime(LocalTime.of(10, 30));
        appointment.setStatus(AppointmentStatus.BOOKED);
        return appointment;
    }
}
