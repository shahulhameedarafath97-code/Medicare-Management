package com.mednexus.healthcare.clinical;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface PrescriptionRepository extends JpaRepository<Prescription, UUID> {
    List<Prescription> findByHospitalIdOrderByCreatedAtDesc(UUID hospitalId);
    List<Prescription> findByHospitalIdAndPatientIdOrderByCreatedAtDesc(UUID hospitalId, UUID patientId);
    List<Prescription> findByPatientIdOrderByCreatedAtDesc(UUID patientId);
}
