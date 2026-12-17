package com.ym.yanaiagent.service.knowledge.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.ym.yanaiagent.config.knowledge.KnowledgeProperties;
import com.ym.yanaiagent.exception.BusinessException;
import com.ym.yanaiagent.exception.ErrorCode;
import com.ym.yanaiagent.service.knowledge.service.KnowledgeService;
import com.ym.yanaiagent.service.knowledge.mapper.DocumentChunkMapper;
import com.ym.yanaiagent.service.knowledge.mapper.KnowledgeBaseMapper;
import com.ym.yanaiagent.service.knowledge.mapper.KnowledgeDocumentMapper;
import com.ym.yanaiagent.service.knowledge.model.dto.CreateKnowledgeBaseRequest;
import com.ym.yanaiagent.service.knowledge.model.dto.KnowledgeSearchRequest;
import com.ym.yanaiagent.service.knowledge.model.entity.DocumentChunkEntity;
import com.ym.yanaiagent.service.knowledge.model.entity.KnowledgeBaseEntity;
import com.ym.yanaiagent.service.knowledge.model.entity.KnowledgeDocumentEntity;
import com.ym.yanaiagent.service.knowledge.model.enums.KnowledgeDocumentStatus;
import com.ym.yanaiagent.service.knowledge.model.vo.KnowledgeBase;
import com.ym.yanaiagent.service.knowledge.model.vo.KnowledgeCitation;
import com.ym.yanaiagent.service.knowledge.model.vo.KnowledgeDocument;
import com.ym.yanaiagent.service.knowledge.model.vo.KnowledgeRetrieval;
import com.ym.yanaiagent.service.knowledge.model.vo.KnowledgeSearchResult;
import com.ym.yanaiagent.service.knowledge.support.KnowledgeDocumentParser;
import com.ym.yanaiagent.service.knowledge.support.KnowledgeFileStorage;
import com.ym.yanaiagent.service.knowledge.support.KnowledgeFileValidator;
import com.ym.yanaiagent.service.knowledge.support.ParsedKnowledgeChunk;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 基于 MyBatis-Plus、Spring AI DocumentReader 和 PgVectorStore 的知识库实现。
 */
@Slf4j
@Service
@Profile("session-postgres")
public class KnowledgeServiceImpl implements KnowledgeService {

    private final KnowledgeBaseMapper knowledgeBases;
    private final KnowledgeDocumentMapper documents;
    private final DocumentChunkMapper chunks;
    private final KnowledgeFileValidator validator;
    private final KnowledgeFileStorage storage;
    private final KnowledgeDocumentParser parser;
    private final VectorStore vectorStore;
    private final KnowledgeProperties properties;
    private final TransactionTemplate transaction;

    /**
     * 注入知识库持久化和 Spring AI 向量组件。
     */
    public KnowledgeServiceImpl(
            KnowledgeBaseMapper knowledgeBases,
            KnowledgeDocumentMapper documents,
            DocumentChunkMapper chunks,
            KnowledgeFileValidator validator,
            KnowledgeFileStorage storage,
            KnowledgeDocumentParser parser,
            VectorStore vectorStore,
            KnowledgeProperties properties,
            PlatformTransactionManager transactionManager) {
        this.knowledgeBases = knowledgeBases;
        this.documents = documents;
        this.chunks = chunks;
        this.validator = validator;
        this.storage = storage;
        this.parser = parser;
        this.vectorStore = vectorStore;
        this.properties = properties;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    @Override
    public KnowledgeBase create(CreateKnowledgeBaseRequest request) {
        OffsetDateTime now = now();
        KnowledgeBaseEntity entity = new KnowledgeBaseEntity();
        entity.setName(request.name().trim());
        entity.setDescription(StringUtils.hasText(request.description()) ? request.description().trim() : null);
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        transaction.executeWithoutResult(status -> knowledgeBases.insert(entity));
        return toView(entity);
    }

    @Override
    public List<KnowledgeBase> list() {
        return knowledgeBases.selectList(Wrappers.<KnowledgeBaseEntity>lambdaQuery()
                        .orderByDesc(KnowledgeBaseEntity::getUpdatedAt)
                        .orderByDesc(KnowledgeBaseEntity::getId))
                .stream().map(KnowledgeServiceImpl::toView).toList();
    }

    @Override
    public KnowledgeDocument upload(Long knowledgeBaseId, MultipartFile file) {
        requireKnowledgeBase(knowledgeBaseId);
        var validated = validator.validate(file);
        OffsetDateTime now = now();
        KnowledgeDocumentEntity entity = new KnowledgeDocumentEntity();
        entity.setKnowledgeBaseId(knowledgeBaseId);
        entity.setTitle(validated.title());
        entity.setSourceName(validated.sourceName());
        entity.setContentType(validated.contentType());
        entity.setFileExtension(validated.extension());
        entity.setFileSize((long) validated.bytes().length);
        entity.setStatus(KnowledgeDocumentStatus.PROCESSING);
        entity.setChunkCount(0);
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        transaction.executeWithoutResult(status -> documents.insert(entity));

        List<ParsedKnowledgeChunk> parsed = List.of();
        try {
            String path = storage.save(knowledgeBaseId, entity.getId(), validated.extension(), validated.bytes());
            entity.setStoragePath(path);
            transaction.executeWithoutResult(status -> documents.updateById(entity));

            parsed = parser.parse(knowledgeBaseId, entity.getId(), validated);
            List<Document> vectorDocuments = parsed.stream().map(ParsedKnowledgeChunk::document).toList();
            vectorStore.add(vectorDocuments);

            List<ParsedKnowledgeChunk> completedChunks = parsed;
            transaction.executeWithoutResult(status -> completeDocument(entity, completedChunks));
            return toView(entity);
        } catch (BusinessException exception) {
            cleanupPartialVectors(parsed);
            markFailed(entity.getId(), exception.getMessage());
            throw exception;
        } catch (RuntimeException exception) {
            cleanupPartialVectors(parsed);
            markFailed(entity.getId(), "文档解析或向量化失败，请检查文件与 Embedding 配置");
            log.warn("Knowledge document processing failed: documentId={}, exceptionType={}",
                    entity.getId(), exception.getClass().getSimpleName());
            throw new BusinessException(ErrorCode.AI_SERVICE_ERROR, "文档处理失败，请确认 Embedding 服务配置后重试");
        }
    }

    @Override
    public List<KnowledgeDocument> documents(Long knowledgeBaseId) {
        requireKnowledgeBase(knowledgeBaseId);
        return documents.selectList(Wrappers.<KnowledgeDocumentEntity>lambdaQuery()
                        .eq(KnowledgeDocumentEntity::getKnowledgeBaseId, knowledgeBaseId)
                        .orderByDesc(KnowledgeDocumentEntity::getUpdatedAt)
                        .orderByDesc(KnowledgeDocumentEntity::getId))
                .stream().map(KnowledgeServiceImpl::toView).toList();
    }

    @Override
    public void deleteDocument(Long knowledgeBaseId, Long documentId) {
        requireKnowledgeBase(knowledgeBaseId);
        KnowledgeDocumentEntity entity = requireDocument(knowledgeBaseId, documentId);
        vectorStore.delete(new FilterExpressionBuilder()
                .eq("document_id", documentId.toString()).build());
        storage.delete(entity.getStoragePath());
        transaction.executeWithoutResult(status -> {
            chunks.delete(Wrappers.<DocumentChunkEntity>lambdaQuery()
                    .eq(DocumentChunkEntity::getDocumentId, documentId));
            documents.deleteById(documentId);
        });
    }

    @Override
    public KnowledgeSearchResult search(Long knowledgeBaseId, KnowledgeSearchRequest request) {
        return new KnowledgeSearchResult(retrieve(
                knowledgeBaseId, request.query(), request.topK(), request.similarityThreshold()).citations());
    }

    @Override
    public KnowledgeRetrieval retrieve(Long knowledgeBaseId, String query) {
        return retrieve(knowledgeBaseId, query, null, null);
    }

    private KnowledgeRetrieval retrieve(
            Long knowledgeBaseId, String query, Integer topK, Double similarityThreshold) {
        requireKnowledgeBase(knowledgeBaseId);
        if (!StringUtils.hasText(query)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "请输入检索问题");
        }
        int selectedTopK = topK == null ? properties.defaultTopK() : topK;
        double selectedThreshold = similarityThreshold == null
                ? properties.similarityThreshold() : similarityThreshold;
        if (selectedTopK < 1 || selectedTopK > 20) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "topK 必须在 1 到 20 之间");
        }
        if (selectedThreshold < 0.0 || selectedThreshold > 1.0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "相似度阈值必须在 0 到 1 之间");
        }
        List<Document> results = vectorStore.similaritySearch(SearchRequest.builder()
                .query(query.trim())
                .topK(selectedTopK)
                .similarityThreshold(selectedThreshold)
                .filterExpression(new FilterExpressionBuilder()
                        .eq("knowledge_base_id", knowledgeBaseId.toString()).build())
                .build());
        if (results.isEmpty()) {
            return KnowledgeRetrieval.empty();
        }

        List<KnowledgeCitation> citations = results.stream().map(this::citation).toList();
        StringBuilder context = new StringBuilder();
        for (int index = 0; index < results.size(); index++) {
            Document result = results.get(index);
            KnowledgeCitation citation = citations.get(index);
            context.append("[资料").append(index + 1).append("]\n")
                    .append("标题：").append(citation.title()).append('\n')
                    .append("来源：").append(citation.sourceName()).append('\n');
            if (citation.pageNumber() != null) {
                context.append("页码：").append(citation.pageNumber()).append('\n');
            }
            context.append("切片 ID：").append(citation.chunkId()).append('\n')
                    .append("内容：\n").append(result.getText()).append("\n\n");
        }
        return new KnowledgeRetrieval(List.copyOf(citations), context.toString().trim());
    }

    private void completeDocument(KnowledgeDocumentEntity entity, List<ParsedKnowledgeChunk> parsed) {
        OffsetDateTime completedAt = now();
        for (ParsedKnowledgeChunk chunk : parsed) {
            DocumentChunkEntity chunkEntity = new DocumentChunkEntity();
            chunkEntity.setId(chunk.id());
            chunkEntity.setKnowledgeBaseId(entity.getKnowledgeBaseId());
            chunkEntity.setDocumentId(entity.getId());
            chunkEntity.setChunkIndex(chunk.chunkIndex());
            chunkEntity.setPageNumber(chunk.pageNumber());
            chunkEntity.setSectionTitle(chunk.sectionTitle());
            chunkEntity.setContent(chunk.content());
            chunkEntity.setCreatedAt(completedAt);
            chunks.insert(chunkEntity);
        }
        entity.setStatus(KnowledgeDocumentStatus.COMPLETED);
        entity.setFailureReason(null);
        entity.setChunkCount(parsed.size());
        entity.setCompletedAt(completedAt);
        entity.setUpdatedAt(completedAt);
        documents.updateById(entity);
    }

    private void markFailed(Long documentId, String failureReason) {
        String safeReason = failureReason == null || failureReason.isBlank()
                ? "文档处理失败"
                : failureReason.substring(0, Math.min(failureReason.length(), 2000));
        transaction.executeWithoutResult(status -> {
            KnowledgeDocumentEntity failed = documents.selectById(documentId);
            if (failed == null) {
                return;
            }
            failed.setStatus(KnowledgeDocumentStatus.FAILED);
            failed.setFailureReason(safeReason);
            failed.setChunkCount(0);
            failed.setCompletedAt(null);
            failed.setUpdatedAt(now());
            documents.updateById(failed);
        });
    }

    private void cleanupPartialVectors(List<ParsedKnowledgeChunk> parsed) {
        if (parsed.isEmpty()) {
            return;
        }
        try {
            vectorStore.delete(parsed.stream()
                    .map(chunk -> chunk.document().getId())
                    .toList());
        } catch (RuntimeException cleanupFailure) {
            log.error("Failed to clean partial knowledge vectors: chunkCount={}, exceptionType={}",
                    parsed.size(), cleanupFailure.getClass().getSimpleName());
        }
    }

    private KnowledgeCitation citation(Document document) {
        Map<String, Object> metadata = document.getMetadata();
        String chunkId = stringMetadata(metadata, "chunk_id", document.getId());
        String documentId = requiredMetadata(metadata, "document_id");
        String sourceName = requiredMetadata(metadata, "source_name");
        String title = stringMetadata(metadata, "title", sourceName);
        return new KnowledgeCitation(
                documentId,
                chunkId,
                title,
                sourceName,
                optionalInteger(metadata, "page_number"),
                stringMetadata(metadata, "section_title", title),
                integerMetadata(metadata, "chunk_index"),
                Objects.requireNonNullElse(document.getScore(), 0.0d),
                shorten(document.getText(), 240));
    }

    private KnowledgeBaseEntity requireKnowledgeBase(Long knowledgeBaseId) {
        KnowledgeBaseEntity entity = knowledgeBases.selectById(knowledgeBaseId);
        if (entity == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR, "知识库不存在");
        }
        return entity;
    }

    private KnowledgeDocumentEntity requireDocument(Long knowledgeBaseId, Long documentId) {
        KnowledgeDocumentEntity entity = documents.selectOne(Wrappers.<KnowledgeDocumentEntity>lambdaQuery()
                .eq(KnowledgeDocumentEntity::getKnowledgeBaseId, knowledgeBaseId)
                .eq(KnowledgeDocumentEntity::getId, documentId));
        if (entity == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR, "文档不存在或不属于该知识库");
        }
        return entity;
    }

    private static KnowledgeBase toView(KnowledgeBaseEntity entity) {
        return new KnowledgeBase(entity.getId().toString(), entity.getName(), entity.getDescription(),
                entity.getCreatedAt(), entity.getUpdatedAt());
    }

    private static KnowledgeDocument toView(KnowledgeDocumentEntity entity) {
        return new KnowledgeDocument(
                entity.getId().toString(),
                entity.getKnowledgeBaseId().toString(),
                entity.getTitle(),
                entity.getSourceName(),
                entity.getContentType(),
                entity.getFileSize(),
                entity.getStatus(),
                entity.getFailureReason(),
                entity.getChunkCount(),
                entity.getCreatedAt(),
                entity.getUpdatedAt(),
                entity.getCompletedAt());
    }

    private static String requiredMetadata(Map<String, Object> metadata, String key) {
        String value = stringMetadata(metadata, key, null);
        if (!StringUtils.hasText(value)) {
            throw new IllegalStateException("Vector document is missing required metadata: " + key);
        }
        return value;
    }

    private static String stringMetadata(Map<String, Object> metadata, String key, String fallback) {
        Object value = metadata.get(key);
        return value == null ? fallback : value.toString();
    }

    private static Integer optionalInteger(Map<String, Object> metadata, String key) {
        Object value = metadata.get(key);
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (value instanceof String text && StringUtils.hasText(text)) {
            try {
                return Integer.valueOf(text);
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    private static int integerMetadata(Map<String, Object> metadata, String key) {
        Integer value = optionalInteger(metadata, key);
        if (value == null) {
            throw new IllegalStateException("Vector document is missing numeric metadata: " + key);
        }
        return value;
    }

    private static String shorten(String text, int maximumCodePoints) {
        if (!StringUtils.hasText(text)) {
            return "";
        }
        String normalized = text.replaceAll("\\s+", " ").trim();
        int[] codePoints = normalized.codePoints().toArray();
        if (codePoints.length <= maximumCodePoints) {
            return normalized;
        }
        return new String(codePoints, 0, maximumCodePoints - 1) + "…";
    }

    private static OffsetDateTime now() {
        return OffsetDateTime.now(ZoneOffset.UTC);
    }
}
