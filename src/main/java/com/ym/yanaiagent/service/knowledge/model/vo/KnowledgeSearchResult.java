package com.ym.yanaiagent.service.knowledge.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * 知识库语义检索响应。
 *
 * @param citations 按相似度排序的真实引用
 */
@Schema(description = "知识库检索结果")
public record KnowledgeSearchResult(
        @Schema(description = "按相似度排序的真实资料引用")
        List<KnowledgeCitation> citations) {
}
