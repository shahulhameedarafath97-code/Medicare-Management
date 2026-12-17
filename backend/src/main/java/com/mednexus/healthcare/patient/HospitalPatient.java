package com.mednexus.healthcare.patient;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "hospital_patients")
public class HospitalPatient {

    @Id
    private UUID id;

    @Column(name = "hospital_id", nullable = false)
    private UUID hospitalId;

    @Column(name = "patient_id", nullable = false)
    private UUID patientId;

    @Column(name = "hospital_mrn", nullable = false, length = 64)
    private String hospitalMrn;

    @Column(name = "registered_via", nullable = false, length = 32)
    private String registeredVia;

    @Column(name = "first_visit_at", nullable = false)
    private Instant firstVisitAt;

    @Column(name = "last_visit_at", nullable = false)
    private Instant lastVisitAt;

    @PrePersist
    void prePersist() {
        if (id == null) id = UUID.randomUUID();
        Instant now = Instant.now();
        if (firstVisitAt == null) firstVisitAt = now;
        if (lastVisitAt == null) lastVisitAt = now;
    }

    public UUID getId() { return id; }
    public UUID getHospitalId() { return hospitalId; }
    public void setHospitalId(UUID hospitalId) { this.hospitalId = hospitalId; }
    public UUID getPatientId() { return patientId; }
    public void setPatientId(UUID patientId) { this.patientId = patientId; }
    public String getHospitalMrn() { return hospitalMrn; }
    public void setHospitalMrn(String hospitalMrn) { this.hospitalMrn = hospitalMrn; }
    public String getRegisteredVia() { return registeredVia; }
    public void setRegisteredVia(String registeredVia) { this.registeredVia = registeredVia; }
    public Instant getFirstVisitAt() { return firstVisitAt; }
    public Instant getLastVisitAt() { return lastVisitAt; }
    public void setLastVisitAt(Instant lastVisitAt) { this.lastVisitAt = lastVisitAt; }
}
