package com.medicare.billing.client;

import com.medicare.billing.dto.DoctorResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/** Billing asks Doctor Service what a consultation costs. */
@FeignClient(name = "DOCTOR-SERVICE", fallback = DoctorClientFallback.class)
public interface DoctorClient {

    @GetMapping("/api/doctors/{id}")
    DoctorResponse getDoctor(@PathVariable("id") Long id);
}
