package com.ym.yanaiagent.service.knowledge.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 来自 pgvector 实际检索结果的可追溯引用。
 *
 * @param documentId 业务文档 ID
 * @param chunkId 业务切片雪花 ID
 * @param title 文档标题
 * @param sourceName 原始文件名
 * @param pageNumber PDF 页码；非 PDF 文档为空
 * @param sectionTitle 章节或文档标题
 * @param chunkIndex 文档内从零开始的切片序号
 * @param score 向量检索返回的相似度分数
 * @param snippet 用于界面预览的规范化原文片段
 */
@Schema(description = "知识库引用")
public record KnowledgeCitation(
        @Schema(description = "业务文档 ID", example = "1990123456789012345") String documentId,
        @Schema(description = "业务切片雪花 ID",
                example = "1990123456789012345") String chunkId,
        @Schema(description = "文档标题") String title,
        @Schema(description = "原始文件名") String sourceName,
        @Schema(description = "PDF 页码；非 PDF 文档为空", example = "3") Integer pageNumber,
        @Schema(description = "章节或文档标题") String sectionTitle,
        @Schema(description = "文档内从零开始的切片序号", example = "2") int chunkIndex,
        @Schema(description = "向量相似度分数", example = "0.87") double score,
        @Schema(description = "用于预览的原文片段") String snippet) {
}
