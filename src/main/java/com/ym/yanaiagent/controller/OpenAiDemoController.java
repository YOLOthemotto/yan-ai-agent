package com.ym.yanaiagent.controller;

import com.ym.yanaiagent.common.BaseResponse;
import com.ym.yanaiagent.common.ResultUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.messages.part.ReasoningPart;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.openai.autoconfigure.OpenAiConnectionDetails;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.openai.responses.OpenAiResponsesChatModel;
import org.springframework.ai.openai.responses.OpenAiResponsesChatOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

import java.util.List;

@Tag(name = "OpenAI 协议演示", description = "Chat Completions 与 Responses API 的调用对照示例")
@RestController
@RequestMapping("/demo/openai")
public class OpenAiDemoController {

    private static final String DEFAULT_SYSTEM_PROMPT =
            "你是一名严谨、友好的 Java AI 编程导师。请使用中文回答，并给出简洁示例。";
    private static final String DEFAULT_PROMPT = "用三句话介绍 Spring AI";
    private static final String DEFAULT_REASONING_EFFORT_LOW = "low";
    private static final String DEFAULT_REASONING_EFFORT_MEDIUM = "medium";
    private static final String DEFAULT_REASONING_SUMMARY_AUTO = "auto";

    private final ChatModel chatCompletionsModel;
    private final String responsesBaseUrl;
    private final String responsesApiKey;
    private final String defaultModel;

    public OpenAiDemoController(
            ChatModel chatCompletionsModel,
            OpenAiConnectionDetails connectionDetails,
            @Value("${spring.ai.openai.chat.options.model:${spring.ai.openai.chat.model:gpt-4o-mini}}")
            String defaultModel) {
        this.chatCompletionsModel = chatCompletionsModel;
        this.responsesBaseUrl = connectionDetails.getBaseUrl();
        this.responsesApiKey = connectionDetails.getApiKey();
        this.defaultModel = defaultModel;
    }

    /**
     * Chat Completions（/v1/chat/completions）同步调用示例。
     */
    @Operation(summary = "Chat Completions 同步调用", description = "调用 /v1/chat/completions 协议并返回回答与推理摘要。")
    @GetMapping("/chat-completions")
    public BaseResponse<ChatDemoResponse> chatCompletions(
            @RequestParam(defaultValue = DEFAULT_PROMPT) String prompt,
            @RequestParam(defaultValue = DEFAULT_SYSTEM_PROMPT) String systemPrompt,
            @RequestParam(defaultValue = DEFAULT_REASONING_EFFORT_LOW) String reasoningEffort) {
        OpenAiChatOptions options = OpenAiChatOptions.builder()
                .model(defaultModel)
                .reasoningEffort(reasoningEffort)
                .build();
        AssistantMessage message = chatCompletionsModel.call(new Prompt(messages(systemPrompt, prompt), options))
                .getResult()
                .getOutput();
        return ResultUtils.success(toResponse(message));
    }

    /**
     * Responses API（/v1/responses）同步调用示例。
     * 中转服务必须实现该协议，思考摘要通过 reasoningSummary 返回。
     */
    @Operation(summary = "Responses API 同步调用", description = "调用 /v1/responses 协议，并将推理摘要作为独立字段返回。")
    @GetMapping("/responses")
    public BaseResponse<ChatDemoResponse> responses(
            @RequestParam(defaultValue = DEFAULT_PROMPT) String prompt,
            @RequestParam(defaultValue = DEFAULT_SYSTEM_PROMPT) String systemPrompt,
            @RequestParam(defaultValue = DEFAULT_REASONING_EFFORT_MEDIUM) String reasoningEffort,
            @RequestParam(defaultValue = DEFAULT_REASONING_SUMMARY_AUTO) String reasoningSummary) {
        OpenAiResponsesChatOptions options = OpenAiResponsesChatOptions.builder()
                .baseUrl(responsesBaseUrl)
                .apiKey(responsesApiKey)
                .model(defaultModel)
                .reasoningEffort(reasoningEffort)
                .reasoningSummary(reasoningSummary)
                .build();
        OpenAiResponsesChatModel responsesModel = OpenAiResponsesChatModel.builder()
                .options(options)
                .build();

        AssistantMessage message = responsesModel.call(new Prompt(messages(systemPrompt, prompt), options))
                .getResult()
                .getOutput();
        return ResultUtils.success(toResponse(message));
    }

    /**
     * Responses API 流式输出示例，返回仅包含回答文本的 SSE。
     */
    @Operation(summary = "Responses API 流式调用", description = "通过 SSE 按增量返回 Responses API 生成的回答文本。")
    @GetMapping(path = "/responses/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> streamResponses(
            @RequestParam(defaultValue = "给 Java AI 初学者一份学习路线") String prompt,
            @RequestParam(defaultValue = DEFAULT_SYSTEM_PROMPT) String systemPrompt,
            @RequestParam(defaultValue = DEFAULT_REASONING_EFFORT_LOW) String reasoningEffort) {
        OpenAiResponsesChatOptions options = OpenAiResponsesChatOptions.builder()
                .baseUrl(responsesBaseUrl)
                .apiKey(responsesApiKey)
                .model(defaultModel)
                .reasoningEffort(reasoningEffort)
                .reasoningSummary("auto")
                .build();
        OpenAiResponsesChatModel responsesModel = OpenAiResponsesChatModel.builder()
                .options(options)
                .build();

        return responsesModel.stream(new Prompt(messages(systemPrompt, prompt), options))
                .map(response -> response.getResult().getOutput().getText())
                .filter(StringUtils::hasText);
    }

    private static List<Message> messages(String systemPrompt, String prompt) {
        return List.of(new SystemMessage(systemPrompt), new UserMessage(prompt));
    }

    private static ChatDemoResponse toResponse(AssistantMessage message) {
        String reasoning = message.getReasoning()
                .stream()
                .map(ReasoningPart::text)
                .filter(StringUtils::hasText)
                .reduce("", (left, right) -> left + right);
        return new ChatDemoResponse(message.getText(), reasoning);
    }

    /**
     * OpenAI 协议演示接口的响应视图。
     *
     * @param answer          模型回答文本
     * @param reasoningSummary 模型返回的推理摘要；未返回时为空字符串
     */
    @Schema(description = "OpenAI 协议演示响应")
    public record ChatDemoResponse(
            @Schema(description = "模型回答文本") String answer,
            @Schema(description = "模型推理摘要") String reasoningSummary) {
    }
}
