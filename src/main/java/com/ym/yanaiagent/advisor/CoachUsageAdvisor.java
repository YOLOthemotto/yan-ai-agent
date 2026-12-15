package com.ym.yanaiagent.advisor;

import com.ym.yanaiagent.model.enums.CoachMode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisor;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisorChain;
import org.springframework.ai.chat.metadata.EmptyUsage;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.tokenizer.TokenCountEstimator;
import org.springframework.core.Ordered;
import reactor.core.publisher.Flux;

import java.util.concurrent.atomic.AtomicReference;

/** 记录模型调用的 Token 计数和模板标识。 */
@Slf4j
public record CoachUsageAdvisor(TokenCountEstimator estimator, String requestId, String version, CoachMode mode, int attempt)
        implements CallAdvisor, StreamAdvisor {

    @Override
    public ChatClientResponse adviseCall(ChatClientRequest request, CallAdvisorChain chain) {
        int estimated = estimatePrompt(request);
        Usage reported = null;
        try {
            ChatClientResponse response = chain.nextCall(request);
            reported = usage(response);
            return response;
        } finally {
            logUsage(estimated, reported);
        }
    }

    @Override
    public Flux<ChatClientResponse> adviseStream(ChatClientRequest request, StreamAdvisorChain chain) {
        int estimated = estimatePrompt(request);
        AtomicReference<Usage> reported = new AtomicReference<>();
        return chain.nextStream(request)
                .doOnNext(response -> {
                    Usage usage = usage(response);
                    if (usage != null) {
                        reported.set(usage);
                    }
                })
                .doFinally(signal -> logUsage(estimated, reported.get()));
    }

    private int estimatePrompt(ChatClientRequest request) {
        return request.prompt().getInstructions().stream()
                .mapToInt(message -> estimator.estimate(message.getText()))
                .sum();
    }

    private Usage usage(ChatClientResponse response) {
        if (response.chatResponse() == null) {
            return null;
        }
        Usage usage = response.chatResponse().getMetadata().getUsage();
        return usage instanceof EmptyUsage ? null : usage;
    }

    private void logUsage(int estimated, Usage reported) {
        log.info("Coach chat: requestId={}, promptVersion={}, mode={}, attempt={}, estimatedPromptTextTokens={}, "
                        + "modelPromptTokens={}, modelCompletionTokens={}",
                requestId, version, mode, attempt, estimated,
                reported == null ? null : reported.getPromptTokens(),
                reported == null ? null : reported.getCompletionTokens());
    }

    @Override
    public String getName() {
        return "CoachUsageAdvisor";
    }

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE - 1;
    }
}
