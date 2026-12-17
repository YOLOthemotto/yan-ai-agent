package com.ym.yanaiagent.service.knowledge.model.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 创建个人知识库的请求。
 *
 * @param name 知识库名称
 * @param description 知识库用途说明，可省略
 */
@Schema(description = "创建知识库")
public record CreateKnowledgeBaseRequest(
        @Schema(description = "知识库名称", example = "Spring AI 学习资料")
        @NotBlank(message = "请输入知识库名称")
        @Size(max = 120, message = "知识库名称不能超过 120 个字符")
        String name,
        @Schema(description = "知识库说明", example = "Spring AI 官方文档和课程笔记")
        @Size(max = 500, message = "知识库说明不能超过 500 个字符")
        String description) {
}
