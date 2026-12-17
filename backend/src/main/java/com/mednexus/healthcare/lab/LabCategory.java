package com.mednexus.healthcare.lab;

import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name = "lab_categories")
public class LabCategory {
    @Id
    private UUID id;
    @Column(name = "hospital_id", nullable = false)
    private UUID hospitalId;
    @Column(nullable = false, length = 120)
    private String name;
    private String description;
    @Column(nullable = false)
    private boolean active = true;

    @PrePersist
    void prePersist() { if (id == null) id = UUID.randomUUID(); }

    public UUID getId() { return id; }
    public UUID getHospitalId() { return hospitalId; }
    public void setHospitalId(UUID hospitalId) { this.hospitalId = hospitalId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
