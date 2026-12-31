package com.shopflow.ai_agent.service;

import java.util.Map;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import com.shopflow.ai_agent.guardrail.PromptGuardrailService;
import com.shopflow.ai_agent.guardrail.TokenBudgetAdvisor;
import org.springframework.core.env.Environment;

@Service
public class ShopFlowAgentService {

    private static final Logger log = LoggerFactory.getLogger(ShopFlowAgentService.class);

    private final ChatClient chatClient;
    private final ChatMemory chatMemory;
    private final Environment environment;
    private final PromptGuardrailService guardrailService;

    public ShopFlowAgentService(
            ChatClient shopFlowChatClient,
            ChatMemory chatMemory,
            PromptGuardrailService guardrailService,
            Environment environment) {
        this.chatClient = shopFlowChatClient;
        this.chatMemory = chatMemory;
        this.guardrailService = guardrailService;
        this.environment = environment;
    }

    public String chat(String userId, String conversationId, String userMessage) {
        guardrailService.validateInput(userMessage);

        String scopedConversationId = userId + ":" + conversationId;

        String turnId = UUID.randomUUID().toString();
        log.debug("chat.start turn={} conversation={} input={}",
                turnId, conversationId, clip(userMessage));

        String key = environment.getProperty("spring.ai.google.genai.api-key");
        log.info("Gemini API key configured: {}", StringUtils.hasText(key));

        String response = chatClient.prompt()
                .user(userMessage)
                // Propagated out-of-band to MCP Server's McpMeta (LLM cannot spoof userId)
                .toolContext(Map.of("userId", userId))
                .advisors(spec -> spec
                        .param(ChatMemory.CONVERSATION_ID, scopedConversationId)
                        .param(TokenBudgetAdvisor.USER_ID_KEY, userId))
                .call()
                .content();
        log.debug("chat.complete turn={} output={}", turnId, clip(response));
        return response;
    }

    public void clearConversation(String userId, String conversationId) {
        chatMemory.clear(userId + ":" + conversationId);
    }

    private static String clip(String text) {
        if (text == null) {
            return "";
        }
        return text.length() <= 500 ? text : text.substring(0, 500) + "...";
    }
}
