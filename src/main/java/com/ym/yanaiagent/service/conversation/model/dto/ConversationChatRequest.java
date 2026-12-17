package com.ym.yanaiagent.service.conversation.model.dto;

import com.ym.yanaiagent.model.dto.chat.ChatRequest;
import com.ym.yanaiagent.model.enums.CoachMode;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 在指定持久化会话中发送消息的请求参数。
 *
 * @param message 用户发送的问题，不能为空且最多 4,000 个字符
 * @param mode 本轮教练模式，省略时使用服务端默认模式
 * @param knowledgeBaseId 本轮检索的知识库 ID，省略时不启用 RAG
 */
@Schema(description = "在指定会话中发送消息的请求")
public record ConversationChatRequest(
        @Schema(description = "用户发送的问题内容", example = "请解释 Spring AI Session")
        @NotBlank(message = "请输入问题内容")
        @Size(max = ChatRequest.MAX_MESSAGE_LENGTH, message = "问题长度不能超过 4000 个字符")
        String message,
        @Schema(description = "指定时保存教练模式，省略时沿用会话设置或服务端默认模式") CoachMode mode,
        @Schema(description = "本轮使用的知识库 ID；省略时仅使用模型知识和会话历史",
                example = "1990123456789012345")
        Long knowledgeBaseId) {
}
