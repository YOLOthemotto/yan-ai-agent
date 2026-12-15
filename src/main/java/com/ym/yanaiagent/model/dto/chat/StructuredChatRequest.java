package com.ym.yanaiagent.model.dto.chat;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 生成结构化学习拆解的单轮问题。 */
public record StructuredChatRequest(
        @NotBlank(message = "请输入问题内容")
        @Size(max = ChatRequest.MAX_MESSAGE_LENGTH, message = "问题长度不能超过 4000 个字符")
        String message) {
}
