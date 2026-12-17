package com.mednexus.healthcare.token;

import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface AppointmentRepository extends JpaRepository<Appointment, UUID> {
    List<Appointment> findByHospitalIdAndAppointmentDateOrderByCreatedAtDesc(UUID hospitalId, LocalDate date);
    List<Appointment> findByHospitalIdOrderByAppointmentDateDescCreatedAtDesc(UUID hospitalId);
    List<Appointment> findByPatientIdOrderByAppointmentDateDescCreatedAtDesc(UUID patientId);
    List<Appointment> findByDoctorIdAndAppointmentDateOrderByCreatedAtAsc(UUID doctorId, LocalDate date);
    long countByHospitalIdAndAppointmentDate(UUID hospitalId, LocalDate date);
}
