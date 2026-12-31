package com.shopflow.ai_agent.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.model.Generation;

import org.springframework.stereotype.Component;

@Component
public class ChatFlowLoggingAdvisor implements CallAdvisor {

    private static final Logger log = LoggerFactory.getLogger(ChatFlowLoggingAdvisor.class);
    private static final int MAX_LOG_CHARS = 500;

    @Override
    public String getName() {
        return "chatFlowLoggingAdvisor";
    }

    @Override
    public int getOrder() {
        return 100;
    }

    @Override
    public ChatClientResponse adviseCall(ChatClientRequest request, CallAdvisorChain chain) {
        if (log.isDebugEnabled()) {
            for (Message message : request.prompt().getInstructions()) {
                log.debug("llm.request role={} text={}",
                        message.getMessageType(), clip(message.getText()));
            }
        }

        ChatClientResponse response = chain.nextCall(request);

        if (response.chatResponse() != null) {
            for (Generation generation : response.chatResponse().getResults()) {
                var assistant = generation.getOutput();

                if (assistant.hasToolCalls()) {
                    assistant.getToolCalls().forEach(call ->
                            log.debug("llm.tool_suggested name={} args={}",
                                    call.name(), clip(call.arguments())));
                }

                if (assistant.getText() != null && !assistant.getText().isBlank()) {
                    log.debug("llm.response text={}", clip(assistant.getText()));
                }
            }
        }

        return response;
    }

    private static String clip(String text) {
        if (text == null) {
            return "";
        }
        return text.length() <= MAX_LOG_CHARS
                ? text
                : text.substring(0, MAX_LOG_CHARS) + "...";
    }
}