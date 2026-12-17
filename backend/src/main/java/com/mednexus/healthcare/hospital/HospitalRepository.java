package com.mednexus.healthcare.hospital;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface HospitalRepository extends JpaRepository<Hospital, UUID> {
    Optional<Hospital> findByHospitalCode(String hospitalCode);
    List<Hospital> findByStatusOrderByCreatedAtDesc(String status);
    List<Hospital> findAllByOrderByCreatedAtDesc();
    long countByStatus(String status);
    List<Hospital> findByStatusAndCityIgnoreCaseOrderByNameAsc(String status, String city);
}
