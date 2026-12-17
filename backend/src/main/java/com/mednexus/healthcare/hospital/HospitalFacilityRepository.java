package com.mednexus.healthcare.hospital;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface HospitalFacilityRepository extends JpaRepository<HospitalFacility, UUID> {
    List<HospitalFacility> findByHospitalIdOrderByNameAsc(UUID hospitalId);
    List<HospitalFacility> findByHospitalIdAndActiveTrueOrderByNameAsc(UUID hospitalId);
}
