package com.ym.yanaiagent.model.vo.chat;

import com.ym.yanaiagent.model.enums.MessageRole;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 单轮聊天接口的响应视图。
 *
 * @param requestId 用于日志排查的本次请求编号
 * @param message   AI 助手返回的消息
 */
@Schema(description = "单轮聊天响应")
public record ChatResponse(
        @Schema(description = "本次请求的跟踪编号") String requestId,
        @Schema(description = "AI 助手回复") AssistantMessage message) {

    /**
     * AI 助手消息视图。
     *
     * @param role    消息角色，固定为 {@link MessageRole#ASSISTANT}
     * @param content 助手生成的完整文本
     */
    @Schema(description = "AI 助手消息")
    public record AssistantMessage(
            @Schema(description = "消息角色", example = "assistant") MessageRole role,
            @Schema(description = "回复正文") String content) {
    }
}
