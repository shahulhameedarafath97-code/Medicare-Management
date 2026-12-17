package com.mednexus.healthcare.lab;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "lab_samples")
public class LabSample {
    @Id
    private UUID id;
    @Column(name = "hospital_id", nullable = false)
    private UUID hospitalId;
    @Column(name = "lab_order_id", nullable = false)
    private UUID labOrderId;
    @Column(name = "sample_barcode", nullable = false, unique = true, length = 64)
    private String sampleBarcode;
    @Column(name = "sample_type", nullable = false, length = 80)
    private String sampleType;
    @Column(nullable = false, length = 32)
    private String status = "COLLECTED";
    @Column(name = "collected_by_user_id")
    private UUID collectedByUserId;
    @Column(name = "collected_at", nullable = false)
    private Instant collectedAt;

    @PrePersist
    void prePersist() {
        if (id == null) id = UUID.randomUUID();
        if (collectedAt == null) collectedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getHospitalId() { return hospitalId; }
    public void setHospitalId(UUID hospitalId) { this.hospitalId = hospitalId; }
    public UUID getLabOrderId() { return labOrderId; }
    public void setLabOrderId(UUID labOrderId) { this.labOrderId = labOrderId; }
    public String getSampleBarcode() { return sampleBarcode; }
    public void setSampleBarcode(String sampleBarcode) { this.sampleBarcode = sampleBarcode; }
    public String getSampleType() { return sampleType; }
    public void setSampleType(String sampleType) { this.sampleType = sampleType; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public UUID getCollectedByUserId() { return collectedByUserId; }
    public void setCollectedByUserId(UUID collectedByUserId) { this.collectedByUserId = collectedByUserId; }
    public Instant getCollectedAt() { return collectedAt; }
}
