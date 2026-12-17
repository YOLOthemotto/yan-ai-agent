package com.ym.yanaiagent.service.conversation.model.vo;

import com.ym.yanaiagent.service.knowledge.model.vo.KnowledgeCitation;
import com.ym.yanaiagent.model.enums.MessageRole;
import com.ym.yanaiagent.service.conversation.model.enums.MessageStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * 返回给客户端展示的单条会话消息。
 *
 * @param id             雪花消息 ID，以字符串形式传输以避免 JavaScript 精度损失
 * @param conversationId 所属会话雪花 ID，以字符串形式传输
 * @param sequence       会话内消息顺序号
 * @param role           消息角色，取值为 user 或 assistant
 * @param content        消息文本
 * @param status         消息生成状态
 * @param createdAt      消息创建时间
 * @param sources        本回答引用的真实检索资料
 */
@Schema(description = "会话消息视图")
public record ConversationMessage(
        @Schema(description = "雪花消息 ID；使用字符串避免 JavaScript 数值精度损失", example = "1990123456789012345")
        String id,
        @Schema(description = "所属会话雪花 ID；使用字符串避免 JavaScript 数值精度损失", example = "1990123456789012345")
        String conversationId,
        @Schema(description = "会话内消息顺序号", example = "1")
        long sequence,
        @Schema(description = "消息角色", example = "user")
        MessageRole role,
        @Schema(description = "消息正文") String content,
        @Schema(description = "消息生成状态", example = "completed")
        MessageStatus status,
        @Schema(description = "创建时间") OffsetDateTime createdAt,
        @Schema(description = "知识库引用；非 RAG 回答为空列表")
        List<KnowledgeCitation> sources) {
}
