package com.ym.yanaiagent.controller.chat;

import com.ym.yanaiagent.exception.ErrorCode;
import com.ym.yanaiagent.service.knowledge.model.vo.KnowledgeCitation;
import com.ym.yanaiagent.model.vo.chat.ChatStreamEvent;
import org.jspecify.annotations.NonNull;
import org.reactivestreams.Subscription;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import reactor.core.publisher.BaseSubscriber;

import java.io.IOException;
import java.util.List;

/** 每次请求独享一个订阅，把模型文本写入对应的 MVC 连接。 */
public final class ChatSseWriter extends BaseSubscriber<String> {

    private static final String STREAM_FAILURE_DETAIL = "AI 服务暂时无法完成回答，请稍后重试。";

    private final SseEmitter emitter;
    private final String requestId;
    private final List<KnowledgeCitation> sources;

    public ChatSseWriter(SseEmitter emitter, String requestId) {
        this(emitter, requestId, null);
    }

    /**
     * 创建可选携带真实资料引用的 SSE 写入器。
     *
     * @param emitter 当前 HTTP 响应
     * @param requestId 请求编号
     * @param sources null 表示未启用 RAG；空列表表示已检索但没有结果
     */
    public ChatSseWriter(SseEmitter emitter, String requestId, List<KnowledgeCitation> sources) {
        this.emitter = emitter;
        this.requestId = requestId;
        this.sources = sources == null ? null : List.copyOf(sources);
        // 先绑定回调再订阅，即使客户端在首段到来前离开，也能取消上游。
        emitter.onCompletion(this::cancel);
        emitter.onError(error -> cancel());
        emitter.onTimeout(this::cancel);
    }

    @Override
    protected void hookOnSubscribe(@NonNull Subscription subscription) {
        if (send(ChatStreamEvent.EVENT_START, new ChatStreamEvent.Start(requestId))) {
            if (sources == null || send(ChatStreamEvent.EVENT_SOURCES, new ChatStreamEvent.Sources(sources))) {
                request(1);
            }
        }
    }

    @Override
    protected void hookOnNext(@NonNull String chunk) {
        if (send(ChatStreamEvent.EVENT_DELTA, new ChatStreamEvent.Delta(chunk))) {
            request(1);
        }
    }

    @Override
    protected void hookOnComplete() {
        if (send(ChatStreamEvent.EVENT_COMPLETED,
                new ChatStreamEvent.Completed(ChatStreamEvent.FINISH_REASON_STOP))) {
            emitter.complete();
        }
    }

    @Override
    protected void hookOnError(@NonNull Throwable error) {
        // 响应已经开始，模型失败要用终止事件告知前端，不能再改 HTTP 状态码。
        var failure = new ChatStreamEvent.Error(requestId, ErrorCode.AI_SERVICE_ERROR.getCode(),
                STREAM_FAILURE_DETAIL);
        if (send(ChatStreamEvent.EVENT_ERROR, failure)) {
            emitter.complete();
        }
    }

    private boolean send(String name, ChatStreamEvent data) {
        try {
            emitter.send(SseEmitter.event().name(name).data(data, MediaType.APPLICATION_JSON));
            return true;
        } catch (IOException disconnected) {
            // 容器会通知 MVC 清理断开的连接，不再向同一连接写错误事件。
            cancel();
        } catch (IllegalStateException failure) {
            cancel();
            emitter.completeWithError(failure);
        }
        return false;
    }
}
