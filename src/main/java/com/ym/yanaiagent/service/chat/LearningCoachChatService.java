package com.ym.yanaiagent.service.chat;

import com.ym.yanaiagent.exception.ChatModelUnavailableException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Slf4j
@Service
public class LearningCoachChatService {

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

    public LearningCoachChatService(ChatClient.Builder builder) {
        // 此阶段不接入 Session、RAG 或 Tools；System Prompt 由服务端固定，避免客户端覆盖角色约束。
        this.chatClient = builder.defaultSystem(SYSTEM_PROMPT).build();
    }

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
            // 不把供应商异常或响应内容回传给浏览器，避免泄露内部配置和诊断细节。
            log.warn("Chat model request failed: requestId={}, exceptionType={}",
                    requestId, exception.getClass().getSimpleName());
            throw new ChatModelUnavailableException(requestId);
        }
    }
}
