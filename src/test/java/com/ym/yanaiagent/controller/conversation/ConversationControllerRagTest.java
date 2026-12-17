package com.ym.yanaiagent.controller.conversation;

import com.ym.yanaiagent.exception.GlobalExceptionHandler;
import com.ym.yanaiagent.service.knowledge.service.KnowledgeService;
import com.ym.yanaiagent.service.knowledge.model.vo.KnowledgeCitation;
import com.ym.yanaiagent.service.knowledge.model.vo.KnowledgeRetrieval;
import com.ym.yanaiagent.model.enums.CoachMode;
import com.ym.yanaiagent.service.chat.LearningCoachChatService;
import com.ym.yanaiagent.service.conversation.model.vo.StartedTurn;
import com.ym.yanaiagent.service.conversation.service.ConversationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import reactor.core.publisher.Flux;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ConversationController.class)
@Import(GlobalExceptionHandler.class)
@ActiveProfiles("session-postgres")
class ConversationControllerRagTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ConversationService conversations;

    @MockitoBean
    private LearningCoachChatService chat;

    @MockitoBean
    private KnowledgeService knowledge;

    @Test
    void streamsActualRetrievalSourcesBeforeAnswerAndPersistsThem() throws Exception {
        var citation = new KnowledgeCitation(
                "77", "2133566171625025538", "Spring AI", "rag.md",
                3, "Vector Store", 1, 0.83, "pgvector stores embeddings");
        var retrieval = new KnowledgeRetrieval(
                List.of(citation), "[资料1]\n内容：pgvector stores embeddings");
        when(knowledge.retrieve(42L, "RAG 怎么检索？")).thenReturn(retrieval);
        when(conversations.startTurn(9L, "RAG 怎么检索？", CoachMode.TUTOR))
                .thenReturn(new StartedTurn("session-9", 1001L, CoachMode.TUTOR));
        when(chat.streamReply(
                eq("RAG 怎么检索？"), anyString(), eq("session-9"), eq(CoachMode.TUTOR), eq(retrieval)))
                .thenReturn(Flux.just("先检索向量，再生成回答。"));

        MvcResult result = mockMvc.perform(post("/v1/conversations/9/messages/stream")
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.TEXT_EVENT_STREAM, MediaType.APPLICATION_PROBLEM_JSON)
                        .content("""
                                {"message":"RAG 怎么检索？","mode":"TUTOR","knowledgeBaseId":"42"}
                                """))
                .andExpect(request().asyncStarted())
                .andReturn();
        result.getAsyncResult(3000);
        String stream = mockMvc.perform(asyncDispatch(result))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String[] events = stream.split("\n\n");

        assertThat(events).hasSize(4);
        JsonNode sources = eventData(events[1], "message_sources");
        assertThat(sources.path("sources").size()).isOne();
        assertThat(sources.path("sources").path(0).path("documentId").asString()).isEqualTo("77");
        assertThat(sources.path("sources").path(0).path("chunkId").asString())
                .isEqualTo("2133566171625025538");
        assertThat(eventData(events[2], "message_delta").path("content").asString())
                .isEqualTo("先检索向量，再生成回答。");
        verify(conversations).finishAssistantMessage(
                eq(1001L), eq("先检索向量，再生成回答。"), any(), eq(List.of(citation)));
    }

    private static JsonNode eventData(String frame, String name) {
        String prefix = "event:" + name + "\ndata:";
        assertThat(frame).startsWith(prefix);
        return JsonMapper.shared().readTree(frame.substring(prefix.length()));
    }
}
