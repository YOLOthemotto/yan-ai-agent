package com.ym.yanaiagent.service.chat.impl;

import com.ym.yanaiagent.advisor.CoachUsageAdvisor;
import com.ym.yanaiagent.config.chat.CoachChatProperties;
import com.ym.yanaiagent.exception.ChatModelUnavailableException;
import com.ym.yanaiagent.model.enums.CoachMode;
import com.ym.yanaiagent.model.vo.chat.StudyBreakdown;
import com.ym.yanaiagent.prompt.CoachPrompts;
import com.ym.yanaiagent.service.chat.LearningCoachChatService;
import jakarta.validation.Validator;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.session.EventFilter;
import org.springframework.ai.session.SessionService;
import org.springframework.ai.session.advisor.SessionAdvisors;
import org.springframework.ai.session.compaction.TokenCountTrigger;
import org.springframework.ai.session.compaction.WindowCompactionStrategy;
import org.springframework.ai.tokenizer.JTokkitTokenCountEstimator;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import tools.jackson.core.JacksonException;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

@Slf4j
@Service
public class LearningCoachChatServiceImpl implements LearningCoachChatService {

    private static final int STRUCTURED_ATTEMPTS = 2;

    private final ChatClient chatClient;
    private final CoachChatProperties properties;
    private final CoachPrompts prompts;
    private final Validator validator;
    private final List<Advisor> sessionAdvisors;
    private final JTokkitTokenCountEstimator tokenEstimator = new JTokkitTokenCountEstimator();

    public LearningCoachChatServiceImpl(ChatClient.Builder builder, SessionService sessionService,
            CoachChatProperties properties, CoachPrompts prompts, Validator validator) {
        this.chatClient = builder.build();
        this.properties = properties;
        this.prompts = prompts;
        this.validator = validator;
        this.sessionAdvisors = SessionAdvisors.builder(sessionService)
                .memory(memory -> memory.eventFilter(EventFilter.lastN(properties.recallEvents())))
                .compaction(TokenCountTrigger.builder().threshold(properties.historyTokenBudget())
                                .tokenCountEstimator(tokenEstimator).build(),
                        WindowCompactionStrategy.builder().tokenBudget(properties.historyTokenBudget())
                                .tokenCountEstimator(tokenEstimator).build())
                .build();
    }

    @Override
    public String reply(String message, String requestId, CoachMode mode) {
        try {
            String answer = prompt(message, requestId, mode, 1).call().content();
            if (!StringUtils.hasText(answer)) {
                throw new IllegalStateException("Empty chat response");
            }
            return answer;
        } catch (RuntimeException exception) {
            throw modelFailure(requestId, exception);
        }
    }

    @Override
    public Flux<String> streamReply(String message, String requestId, CoachMode mode) {
        return streamReply(message, requestId, null, mode);
    }

    @Override
    public Flux<String> streamReply(String message, String requestId, String sessionId, CoachMode mode) {
        return Flux.defer(() -> {
            AtomicBoolean hasText = new AtomicBoolean();
            var request = prompt(message, requestId, mode, 1);
            if (StringUtils.hasText(sessionId)) {
                request.advisors(sessionAdvisors).advisors(SessionAdvisors.session(sessionId));
            }
            return request.stream().content()
                    .doOnNext(chunk -> {
                        if (StringUtils.hasText(chunk)) {
                            hasText.set(true);
                        }
                    })
                    .concatWith(Mono.defer(() -> hasText.get() ? Mono.empty()
                            : Mono.error(new IllegalStateException("Empty chat response"))));
        }).timeout(properties.streamIdleTimeout())
                .onErrorMap(error -> modelFailure(requestId, error));
    }

    @Override
    public StudyBreakdown structuredReply(String message, String requestId) {
        for (int attempt = 1; attempt <= STRUCTURED_ATTEMPTS; attempt++) {
            try {
                StudyBreakdown answer = prompt(message, requestId, CoachMode.EXPLAIN, attempt)
                        .call().entity(StudyBreakdown.class);
                if (answer != null && validator.validate(answer).isEmpty()) {
                    return answer;
                }
                log.warn("Invalid structured chat fields: requestId={}, attempt={}", requestId, attempt);
            } catch (JacksonException exception) {
                log.warn("Invalid structured chat JSON: requestId={}, attempt={}", requestId, attempt);
            } catch (RuntimeException exception) {
                throw modelFailure(requestId, exception);
            }
        }
        throw new ChatModelUnavailableException(requestId);
    }

    private ChatClient.ChatClientRequestSpec prompt(String message, String requestId, CoachMode mode, int attempt) {
        CoachMode selected = mode == null ? properties.defaultMode() : mode;
        var usage = new CoachUsageAdvisor(tokenEstimator, requestId, properties.promptVersion(), selected, attempt);
        return chatClient.prompt().system(prompts.text(selected)).user(message).advisors(usage);
    }

    private ChatModelUnavailableException modelFailure(String requestId, Throwable error) {
        log.warn("Chat model request failed: requestId={}, exceptionType={}",
                requestId, error.getClass().getSimpleName());
        return new ChatModelUnavailableException(requestId);
    }
}
