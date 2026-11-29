package com.medicare.queue.repo;
import com.medicare.queue.entity.QueueToken; import org.springframework.data.jpa.repository.JpaRepository; import java.time.LocalDate; import java.util.*;
public interface QueueTokenRepository extends JpaRepository<QueueToken,Long>{ Optional<QueueToken> findFirstByDepartmentAndQueueDateOrderByTokenNumberDesc(String d,LocalDate date); List<QueueToken> findByDepartmentAndQueueDateOrderByTokenNumber(String d,LocalDate date); List<QueueToken> findByPatientIdOrderByCreatedAtDesc(String patientId); }
