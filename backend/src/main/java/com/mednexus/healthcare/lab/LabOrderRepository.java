package com.mednexus.healthcare.lab;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface LabOrderRepository extends JpaRepository<LabOrder, UUID> {
    List<LabOrder> findByHospitalIdOrderByCreatedAtDesc(UUID hospitalId);
    List<LabOrder> findByPatientIdOrderByCreatedAtDesc(UUID patientId);
    long countByHospitalIdAndStatusNot(UUID hospitalId, String status);
}
