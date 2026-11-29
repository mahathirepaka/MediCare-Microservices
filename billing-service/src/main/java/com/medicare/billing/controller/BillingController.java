package com.medicare.billing.controller;
import com.medicare.billing.dto.RazorpayOrderResponse;
import com.medicare.billing.service.RazorpayPaymentService;
import com.medicare.billing.dto.InvoiceRequest;
import com.medicare.billing.entity.Invoice;
import com.medicare.billing.service.BillingService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.medicare.billing.dto.RazorpayVerifyRequest;
import com.medicare.billing.dto.RazorpayOrderResponse;
import com.medicare.billing.service.RazorpayPaymentService;
import org.springframework.http.HttpStatus;
import java.util.List;

@RestController
@RequestMapping("/api/billing")
public class BillingController {

    private final BillingService billingService;
    private final RazorpayPaymentService razorpayPaymentService;

    public BillingController(
            BillingService billingService,
            RazorpayPaymentService razorpayPaymentService) {

        this.billingService = billingService;
        this.razorpayPaymentService = razorpayPaymentService;
    }

    /** Internal: called by Appointment Service right after a booking succeeds. */
    @PostMapping("/generate")
    public ResponseEntity<Invoice> generate(@Valid @RequestBody InvoiceRequest request) {
        return ResponseEntity.ok(billingService.generate(request));
    }

    @GetMapping("/my")
    public List<Invoice> myInvoices(@RequestHeader("X-User-Email") String patientEmail) {
        return billingService.findMine(patientEmail);
    }

    @GetMapping("/{id}")
    public Invoice getOne(@PathVariable Long id) {
        return billingService.findById(id);
    }

    @PutMapping("/{id}/pay")
    public ResponseEntity<String> pay(@PathVariable Long id) {
        return ResponseEntity.status(HttpStatus.GONE)
                .body("Direct payment is disabled. Use Razorpay Checkout.");
    }

    @PostMapping("/{id}/create-order")
    public ResponseEntity<RazorpayOrderResponse> createOrder(
            @PathVariable Long id,
            @RequestHeader("X-User-Email") String patientEmail) {

        return ResponseEntity.ok(
                razorpayPaymentService.createOrder(id, patientEmail)
        );
    }
    @PostMapping("/{id}/verify-payment")
    public ResponseEntity<Invoice> verifyPayment(
            @PathVariable Long id,
            @RequestHeader("X-User-Email") String patientEmail,
            @RequestBody RazorpayVerifyRequest request) {

        return ResponseEntity.ok(
                razorpayPaymentService.verifyPayment(
                        id, patientEmail, request)
        );
    }
}
