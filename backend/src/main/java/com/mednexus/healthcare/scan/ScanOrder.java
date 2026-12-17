package com.mednexus.healthcare.scan;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "scan_orders")
public class ScanOrder {
    @Id
    private UUID id;
    @Column(name = "order_code", nullable = false, unique = true, length = 32)
    private String orderCode;
    @Column(name = "hospital_id", nullable = false)
    private UUID hospitalId;
    @Column(name = "patient_id", nullable = false)
    private UUID patientId;
    @Column(name = "doctor_id")
    private UUID doctorId;
    @Column(name = "consultation_id")
    private UUID consultationId;
    @Column(name = "scan_service_id", nullable = false)
    private UUID scanServiceId;
    @Column(name = "token_id")
    private UUID tokenId;
    @Column(name = "clinical_indication", columnDefinition = "TEXT")
    private String clinicalIndication;
    @Column(nullable = false, length = 32)
    private String status = "ORDERED";
    @Column(name = "dicom_study_uid", length = 128)
    private String dicomStudyUid;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    void prePersist() {
        if (id == null) id = UUID.randomUUID();
        Instant now = Instant.now();
        if (createdAt == null) createdAt = now;
        if (updatedAt == null) updatedAt = now;
    }

    @PreUpdate
    void preUpdate() { updatedAt = Instant.now(); }

    public UUID getId() { return id; }
    public String getOrderCode() { return orderCode; }
    public void setOrderCode(String orderCode) { this.orderCode = orderCode; }
    public UUID getHospitalId() { return hospitalId; }
    public void setHospitalId(UUID hospitalId) { this.hospitalId = hospitalId; }
    public UUID getPatientId() { return patientId; }
    public void setPatientId(UUID patientId) { this.patientId = patientId; }
    public UUID getDoctorId() { return doctorId; }
    public void setDoctorId(UUID doctorId) { this.doctorId = doctorId; }
    public UUID getConsultationId() { return consultationId; }
    public void setConsultationId(UUID consultationId) { this.consultationId = consultationId; }
    public UUID getScanServiceId() { return scanServiceId; }
    public void setScanServiceId(UUID scanServiceId) { this.scanServiceId = scanServiceId; }
    public UUID getTokenId() { return tokenId; }
    public void setTokenId(UUID tokenId) { this.tokenId = tokenId; }
    public String getClinicalIndication() { return clinicalIndication; }
    public void setClinicalIndication(String clinicalIndication) { this.clinicalIndication = clinicalIndication; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getDicomStudyUid() { return dicomStudyUid; }
    public void setDicomStudyUid(String dicomStudyUid) { this.dicomStudyUid = dicomStudyUid; }
    public Instant getCreatedAt() { return createdAt; }
}
