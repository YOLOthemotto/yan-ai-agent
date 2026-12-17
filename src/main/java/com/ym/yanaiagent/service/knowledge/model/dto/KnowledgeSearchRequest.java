package com.ym.yanaiagent.service.knowledge.model.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 在指定知识库中执行语义检索的请求。
 *
 * @param query 检索问题或关键词
 * @param topK 最多返回的切片数，省略时使用服务端配置
 * @param similarityThreshold 最低相似度，省略时使用服务端配置
 */
@Schema(description = "知识库语义检索")
public record KnowledgeSearchRequest(
        @Schema(description = "检索问题", example = "Spring AI 的 Advisor 如何工作？")
        @NotBlank(message = "请输入检索问题")
        @Size(max = 4000, message = "检索问题不能超过 4000 个字符")
        String query,
        @Schema(description = "最多返回的切片数", example = "5")
        @Min(value = 1, message = "topK 必须大于 0")
        @Max(value = 20, message = "topK 不能超过 20")
        Integer topK,
        @Schema(description = "最低相似度", example = "0.3")
        @DecimalMin(value = "0.0", message = "相似度不能小于 0")
        @DecimalMax(value = "1.0", message = "相似度不能大于 1")
        Double similarityThreshold) {
}
