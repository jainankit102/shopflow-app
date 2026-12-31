package com.shopflow.ai_agent.controller;

import java.util.Map;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.shopflow.ai_agent.guardrail.TokenBudgetAdvisor;
import com.shopflow.ai_agent.service.ShopFlowAgentService;

@RestController
@RequestMapping("/api/ai")
public class AiChatController {

    private final ShopFlowAgentService agentService;
    private final TokenBudgetAdvisor tokenBudgetAdvisor;

    public AiChatController(ShopFlowAgentService agentService, TokenBudgetAdvisor tokenBudgetAdvisor) {
        this.agentService = agentService;
        this.tokenBudgetAdvisor = tokenBudgetAdvisor;
    }

    public record ChatRequest(String conversationId, String message) {
    }

    public record ChatResponse(String conversationId, String reply) {
    }

    @PostMapping("/chat")
    public ResponseEntity<ChatResponse> chat(
            @RequestHeader(value = "X-User-Id", defaultValue = "user-101") String userId,
            @RequestBody ChatRequest request) {

        String convId = (request.conversationId() != null && !request.conversationId().isBlank())
                ? request.conversationId()
                : UUID.randomUUID().toString();

        String reply = agentService.chat(userId, convId, request.message());
        return ResponseEntity.ok(new ChatResponse(convId, reply));
    }

    @DeleteMapping("/chat/{conversationId}")
    public ResponseEntity<Void> clearSession(
            @RequestHeader(value = "X-User-Id", defaultValue = "user-101") String userId,
            @PathVariable String conversationId) {
        agentService.clearConversation(userId, conversationId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/usage")
    public ResponseEntity<Map<String, Object>> usage(
            @RequestHeader(value = "X-User-Id", defaultValue = "user-101") String userId) {
        return ResponseEntity.ok(Map.of(
                "userId", userId,
                "tokensUsedToday", tokenBudgetAdvisor.getUsedTokensToday(userId)));
    }

}
