package com.ym.yanaiagent.service.knowledge.support;

import org.springframework.ai.document.Document;

/**
 * 解析后的切片及其 pgvector Document。
 *
 * @param id 业务 Chunk 使用的雪花算法 ID
 * @param chunkIndex 文档内从零开始的切片序号
 * @param pageNumber PDF 页码；非 PDF 文档为 null
 * @param sectionTitle Markdown 标题或文档标题
 * @param content 原始切片文本
 * @param document 写入向量库的 Spring AI Document
 */
public record ParsedKnowledgeChunk(
        Long id,
        int chunkIndex,
        Integer pageNumber,
        String sectionTitle,
        String content,
        Document document) {
}
