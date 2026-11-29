
package com.medicare.billing.service;
import com.medicare.billing.dto.RazorpayVerifyRequest;
import com.razorpay.Payment;
import com.razorpay.Utils;
import org.json.JSONObject;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.medicare.billing.dto.RazorpayOrderResponse;
import com.medicare.billing.entity.Invoice;
import com.medicare.billing.entity.InvoiceStatus;
import com.medicare.billing.exception.ApiException;
import com.medicare.billing.repository.InvoiceRepository;
import com.razorpay.Order;
import com.razorpay.RazorpayClient;
import com.razorpay.RazorpayException;

import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Service
public class RazorpayPaymentService {
    private static final Logger log =
        LoggerFactory.getLogger(RazorpayPaymentService.class);

    private final RazorpayClient razorpayClient;
    private final InvoiceRepository invoiceRepository;
    private final String razorpayKeyId;
    private final String razorpayKeySecret;

    public RazorpayPaymentService(
            RazorpayClient razorpayClient,
            InvoiceRepository invoiceRepository,
            @Value("${razorpay.key-id}") String razorpayKeyId,
            @Value("${razorpay.key-secret}") String razorpayKeySecret) {

        this.razorpayClient = razorpayClient;
        this.invoiceRepository = invoiceRepository;
        this.razorpayKeyId = razorpayKeyId;
        this.razorpayKeySecret = razorpayKeySecret;
    }

    @Transactional
    public RazorpayOrderResponse createOrder(Long invoiceId, String patientEmail) {

        Invoice invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new ApiException(
                        "Invoice not found", HttpStatus.NOT_FOUND));

        if (!invoice.getPatientEmail().equalsIgnoreCase(patientEmail)) {
            throw new ApiException(
                    "You cannot pay another patient's invoice",
                    HttpStatus.FORBIDDEN);
        }

        if (invoice.getStatus() == InvoiceStatus.PAID) {
            throw new ApiException(
                    "Invoice is already paid", HttpStatus.CONFLICT);
        }

        if (invoice.getRazorpayOrderId() != null) {
            return response(invoice);
        }

        long amountInPaise = BigDecimal.valueOf(invoice.getAmount())
                .multiply(BigDecimal.valueOf(100))
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact();

        try {
            JSONObject orderRequest = new JSONObject();
            orderRequest.put("amount", amountInPaise);
            orderRequest.put("currency", "INR");
            orderRequest.put("receipt", "invoice_" + invoice.getId());

            Order order = razorpayClient.orders.create(orderRequest);

            invoice.setRazorpayOrderId(order.get("id").toString());
            invoiceRepository.save(invoice);

            return response(invoice);

        } catch (RazorpayException ex) {

            log.error("Razorpay order creation failed for invoiceId={}",
                    invoiceId, ex);

            throw new ApiException(
                    "Unable to create Razorpay order",
                    HttpStatus.BAD_GATEWAY);
        }
    }

    private RazorpayOrderResponse response(Invoice invoice) {

        long amountInPaise = BigDecimal.valueOf(invoice.getAmount())
                .multiply(BigDecimal.valueOf(100))
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact();

        return new RazorpayOrderResponse(
                invoice.getId(),
                invoice.getRazorpayOrderId(),
                razorpayKeyId,
                amountInPaise,
                "INR"
        );
    }

    @Transactional
    public Invoice verifyPayment(
            Long invoiceId,
            String patientEmail,
            RazorpayVerifyRequest request) {

        Invoice invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new ApiException(
                        "Invoice not found", HttpStatus.NOT_FOUND));

        if (!invoice.getPatientEmail().equalsIgnoreCase(patientEmail)) {
            throw new ApiException(
                    "You cannot verify another patient's invoice",
                    HttpStatus.FORBIDDEN);
        }

        if (invoice.getStatus() == InvoiceStatus.PAID) {
            throw new ApiException(
                    "Invoice is already paid", HttpStatus.CONFLICT);
        }

        String savedOrderId = invoice.getRazorpayOrderId();

        if (savedOrderId == null ||
                !savedOrderId.equals(request.getRazorpayOrderId())) {
            throw new ApiException(
                    "Invalid Razorpay order", HttpStatus.BAD_REQUEST);
        }

        try {
            JSONObject options = new JSONObject();
            options.put("razorpay_order_id", savedOrderId);
            options.put("razorpay_payment_id", request.getRazorpayPaymentId());
            options.put("razorpay_signature", request.getRazorpaySignature());

            boolean validSignature =
                    Utils.verifyPaymentSignature(options, razorpayKeySecret);

            if (!validSignature) {
                throw new ApiException(
                        "Invalid payment signature", HttpStatus.BAD_REQUEST);
            }

            Payment payment =
                    razorpayClient.payments.fetch(request.getRazorpayPaymentId());

            if (!savedOrderId.equals(payment.get("order_id").toString())) {
                throw new ApiException(
                        "Payment order mismatch", HttpStatus.BAD_REQUEST);
            }

            long expectedAmount = BigDecimal.valueOf(invoice.getAmount())
                    .multiply(BigDecimal.valueOf(100))
                    .longValueExact();

            long paidAmount = ((Number) payment.get("amount")).longValue();

            if (paidAmount != expectedAmount ||
                    !"INR".equals(payment.get("currency").toString())) {
                throw new ApiException(
                        "Payment amount or currency mismatch",
                        HttpStatus.BAD_REQUEST);
            }

            if (!"captured".equalsIgnoreCase(payment.get("status").toString())) {
                throw new ApiException(
                        "Payment has not been captured yet",
                        HttpStatus.CONFLICT);
            }

            invoice.setRazorpayPaymentId(request.getRazorpayPaymentId());

            invoice.setStatus(InvoiceStatus.PAID);

            return invoiceRepository.save(invoice);

        } catch (RazorpayException ex) {
            throw new ApiException(
                    "Unable to verify Razorpay payment",
                    HttpStatus.BAD_GATEWAY);
        }
    }

    @Transactional
    public void processWebhookEvent(String rawBody) {

        JSONObject event = new JSONObject(rawBody);

        String eventType = event.getString("event");

        if (!eventType.equals("payment.captured")
                && !eventType.equals("payment.failed")) {
            return;
        }

        JSONObject payment = event
                .getJSONObject("payload")
                .getJSONObject("payment")
                .getJSONObject("entity");

        String paymentId = payment.getString("id");
        String orderId = payment.getString("order_id");
        String paymentStatus = payment.getString("status");

        Invoice invoice = invoiceRepository
                .findByRazorpayOrderId(orderId)
                .orElseThrow(() -> new ApiException(
                        "Invoice not found for Razorpay order",
                        HttpStatus.NOT_FOUND));

        if (eventType.equals("payment.failed")) {
            return;
        }

        if (invoice.getStatus() == InvoiceStatus.PAID) {
            return;
        }

        long expectedAmount = BigDecimal.valueOf(invoice.getAmount())
                .multiply(BigDecimal.valueOf(100))
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact();

        long receivedAmount = payment.getLong("amount");

        if (!"captured".equalsIgnoreCase(paymentStatus)
                || receivedAmount != expectedAmount
                || !"INR".equals(payment.getString("currency"))) {
            throw new ApiException(
                    "Webhook payment details do not match invoice",
                    HttpStatus.BAD_REQUEST);
        }

        invoice.setRazorpayPaymentId(paymentId);
        invoice.setStatus(InvoiceStatus.PAID);

        invoiceRepository.save(invoice);
    }

}
