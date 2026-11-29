package com.medicare.appointment.client;

import com.medicare.appointment.dto.SlotResponse;
import com.medicare.appointment.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/**
 * THE CIRCUIT BREAKER IN ACTION.
 *
 * If Doctor Service is down or too slow, this runs instead of the real call. The
 * patient gets one clear sentence rather than a request that hangs until it times
 * out, and Appointment Service itself stays healthy.
 *
 * A slot reservation cannot be faked, so these throw - but they throw something
 * meaningful, with the right HTTP status.
 */
@Component
public class DoctorClientFallback implements DoctorClient {

    private static final String MESSAGE =
            "Doctor service is temporarily unavailable. Please try again in a moment.";

    @Override
    public SlotResponse getSlot(Long slotId) {
        throw new ApiException(MESSAGE, HttpStatus.SERVICE_UNAVAILABLE);
    }

    @Override
    public SlotResponse reserveSlot(Long slotId) {
        throw new ApiException(MESSAGE, HttpStatus.SERVICE_UNAVAILABLE);
    }

    @Override
    public SlotResponse releaseSlot(Long slotId) {
        throw new ApiException(MESSAGE, HttpStatus.SERVICE_UNAVAILABLE);
    }
}
