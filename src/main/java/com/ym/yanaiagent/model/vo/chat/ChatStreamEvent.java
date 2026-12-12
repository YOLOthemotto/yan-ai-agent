package com.ym.yanaiagent.model.vo.chat;

/**
 * 聊天 SSE 的 data 部分，事件名由 Controller 写入 event 字段。
 */
public sealed interface ChatStreamEvent {

    /**
     * @param requestId 本次问答的跟踪编号
     */
    record Start(String requestId) implements ChatStreamEvent {
    }

    /**
     * @param content 追加到当前回答的原始文本片段
     */
    record Delta(String content) implements ChatStreamEvent {
    }

    /**
     * @param finishReason 正常结束原因
     */
    record Completed(String finishReason) implements ChatStreamEvent {
    }

    /**
     * @param requestId 与开始事件一致的请求编号
     * @param code      应用错误码
     * @param detail    可直接展示的错误说明
     */
    record Error(String requestId, int code, String detail) implements ChatStreamEvent {
    }
}
