package com.medicare.billing.dto;

import jakarta.validation.constraints.NotNull;

public class InvoiceRequest {

    @NotNull(message = "appointmentId is required")
    private Long appointmentId;

    @NotNull(message = "doctorId is required")
    private Long doctorId;

    @NotNull(message = "patientEmail is required")
    private String patientEmail;

    private String consultationType;

    public Long getAppointmentId() { return appointmentId; }
    public void setAppointmentId(Long appointmentId) { this.appointmentId = appointmentId; }

    public Long getDoctorId() { return doctorId; }
    public void setDoctorId(Long doctorId) { this.doctorId = doctorId; }

    public String getPatientEmail() { return patientEmail; }
    public void setPatientEmail(String patientEmail) { this.patientEmail = patientEmail; }

    public String getConsultationType() { return consultationType; }
    public void setConsultationType(String consultationType) { this.consultationType = consultationType; }
}
