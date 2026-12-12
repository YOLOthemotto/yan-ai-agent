package com.ym.yanaiagent.model.dto.chat;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChatRequest(
        @NotBlank(message = "请输入问题内容")
        @Size(max = 4000, message = "问题长度不能超过 4000 个字符")
        String message) {
}
