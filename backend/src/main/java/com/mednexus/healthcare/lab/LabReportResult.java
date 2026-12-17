package com.mednexus.healthcare.lab;

import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name = "lab_report_results")
public class LabReportResult {
    @Id
    private UUID id;
    @Column(name = "lab_report_id", nullable = false)
    private UUID labReportId;
    @Column(name = "parameter_name", nullable = false, length = 160)
    private String parameterName;
    @Column(name = "result_value", nullable = false, length = 160)
    private String resultValue;
    @Column(length = 64)
    private String unit;
    @Column(name = "reference_range", length = 120)
    private String referenceRange;
    @Column(length = 32)
    private String flag;

    @PrePersist
    void prePersist() { if (id == null) id = UUID.randomUUID(); }

    public UUID getId() { return id; }
    public UUID getLabReportId() { return labReportId; }
    public void setLabReportId(UUID labReportId) { this.labReportId = labReportId; }
    public String getParameterName() { return parameterName; }
    public void setParameterName(String parameterName) { this.parameterName = parameterName; }
    public String getResultValue() { return resultValue; }
    public void setResultValue(String resultValue) { this.resultValue = resultValue; }
    public String getUnit() { return unit; }
    public void setUnit(String unit) { this.unit = unit; }
    public String getReferenceRange() { return referenceRange; }
    public void setReferenceRange(String referenceRange) { this.referenceRange = referenceRange; }
    public String getFlag() { return flag; }
    public void setFlag(String flag) { this.flag = flag; }
}
