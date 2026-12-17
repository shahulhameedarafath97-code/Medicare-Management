package com.mednexus.healthcare.lab;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "lab_tests")
public class LabTest {
    @Id
    private UUID id;
    @Column(name = "hospital_id", nullable = false)
    private UUID hospitalId;
    @Column(name = "category_id")
    private UUID categoryId;
    @Column(name = "test_code", nullable = false, length = 32)
    private String testCode;
    @Column(nullable = false, length = 160)
    private String name;
    @Column(name = "sample_type", nullable = false, length = 80)
    private String sampleType;
    @Column(name = "parameters_json", columnDefinition = "TEXT")
    private String parametersJson;
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price = BigDecimal.ZERO;
    @Column(name = "turnaround_hours", nullable = false)
    private int turnaroundHours = 24;
    @Column(nullable = false)
    private boolean active = true;

    @PrePersist
    void prePersist() { if (id == null) id = UUID.randomUUID(); }

    public UUID getId() { return id; }
    public UUID getHospitalId() { return hospitalId; }
    public void setHospitalId(UUID hospitalId) { this.hospitalId = hospitalId; }
    public UUID getCategoryId() { return categoryId; }
    public void setCategoryId(UUID categoryId) { this.categoryId = categoryId; }
    public String getTestCode() { return testCode; }
    public void setTestCode(String testCode) { this.testCode = testCode; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getSampleType() { return sampleType; }
    public void setSampleType(String sampleType) { this.sampleType = sampleType; }
    public String getParametersJson() { return parametersJson; }
    public void setParametersJson(String parametersJson) { this.parametersJson = parametersJson; }
    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }
    public int getTurnaroundHours() { return turnaroundHours; }
    public void setTurnaroundHours(int turnaroundHours) { this.turnaroundHours = turnaroundHours; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
