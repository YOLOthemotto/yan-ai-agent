package com.ym.yanaiagent.service.conversation.service;

import com.ym.yanaiagent.service.conversation.model.dto.CreateConversationRequest;
import com.ym.yanaiagent.service.conversation.model.vo.Conversation;
import com.ym.yanaiagent.service.conversation.model.vo.ConversationMessage;
import com.ym.yanaiagent.service.conversation.model.enums.MessageStatus;

import java.util.List;

public interface ConversationService {

    /**
     * 按最近活动时间倒序读取会话分页；多取一条用于计算是否还有下一页。
     *
     * @param offset 查询起始偏移量
     * @param limit  期望返回的最大条数
     * @return 当前页最多 limit + 1 条记录
     */
    List<Conversation> list(int offset, int limit);

    /**
     * 查询单个活跃会话。
     *
     * @param id 雪花会话 ID
     * @return 会话信息
     * @throws com.ym.yanaiagent.exception.BusinessException 会话不存在或已删除时抛出
     */
    Conversation get(Long id);

    /**
     * 按会话内顺序读取业务消息。
     *
     * @param id 雪花会话 ID
     * @return 会话消息列表
     */
    List<ConversationMessage> messages(Long id);

    /**
     * 创建业务会话并分配对应的 Spring AI Session。
     *
     * @param request 会话创建参数
     * @return 新会话视图
     */
    Conversation create(CreateConversationRequest request);

    /**
     * 更新会话标题。
     *
     * @param id    雪花会话 ID
     * @param title 新标题
     * @return 更新后的会话视图
     */
    Conversation rename(Long id, String title);

    /**
     * 删除 Spring AI Session 历史，并逻辑删除业务会话；业务消息记录保留。
     *
     * @param id 雪花会话 ID
     */
    void delete(Long id);

    /**
     * 在持有会话行锁的事务中写入用户消息和待生成的助手消息。
     *
     * @param id     雪花会话 ID
     * @param prompt 用户消息文本
     * @return 包含 Spring AI Session ID 和助手消息 ID 的执行上下文
     */
    StartedTurn startTurn(Long id, String prompt);

    /**
     * 写入助手消息的最终文本和生命周期状态。
     *
     * @param messageId 助手消息雪花 ID
     * @param content   当前已生成的文本
     * @param status    最终消息状态
     */
    void finishAssistantMessage(Long messageId, String content, MessageStatus status);

    /**
     * 单次聊天流程开始时返回的内部关联信息。
     *
     * @param sessionId          Spring AI Session ID
     * @param assistantMessageId 待更新的业务助手消息 ID
     */
    record StartedTurn(String sessionId, Long assistantMessageId) {
    }
}
