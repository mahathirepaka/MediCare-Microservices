package com.medicare.appointment.client;

import com.medicare.appointment.dto.InvoiceRequest;
import com.medicare.appointment.dto.InvoiceResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "BILLING-SERVICE", fallback = BillingClientFallback.class)
public interface BillingClient {

    @PostMapping("/api/billing/generate")
    InvoiceResponse generateInvoice(@RequestBody InvoiceRequest request);
}
