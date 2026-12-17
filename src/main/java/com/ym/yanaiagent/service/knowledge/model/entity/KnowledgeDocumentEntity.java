package com.ym.yanaiagent.service.knowledge.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.ym.yanaiagent.service.knowledge.model.enums.KnowledgeDocumentStatus;
import lombok.Getter;
import lombok.Setter;

import java.time.OffsetDateTime;

/**
 * 上传文档及其处理状态。
 */
@Getter
@Setter
@TableName("knowledge_documents")
public class KnowledgeDocumentEntity {
    /**
     * 由 MyBatis-Plus 使用雪花算法生成的业务文档 ID。
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 所属知识库的雪花算法 ID。
     */
    @TableField("knowledge_base_id")
    private Long knowledgeBaseId;

    /**
     * 从文件名中提取的文档展示标题。
     */
    private String title;

    /**
     * 用户上传时的原始文件名，不参与服务端存储路径生成。
     */
    @TableField("source_name")
    private String sourceName;

    /**
     * 校验后的规范化 MIME 类型。
     */
    @TableField("content_type")
    private String contentType;

    /**
     * 校验后的文件扩展名，用于选择 DocumentReader。
     */
    @TableField("file_extension")
    private String fileExtension;

    /**
     * 上传文件的字节大小。
     */
    @TableField("file_size")
    private Long fileSize;

    /**
     * 应用存储根目录内由内部 ID 生成的相对路径。
     */
    @TableField("storage_path")
    private String storagePath;

    /**
     * 文档处理状态：processing、completed 或 failed。
     */
    private KnowledgeDocumentStatus status;

    /**
     * 可安全返回给客户端的处理失败原因；成功时为空。
     */
    @TableField("failure_reason")
    private String failureReason;

    /**
     * 已写入向量库的切片数量；失败或未开始时为零。
     */
    @TableField("chunk_count")
    private Integer chunkCount;

    /**
     * 文档记录创建时间。
     */
    @TableField("created_at")
    private OffsetDateTime createdAt;

    /**
     * 最近一次处理状态或元数据更新时间。
     */
    @TableField("updated_at")
    private OffsetDateTime updatedAt;

    /**
     * 文档完成解析和向量化的时间；未成功时为空。
     */
    @TableField("completed_at")
    private OffsetDateTime completedAt;
}
