package com.ym.yanaiagent.service.chat;

import com.ym.yanaiagent.service.knowledge.model.vo.KnowledgeRetrieval;
import com.ym.yanaiagent.model.enums.CoachMode;
import com.ym.yanaiagent.model.vo.chat.StudyBreakdown;
import reactor.core.publisher.Flux;

/**
 * 学习教练的单轮问答和带 Session 历史的流式问答。
 */
public interface LearningCoachChatService {

    /**
     * 同步获取不使用 Session 历史的单轮回答。
     *
     * @param message 本次问题
     * @param requestId 请求编号，用于定位模型调用异常
     * @param mode 本轮教练模式，null 表示使用默认模式
     * @return 完整回答
     */
    String reply(String message, String requestId, CoachMode mode);

    /**
     * 在不加载会话历史的情况下流式生成单轮回答。
     *
     * @param message 本次问题
     * @param requestId 请求编号，用于定位模型调用异常
     * @param mode 本轮教练模式，null 表示使用默认模式
     * @return 按生成顺序输出的文本片段，调用方可取消订阅以停止接收
     */
    Flux<String> streamReply(String message, String requestId, CoachMode mode);

    /**
     * 在指定 Spring AI Session 上流式生成带历史上下文的回答。
     *
     * @param message 本次问题
     * @param requestId 请求编号
     * @param sessionId Spring AI Session ID
     * @param mode 本轮教练模式，null 表示使用默认模式
     * @return 带 Session 上下文的流式回答
     */
    Flux<String> streamReply(String message, String requestId, String sessionId, CoachMode mode);

    /**
     * 在指定 Session 上流式回答，并把已检索资料作为低信任数据注入 Prompt。
     *
     * @param message 本次问题
     * @param requestId 请求编号
     * @param sessionId Spring AI Session ID
     * @param mode 本轮教练模式，null 表示使用默认模式
     * @param retrieval 本轮服务端检索结果
     * @return 带 Session 和检索上下文的流式回答
     */
    Flux<String> streamReply(String message, String requestId, String sessionId, CoachMode mode,
                             KnowledgeRetrieval retrieval);

    /**
     * 生成并校验不使用 Session 历史的学习拆解。
     *
     * @param message 本次问题
     * @param requestId 请求编号
     * @return 经过校验的学习拆解
     */
    StudyBreakdown structuredReply(String message, String requestId);
}
