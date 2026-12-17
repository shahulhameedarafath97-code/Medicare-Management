package com.mednexus.healthcare.lab;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "lab_order_items")
public class LabOrderItem {
    @Id
    private UUID id;
    @Column(name = "lab_order_id", nullable = false)
    private UUID labOrderId;
    @Column(name = "lab_test_id", nullable = false)
    private UUID labTestId;
    @Column(name = "test_name", nullable = false, length = 160)
    private String testName;
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price = BigDecimal.ZERO;

    @PrePersist
    void prePersist() { if (id == null) id = UUID.randomUUID(); }

    public UUID getId() { return id; }
    public UUID getLabOrderId() { return labOrderId; }
    public void setLabOrderId(UUID labOrderId) { this.labOrderId = labOrderId; }
    public UUID getLabTestId() { return labTestId; }
    public void setLabTestId(UUID labTestId) { this.labTestId = labTestId; }
    public String getTestName() { return testName; }
    public void setTestName(String testName) { this.testName = testName; }
    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }
}
