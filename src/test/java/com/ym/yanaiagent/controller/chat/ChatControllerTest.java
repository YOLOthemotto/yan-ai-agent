package com.ym.yanaiagent.controller.chat;

import com.ym.yanaiagent.exception.BusinessException;
import com.ym.yanaiagent.exception.ChatModelUnavailableException;
import com.ym.yanaiagent.exception.ErrorCode;
import com.ym.yanaiagent.exception.GlobalExceptionHandler;
import com.ym.yanaiagent.model.enums.CoachMode;
import com.ym.yanaiagent.model.vo.chat.StudyBreakdown;
import com.ym.yanaiagent.service.chat.LearningCoachChatService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.context.request.async.AsyncRequestNotUsableException;
import org.springframework.web.servlet.HandlerExceptionResolver;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.http.MediaType.APPLICATION_PROBLEM_JSON;
import static org.springframework.http.MediaType.TEXT_EVENT_STREAM;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ChatController.class)
@Import(GlobalExceptionHandler.class)
class ChatControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private LearningCoachChatService chatService;

    @Test
    void returnsAssistantMessageAndRequestId() throws Exception {
        when(chatService.reply(eq("解释一下 RAG"), anyString(), eq(null))).thenReturn("RAG 是检索增强生成。");

        mockMvc.perform(post("/v1/chat")
                        .contentType(APPLICATION_JSON)
                        .content("{\"message\":\"解释一下 RAG\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(ErrorCode.SUCCESS.getCode()))
                .andExpect(jsonPath("$.data.requestId").isNotEmpty())
                .andExpect(jsonPath("$.data.message.role").value("assistant"))
                .andExpect(jsonPath("$.data.message.content").value("RAG 是检索增强生成。"));

        verify(chatService).reply(eq("解释一下 RAG"), anyString(), eq(null));
    }

    @Test
    void passesExplicitCoachModeToService() throws Exception {
        when(chatService.reply(eq("考考我 Java"), anyString(), eq(CoachMode.INTERVIEW)))
                .thenReturn("接口和抽象类有什么区别？");

        mockMvc.perform(post("/v1/chat").contentType(APPLICATION_JSON)
                        .content("{\"message\":\"考考我 Java\",\"mode\":\"INTERVIEW\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.message.content").value("接口和抽象类有什么区别？"));
    }

    @Test
    void returnsStructuredLearningBreakdownAsJson() throws Exception {
        when(chatService.structuredReply(eq("解释 Java 接口"), anyString()))
                .thenReturn(new StudyBreakdown("接口定义约定", List.of("支持多种实现"), "写一个接口"));

        mockMvc.perform(post("/v1/chat/structured").contentType(APPLICATION_JSON)
                        .content("{\"message\":\"解释 Java 接口\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.requestId").isNotEmpty())
                .andExpect(jsonPath("$.data.answer.summary").value("接口定义约定"))
                .andExpect(jsonPath("$.data.answer.keyPoints[0]").value("支持多种实现"))
                .andExpect(jsonPath("$.data.answer.exercise").value("写一个接口"));
    }

    @Test
    void streamsNamedEventsAndEscapesNewlinesInJson() throws Exception {
        when(chatService.streamReply(eq("示例"), anyString(), eq(null))).thenReturn(Flux.just("中文", "\n  代码"));

        String[] events = readStream().split("\n\n");
        assertThat(events).hasSize(4);
        assertThat(eventData(events[0], "message_start").path("requestId").asString()).isNotBlank();
        assertThat(eventData(events[1], "message_delta").path("content").asString()).isEqualTo("中文");
        assertThat(eventData(events[2], "message_delta").path("content").asString()).isEqualTo("\n  代码");
        assertThat(eventData(events[3], "message_completed").path("finishReason").asString()).isEqualTo("stop");
    }

    @Test
    void flushesFirstDeltaWhileModelIsStillGenerating() throws Exception {
        var chunks = Sinks.many().unicast().<String>onBackpressureBuffer();
        when(chatService.streamReply(eq("示例"), anyString(), eq(null))).thenReturn(chunks.asFlux());
        MvcResult result = startStream();
        try {
            chunks.tryEmitNext("第一段");
            await().atMost(java.time.Duration.ofSeconds(3)).untilAsserted(() ->
                    assertThat(result.getResponse().getContentAsString(StandardCharsets.UTF_8))
                            .contains("event:message_delta", "第一段").doesNotContain("message_completed"));
            assertThat(result.getRequest().isAsyncStarted()).isTrue();
        } finally {
            chunks.tryEmitComplete();
        }
        result.getAsyncResult(3000);
        mockMvc.perform(asyncDispatch(result)).andExpect(status().isOk());
    }

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void doesNotWriteProblemDetailAfterStreamDisconnects(CapturedOutput output,
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolver) throws Exception {
        // 直接进入异常解析阶段，保留真实容器在首帧提交后已固定的 Content-Type。
        var request = new MockHttpServletRequest("POST", "/v1/chat/stream");
        var response = new MockHttpServletResponse();
        response.setContentType(TEXT_EVENT_STREAM.toString());
        response.getWriter().write("event:message_start\ndata:{}\n\n");
        response.flushBuffer();
        String sent = response.getContentAsString();

        var failure = new AsyncRequestNotUsableException("Connection closed");
        var handled = resolver.resolveException(request, response, null, failure);

        assertThat(output.getAll()).doesNotContain("HttpMessageNotWritableException", "Failure in @ExceptionHandler");
        assertThat(handled).isNotNull();
        assertThat(response.getContentAsString()).isEqualTo(sent);
    }

    @Test
    void terminatesPartialAnswerWithErrorAndOriginalRequestId() throws Exception {
        when(chatService.streamReply(eq("示例"), anyString(), eq(null))).thenAnswer(invocation ->
                Flux.just("部分内容").concatWith(Flux.error(new ChatModelUnavailableException(invocation.getArgument(1)))));

        String[] events = readStream().split("\n\n");
        assertThat(events).hasSize(3);
        String requestId = eventData(events[0], "message_start").path("requestId").asString();
        assertThat(eventData(events[1], "message_delta").path("content").asString()).isEqualTo("部分内容");
        JsonNode error = eventData(events[2], "message_error");
        assertThat(error.path("requestId").asString()).isEqualTo(requestId);
        assertThat(error.path("code").asInt()).isEqualTo(ErrorCode.AI_SERVICE_ERROR.getCode());
        assertThat(error.path("detail").asString()).isNotBlank().doesNotContain("Exception");
    }

    private static JsonNode eventData(String frame, String name) {
        String prefix = "event:" + name + "\ndata:";
        assertThat(frame).startsWith(prefix);
        return JsonMapper.shared().readTree(frame.substring(prefix.length()));
    }

    @Test
    void rejectsInvalidInputBeforeStartingStream() throws Exception {
        mockMvc.perform(post("/v1/chat/stream").contentType(APPLICATION_JSON)
                        .accept(TEXT_EVENT_STREAM, APPLICATION_PROBLEM_JSON).content("{\"message\":\" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("请输入问题内容"));
        verifyNoInteractions(chatService);
    }

    private MvcResult startStream() throws Exception {
        return mockMvc.perform(post("/v1/chat/stream").contentType(APPLICATION_JSON)
                        .accept(TEXT_EVENT_STREAM, APPLICATION_PROBLEM_JSON).content("{\"message\":\"示例\"}"))
                .andExpect(request().asyncStarted()).andReturn();
    }

    private String readStream() throws Exception {
        MvcResult result = startStream();
        // SseEmitter 不设总时限，测试单独限制等待时间。
        result.getAsyncResult(3000);
        return mockMvc.perform(asyncDispatch(result))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(TEXT_EVENT_STREAM))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    @Test
    void returnsSafeProblemDetailsWhenModelIsUnavailable() throws Exception {
        when(chatService.reply(eq("解释一下 RAG"), anyString(), eq(null))).thenAnswer(invocation -> {
            throw new ChatModelUnavailableException(invocation.getArgument(1));
        });

        mockMvc.perform(post("/v1/chat")
                        .contentType(APPLICATION_JSON)
                        .content("{\"message\":\"解释一下 RAG\"}"))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.detail").value("AI 服务暂时无法响应，请稍后重试。"))
                .andExpect(jsonPath("$.requestId").isNotEmpty());
    }

    @Test
    void rejectsBlankQuestionBeforeCallingModel() throws Exception {
        mockMvc.perform(post("/v1/chat")
                        .contentType(APPLICATION_JSON)
                        .content("{\"message\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("请输入问题内容"));

        verifyNoInteractions(chatService);
    }

    @Test
    void returnsProblemDetailForMalformedJson() throws Exception {
        mockMvc.perform(post("/v1/chat")
                        .contentType(APPLICATION_JSON)
                        .content("{\"message\":"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("请求体格式无效"))
                .andExpect(jsonPath("$.requestId").isNotEmpty());

        verifyNoInteractions(chatService);
    }

    @Test
    void returnsProblemDetailForBusinessException() throws Exception {
        when(chatService.reply(eq("解释一下 RAG"), anyString(), eq(null)))
                .thenThrow(new BusinessException(ErrorCode.OPERATION_ERROR, "当前操作不可用"));

        mockMvc.perform(post("/v1/chat")
                        .contentType(APPLICATION_JSON)
                        .content("{\"message\":\"解释一下 RAG\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("当前操作不可用"))
                .andExpect(jsonPath("$.code").value(ErrorCode.OPERATION_ERROR.getCode()))
                .andExpect(jsonPath("$.requestId").isNotEmpty());
    }
}
