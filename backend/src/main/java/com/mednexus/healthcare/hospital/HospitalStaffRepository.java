package com.mednexus.healthcare.hospital;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface HospitalStaffRepository extends JpaRepository<HospitalStaff, UUID> {
    List<HospitalStaff> findByHospitalIdOrderByCreatedAtDesc(UUID hospitalId);
    Optional<HospitalStaff> findByUserId(UUID userId);
    long countByHospitalId(UUID hospitalId);
}
