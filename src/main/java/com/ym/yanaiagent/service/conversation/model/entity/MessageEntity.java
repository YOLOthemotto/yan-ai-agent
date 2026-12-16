package com.ym.yanaiagent.service.conversation.model.entity;

import com.ym.yanaiagent.model.enums.MessageRole;
import com.ym.yanaiagent.service.conversation.model.enums.MessageStatus;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.OffsetDateTime;

/**
 * 消息业务表实体，保存前端展示内容及其生成状态。
 */
@Getter
@Setter
@TableName("messages")
public class MessageEntity {
    /** 由 MyBatis-Plus 使用雪花算法生成的消息 ID。 */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 所属业务会话的雪花算法 ID。 */
    @TableField("conversation_id")
    private Long conversationId;

    /** 会话内递增的展示顺序号。 */
    private Long sequence;

    /** user 或 assistant。 */
    private MessageRole role;

    /** 消息文本；流式生成期间逐步汇总，结束后写入完整内容。 */
    private String content;

    /** streaming、completed、failed 或 stopped。 */
    private MessageStatus status;

    /** JSON 格式的扩展元数据。 */
    private String metadata;

    /** 消息创建时间。 */
    @TableField("created_at")
    private OffsetDateTime createdAt;
}
