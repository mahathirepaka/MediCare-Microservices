
package com.medicare.billing.controller;

import com.medicare.billing.service.RazorpayPaymentService;
import com.razorpay.Utils;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/billing/webhook")
public class RazorpayWebhookController {

    private final RazorpayPaymentService razorpayPaymentService;

    @Value("${razorpay.webhook-secret}")
    private String webhookSecret;

    public RazorpayWebhookController(
            RazorpayPaymentService razorpayPaymentService) {
        this.razorpayPaymentService = razorpayPaymentService;
    }

    @PostMapping
    public ResponseEntity<String> receiveWebhook(
            @RequestBody String rawBody,
            @RequestHeader("X-Razorpay-Signature") String signature) {

        try {
            boolean valid = Utils.verifyWebhookSignature(
                    rawBody,
                    signature,
                    webhookSecret
            );

            if (!valid) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body("Invalid webhook signature");
            }

            razorpayPaymentService.processWebhookEvent(rawBody);

            return ResponseEntity.ok("Webhook processed successfully");

        } catch (Exception ex) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body("Webhook processing failed");
        }
    }
}
