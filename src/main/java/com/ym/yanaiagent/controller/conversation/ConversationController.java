package com.ym.yanaiagent.controller.conversation;

import com.ym.yanaiagent.service.conversation.model.dto.ModeRequest;
import com.ym.yanaiagent.service.conversation.model.vo.StartedTurn;
import com.ym.yanaiagent.service.conversation.model.vo.ConversationDetail;

import com.ym.yanaiagent.common.BaseResponse;
import com.ym.yanaiagent.common.ResultUtils;
import com.ym.yanaiagent.service.conversation.model.dto.ConversationChatRequest;
import com.ym.yanaiagent.service.conversation.model.vo.ConversationResponse;
import com.ym.yanaiagent.service.conversation.model.vo.ConversationPageResponse;
import com.ym.yanaiagent.service.conversation.model.dto.CreateConversationRequest;
import com.ym.yanaiagent.service.conversation.model.dto.RenameConversationRequest;
import com.ym.yanaiagent.service.conversation.model.vo.Conversation;
import com.ym.yanaiagent.service.conversation.model.enums.MessageStatus;
import com.ym.yanaiagent.service.knowledge.service.KnowledgeService;
import com.ym.yanaiagent.service.knowledge.model.vo.KnowledgeCitation;
import com.ym.yanaiagent.service.knowledge.model.vo.KnowledgeRetrieval;
import com.ym.yanaiagent.exception.BusinessException;
import com.ym.yanaiagent.exception.ErrorCode;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import com.ym.yanaiagent.service.conversation.service.ConversationService;
import com.ym.yanaiagent.controller.chat.ChatSseWriter;
import com.ym.yanaiagent.service.chat.LearningCoachChatService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import reactor.core.publisher.Flux;
import reactor.core.scheduler.Schedulers;

import java.util.List;
import java.util.UUID;

@Tag(name = "会话管理", description = "持久化会话的查询、维护和聊天接口")
@Validated
@RestController
@RequestMapping("/v1/conversations")
public class ConversationController {

    /** 默认会话列表起始偏移量。 */
    public static final int DEFAULT_OFFSET = 0;
    /** 会话列表允许的最小页大小。 */
    public static final int MIN_PAGE_SIZE = 1;
    /** 默认会话列表页大小。 */
    public static final int DEFAULT_PAGE_SIZE = 30;
    /** 会话列表允许的最大页大小。 */
    public static final int MAX_PAGE_SIZE = 100;

    private final ConversationService conversations;
    private final LearningCoachChatService chatService;
    private final ObjectProvider<KnowledgeService> knowledgeProvider;

    public ConversationController(ConversationService conversations, LearningCoachChatService chatService,
                                  ObjectProvider<KnowledgeService> knowledgeProvider) {
        this.conversations = conversations;
        this.chatService = chatService;
        this.knowledgeProvider = knowledgeProvider;
    }

    @Operation(summary = "分页查询会话", description = "按最近活动时间倒序返回当前可用会话。")
    @ApiResponse(responseCode = "200", description = "返回会话分页结果")
    @GetMapping
    public BaseResponse<ConversationPageResponse> list(
            @Parameter(description = "从第几条记录开始", example = "0")
            @RequestParam(defaultValue = "" + DEFAULT_OFFSET) @Min(DEFAULT_OFFSET) int offset,
            @Parameter(description = "本页最多返回的会话数量", example = "30")
            @RequestParam(defaultValue = "" + DEFAULT_PAGE_SIZE) @Min(MIN_PAGE_SIZE) @Max(MAX_PAGE_SIZE) int limit) {
        List<Conversation> page = conversations.list(offset, limit);
        boolean hasMore = page.size() > limit;
        List<ConversationResponse> items = page.stream().limit(limit).map(ConversationResponse::from).toList();
        return ResultUtils.success(new ConversationPageResponse(items, offset, limit, hasMore));
    }

    @Operation(summary = "创建会话", description = "新建会话和独立的 Spring AI Session；请求体标题可省略。")
    @ApiResponse(responseCode = "201", description = "会话创建成功")
    @ApiResponse(responseCode = "400", description = "会话标题无效")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BaseResponse<ConversationResponse> create(@Valid @RequestBody(required = false) CreateConversationRequest request) {
        return ResultUtils.success(ConversationResponse.from(
                conversations.create(request == null ? new CreateConversationRequest(null) : request)));
    }

    @Operation(summary = "查询会话详情", description = "返回会话基本信息及按顺序排列的消息历史。")
    @ApiResponse(responseCode = "200", description = "会话详情")
    @ApiResponse(responseCode = "404", description = "会话不存在")
    @GetMapping("/{id}")
    public BaseResponse<ConversationDetail> get(
            @Parameter(description = "会话雪花 ID；以十进制字符串形式传递", example = "1990123456789012345")
            @PathVariable Long id) {
        return ResultUtils.success(new ConversationDetail(
                ConversationResponse.from(conversations.get(id)), conversations.messages(id)));
    }

    @Operation(summary = "重命名会话", description = "使用请求中的标题更新会话名称。")
    @ApiResponse(responseCode = "200", description = "会话标题更新成功")
    @ApiResponse(responseCode = "400", description = "标题无效")
    @ApiResponse(responseCode = "404", description = "会话不存在")
    @PatchMapping("/{id}")
    public BaseResponse<ConversationResponse> rename(
            @Parameter(description = "会话雪花 ID；以十进制字符串形式传递", example = "1990123456789012345")
            @PathVariable Long id,
            @Valid @RequestBody RenameConversationRequest request) {
        return ResultUtils.success(ConversationResponse.from(conversations.rename(id, request.title())));
    }


    @Operation(summary = "设置会话模式，null 恢复默认")
    @PatchMapping("/{id}/mode")
    public BaseResponse<ConversationResponse> changeMode(@PathVariable Long id, @RequestBody ModeRequest request) {
        return ResultUtils.success(ConversationResponse.from(conversations.changeMode(id, request.mode())));
    }

    @Operation(summary = "删除会话", description = "删除业务会话及其关联的 Spring AI Session 历史。")
    @ApiResponse(responseCode = "200", description = "会话删除成功，响应数据为空")
    @ApiResponse(responseCode = "404", description = "会话不存在")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.OK)
    public BaseResponse<Void> delete(
            @Parameter(description = "会话雪花 ID；以十进制字符串形式传递", example = "1990123456789012345")
            @PathVariable Long id) {
        conversations.delete(id);
        return ResultUtils.success(null);
    }

    @Operation(summary = "在会话中流式聊天", description = "使用指定会话的 Spring AI Session 上下文，通过 SSE 返回文本增量。")
    @ApiResponse(responseCode = "200", description = "成功建立 SSE 回复流")
    @ApiResponse(responseCode = "400", description = "消息参数无效")
    @ApiResponse(responseCode = "404", description = "会话不存在")
    @PostMapping(path = "/{id}/messages/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(
            @Parameter(description = "会话雪花 ID；以十进制字符串形式传递", example = "1990123456789012345")
            @PathVariable Long id,
            @Valid @RequestBody ConversationChatRequest request) {
        String requestId = UUID.randomUUID().toString();
        KnowledgeRetrieval retrieval = retrieval(request);
        StartedTurn turn = conversations.startTurn(id, request.message(), request.mode());
        SseEmitter emitter = new SseEmitter(0L);
        ChatSseWriter writer = new ChatSseWriter(
                emitter, requestId, retrieval == null ? null : retrieval.citations());
        StringBuilder answer = new StringBuilder();
        List<KnowledgeCitation> sources =
                retrieval == null ? List.of() : retrieval.citations();
        Flux.defer(() -> retrieval == null
                        ? chatService.streamReply(request.message(), requestId, turn.sessionId(), turn.mode())
                        : chatService.streamReply(
                                request.message(), requestId, turn.sessionId(), turn.mode(), retrieval))
                .doOnNext(answer::append)
                .doOnComplete(() -> conversations.finishAssistantMessage(
                        turn.assistantMessageId(), answer.toString(), MessageStatus.COMPLETED, sources))
                .doOnError(error -> conversations.finishAssistantMessage(
                        turn.assistantMessageId(), answer.toString(), MessageStatus.FAILED, sources))
                .doOnCancel(() -> conversations.finishAssistantMessage(
                        turn.assistantMessageId(), answer.toString(), MessageStatus.STOPPED, sources))
                .publishOn(Schedulers.boundedElastic(), true, 1)
                .subscribe(writer);
        return emitter;
    }

    private KnowledgeRetrieval retrieval(ConversationChatRequest request) {
        if (request.knowledgeBaseId() == null) {
            return null;
        }
        KnowledgeService knowledge = knowledgeProvider.getIfAvailable();
        if (knowledge == null) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR,
                    "当前运行模式未启用 PostgreSQL pgvector 知识库");
        }
        return knowledge.retrieve(request.knowledgeBaseId(), request.message());
    }

}
