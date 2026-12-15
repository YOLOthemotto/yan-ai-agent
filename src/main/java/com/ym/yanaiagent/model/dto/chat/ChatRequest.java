package com.ym.yanaiagent.model.dto.chat;

import com.ym.yanaiagent.model.enums.CoachMode;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * AI 聊天请求参数。
 *
 * @param message 用户发送的问题，不能为空且最多 4,000 个字符
 * @param mode 本轮教练模式，省略时使用服务端默认模式
 */
@Schema(description = "向学习教练发送的单轮聊天请求")
public record ChatRequest(
        @Schema(description = "用户发送的问题内容", example = "Spring AI 的 ChatClient 是什么？", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "请输入问题内容")
        @Size(max = MAX_MESSAGE_LENGTH, message = "问题长度不能超过 4000 个字符")
        String message,
        @Schema(description = "教练模式，省略时使用服务端默认模式") CoachMode mode) {

    /** 单条聊天消息允许的最大字符数。 */
    public static final int MAX_MESSAGE_LENGTH = 4000;
}
