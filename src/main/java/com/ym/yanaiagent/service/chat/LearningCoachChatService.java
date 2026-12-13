package com.ym.yanaiagent.service.chat;

import reactor.core.publisher.Flux;

/**
 * 学习教练的单轮问答，每次调用只使用本次问题。
 */
public interface LearningCoachChatService {

    /**
     * 同步获取不使用 Session 历史的单轮回答。
     *
     * @param message 本次问题
     * @param requestId 请求编号，用于定位模型调用异常
     * @return 完整回答
     */
    String reply(String message, String requestId);

    /**
     * 在不加载会话历史的情况下流式生成单轮回答。
     *
     * @param message 本次问题
     * @param requestId 请求编号，用于定位模型调用异常
     * @return 按生成顺序输出的文本片段，调用方可取消订阅以停止接收
     */
    Flux<String> streamReply(String message, String requestId);

    /**
     * 在指定 Spring AI Session 上流式生成带历史上下文的回答。
     *
     * @param message 本次问题
     * @param requestId 请求编号
     * @param sessionId Spring AI Session ID
     * @return 带 Session 上下文的流式回答
     */
    Flux<String> streamReply(String message, String requestId, String sessionId);
}
