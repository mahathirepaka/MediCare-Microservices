package com.medicare.appointment.dto;

/** Sent to Billing Service to ask for an invoice. */
public class InvoiceRequest {

    private Long appointmentId;
    private Long doctorId;
    private String patientEmail;
    private String consultationType;

    public InvoiceRequest() {
    }

    public InvoiceRequest(Long appointmentId, Long doctorId, String patientEmail, String consultationType) {
        this.appointmentId = appointmentId;
        this.doctorId = doctorId;
        this.patientEmail = patientEmail;
        this.consultationType = consultationType;
    }

    public Long getAppointmentId() { return appointmentId; }
    public void setAppointmentId(Long appointmentId) { this.appointmentId = appointmentId; }

    public Long getDoctorId() { return doctorId; }
    public void setDoctorId(Long doctorId) { this.doctorId = doctorId; }

    public String getPatientEmail() { return patientEmail; }
    public void setPatientEmail(String patientEmail) { this.patientEmail = patientEmail; }

    public String getConsultationType() { return consultationType; }
    public void setConsultationType(String consultationType) { this.consultationType = consultationType; }
}
