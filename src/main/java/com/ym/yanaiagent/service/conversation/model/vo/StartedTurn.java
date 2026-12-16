package com.ym.yanaiagent.service.conversation.model.vo;

import com.ym.yanaiagent.model.enums.CoachMode;

/**
 * 单次聊天流程开始时返回的内部关联信息。
 *
 * @param sessionId          Spring AI Session ID
 * @param assistantMessageId 待更新的业务助手消息 ID
 */
public record StartedTurn(String sessionId, Long assistantMessageId, CoachMode mode) {
}
