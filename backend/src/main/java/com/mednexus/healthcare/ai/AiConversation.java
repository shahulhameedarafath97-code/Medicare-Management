package com.mednexus.healthcare.ai;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "ai_conversations")
public class AiConversation {
    @Id
    private UUID id;
    @Column(name = "hospital_id")
    private UUID hospitalId;
    @Column(name = "user_id", nullable = false)
    private UUID userId;
    @Column(name = "assistant_role", nullable = false, length = 64)
    private String assistantRole;
    @Column(nullable = false, columnDefinition = "TEXT")
    private String prompt;
    @Column(nullable = false, columnDefinition = "TEXT")
    private String response;
    @Column(name = "provider_name", nullable = false, length = 64)
    private String providerName;
    @Column(name = "requires_review", nullable = false)
    private boolean requiresReview = false;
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
    public String getPrompt() { return prompt; }
    public void setPrompt(String prompt) { this.prompt = prompt; }
    public String getResponse() { return response; }
    public void setResponse(String response) { this.response = response; }
    public String getProviderName() { return providerName; }
    public void setProviderName(String providerName) { this.providerName = providerName; }
    public boolean isRequiresReview() { return requiresReview; }
    public void setRequiresReview(boolean requiresReview) { this.requiresReview = requiresReview; }
    public Instant getCreatedAt() { return createdAt; }
}
