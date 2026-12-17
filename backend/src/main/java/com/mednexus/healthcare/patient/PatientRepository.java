package com.mednexus.healthcare.patient;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PatientRepository extends JpaRepository<Patient, UUID> {
    Optional<Patient> findByUserId(UUID userId);
    Optional<Patient> findByGlobalPatientId(String globalPatientId);
    Optional<Patient> findByMobileNumber(String mobileNumber);
    Optional<Patient> findByIdentityHash(String identityHash);
    Optional<Patient> findByEmailIgnoreCase(String email);
    List<Patient> findByFullNameContainingIgnoreCaseOrGlobalPatientIdContainingIgnoreCaseOrMobileNumberContaining(
            String name, String globalId, String mobile);
}
