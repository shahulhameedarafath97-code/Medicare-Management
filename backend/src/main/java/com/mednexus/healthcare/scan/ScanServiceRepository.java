package com.mednexus.healthcare.scan;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface ScanServiceRepository extends JpaRepository<ScanServiceEntity, UUID> {
    List<ScanServiceEntity> findByHospitalIdOrderByNameAsc(UUID hospitalId);
    List<ScanServiceEntity> findByHospitalIdAndActiveTrueOrderByNameAsc(UUID hospitalId);
}
