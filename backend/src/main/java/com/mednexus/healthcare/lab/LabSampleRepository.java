package com.mednexus.healthcare.lab;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface LabSampleRepository extends JpaRepository<LabSample, UUID> {
    List<LabSample> findByLabOrderId(UUID labOrderId);
}
