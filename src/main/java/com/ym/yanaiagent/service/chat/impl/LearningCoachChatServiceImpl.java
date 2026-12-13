package com.ym.yanaiagent.service.chat.impl;

import com.ym.yanaiagent.exception.ChatModelUnavailableException;
import com.ym.yanaiagent.service.chat.LearningCoachChatService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.session.SessionService;
import org.springframework.ai.session.advisor.SessionAdvisors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 使用同一个教练角色处理同步和流式问答。
 */
@Slf4j
@Service
public class LearningCoachChatServiceImpl implements LearningCoachChatService {

    private static final String SYSTEM_PROMPT = """
            你是一名耐心、严谨的 AI 应用开发学习教练，主要帮助用户学习 Java、Spring AI、Python 和相关工程实践。

            - 先给核心结论，再循序渐进地解释；不要假设用户已经掌握高级概念。
            - 优先用小而具体的例子说明原理，并明确区分事实与不确定信息。
            - 涉及框架 API 或版本差异时，不确定就说明，不要编造。
            - 用户在学习时，优先帮助理解；只有用户明确要求时才直接给完整实现。
            - 使用简体中文回答，技术术语、类名和 API 名称保留原文。
            - 不声称执行了未实际执行的代码、工具或操作。
            """;

    private final ChatClient chatClient;

    private final Duration streamIdleTimeout;

    /**
     * @param builder Spring AI 提供的客户端构建器
     * @param streamIdleTimeout 等待首个或下一个文本片段的最长时间
     */
    @Autowired
    public LearningCoachChatServiceImpl(ChatClient.Builder builder, SessionService sessionService,
            @Value("${app.chat.stream-idle-timeout:60s}") Duration streamIdleTimeout) {
        this(builder.defaultSystem(SYSTEM_PROMPT)
                .defaultAdvisors(SessionAdvisors.builder(sessionService).build()).build(), streamIdleTimeout);
    }

    public LearningCoachChatServiceImpl(ChatClient.Builder builder, Duration streamIdleTimeout) {
        this(builder.defaultSystem(SYSTEM_PROMPT).build(), streamIdleTimeout);
    }

    private LearningCoachChatServiceImpl(ChatClient chatClient, Duration streamIdleTimeout) {
        this.chatClient = chatClient;
        this.streamIdleTimeout = streamIdleTimeout;
    }

    @Override
    public String reply(String message, String requestId) {
        try {
            String answer = chatClient.prompt()
                    .user(message)
                    .call()
                    .content();
            if (!StringUtils.hasText(answer)) {
                throw new IllegalStateException("The chat model returned an empty response");
            }
            return answer;
        } catch (RuntimeException exception) {
            throw modelFailure(requestId, exception);
        }
    }

    @Override
    public Flux<String> streamReply(String message, String requestId) {
        return streamReplyInternal(message, requestId, null);
    }

    @Override
    public Flux<String> streamReply(String message, String requestId, String sessionId) {
        return streamReplyInternal(message, requestId, sessionId);
    }

    private Flux<String> streamReplyInternal(String message, String requestId, String sessionId) {
        // 每次订阅独立创建请求和输出标记，不能把它们放到单例 Service 的成员变量上。
        return Flux.defer(() -> {
            AtomicBoolean hasText = new AtomicBoolean();
            var prompt = chatClient.prompt().user(message);
            if (StringUtils.hasText(sessionId)) {
                prompt.advisors(SessionAdvisors.session(sessionId));
            }
            return prompt.stream().content()
                    .doOnNext(chunk -> {
                        // 空格和换行可能单独到达，原样转发才能保留 Markdown 缩进。
                        if (StringUtils.hasText(chunk)) {
                            hasText.set(true);
                        }
                    })
                    .concatWith(Mono.defer(() -> hasText.get() ? Mono.empty()
                            : Mono.error(new IllegalStateException("Empty chat response"))));
        }).timeout(streamIdleTimeout)
                .onErrorMap(error -> modelFailure(requestId, error));
    }

    private ChatModelUnavailableException modelFailure(String requestId, Throwable error) {
        // 供应商异常可能包含敏感配置，日志仅保留定位所需的信息。
        log.warn("Chat model request failed: requestId={}, exceptionType={}",
                requestId, error.getClass().getSimpleName());
        return new ChatModelUnavailableException(requestId);
    }
}
