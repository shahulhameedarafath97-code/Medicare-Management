package com.mednexus.healthcare.scan;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "scan_services")
public class ScanServiceEntity {
    @Id
    private UUID id;
    @Column(name = "hospital_id", nullable = false)
    private UUID hospitalId;
    @Column(name = "service_code", nullable = false, length = 32)
    private String serviceCode;
    @Column(nullable = false, length = 160)
    private String name;
    @Column(nullable = false, length = 64)
    private String modality;
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price = BigDecimal.ZERO;
    @Column(name = "working_hours", length = 120)
    private String workingHours;
    @Column(nullable = false)
    private boolean active = true;

    @PrePersist
    void prePersist() { if (id == null) id = UUID.randomUUID(); }

    public UUID getId() { return id; }
    public UUID getHospitalId() { return hospitalId; }
    public void setHospitalId(UUID hospitalId) { this.hospitalId = hospitalId; }
    public String getServiceCode() { return serviceCode; }
    public void setServiceCode(String serviceCode) { this.serviceCode = serviceCode; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getModality() { return modality; }
    public void setModality(String modality) { this.modality = modality; }
    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }
    public String getWorkingHours() { return workingHours; }
    public void setWorkingHours(String workingHours) { this.workingHours = workingHours; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
