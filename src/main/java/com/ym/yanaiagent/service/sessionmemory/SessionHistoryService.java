package com.ym.yanaiagent.service.sessionmemory;

import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.session.SessionEvent;

import java.util.List;

/**
 * 提供完整历史和压缩后上下文两种会话视图。
 */
public interface SessionHistoryService {

    /**
     * @param sessionId 会话编号
     * @return 完整事件日志中的聊天消息，供页面展示
     */
    List<Message> getMessages(String sessionId);

    /**
     * @param sessionId 会话编号
     * @return 压缩后仍参与模型上下文的消息
     */
    List<Message> getActiveMessages(String sessionId);

    /**
     * @param sessionId 会话编号
     * @param keyword 搜索关键词
     * @return 完整历史中匹配的事件
     */
    List<SessionEvent> search(String sessionId, String keyword);

    /**
     * 删除会话元数据和全部历史。
     *
     * @param sessionId 会话编号
     */
    void delete(String sessionId);
}
