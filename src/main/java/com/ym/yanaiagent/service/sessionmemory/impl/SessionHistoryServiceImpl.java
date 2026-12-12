package com.ym.yanaiagent.service.sessionmemory.impl;

import com.ym.yanaiagent.service.sessionmemory.SessionHistoryService;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.session.EventQuery;
import org.springframework.ai.session.SessionEvent;
import org.springframework.ai.session.SessionService;
import org.springframework.stereotype.Service;
import org.springframework.util.Assert;

import java.util.List;

/**
 * 对 Spring AI SessionService 的轻量封装，供业务层读取或删除历史记录。
 */
@Service
public class SessionHistoryServiceImpl implements SessionHistoryService {

    private final SessionService sessionService;

    /**
     * @param sessionService 当前 Profile 对应的 Spring AI 会话服务
     */
    public SessionHistoryServiceImpl(SessionService sessionService) {
        this.sessionService = sessionService;
    }

    @Override
    public List<Message> getMessages(String sessionId) {
        Assert.hasText(sessionId, "sessionId must not be null or empty");
        return sessionService.getMessages(sessionId);
    }

    @Override
    public List<Message> getActiveMessages(String sessionId) {
        Assert.hasText(sessionId, "sessionId must not be null or empty");
        return sessionService.getActiveMessages(sessionId);
    }

    @Override
    public List<SessionEvent> search(String sessionId, String keyword) {
        Assert.hasText(sessionId, "sessionId must not be null or empty");
        Assert.hasText(keyword, "keyword must not be null or empty");
        return sessionService.searchEvents(sessionId, EventQuery.keyword(keyword));
    }

    @Override
    public void delete(String sessionId) {
        Assert.hasText(sessionId, "sessionId must not be null or empty");
        sessionService.delete(sessionId);
    }
}
