package com.ym.yanaiagent.service.knowledge.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.OffsetDateTime;

/**
 * 业务侧可追溯切片；对应 pgvector Document 的内部 UUID 只保存在向量库。
 */
@Getter
@Setter
@TableName("document_chunks")
public class DocumentChunkEntity {
    /**
     * 由 MyBatis-Plus 使用雪花算法生成的业务切片 ID。
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 切片所属知识库 ID。
     */
    @TableField("knowledge_base_id")
    private Long knowledgeBaseId;

    /**
     * 切片来源的业务文档 ID。
     */
    @TableField("document_id")
    private Long documentId;

    /**
     * 文档内从零开始的切片序号。
     */
    @TableField("chunk_index")
    private Integer chunkIndex;

    /**
     * PDF 原始页码；Markdown 和 TXT 文档为空。
     */
    @TableField("page_number")
    private Integer pageNumber;

    /**
     * Markdown 标题或文档标题，用于展示引用位置。
     */
    @TableField("section_title")
    private String sectionTitle;

    /**
     * 写入向量库和检索 Prompt 的原始切片文本。
     */
    private String content;

    /**
     * 切片业务记录创建时间。
     */
    @TableField("created_at")
    private OffsetDateTime createdAt;
}
