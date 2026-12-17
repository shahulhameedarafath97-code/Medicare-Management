package com.mednexus.healthcare.lab;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface LabTestRepository extends JpaRepository<LabTest, UUID> {
    List<LabTest> findByHospitalIdOrderByNameAsc(UUID hospitalId);
    List<LabTest> findByHospitalIdAndActiveTrueOrderByNameAsc(UUID hospitalId);
}
