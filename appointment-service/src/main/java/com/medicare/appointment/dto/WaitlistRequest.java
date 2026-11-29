package com.medicare.appointment.dto;

import jakarta.validation.constraints.NotNull;

public class WaitlistRequest {

    @NotNull(message = "doctorId is required")
    private Long doctorId;

    @NotNull(message = "slotId is required")
    private Long slotId;

    public Long getDoctorId() { return doctorId; }
    public void setDoctorId(Long doctorId) { this.doctorId = doctorId; }

    public Long getSlotId() { return slotId; }
    public void setSlotId(Long slotId) { this.slotId = slotId; }
}
