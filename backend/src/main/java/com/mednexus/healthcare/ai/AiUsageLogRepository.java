package com.mednexus.healthcare.ai;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface AiUsageLogRepository extends JpaRepository<AiUsageLog, UUID> {
    long countByAssistantRole(String assistantRole);
    long countByHospitalId(UUID hospitalId);
}
