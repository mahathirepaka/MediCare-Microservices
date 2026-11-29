package com.medicare.records.repo; import com.medicare.records.entity.MedicalRecord; import org.springframework.data.jpa.repository.JpaRepository; import java.util.List;
public interface MedicalRecordRepository extends JpaRepository<MedicalRecord,Long>{List<MedicalRecord> findByOwnerEmailOrderByUploadedAtDesc(String ownerEmail);}
