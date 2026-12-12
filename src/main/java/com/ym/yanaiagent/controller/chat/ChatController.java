package com.ym.yanaiagent.controller.chat;

import com.ym.yanaiagent.model.dto.chat.ChatRequest;
import com.ym.yanaiagent.model.vo.chat.ChatResponse;
import com.ym.yanaiagent.service.chat.LearningCoachChatService;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import reactor.core.publisher.Flux;
import reactor.core.scheduler.Schedulers;

import java.util.UUID;

@RestController
@RequestMapping("/v1/chat")
public class ChatController {

    private final LearningCoachChatService chatService;

    public ChatController(LearningCoachChatService chatService) {
        this.chatService = chatService;
    }

    @PostMapping
    public ChatResponse chat(@Valid @RequestBody ChatRequest request) {
        String requestId = UUID.randomUUID().toString();
        String answer = chatService.reply(request.message(), requestId);
        return new ChatResponse(requestId, new ChatResponse.AssistantMessage("assistant", answer));
    }

    /**
     * @param request 校验后的单轮问题
     * @return 开始事件、文本增量和一个终止事件，客户端断开时可提前取消
     */
    @PostMapping(path = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@Valid @RequestBody ChatRequest request) {
        String requestId = UUID.randomUUID().toString();
        // 由 Service 限制相邻片段的等待时间，避免 Servlet 总时限截断仍在输出的长回答。
        SseEmitter emitter = new SseEmitter(0L);
        ChatSseWriter writer = new ChatSseWriter(emitter, requestId);
        Flux.defer(() -> chatService.streamReply(request.message(), requestId))
                // send 是阻塞写入。每次预取一段，模型报错时先写完已收到的片段。
                .publishOn(Schedulers.boundedElastic(), true, 1)
                .subscribe(writer);
        return emitter;
    }
}
