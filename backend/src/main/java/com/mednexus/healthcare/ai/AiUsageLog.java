package com.mednexus.healthcare.ai;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "ai_usage_logs")
public class AiUsageLog {
    @Id
    private UUID id;
    @Column(name = "hospital_id")
    private UUID hospitalId;
    @Column(name = "user_id", nullable = false)
    private UUID userId;
    @Column(name = "assistant_role", nullable = false, length = 64)
    private String assistantRole;
    @Column(name = "provider_name", nullable = false, length = 64)
    private String providerName;
    @Column(name = "model_name", length = 100)
    private String modelName;
    @Column(name = "prompt_tokens", nullable = false)
    private int promptTokens = 0;
    @Column(name = "completion_tokens", nullable = false)
    private int completionTokens = 0;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @PrePersist
    void prePersist() {
        if (id == null) id = UUID.randomUUID();
        if (createdAt == null) createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getHospitalId() { return hospitalId; }
    public void setHospitalId(UUID hospitalId) { this.hospitalId = hospitalId; }
    public UUID getUserId() { return userId; }
    public void setUserId(UUID userId) { this.userId = userId; }
    public String getAssistantRole() { return assistantRole; }
    public void setAssistantRole(String assistantRole) { this.assistantRole = assistantRole; }
    public String getProviderName() { return providerName; }
    public void setProviderName(String providerName) { this.providerName = providerName; }
    public String getModelName() { return modelName; }
    public void setModelName(String modelName) { this.modelName = modelName; }
    public int getPromptTokens() { return promptTokens; }
    public void setPromptTokens(int promptTokens) { this.promptTokens = promptTokens; }
    public int getCompletionTokens() { return completionTokens; }
    public void setCompletionTokens(int completionTokens) { this.completionTokens = completionTokens; }
    public Instant getCreatedAt() { return createdAt; }
}
