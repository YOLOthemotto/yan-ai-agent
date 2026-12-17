package com.ym.yanaiagent.service.knowledge.model.vo;

import com.ym.yanaiagent.service.knowledge.model.enums.KnowledgeDocumentStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.OffsetDateTime;

/**
 * 返回给客户端的文档处理状态，不暴露服务端存储路径。
 *
 * @param id 文档雪花 ID，以字符串形式返回
 * @param knowledgeBaseId 所属知识库雪花 ID
 * @param title 文档展示标题
 * @param sourceName 用户上传时的原始文件名
 * @param contentType 校验后的 MIME 类型
 * @param fileSize 文件字节大小
 * @param status 当前处理状态
 * @param failureReason 可安全展示的失败原因；成功时为空
 * @param chunkCount 已完成的切片数量
 * @param createdAt 创建时间
 * @param updatedAt 最近状态更新时间
 * @param completedAt 处理完成时间；未完成时为空
 */
@Schema(description = "知识库文档")
public record KnowledgeDocument(
        @Schema(description = "文档雪花 ID", example = "1990123456789012345") String id,
        @Schema(description = "所属知识库雪花 ID", example = "1990123456789012345") String knowledgeBaseId,
        @Schema(description = "文档标题", example = "Spring AI 官方文档") String title,
        @Schema(description = "原始文件名", example = "spring-ai.md") String sourceName,
        @Schema(description = "规范化 MIME 类型", example = "text/markdown") String contentType,
        @Schema(description = "文件字节大小", example = "2048") long fileSize,
        @Schema(description = "处理状态", example = "completed") KnowledgeDocumentStatus status,
        @Schema(description = "可展示的处理失败原因；成功时为空") String failureReason,
        @Schema(description = "已完成的切片数量", example = "12") int chunkCount,
        @Schema(description = "创建时间") OffsetDateTime createdAt,
        @Schema(description = "最近状态更新时间") OffsetDateTime updatedAt,
        @Schema(description = "处理完成时间；未完成时为空") OffsetDateTime completedAt) {
}
