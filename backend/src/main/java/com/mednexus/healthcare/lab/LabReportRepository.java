package com.mednexus.healthcare.lab;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface LabReportRepository extends JpaRepository<LabReport, UUID> {
    List<LabReport> findByHospitalIdOrderByCreatedAtDesc(UUID hospitalId);
    List<LabReport> findByPatientIdAndStatusOrderByPublishedAtDesc(UUID patientId, String status);
    List<LabReport> findByHospitalIdAndPatientIdOrderByCreatedAtDesc(UUID hospitalId, UUID patientId);
    long countByHospitalIdAndStatusNot(UUID hospitalId, String status);
}
