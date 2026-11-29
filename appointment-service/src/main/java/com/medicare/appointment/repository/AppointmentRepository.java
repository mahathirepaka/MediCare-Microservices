package com.medicare.appointment.repository;

import com.medicare.appointment.entity.Appointment;
import com.medicare.appointment.entity.AppointmentStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {
    List<Appointment> findByPatientEmailOrderByIdDesc(String patientEmail);
    List<Appointment> findByDoctorIdOrderByAppointmentDateAscStartTimeAsc(Long doctorId);
    boolean existsBySlotIdAndStatus(Long slotId, AppointmentStatus status);
}
