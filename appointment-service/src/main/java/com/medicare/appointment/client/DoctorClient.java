package com.medicare.appointment.client;

import com.medicare.appointment.dto.SlotResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;

/**
 * Calls Doctor Service.
 *
 * "DOCTOR-SERVICE" is the name that service registers under in Eureka - no IP or
 * port is written anywhere. That is service discovery. It also gives load
 * balancing for free: if two copies of Doctor Service are running, Feign spreads
 * the calls across them automatically.
 *
 * fallback = the class used when the call fails or the circuit breaker is open.
 */
@FeignClient(name = "DOCTOR-SERVICE", fallback = DoctorClientFallback.class)
public interface DoctorClient {

    @GetMapping("/api/doctors/slots/{slotId}")
    SlotResponse getSlot(@PathVariable("slotId") Long slotId);

    @PutMapping("/api/doctors/slots/{slotId}/reserve")
    SlotResponse reserveSlot(@PathVariable("slotId") Long slotId);

    @PutMapping("/api/doctors/slots/{slotId}/release")
    SlotResponse releaseSlot(@PathVariable("slotId") Long slotId);
}
