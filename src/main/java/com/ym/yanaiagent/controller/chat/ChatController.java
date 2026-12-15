package com.ym.yanaiagent.controller.chat;

import com.ym.yanaiagent.common.BaseResponse;
import com.ym.yanaiagent.common.ResultUtils;
import com.ym.yanaiagent.model.dto.chat.ChatRequest;
import com.ym.yanaiagent.model.dto.chat.StructuredChatRequest;
import com.ym.yanaiagent.model.vo.chat.ChatResponse;
import com.ym.yanaiagent.model.vo.chat.StructuredChatResponse;
import com.ym.yanaiagent.model.enums.MessageRole;
import com.ym.yanaiagent.service.chat.LearningCoachChatService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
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

@Tag(name = "AI 聊天", description = "无状态单轮聊天演示接口")
@RestController
@RequestMapping("/v1/chat")
public class ChatController {

    private final LearningCoachChatService chatService;

    public ChatController(LearningCoachChatService chatService) {
        this.chatService = chatService;
    }

    @Operation(summary = "同步聊天", description = "提交单条消息并等待完整 AI 回答。该演示接口不保存会话历史。")
    @ApiResponse(responseCode = "200", description = "成功返回完整 AI 回复")
    @ApiResponse(responseCode = "400", description = "消息参数无效")
    @ApiResponse(responseCode = "502", description = "AI 模型暂时不可用")
    @PostMapping
    public BaseResponse<ChatResponse> chat(@Valid @RequestBody ChatRequest request) {
        String requestId = UUID.randomUUID().toString();
        String answer = chatService.reply(request.message(), requestId, request.mode());
        return ResultUtils.success(new ChatResponse(requestId,
                new ChatResponse.AssistantMessage(MessageRole.ASSISTANT, answer)));
    }

    @Operation(summary = "结构化学习拆解", description = "提取结论、学习要点和练习题，不读取或保存 Session 历史。")
    @PostMapping("/structured")
    public BaseResponse<StructuredChatResponse> structured(@Valid @RequestBody StructuredChatRequest request) {
        String requestId = UUID.randomUUID().toString();
        return ResultUtils.success(new StructuredChatResponse(requestId,
                chatService.structuredReply(request.message(), requestId)));
    }

    /**
     * @param request 校验后的单轮问题
     * @return 开始事件、文本增量和一个终止事件，客户端断开时可提前取消
     */
    @Operation(summary = "流式聊天", description = "通过 SSE 按增量返回 AI 回复；断开连接会取消本次模型订阅。")
    @ApiResponse(responseCode = "200", description = "成功建立 SSE 回复流")
    @ApiResponse(responseCode = "400", description = "消息参数无效")
    @PostMapping(path = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@Valid @RequestBody ChatRequest request) {
        String requestId = UUID.randomUUID().toString();
        // 由 Service 限制相邻片段的等待时间，避免 Servlet 总时限截断仍在输出的长回答。
        SseEmitter emitter = new SseEmitter(0L);
        ChatSseWriter writer = new ChatSseWriter(emitter, requestId);
        Flux.defer(() -> chatService.streamReply(request.message(), requestId, request.mode()))
                // send 是阻塞写入。每次预取一段，模型报错时先写完已收到的片段。
                .publishOn(Schedulers.boundedElastic(), true, 1)
                .subscribe(writer);
        return emitter;
    }
}
