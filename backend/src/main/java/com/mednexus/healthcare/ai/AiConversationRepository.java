package com.mednexus.healthcare.ai;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface AiConversationRepository extends JpaRepository<AiConversation, UUID> {
    List<AiConversation> findTop30ByUserIdAndAssistantRoleOrderByCreatedAtDesc(UUID userId, String assistantRole);
}
