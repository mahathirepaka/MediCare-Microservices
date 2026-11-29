package com.medicare.billing.service;

import com.medicare.billing.client.DoctorClient;
import com.medicare.billing.dto.DoctorResponse;
import com.medicare.billing.dto.InvoiceRequest;
import com.medicare.billing.entity.Invoice;
import com.medicare.billing.entity.InvoiceStatus;
import com.medicare.billing.exception.ApiException;
import com.medicare.billing.repository.InvoiceRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@Service
public class BillingService {

    private final InvoiceRepository invoiceRepository;
    private final DoctorClient doctorClient;
    private final double followUpDiscountPercent;
    private final double defaultFee;
    private final PlatformEventPublisher eventPublisher;

    @Autowired
    public BillingService(InvoiceRepository invoiceRepository,
                          DoctorClient doctorClient,
                          @Value("${billing.followup-discount-percent:40}") double followUpDiscountPercent,
                          @Value("${billing.default-consultation-fee:500}") double defaultFee,
                          PlatformEventPublisher eventPublisher) {
        this.invoiceRepository = invoiceRepository;
        this.doctorClient = doctorClient;
        this.followUpDiscountPercent = followUpDiscountPercent;
        this.defaultFee = defaultFee;
        this.eventPublisher = eventPublisher;
    }

    public BillingService(InvoiceRepository invoiceRepository, DoctorClient doctorClient,
                          double followUpDiscountPercent, double defaultFee) {
        this(invoiceRepository, doctorClient, followUpDiscountPercent, defaultFee, new PlatformEventPublisher());
    }

    /**
     * TIERED BILLING.
     *
     * The price is not a fixed number. It is read from the doctor's own fee and
     * then adjusted by visit type: a follow-up is charged 40% less than a first
     * consultation. So a Rs 1200 neurologist and a Rs 400 GP produce different
     * invoices from the same code.
     */
    @Transactional
    public Invoice generate(InvoiceRequest request) {

        // One invoice per appointment. If billing is retried after a timeout, the
        // patient must not be charged twice.
        return invoiceRepository.findByAppointmentId(request.getAppointmentId())
                .orElseGet(() -> createInvoice(request));
    }

    private Invoice createInvoice(InvoiceRequest request) {

        DoctorResponse doctor = doctorClient.getDoctor(request.getDoctorId());

        double baseFee = (doctor != null && doctor.getConsultationFee() != null)
                ? doctor.getConsultationFee()
                : defaultFee;

        boolean isFollowUp = "FOLLOWUP".equalsIgnoreCase(request.getConsultationType());
        double discount = isFollowUp ? followUpDiscountPercent : 0.0;

        double amount = baseFee * (1 - discount / 100.0);

        Invoice invoice = new Invoice();
        invoice.setAppointmentId(request.getAppointmentId());
        invoice.setDoctorId(request.getDoctorId());
        invoice.setPatientEmail(request.getPatientEmail());
        invoice.setConsultationType(isFollowUp ? "FOLLOWUP" : "NEW");
        invoice.setBaseFee(round(baseFee));
        invoice.setDiscountPercent(discount);
        invoice.setAmount(round(amount));
        invoice.setStatus(InvoiceStatus.GENERATED);

        Invoice saved = invoiceRepository.save(invoice);
        eventPublisher.billingEvent("INVOICE_CREATED", request.getPatientEmail(), "Invoice #" + saved.getId() + " has been generated.");
        return saved;
    }

    @Transactional(readOnly = true)
    public List<Invoice> findMine(String patientEmail) {
        return invoiceRepository.findByPatientEmailOrderByIdDesc(patientEmail);
    }

    @Transactional(readOnly = true)
    public Invoice findById(Long id) {
        return invoiceRepository.findById(id)
                .orElseThrow(() -> new ApiException("No invoice found with id " + id, HttpStatus.NOT_FOUND));
    }

    @Transactional
    public Invoice markPaid(Long id) {
        Invoice invoice = findById(id);
        if (invoice.getStatus() == InvoiceStatus.PAID) {
            throw new ApiException("That invoice is already paid", HttpStatus.CONFLICT);
        }
        invoice.setStatus(InvoiceStatus.PAID);
        Invoice saved = invoiceRepository.save(invoice);
        eventPublisher.billingEvent("PAYMENT_RECORDED", invoice.getPatientEmail(), "Payment for invoice #" + invoice.getId() + " was recorded.");
        return saved;
    }

    /** Money should never be stored with floating-point noise like 479.99999997. */
    private double round(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }
}
