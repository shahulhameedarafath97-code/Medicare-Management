package com.mednexus.healthcare.token;

import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface TokenRepository extends JpaRepository<Token, UUID> {
    List<Token> findByHospitalIdAndAppointmentDateOrderByTokenNumberAsc(UUID hospitalId, LocalDate date);
    List<Token> findByHospitalIdAndTargetTypeAndTargetIdAndAppointmentDateOrderByTokenNumberAsc(
            UUID hospitalId, String targetType, UUID targetId, LocalDate date);
    List<Token> findByPatientIdOrderByAppointmentDateDescCreatedAtDesc(UUID patientId);
    boolean existsByHospitalIdAndTargetTypeAndTargetIdAndPatientIdAndAppointmentDateAndStatusNotIn(
            UUID hospitalId, String targetType, UUID targetId, UUID patientId, LocalDate date, Collection<String> excludedStatuses);
    long countByHospitalIdAndAppointmentDate(UUID hospitalId, LocalDate date);
    long countByHospitalIdAndAppointmentDateAndStatusIn(UUID hospitalId, LocalDate date, Collection<String> statuses);
    long countByHospitalIdAndTargetTypeAndTargetIdAndAppointmentDateAndStatusNotIn(
            UUID hospitalId, String targetType, UUID targetId, LocalDate date, Collection<String> excludedStatuses);
}
