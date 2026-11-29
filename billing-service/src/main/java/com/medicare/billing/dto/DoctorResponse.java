package com.medicare.billing.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** The part of a Doctor that Billing cares about - mainly the fee. */
@JsonIgnoreProperties(ignoreUnknown = true)
public class DoctorResponse {

    private Long id;
    private String fullName;
    private String specialization;
    private Double consultationFee;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public String getSpecialization() { return specialization; }
    public void setSpecialization(String specialization) { this.specialization = specialization; }

    public Double getConsultationFee() { return consultationFee; }
    public void setConsultationFee(Double consultationFee) { this.consultationFee = consultationFee; }
}
