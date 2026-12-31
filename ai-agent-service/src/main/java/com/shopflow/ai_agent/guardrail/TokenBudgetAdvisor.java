package com.shopflow.ai_agent.guardrail;

import java.time.LocalDate;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;

@Component
public class TokenBudgetAdvisor implements CallAdvisor {

    private static final Logger log = LoggerFactory.getLogger(TokenBudgetAdvisor.class);
    public static final String USER_ID_KEY = "shopflow_user_id";

    private final long maxDailyTokensPerUser;
    private final MeterRegistry meterRegistry;
    private final Map<String, AtomicLong> dailyUsage = new ConcurrentHashMap<>();

    public TokenBudgetAdvisor(
            @Value("${shopflow.ai.max-daily-tokens-per-user:50000}") long maxDailyTokensPerUser,
            MeterRegistry meterRegistry) {
        this.maxDailyTokensPerUser = maxDailyTokensPerUser;
        this.meterRegistry = meterRegistry;
    }

    @Override
    public String getName() {
        // TODO Auto-generated method stub
        return "TokenBudgetAdvisor";
    }

    @Override
    public int getOrder() {
        return 0;
    }

    @Override
    public ChatClientResponse adviseCall(ChatClientRequest request, CallAdvisorChain chain) {
       
        String userId = String.valueOf(request.context().getOrDefault(USER_ID_KEY, "anonymous"));
        String bucketKey = userId + ":" + LocalDate.now();
        AtomicLong used = dailyUsage.computeIfAbsent(bucketKey, k -> new AtomicLong(0));

        if (used.get() >= maxDailyTokensPerUser) {
            throw new IllegalStateException("Daily AI token budget exceeded for user: " + userId);
        }

        ChatClientResponse response = chain.nextCall(request);

        if (response.chatResponse() != null && response.chatResponse().getMetadata() != null) {
            Usage usage = response.chatResponse().getMetadata().getUsage();
            if (usage != null) {
                long promptTokens = usage.getPromptTokens() != null ? usage.getPromptTokens() : 0;
                long completionTokens = usage.getCompletionTokens() != null ? usage.getCompletionTokens() : 0;
                long total = usage.getTotalTokens() != null ? usage.getTotalTokens()
                        : (promptTokens + completionTokens);

                long newTotal = used.addAndGet(total);

                Counter.builder("shopflow.ai.tokens.used")
                        .tag("type", "input")
                        .register(meterRegistry)
                        .increment(promptTokens);
                Counter.builder("shopflow.ai.tokens.used")
                        .tag("type", "output")
                        .register(meterRegistry)
                        .increment(completionTokens);

                log.info("AI usage user={} input={} output={} total={} dailyCumulative={}/{}",
                        userId, promptTokens, completionTokens, total, newTotal, maxDailyTokensPerUser);
            }
        }
        return response;
    }

    public long getUsedTokensToday(String userId) {
        AtomicLong used = dailyUsage.get(userId + ":" + LocalDate.now());
        return used != null ? used.get() : 0L;
    }

}
