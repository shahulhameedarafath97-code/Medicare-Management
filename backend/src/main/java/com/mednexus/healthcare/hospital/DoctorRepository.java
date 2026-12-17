package com.mednexus.healthcare.hospital;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DoctorRepository extends JpaRepository<Doctor, UUID> {
    List<Doctor> findByHospitalIdOrderByFullNameAsc(UUID hospitalId);
    List<Doctor> findByHospitalIdAndActiveTrueOrderByFullNameAsc(UUID hospitalId);
    Optional<Doctor> findByUserId(UUID userId);
    long countByHospitalId(UUID hospitalId);
    long countByHospitalIdAndActiveTrue(UUID hospitalId);
}
