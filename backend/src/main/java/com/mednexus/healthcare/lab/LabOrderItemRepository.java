package com.mednexus.healthcare.lab;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface LabOrderItemRepository extends JpaRepository<LabOrderItem, UUID> {
}
