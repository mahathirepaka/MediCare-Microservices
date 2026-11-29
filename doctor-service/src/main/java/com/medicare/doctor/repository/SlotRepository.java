package com.medicare.doctor.repository;

import com.medicare.doctor.entity.Slot;
import com.medicare.doctor.entity.SlotStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public interface SlotRepository extends JpaRepository<Slot, Long> {

    List<Slot> findByDoctorIdAndStatusOrderByDateAscStartTimeAsc(Long doctorId, SlotStatus status);

    List<Slot> findByDoctorIdOrderByDateAscStartTimeAsc(Long doctorId);

    List<Slot> findByDoctorIdAndDateOrderByStartTimeAsc(Long doctorId, LocalDate date);

    /** Used to stop the same time block being added to a doctor twice. */
    boolean existsByDoctorIdAndDateAndStartTime(Long doctorId, LocalDate date, LocalTime startTime);
}
