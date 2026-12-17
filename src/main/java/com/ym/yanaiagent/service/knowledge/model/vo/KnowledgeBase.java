package com.ym.yanaiagent.service.knowledge.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.OffsetDateTime;

/**
 * 返回给客户端的知识库元数据。
 *
 * @param id 知识库雪花 ID，以字符串形式返回
 * @param name 知识库展示名称
 * @param description 知识库用途说明；未填写时为空
 * @param createdAt 创建时间
 * @param updatedAt 最近更新时间
 */
@Schema(description = "知识库")
public record KnowledgeBase(
        @Schema(description = "知识库雪花 ID", example = "1990123456789012345") String id,
        @Schema(description = "知识库名称", example = "Spring AI 学习资料") String name,
        @Schema(description = "知识库说明；可为空") String description,
        @Schema(description = "创建时间") OffsetDateTime createdAt,
        @Schema(description = "最近更新时间") OffsetDateTime updatedAt) {
}
