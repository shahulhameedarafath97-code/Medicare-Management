package com.mednexus.healthcare.ai;

public interface AiProvider {
    record AiResult(String content, String providerName, String modelName, int promptTokens, int completionTokens) {}

    boolean isAvailable();
    AiResult generate(String systemPrompt, String userPrompt);
}
