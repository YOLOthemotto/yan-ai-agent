package com.ym.yanaiagent.knowledge.impl;

import com.ym.yanaiagent.config.knowledge.KnowledgeProperties;
import com.ym.yanaiagent.exception.BusinessException;
import com.ym.yanaiagent.exception.ErrorCode;
import com.ym.yanaiagent.service.knowledge.service.impl.KnowledgeServiceImpl;
import com.ym.yanaiagent.service.knowledge.mapper.DocumentChunkMapper;
import com.ym.yanaiagent.service.knowledge.mapper.KnowledgeBaseMapper;
import com.ym.yanaiagent.service.knowledge.mapper.KnowledgeDocumentMapper;
import com.ym.yanaiagent.service.knowledge.model.dto.KnowledgeSearchRequest;
import com.ym.yanaiagent.service.knowledge.model.entity.DocumentChunkEntity;
import com.ym.yanaiagent.service.knowledge.model.entity.KnowledgeBaseEntity;
import com.ym.yanaiagent.service.knowledge.model.entity.KnowledgeDocumentEntity;
import com.ym.yanaiagent.service.knowledge.model.enums.KnowledgeDocumentStatus;
import com.ym.yanaiagent.service.knowledge.model.vo.KnowledgeRetrieval;
import com.ym.yanaiagent.service.knowledge.model.vo.KnowledgeSearchResult;
import com.ym.yanaiagent.service.knowledge.support.KnowledgeDocumentParser;
import com.ym.yanaiagent.service.knowledge.support.KnowledgeFileStorage;
import com.ym.yanaiagent.service.knowledge.support.KnowledgeFileValidator;
import com.ym.yanaiagent.service.knowledge.support.ValidatedKnowledgeFile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.Filter;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.util.unit.DataSize;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class KnowledgeServiceImplTest {

    private final KnowledgeBaseMapper knowledgeBases = mock(KnowledgeBaseMapper.class);
    private final KnowledgeDocumentMapper documents = mock(KnowledgeDocumentMapper.class);
    private final DocumentChunkMapper chunks = mock(DocumentChunkMapper.class);
    private final KnowledgeFileValidator validator = mock(KnowledgeFileValidator.class);
    private final KnowledgeFileStorage storage = mock(KnowledgeFileStorage.class);
    private final VectorStore vectorStore = mock(VectorStore.class);
    private final KnowledgeProperties properties = new KnowledgeProperties(
            Path.of("target/test-knowledge"), DataSize.ofMegabytes(1),
            30, 5, 1, 1, 100, 5, 0.3);
    private final AtomicReference<KnowledgeDocumentEntity> persistedDocument = new AtomicReference<>();
    private KnowledgeServiceImpl service;

    @BeforeEach
    void setUp() {
        var transactionManager = mock(PlatformTransactionManager.class);
        when(transactionManager.getTransaction(any(TransactionDefinition.class)))
                .thenAnswer(invocation -> new SimpleTransactionStatus());
        service = new KnowledgeServiceImpl(
                knowledgeBases, documents, chunks, validator, storage,
                new KnowledgeDocumentParser(properties), vectorStore, properties, transactionManager);
        when(knowledgeBases.selectById(42L)).thenReturn(knowledgeBase(42));
        doAnswer(invocation -> {
            KnowledgeDocumentEntity entity = invocation.getArgument(0);
            entity.setId(1001L);
            persistedDocument.set(entity);
            return 1;
        }).when(documents).insert(any(KnowledgeDocumentEntity.class));
        when(documents.selectById(1001L)).thenAnswer(invocation -> persistedDocument.get());
    }

    @Test
    void uploadsDocumentAsTraceableVectorsAndCompletedBusinessRecord() {
        byte[] bytes = "# Advisor\n\nSpring AI Advisors augment a ChatClient request."
                .getBytes(StandardCharsets.UTF_8);
        var upload = new MockMultipartFile("file", "advisor.md", "text/markdown", bytes);
        when(validator.validate(upload)).thenReturn(new ValidatedKnowledgeFile(
                "advisor.md", "advisor", "text/markdown", "md", bytes));
        when(storage.save(42, 1001, "md", bytes)).thenReturn("42/1001.md");

        var result = service.upload(42L, upload);

        assertThat(result.status()).isEqualTo(KnowledgeDocumentStatus.COMPLETED);
        assertThat(result.chunkCount()).isPositive();
        verify(vectorStore).add(org.mockito.ArgumentMatchers.argThat(vectorDocuments -> {
            assertThat(vectorDocuments).isNotEmpty();
            assertThat(vectorDocuments).allSatisfy(document -> assertThat(document.getMetadata())
                    .containsEntry("knowledge_base_id", "42")
                    .containsEntry("document_id", "1001")
                    .containsKey("chunk_id"));
            return true;
        }));
        verify(chunks, org.mockito.Mockito.atLeastOnce()).insert(any(DocumentChunkEntity.class));
    }

    @Test
    void persistsFailedStatusWhenEmbeddingFails() {
        byte[] bytes = "retrieval context".getBytes(StandardCharsets.UTF_8);
        var upload = new MockMultipartFile("file", "notes.txt", "text/plain", bytes);
        when(validator.validate(upload)).thenReturn(new ValidatedKnowledgeFile(
                "notes.txt", "notes", "text/plain", "txt", bytes));
        when(storage.save(42, 1001, "txt", bytes)).thenReturn("42/1001.txt");
        doThrow(new IllegalStateException("provider secret")).when(vectorStore).add(any());

        assertThatThrownBy(() -> service.upload(42L, upload))
                .isInstanceOf(BusinessException.class)
                .satisfies(error -> assertThat(((BusinessException) error).getCode())
                        .isEqualTo(ErrorCode.AI_SERVICE_ERROR.getCode()))
                .hasMessageNotContaining("provider secret");

        assertThat(persistedDocument.get().getStatus()).isEqualTo(KnowledgeDocumentStatus.FAILED);
        assertThat(persistedDocument.get().getFailureReason()).contains("Embedding");
        verify(vectorStore).delete(org.mockito.ArgumentMatchers.<List<String>>argThat(ids -> !ids.isEmpty()));
        verify(chunks, never()).insert(any(DocumentChunkEntity.class));
    }

    @Test
    void filtersSearchOnServerAndReturnsTraceableCitations() {
        var result = new Document.Builder()
                .id("00000000-0000-0000-0000-000000000010")
                .text("PgVectorStore stores Document embeddings and metadata.")
                .metadata(Map.of(
                        "knowledge_base_id", "42",
                        "document_id", "77",
                        "chunk_id", "2133566171625025538",
                        "source_name", "rag.md",
                        "title", "RAG",
                        "page_number", 3,
                        "section_title", "Vector Store",
                        "chunk_index", 2))
                .score(0.82)
                .build();
        when(vectorStore.similaritySearch(any(SearchRequest.class))).thenReturn(List.of(result));

        KnowledgeRetrieval retrieval = service.retrieve(42L, "How is pgvector used?");
        KnowledgeSearchResult search = service.search(42L,
                new KnowledgeSearchRequest("How is pgvector used?", 3, 0.4));

        assertThat(retrieval.citations()).hasSize(1);
        var citation = retrieval.citations().getFirst();
        assertThat(citation.documentId()).isEqualTo("77");
        assertThat(citation.chunkId()).isEqualTo("2133566171625025538");
        assertThat(citation.pageNumber()).isEqualTo(3);
        assertThat(citation.score()).isEqualTo(0.82);
        assertThat(retrieval.promptContext()).contains("[资料1]", "切片 ID");
        assertThat(search.citations()).hasSize(1);
        verify(vectorStore, org.mockito.Mockito.times(2))
                .similaritySearch(org.mockito.ArgumentMatchers.<SearchRequest>argThat(request -> {
                    assertThat(request.getFilterExpression().toString())
                            .contains("knowledge_base_id").contains("42");
                    return true;
                }));
    }

    @Test
    void deletesVectorsFileAndBusinessRecordsTogether() {
        var document = new KnowledgeDocumentEntity();
        document.setId(1001L);
        document.setKnowledgeBaseId(42L);
        document.setStoragePath("42/1001.md");
        when(documents.selectOne(any())).thenReturn(document);

        service.deleteDocument(42L, 1001L);

        verify(vectorStore).delete(org.mockito.ArgumentMatchers.<Filter.Expression>argThat(filter -> {
            assertThat(filter.toString()).contains("document_id").contains("1001");
            return true;
        }));
        verify(storage).delete("42/1001.md");
        verify(documents).deleteById(1001L);
        verify(chunks).delete(any());
    }

    private static KnowledgeBaseEntity knowledgeBase(long id) {
        var entity = new KnowledgeBaseEntity();
        entity.setId(id);
        entity.setName("Spring AI");
        return entity;
    }
}
