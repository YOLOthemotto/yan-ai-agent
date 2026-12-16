package com.ym.yanaiagent.service.conversation.model.vo;

import com.ym.yanaiagent.service.conversation.model.enums.ConversationStatus;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.OffsetDateTime;
import com.ym.yanaiagent.model.enums.CoachMode;

/**
 * 服务层使用的会话视图，包含内部 Session 映射以供业务流程调用。
 *
 * @param id        业务会话雪花 ID
 * @param sessionId Spring AI Session 的内部标识，不应直接暴露给前端
 * @param title     前端展示标题
 * @param status    会话业务状态
 * @param createdAt 创建时间
 * @param updatedAt 最近活动时间
 */
@Schema(description = "服务层会话视图；sessionId 为内部字段，不作为 API 响应")
public record Conversation(Long id, String sessionId, String title, ConversationStatus status,
                           CoachMode mode, boolean titlePending, OffsetDateTime createdAt, OffsetDateTime updatedAt) {
}
