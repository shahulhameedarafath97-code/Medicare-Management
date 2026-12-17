package com.mednexus.healthcare.hospital;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface DepartmentRepository extends JpaRepository<Department, UUID> {
    List<Department> findByHospitalIdOrderByNameAsc(UUID hospitalId);
    List<Department> findByHospitalIdAndActiveTrueOrderByNameAsc(UUID hospitalId);
    long countByHospitalId(UUID hospitalId);
}
