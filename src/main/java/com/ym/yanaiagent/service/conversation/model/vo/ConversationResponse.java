package com.ym.yanaiagent.service.conversation.model.vo;

import com.ym.yanaiagent.service.conversation.model.enums.ConversationStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.OffsetDateTime;
import com.ym.yanaiagent.model.enums.CoachMode;

/**
 * 返回给前端的业务会话信息，不包含 Spring AI Session 内部标识。
 *
 * @param id        雪花会话 ID，以字符串传输以避免 JavaScript 精度损失
 * @param title     会话标题
 * @param status    会话状态
 * @param createdAt 创建时间
 * @param updatedAt 最近活动时间
 */
@Schema(description = "前端会话视图")
public record ConversationResponse(
        @Schema(description = "雪花会话 ID；使用字符串避免 JavaScript 数值精度损失", example = "1990123456789012345")
        String id,
        @Schema(description = "会话标题", example = "Spring AI 学习") String title,
        @Schema(description = "会话状态", example = "active") ConversationStatus status,
        @Schema(description = "会话模式，null 跟随默认") CoachMode mode,
        boolean titlePending,
        @Schema(description = "创建时间") OffsetDateTime createdAt,
        @Schema(description = "最近活动时间") OffsetDateTime updatedAt) {

    /**
     * 将服务层会话对象转换为不含内部 Session ID 的 API 响应。
     *
     * @param conversation 服务层会话对象
     * @return 前端可使用的会话响应
     */
    public static ConversationResponse from(Conversation conversation) {
        return new ConversationResponse(conversation.id().toString(), conversation.title(),
                conversation.status(),
                conversation.mode(), conversation.titlePending(), conversation.createdAt(), conversation.updatedAt());
    }
}
