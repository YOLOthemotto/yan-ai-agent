package com.ym.yanaiagent.service.knowledge.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.OffsetDateTime;

/**
 * 个人知识库业务实体。
 */
@Getter
@Setter
@TableName("knowledge_bases")
public class KnowledgeBaseEntity {
    /**
     * 由 MyBatis-Plus 使用雪花算法生成的知识库 ID。
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 知识库展示名称。
     */
    private String name;

    /**
     * 知识库用途说明；未填写时为空。
     */
    private String description;

    /**
     * 知识库创建时间。
     */
    @TableField("created_at")
    private OffsetDateTime createdAt;

    /**
     * 最近一次知识库变更时间。
     */
    @TableField("updated_at")
    private OffsetDateTime updatedAt;
}
