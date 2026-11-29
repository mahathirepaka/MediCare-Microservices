package com.medicare.billing.client;

import com.medicare.billing.dto.DoctorResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * If Doctor Service cannot be reached, bill a standard default fee rather than
 * refusing to invoice at all. The invoice can be corrected later; blocking the
 * booking over a pricing lookup would be the worse outcome.
 */
@Component
public class DoctorClientFallback implements DoctorClient {

    private static final Logger log = LoggerFactory.getLogger(DoctorClientFallback.class);

    private final Double defaultFee;

    public DoctorClientFallback(@Value("${billing.default-consultation-fee:500}") Double defaultFee) {
        this.defaultFee = defaultFee;
    }

    @Override
    public DoctorResponse getDoctor(Long id) {
        log.warn("Doctor service unavailable - using default fee {} for doctor {}", defaultFee, id);
        DoctorResponse fallback = new DoctorResponse();
        fallback.setId(id);
        fallback.setFullName("Unknown");
        fallback.setConsultationFee(defaultFee);
        return fallback;
    }
}
