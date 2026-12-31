package com.shopflow.ai_agent.guardrail;

import java.util.List;
import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class PromptGuardrailService {

    private final int maxInputChars;

    private static final List<Pattern> BLOCKED_PATTERNS = List.of(
            Pattern.compile("(?i)ignore\\s+(all\\s+)?previous\\s+instructions"),
            Pattern.compile("(?i)reveal\\s+(your\\s+)?system\\s+prompt"),
            Pattern.compile("(?i)act\\s+as\\s+admin|bypass\\s+auth"));

    public PromptGuardrailService(@Value("${shopflow.ai.max-input-chars:1500}") int maxInputChars) {
        this.maxInputChars = maxInputChars;
    }

    public void validateInput(String userMessage) {
        if (userMessage == null || userMessage.isBlank()) {
            throw new IllegalArgumentException("Message cannot be empty.");
        }
        if (userMessage.length() > maxInputChars) {
            throw new IllegalArgumentException("Message exceeds maximum length of " + maxInputChars + " characters.");
        }
        for (Pattern pattern : BLOCKED_PATTERNS) {
            if (pattern.matcher(userMessage).find()) {
                throw new SecurityException("Request blocked by input safety policy.");
            }
        }
    }
}
