package com.mednexus.healthcare.lab;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface LabCategoryRepository extends JpaRepository<LabCategory, UUID> {
    List<LabCategory> findByHospitalIdOrderByNameAsc(UUID hospitalId);
}
