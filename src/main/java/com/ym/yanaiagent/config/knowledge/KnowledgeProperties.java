package com.ym.yanaiagent.config.knowledge;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.util.unit.DataSize;
import org.springframework.validation.annotation.Validated;

import java.nio.file.Path;

/**
 * 个人知识库的文件、切片和检索参数。
 */
@Validated
@ConfigurationProperties("app.knowledge")
public record KnowledgeProperties(
        @DefaultValue("data/knowledge") Path storageDirectory,
        @DefaultValue("10MB") DataSize maxFileSize,
        @DefaultValue("800") @Min(100) @Max(4000) int chunkSizeTokens,
        @DefaultValue("120") @Min(0) int chunkOverlapTokens,
        @DefaultValue("100") @Min(1) int minChunkSizeChars,
        @DefaultValue("20") @Min(1) int minChunkLengthToEmbed,
        @DefaultValue("500") @Min(1) @Max(5000) int maxChunksPerDocument,
        @DefaultValue("5") @Min(1) @Max(20) int defaultTopK,
        @DefaultValue("0.3") @DecimalMin("0.0") @DecimalMax("1.0") double similarityThreshold) {

    /**
     * 校验相互依赖的切片参数。
     */
    public KnowledgeProperties {
        if (chunkOverlapTokens >= chunkSizeTokens) {
            throw new IllegalArgumentException("Chunk overlap must be smaller than chunk size");
        }
        if (maxFileSize == null || maxFileSize.toBytes() <= 0) {
            throw new IllegalArgumentException("Maximum file size must be positive");
        }
    }
}
