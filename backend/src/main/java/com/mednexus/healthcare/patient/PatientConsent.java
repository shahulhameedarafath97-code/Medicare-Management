package com.mednexus.healthcare.patient;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "patient_consents")
public class PatientConsent {

    @Id
    private UUID id;

    @Column(name = "patient_id", nullable = false)
    private UUID patientId;

    @Column(name = "source_hospital_id")
    private UUID sourceHospitalId;

    @Column(name = "target_hospital_id", nullable = false)
    private UUID targetHospitalId;

    @Column(name = "share_medical_history", nullable = false)
    private boolean shareMedicalHistory = false;

    @Column(name = "share_prescriptions", nullable = false)
    private boolean sharePrescriptions = false;

    @Column(name = "share_lab_reports", nullable = false)
    private boolean shareLabReports = false;

    @Column(name = "share_scan_reports", nullable = false)
    private boolean shareScanReports = false;

    @Column(nullable = false, length = 32)
    private String status = "GRANTED";

    @Column(name = "granted_at", nullable = false)
    private Instant grantedAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @PrePersist
    void prePersist() {
        if (id == null) id = UUID.randomUUID();
        if (grantedAt == null) grantedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getPatientId() { return patientId; }
    public void setPatientId(UUID patientId) { this.patientId = patientId; }
    public UUID getSourceHospitalId() { return sourceHospitalId; }
    public void setSourceHospitalId(UUID sourceHospitalId) { this.sourceHospitalId = sourceHospitalId; }
    public UUID getTargetHospitalId() { return targetHospitalId; }
    public void setTargetHospitalId(UUID targetHospitalId) { this.targetHospitalId = targetHospitalId; }
    public boolean isShareMedicalHistory() { return shareMedicalHistory; }
    public void setShareMedicalHistory(boolean shareMedicalHistory) { this.shareMedicalHistory = shareMedicalHistory; }
    public boolean isSharePrescriptions() { return sharePrescriptions; }
    public void setSharePrescriptions(boolean sharePrescriptions) { this.sharePrescriptions = sharePrescriptions; }
    public boolean isShareLabReports() { return shareLabReports; }
    public void setShareLabReports(boolean shareLabReports) { this.shareLabReports = shareLabReports; }
    public boolean isShareScanReports() { return shareScanReports; }
    public void setShareScanReports(boolean shareScanReports) { this.shareScanReports = shareScanReports; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Instant getGrantedAt() { return grantedAt; }
    public Instant getRevokedAt() { return revokedAt; }
    public void setRevokedAt(Instant revokedAt) { this.revokedAt = revokedAt; }
    public Instant getExpiresAt() { return expiresAt; }
    public void setExpiresAt(Instant expiresAt) { this.expiresAt = expiresAt; }
}
