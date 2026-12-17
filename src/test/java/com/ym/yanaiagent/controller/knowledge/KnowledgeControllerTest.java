package com.ym.yanaiagent.controller.knowledge;

import com.ym.yanaiagent.exception.GlobalExceptionHandler;
import com.ym.yanaiagent.service.knowledge.service.KnowledgeService;
import com.ym.yanaiagent.service.knowledge.model.enums.KnowledgeDocumentStatus;
import com.ym.yanaiagent.service.knowledge.model.vo.KnowledgeDocument;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.OffsetDateTime;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(KnowledgeController.class)
@Import(GlobalExceptionHandler.class)
@ActiveProfiles("session-postgres")
class KnowledgeControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private KnowledgeService knowledge;

    @Test
    void uploadsDocumentAndReturnsCompletedResult() throws Exception {
        var file = new MockMultipartFile("file", "notes.md", "text/markdown", "# Notes".getBytes());
        var now = OffsetDateTime.parse("2026-01-01T00:00:00Z");
        when(knowledge.upload(eq(42L), any())).thenReturn(new KnowledgeDocument(
                "1001", "42", "notes", "notes.md", "text/markdown", 7,
                KnowledgeDocumentStatus.COMPLETED, null, 2, now, now, now));

        mockMvc.perform(multipart("/v1/knowledge-bases/42/documents").file(file))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.id").value("1001"))
                .andExpect(jsonPath("$.data.status").value("completed"))
                .andExpect(jsonPath("$.data.chunkCount").value(2));

        verify(knowledge).upload(eq(42L), eq(file));
    }

    @Test
    void rejectsMissingUploadAndInvalidSearchBeforeCallingService() throws Exception {
        mockMvc.perform(multipart("/v1/knowledge-bases/42/documents"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("请选择要上传的 PDF、Markdown 或 TXT 文件。"));

        mockMvc.perform(post("/v1/knowledge-bases/42/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"query\":\" \",\"topK\":21}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40000));
    }
}
