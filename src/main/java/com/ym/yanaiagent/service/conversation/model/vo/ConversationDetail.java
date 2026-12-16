package com.ym.yanaiagent.service.conversation.model.vo;

import java.util.List;

/**
 * 会话详情响应。
 *
 * @param conversation 会话基本信息
 * @param messages     会话内按顺序排列的消息
 */
public record ConversationDetail(ConversationResponse conversation, List<ConversationMessage> messages) {
}
