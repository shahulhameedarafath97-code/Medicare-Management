package com.mednexus.healthcare.clinical;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface ConsultationRepository extends JpaRepository<Consultation, UUID> {
    List<Consultation> findByHospitalIdOrderByCreatedAtDesc(UUID hospitalId);
    List<Consultation> findByHospitalIdAndPatientIdOrderByCreatedAtDesc(UUID hospitalId, UUID patientId);
    List<Consultation> findByPatientIdOrderByCreatedAtDesc(UUID patientId);
    List<Consultation> findByDoctorIdOrderByCreatedAtDesc(UUID doctorId);
}
