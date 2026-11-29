package com.medicare.billing.service;

import com.medicare.billing.client.DoctorClient;
import com.medicare.billing.dto.DoctorResponse;
import com.medicare.billing.dto.InvoiceRequest;
import com.medicare.billing.entity.Invoice;
import com.medicare.billing.repository.InvoiceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

/** UNIT TESTS for the tiered pricing rules. */
class BillingServiceTest {

    private InvoiceRepository invoiceRepository;
    private DoctorClient doctorClient;
    private BillingService billingService;

    @BeforeEach
    void setUp() {
        invoiceRepository = mock(InvoiceRepository.class);
        doctorClient = mock(DoctorClient.class);
        // 40% off follow-ups, Rs 500 default if the doctor cannot be reached
        billingService = new BillingService(invoiceRepository, doctorClient, 40.0, 500.0);

        when(invoiceRepository.findByAppointmentId(anyLong())).thenReturn(Optional.empty());
        when(invoiceRepository.save(any(Invoice.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    @DisplayName("A new consultation is charged the doctor's full fee")
    void newConsultationChargedFullFee() {
        givenDoctorFee(800.0);

        Invoice invoice = billingService.generate(request("NEW"));

        assertThat(invoice.getBaseFee()).isEqualTo(800.0);
        assertThat(invoice.getDiscountPercent()).isEqualTo(0.0);
        assertThat(invoice.getAmount()).isEqualTo(800.0);
    }

    @Test
    @DisplayName("A follow-up gets 40 percent off")
    void followUpIsDiscounted() {
        givenDoctorFee(800.0);

        Invoice invoice = billingService.generate(request("FOLLOWUP"));

        assertThat(invoice.getDiscountPercent()).isEqualTo(40.0);
        assertThat(invoice.getAmount()).isEqualTo(480.0); // 800 - 40%
    }

    @Test
    @DisplayName("The price follows each doctor's own fee, not a fixed number")
    void priceFollowsTheDoctorsFee() {
        givenDoctorFee(1200.0);
        assertThat(billingService.generate(request("NEW")).getAmount()).isEqualTo(1200.0);

        givenDoctorFee(400.0);
        assertThat(billingService.generate(request("NEW")).getAmount()).isEqualTo(400.0);
    }

    @Test
    @DisplayName("Amounts are rounded to two decimals, never 479.99999")
    void amountsAreRounded() {
        givenDoctorFee(333.33);

        Invoice invoice = billingService.generate(request("FOLLOWUP"));

        assertThat(invoice.getAmount()).isEqualTo(200.0); // 333.33 - 40% = 199.998 -> 200.00
    }

    @Test
    @DisplayName("The same appointment is never invoiced twice")
    void duplicateInvoiceIsNotCreated() {
        Invoice existing = new Invoice();
        existing.setId(7L);
        existing.setAmount(800.0);
        when(invoiceRepository.findByAppointmentId(99L)).thenReturn(Optional.of(existing));

        InvoiceRequest req = request("NEW");
        req.setAppointmentId(99L);

        assertThat(billingService.generate(req).getId()).isEqualTo(7L);
        verify(invoiceRepository, never()).save(any(Invoice.class));
    }

    private void givenDoctorFee(double fee) {
        DoctorResponse doctor = new DoctorResponse();
        doctor.setId(1L);
        doctor.setConsultationFee(fee);
        when(doctorClient.getDoctor(anyLong())).thenReturn(doctor);
    }

    private InvoiceRequest request(String type) {
        InvoiceRequest req = new InvoiceRequest();
        req.setAppointmentId(1L);
        req.setDoctorId(1L);
        req.setPatientEmail("patient@medicare.com");
        req.setConsultationType(type);
        return req;
    }
}
