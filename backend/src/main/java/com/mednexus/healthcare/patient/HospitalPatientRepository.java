package com.mednexus.healthcare.patient;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface HospitalPatientRepository extends JpaRepository<HospitalPatient, UUID> {
    Optional<HospitalPatient> findByHospitalIdAndPatientId(UUID hospitalId, UUID patientId);
    List<HospitalPatient> findByHospitalIdOrderByLastVisitAtDesc(UUID hospitalId);
    List<HospitalPatient> findByPatientIdOrderByLastVisitAtDesc(UUID patientId);
    long countByHospitalId(UUID hospitalId);
}
