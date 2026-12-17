package com.mednexus.healthcare.records;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface MedicalRecordRepository extends JpaRepository<MedicalRecord, UUID> {
    List<MedicalRecord> findByPatientIdOrderByCreatedAtDesc(UUID patientId);
    List<MedicalRecord> findByHospitalIdAndPatientIdOrderByCreatedAtDesc(UUID hospitalId, UUID patientId);
    List<MedicalRecord> findByPatientIdAndHospitalIdInOrderByCreatedAtDesc(UUID patientId, List<UUID> hospitalIds);
}
