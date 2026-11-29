package com.medicare.appointment.repository;

import com.medicare.appointment.entity.WaitlistEntry;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface WaitlistRepository extends JpaRepository<WaitlistEntry, Long> {

    List<WaitlistEntry> findBySlotIdOrderByRequestedAtAsc(Long slotId);

    /** First come, first served - this is the patient who gets a freed slot. */
    Optional<WaitlistEntry> findFirstBySlotIdOrderByRequestedAtAsc(Long slotId);

    boolean existsBySlotIdAndPatientEmail(Long slotId, String patientEmail);
}
