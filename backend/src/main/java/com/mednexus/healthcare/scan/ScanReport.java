package com.mednexus.healthcare.scan;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "scan_reports")
public class ScanReport {
    @Id
    private UUID id;
    @Column(name = "report_code", nullable = false, unique = true, length = 32)
    private String reportCode;
    @Column(name = "hospital_id", nullable = false)
    private UUID hospitalId;
    @Column(name = "patient_id", nullable = false)
    private UUID patientId;
    @Column(name = "scan_order_id", nullable = false)
    private UUID scanOrderId;
    @Column(nullable = false, columnDefinition = "TEXT")
    private String findings;
    @Column(nullable = false, columnDefinition = "TEXT")
    private String impression;
    @Column(nullable = false, length = 32)
    private String status = "DRAFT";
    @Column(name = "technician_user_id")
    private UUID technicianUserId;
    @Column(name = "verified_by_user_id")
    private UUID verifiedByUserId;
    @Column(name = "image_storage_key", length = 512)
    private String imageStorageKey;
    @Column(name = "dicom_pacs_reference")
    private String dicomPacsReference;
    @Column(name = "verified_at")
    private Instant verifiedAt;
    @Column(name = "published_at")
    private Instant publishedAt;
    @Column(name = "amendment_of_id")
    private UUID amendmentOfId;
    @Column(name = "amendment_reason", columnDefinition = "TEXT")
    private String amendmentReason;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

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
    public UUID getScanOrderId() { return scanOrderId; }
    public void setScanOrderId(UUID scanOrderId) { this.scanOrderId = scanOrderId; }
    public String getFindings() { return findings; }
    public void setFindings(String findings) { this.findings = findings; }
    public String getImpression() { return impression; }
    public void setImpression(String impression) { this.impression = impression; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public UUID getTechnicianUserId() { return technicianUserId; }
    public void setTechnicianUserId(UUID technicianUserId) { this.technicianUserId = technicianUserId; }
    public UUID getVerifiedByUserId() { return verifiedByUserId; }
    public void setVerifiedByUserId(UUID verifiedByUserId) { this.verifiedByUserId = verifiedByUserId; }
    public String getImageStorageKey() { return imageStorageKey; }
    public void setImageStorageKey(String imageStorageKey) { this.imageStorageKey = imageStorageKey; }
    public String getDicomPacsReference() { return dicomPacsReference; }
    public void setDicomPacsReference(String dicomPacsReference) { this.dicomPacsReference = dicomPacsReference; }
    public Instant getVerifiedAt() { return verifiedAt; }
    public void setVerifiedAt(Instant verifiedAt) { this.verifiedAt = verifiedAt; }
    public Instant getPublishedAt() { return publishedAt; }
    public void setPublishedAt(Instant publishedAt) { this.publishedAt = publishedAt; }
    public UUID getAmendmentOfId() { return amendmentOfId; }
    public void setAmendmentOfId(UUID amendmentOfId) { this.amendmentOfId = amendmentOfId; }
    public String getAmendmentReason() { return amendmentReason; }
    public void setAmendmentReason(String amendmentReason) { this.amendmentReason = amendmentReason; }
    public Instant getCreatedAt() { return createdAt; }
}
