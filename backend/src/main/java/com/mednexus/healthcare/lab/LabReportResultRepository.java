package com.mednexus.healthcare.lab;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface LabReportResultRepository extends JpaRepository<LabReportResult, UUID> {
}
