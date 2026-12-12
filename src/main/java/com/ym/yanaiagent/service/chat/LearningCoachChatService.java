package com.ym.yanaiagent.service.chat;

import reactor.core.publisher.Flux;

/**
 * 学习教练的单轮问答，每次调用只使用本次问题。
 */
public interface LearningCoachChatService {

    /**
     * @param message 本次问题
     * @param requestId 请求编号，用于定位模型调用异常
     * @return 完整回答
     */
    String reply(String message, String requestId);

    /**
     * @param message 本次问题
     * @param requestId 请求编号，用于定位模型调用异常
     * @return 按生成顺序输出的文本片段，调用方可取消订阅以停止接收
     */
    Flux<String> streamReply(String message, String requestId);
}
