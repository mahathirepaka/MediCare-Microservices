package com.medicare.appointment.client;

import com.medicare.appointment.dto.InvoiceRequest;
import com.medicare.appointment.dto.InvoiceResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Billing failure is treated differently from doctor failure, on purpose.
 *
 * The patient already holds the slot by this point. Refusing the whole booking
 * because an invoice could not be produced would be the wrong trade-off, so this
 * returns a PENDING invoice instead: the appointment stands and the bill can be
 * generated later. Deciding which failures are fatal and which are tolerable is
 * the core of resilient design.
 */
@Component
public class BillingClientFallback implements BillingClient {

    private static final Logger log = LoggerFactory.getLogger(BillingClientFallback.class);

    @Override
    public InvoiceResponse generateInvoice(InvoiceRequest request) {
        log.warn("Billing service unavailable - appointment {} saved with a PENDING invoice.",
                request.getAppointmentId());
        return new InvoiceResponse(null, null, "PENDING");
    }
}
