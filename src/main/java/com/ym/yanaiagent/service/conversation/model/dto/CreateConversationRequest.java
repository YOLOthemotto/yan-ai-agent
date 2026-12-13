package com.ym.yanaiagent.service.conversation.model.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

/**
 * 创建业务会话的请求参数。
 *
 * @param title 可选的初始会话标题；未提供时服务端使用默认标题
 */
@Schema(description = "创建会话请求；标题可选")
public record CreateConversationRequest(
        @Schema(description = "会话标题，最多 160 个字符", example = "Spring AI 学习")
        @Size(max = MAX_TITLE_LENGTH, message = "标题不能超过 160 个字符")
        String title) {

    /** 会话标题允许的最大字符数。 */
    public static final int MAX_TITLE_LENGTH = 160;
}
