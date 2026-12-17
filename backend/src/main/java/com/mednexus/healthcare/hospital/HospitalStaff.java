package com.mednexus.healthcare.hospital;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "hospital_staff")
public class HospitalStaff {

    @Id
    private UUID id;

    @Column(name = "hospital_id", nullable = false)
    private UUID hospitalId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "department_id")
    private UUID departmentId;

    @Column(name = "staff_code", nullable = false, length = 32)
    private String staffCode;

    @Column(name = "staff_type", nullable = false, length = 64)
    private String staffType;

    @Column(name = "enabled_modules", columnDefinition = "TEXT")
    private String enabledModules;

    @Column(name = "custom_permissions", columnDefinition = "TEXT")
    private String customPermissions;

    @Column(name = "restrict_patient_records", nullable = false)
    private boolean restrictPatientRecords = false;

    @Column(nullable = false)
    private boolean active = true;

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
    void preUpdate() {
        updatedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getHospitalId() { return hospitalId; }
    public void setHospitalId(UUID hospitalId) { this.hospitalId = hospitalId; }
    public UUID getUserId() { return userId; }
    public void setUserId(UUID userId) { this.userId = userId; }
    public UUID getDepartmentId() { return departmentId; }
    public void setDepartmentId(UUID departmentId) { this.departmentId = departmentId; }
    public String getStaffCode() { return staffCode; }
    public void setStaffCode(String staffCode) { this.staffCode = staffCode; }
    public String getStaffType() { return staffType; }
    public void setStaffType(String staffType) { this.staffType = staffType; }
    public String getEnabledModules() { return enabledModules; }
    public void setEnabledModules(String enabledModules) { this.enabledModules = enabledModules; }
    public String getCustomPermissions() { return customPermissions; }
    public void setCustomPermissions(String customPermissions) { this.customPermissions = customPermissions; }
    public boolean isRestrictPatientRecords() { return restrictPatientRecords; }
    public void setRestrictPatientRecords(boolean restrictPatientRecords) { this.restrictPatientRecords = restrictPatientRecords; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
