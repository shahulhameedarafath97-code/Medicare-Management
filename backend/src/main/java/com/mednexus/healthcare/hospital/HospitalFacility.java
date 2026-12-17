package com.mednexus.healthcare.hospital;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalTime;
import java.util.UUID;

@Entity
@Table(name = "hospital_facilities")
public class HospitalFacility {

    @Id
    private UUID id;

    @Column(name = "hospital_id", nullable = false)
    private UUID hospitalId;

    @Column(name = "facility_code", nullable = false, length = 32)
    private String facilityCode;

    @Column(nullable = false, length = 160)
    private String name;

    @Column(name = "facility_type", nullable = false, length = 64)
    private String facilityType;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "schedule_summary")
    private String scheduleSummary;

    @Column(name = "booking_start_time", nullable = false)
    private LocalTime bookingStartTime = LocalTime.of(8, 0);

    @Column(name = "booking_end_time", nullable = false)
    private LocalTime bookingEndTime = LocalTime.of(20, 0);

    @Column(name = "daily_token_limit", nullable = false)
    private int dailyTokenLimit = 50;

    @Column(name = "walk_in_allowed", nullable = false)
    private boolean walkInAllowed = true;

    @Column(name = "online_booking_allowed", nullable = false)
    private boolean onlineBookingAllowed = true;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal fee = BigDecimal.ZERO;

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
    public String getFacilityCode() { return facilityCode; }
    public void setFacilityCode(String facilityCode) { this.facilityCode = facilityCode; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getFacilityType() { return facilityType; }
    public void setFacilityType(String facilityType) { this.facilityType = facilityType; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getScheduleSummary() { return scheduleSummary; }
    public void setScheduleSummary(String scheduleSummary) { this.scheduleSummary = scheduleSummary; }
    public LocalTime getBookingStartTime() { return bookingStartTime; }
    public void setBookingStartTime(LocalTime bookingStartTime) { this.bookingStartTime = bookingStartTime; }
    public LocalTime getBookingEndTime() { return bookingEndTime; }
    public void setBookingEndTime(LocalTime bookingEndTime) { this.bookingEndTime = bookingEndTime; }
    public int getDailyTokenLimit() { return dailyTokenLimit; }
    public void setDailyTokenLimit(int dailyTokenLimit) { this.dailyTokenLimit = dailyTokenLimit; }
    public boolean isWalkInAllowed() { return walkInAllowed; }
    public void setWalkInAllowed(boolean walkInAllowed) { this.walkInAllowed = walkInAllowed; }
    public boolean isOnlineBookingAllowed() { return onlineBookingAllowed; }
    public void setOnlineBookingAllowed(boolean onlineBookingAllowed) { this.onlineBookingAllowed = onlineBookingAllowed; }
    public BigDecimal getFee() { return fee; }
    public void setFee(BigDecimal fee) { this.fee = fee; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
