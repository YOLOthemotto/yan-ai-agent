package com.ym.yanaiagent.controller;

import com.ym.yanaiagent.exception.BusinessException;
import com.ym.yanaiagent.exception.ChatModelUnavailableException;
import com.ym.yanaiagent.exception.ErrorCode;
import com.ym.yanaiagent.exception.GlobalExceptionHandler;
import com.ym.yanaiagent.service.chat.LearningCoachChatService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
        when(chatService.reply(eq("解释一下 RAG"), anyString())).thenReturn("RAG 是检索增强生成。");

        mockMvc.perform(post("/v1/chat")
                        .contentType(APPLICATION_JSON)
                        .content("{\"message\":\"解释一下 RAG\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requestId").isNotEmpty())
                .andExpect(jsonPath("$.message.role").value("assistant"))
                .andExpect(jsonPath("$.message.content").value("RAG 是检索增强生成。"));

        verify(chatService).reply(eq("解释一下 RAG"), anyString());
    }

    @Test
    void returnsSafeProblemDetailsWhenModelIsUnavailable() throws Exception {
        when(chatService.reply(eq("解释一下 RAG"), anyString())).thenAnswer(invocation -> {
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
        when(chatService.reply(eq("解释一下 RAG"), anyString()))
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
