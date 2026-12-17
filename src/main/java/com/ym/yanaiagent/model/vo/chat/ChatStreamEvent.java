package com.ym.yanaiagent.model.vo.chat;

import com.ym.yanaiagent.service.knowledge.model.vo.KnowledgeCitation;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * 聊天 SSE 事件的数据结构；具体事件名由 SSE 的 event 字段携带。
 */
public sealed interface ChatStreamEvent {

    /** SSE 开始事件名。 */
    String EVENT_START = "message_start";
    /** SSE 文本增量事件名。 */
    String EVENT_DELTA = "message_delta";
    /** SSE 检索引用事件名。 */
    String EVENT_SOURCES = "message_sources";
    /** SSE 正常完成事件名。 */
    String EVENT_COMPLETED = "message_completed";
    /** SSE 失败事件名。 */
    String EVENT_ERROR = "message_error";
    /** 正常完成的结束原因。 */
    String FINISH_REASON_STOP = "stop";

    /**
     * SSE 开始事件。
     *
     * @param requestId 本次问答的跟踪编号
     */
    @Schema(description = "聊天流开始事件")
    record Start(String requestId) implements ChatStreamEvent {
    }

    /**
     * SSE 文本增量事件。
     *
     * @param content 追加到当前回答的原始文本片段
     */
    @Schema(description = "聊天回答文本增量事件")
    record Delta(String content) implements ChatStreamEvent {
    }

    /**
     * 本轮回答所依据的 pgvector 实际检索结果。
     *
     * @param sources 按相似度排序的真实引用
     */
    @Schema(description = "聊天回答引用资料事件")
    record Sources(List<KnowledgeCitation> sources) implements ChatStreamEvent {
    }

    /**
     * SSE 正常完成事件。
     *
     * @param finishReason 正常结束原因
     */
    @Schema(description = "聊天流正常结束事件")
    record Completed(String finishReason) implements ChatStreamEvent {
    }

    /**
     * SSE 失败事件。
     *
     * @param requestId 与开始事件一致的请求编号
     * @param code      应用错误码
     * @param detail    可直接展示的错误说明
     */
    @Schema(description = "聊天流失败事件")
    record Error(String requestId, int code, String detail) implements ChatStreamEvent {
    }
}
