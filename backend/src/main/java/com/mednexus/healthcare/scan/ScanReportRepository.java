package com.mednexus.healthcare.scan;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface ScanReportRepository extends JpaRepository<ScanReport, UUID> {
    List<ScanReport> findByHospitalIdOrderByCreatedAtDesc(UUID hospitalId);
    List<ScanReport> findByPatientIdAndStatusOrderByPublishedAtDesc(UUID patientId, String status);
    List<ScanReport> findByHospitalIdAndPatientIdOrderByCreatedAtDesc(UUID hospitalId, UUID patientId);
    long countByHospitalIdAndStatusNot(UUID hospitalId, String status);
}
