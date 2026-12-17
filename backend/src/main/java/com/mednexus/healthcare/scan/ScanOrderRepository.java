package com.mednexus.healthcare.scan;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface ScanOrderRepository extends JpaRepository<ScanOrder, UUID> {
    List<ScanOrder> findByHospitalIdOrderByCreatedAtDesc(UUID hospitalId);
    List<ScanOrder> findByPatientIdOrderByCreatedAtDesc(UUID patientId);
    long countByHospitalIdAndStatusNot(UUID hospitalId, String status);
}
