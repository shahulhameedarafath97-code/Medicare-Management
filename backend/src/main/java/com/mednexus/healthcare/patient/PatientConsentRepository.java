package com.mednexus.healthcare.patient;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PatientConsentRepository extends JpaRepository<PatientConsent, UUID> {
    List<PatientConsent> findByPatientIdOrderByGrantedAtDesc(UUID patientId);
    Optional<PatientConsent> findFirstByPatientIdAndTargetHospitalIdAndStatusOrderByGrantedAtDesc(
            UUID patientId, UUID targetHospitalId, String status);
}
