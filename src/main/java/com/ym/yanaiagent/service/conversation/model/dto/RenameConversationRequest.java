package com.ym.yanaiagent.service.conversation.model.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 修改业务会话标题的请求参数。
 *
 * @param title 非空的新会话标题，最多 160 个字符
 */
@Schema(description = "修改会话标题请求")
public record RenameConversationRequest(
        @Schema(description = "新的会话标题", example = "Spring AI Session API")
        @NotBlank(message = "标题不能为空")
        @Size(max = CreateConversationRequest.MAX_TITLE_LENGTH, message = "标题不能超过 160 个字符")
        String title) {
}
