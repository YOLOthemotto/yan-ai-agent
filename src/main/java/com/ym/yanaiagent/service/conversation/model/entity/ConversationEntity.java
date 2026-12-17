package com.ym.yanaiagent.service.conversation.model.entity;

import com.ym.yanaiagent.model.enums.CoachMode;
import com.ym.yanaiagent.service.conversation.model.enums.TitleState;
import com.ym.yanaiagent.service.conversation.model.enums.ConversationStatus;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Getter;
import lombok.Setter;

import java.time.OffsetDateTime;

/**
 * 会话业务表实体；Spring AI Session 的事件不存放在此实体中。
 */
@Getter
@Setter
@TableName("conversations")
public class ConversationEntity {
    /**
     * 由 MyBatis-Plus 使用雪花算法生成的业务会话 ID。
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 映射到 Spring AI Session 的内部 ID，不作为 API 字段返回。
     */
    @TableField("session_id")
    private String sessionId;

    /**
     * 前端展示的会话标题。
     */
    private String title;

    /**
     * 标题状态，用于区分新建、自动生成、完成和手动命名。
     */
    private TitleState titleState;

    /**
     * 会话保存的教练模式；为空时跟随服务端默认模式。
     */
    private CoachMode mode;

    /**
     * 业务状态，例如 active 或 archived。
     */
    private ConversationStatus status;

    /**
     * 创建时间。
     */
    @TableField("created_at")
    private OffsetDateTime createdAt;

    /**
     * 最近一次业务活动时间。
     */
    @TableField("updated_at")
    private OffsetDateTime updatedAt;

    /**
     * 软删除标记；false 表示正常，true 表示已删除。
     */
    @TableLogic(value = "false", delval = "true")
    @TableField("is_deleted")
    private Boolean deleted;
}
