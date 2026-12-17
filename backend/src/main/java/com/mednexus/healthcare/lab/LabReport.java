package com.mednexus.healthcare.lab;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "lab_reports")
public class LabReport {
    @Id
    private UUID id;
    @Column(name = "report_code", nullable = false, unique = true, length = 32)
    private String reportCode;
    @Column(name = "hospital_id", nullable = false)
    private UUID hospitalId;
    @Column(name = "patient_id", nullable = false)
    private UUID patientId;
    @Column(name = "lab_order_id", nullable = false)
    private UUID labOrderId;
    @Column(name = "doctor_id")
    private UUID doctorId;
    @Column(name = "test_name", nullable = false, length = 160)
    private String testName;
    @Column(name = "sample_type", length = 80)
    private String sampleType;
    @Column(name = "sample_collection_date")
    private Instant sampleCollectionDate;
    @Column(nullable = false, length = 32)
    private String status = "DRAFT";
    @Column(name = "technician_user_id")
    private UUID technicianUserId;
    @Column(name = "verified_by_user_id")
    private UUID verifiedByUserId;
    @Column(name = "verified_at")
    private Instant verifiedAt;
    @Column(name = "published_at")
    private Instant publishedAt;
    @Column(name = "amendment_of_id")
    private UUID amendmentOfId;
    @Column(name = "amendment_reason", columnDefinition = "TEXT")
    private String amendmentReason;
    @Column(columnDefinition = "TEXT")
    private String remarks;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @OneToMany(mappedBy = "labReportId", cascade = CascadeType.ALL, fetch = FetchType.EAGER)
    private List<LabReportResult> results = new ArrayList<>();

    @PrePersist
    void prePersist() {
        if (id == null) id = UUID.randomUUID();
        if (createdAt == null) createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public String getReportCode() { return reportCode; }
    public void setReportCode(String reportCode) { this.reportCode = reportCode; }
    public UUID getHospitalId() { return hospitalId; }
    public void setHospitalId(UUID hospitalId) { this.hospitalId = hospitalId; }
    public UUID getPatientId() { return patientId; }
    public void setPatientId(UUID patientId) { this.patientId = patientId; }
    public UUID getLabOrderId() { return labOrderId; }
    public void setLabOrderId(UUID labOrderId) { this.labOrderId = labOrderId; }
    public UUID getDoctorId() { return doctorId; }
    public void setDoctorId(UUID doctorId) { this.doctorId = doctorId; }
    public String getTestName() { return testName; }
    public void setTestName(String testName) { this.testName = testName; }
    public String getSampleType() { return sampleType; }
    public void setSampleType(String sampleType) { this.sampleType = sampleType; }
    public Instant getSampleCollectionDate() { return sampleCollectionDate; }
    public void setSampleCollectionDate(Instant sampleCollectionDate) { this.sampleCollectionDate = sampleCollectionDate; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public UUID getTechnicianUserId() { return technicianUserId; }
    public void setTechnicianUserId(UUID technicianUserId) { this.technicianUserId = technicianUserId; }
    public UUID getVerifiedByUserId() { return verifiedByUserId; }
    public void setVerifiedByUserId(UUID verifiedByUserId) { this.verifiedByUserId = verifiedByUserId; }
    public Instant getVerifiedAt() { return verifiedAt; }
    public void setVerifiedAt(Instant verifiedAt) { this.verifiedAt = verifiedAt; }
    public Instant getPublishedAt() { return publishedAt; }
    public void setPublishedAt(Instant publishedAt) { this.publishedAt = publishedAt; }
    public UUID getAmendmentOfId() { return amendmentOfId; }
    public void setAmendmentOfId(UUID amendmentOfId) { this.amendmentOfId = amendmentOfId; }
    public String getAmendmentReason() { return amendmentReason; }
    public void setAmendmentReason(String amendmentReason) { this.amendmentReason = amendmentReason; }
    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }
    public Instant getCreatedAt() { return createdAt; }
    public List<LabReportResult> getResults() { return results; }
}
