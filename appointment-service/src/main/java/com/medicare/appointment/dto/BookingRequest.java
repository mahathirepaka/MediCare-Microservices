package com.medicare.appointment.dto;

import jakarta.validation.constraints.NotNull;

public class BookingRequest {

    @NotNull(message = "doctorId is required")
    private Long doctorId;

    @NotNull(message = "slotId is required")
    private Long slotId;

    /** NEW or FOLLOWUP. Defaults to NEW when not supplied. */
    private String consultationType;

    public Long getDoctorId() { return doctorId; }
    public void setDoctorId(Long doctorId) { this.doctorId = doctorId; }

    public Long getSlotId() { return slotId; }
    public void setSlotId(Long slotId) { this.slotId = slotId; }

    public String getConsultationType() { return consultationType; }
    public void setConsultationType(String consultationType) { this.consultationType = consultationType; }
}
