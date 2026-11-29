package com.medicare.billing.repository;

import com.medicare.billing.entity.Invoice;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface InvoiceRepository extends JpaRepository<Invoice, Long> {
    List<Invoice> findByPatientEmailOrderByIdDesc(String patientEmail);
    Optional<Invoice> findByAppointmentId(Long appointmentId);
    Optional<Invoice> findByRazorpayOrderId(String razorpayOrderId);
}
