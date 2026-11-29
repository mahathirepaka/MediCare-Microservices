package com.medicare.appointment.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * A patient queued for a slot that is already booked.
 *
 * When the current holder cancels, the oldest entry here is promoted to a real
 * appointment automatically - so a freed slot is never wasted.
 */
@Entity
@Table(
    name = "waitlist",
    uniqueConstraints = @UniqueConstraint(
        name = "uk_waitlist_slot_patient",
        columnNames = {"slot_id", "patient_email"}
    )
)
public class WaitlistEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long doctorId;

    @Column(name = "slot_id", nullable = false)
    private Long slotId;

    @Column(name = "patient_email", nullable = false, length = 150)
    private String patientEmail;

    @Column(nullable = false)
    private LocalDateTime requestedAt = LocalDateTime.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getDoctorId() { return doctorId; }
    public void setDoctorId(Long doctorId) { this.doctorId = doctorId; }

    public Long getSlotId() { return slotId; }
    public void setSlotId(Long slotId) { this.slotId = slotId; }

    public String getPatientEmail() { return patientEmail; }
    public void setPatientEmail(String patientEmail) { this.patientEmail = patientEmail; }

    public LocalDateTime getRequestedAt() { return requestedAt; }
    public void setRequestedAt(LocalDateTime requestedAt) { this.requestedAt = requestedAt; }
}
