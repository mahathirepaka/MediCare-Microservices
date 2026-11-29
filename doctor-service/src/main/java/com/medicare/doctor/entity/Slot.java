package com.medicare.doctor.entity;

import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * One bookable block of a doctor's time.
 *
 * NOTE ON DESIGN: doctorId is stored as a plain Long, not as a @ManyToOne link to
 * Doctor. A JPA relationship would be loaded lazily, and turning a lazily-loaded
 * object into JSON is a classic source of runtime errors. A plain id keeps the
 * entity simple to serialise and is also how you would model it if doctors ever
 * moved into a separate database.
 */
@Entity
@Table(
    name = "slots",
    uniqueConstraints = @UniqueConstraint(
        name = "uk_slot_doctor_date_start",
        columnNames = {"doctor_id", "slot_date", "start_time"}
    )
)
public class Slot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "doctor_id", nullable = false)
    private Long doctorId;

    @Column(name = "slot_date", nullable = false)
    private LocalDate date;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalTime endTime;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SlotStatus status = SlotStatus.AVAILABLE;

    /**
     * THE DOUBLE-BOOKING GUARD (optimistic locking).
     *
     * Every update checks that this number still matches what was read. If two
     * patients read version 3 at the same instant and both try to save version 4,
     * the first save wins and the second is rejected automatically - no manual
     * locking code, and no chance of both getting the slot.
     */
    @Version
    private Long version;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getDoctorId() { return doctorId; }
    public void setDoctorId(Long doctorId) { this.doctorId = doctorId; }

    public LocalDate getDate() { return date; }
    public void setDate(LocalDate date) { this.date = date; }

    public LocalTime getStartTime() { return startTime; }
    public void setStartTime(LocalTime startTime) { this.startTime = startTime; }

    public LocalTime getEndTime() { return endTime; }
    public void setEndTime(LocalTime endTime) { this.endTime = endTime; }

    public SlotStatus getStatus() { return status; }
    public void setStatus(SlotStatus status) { this.status = status; }

    public Long getVersion() { return version; }
    public void setVersion(Long version) { this.version = version; }
}
