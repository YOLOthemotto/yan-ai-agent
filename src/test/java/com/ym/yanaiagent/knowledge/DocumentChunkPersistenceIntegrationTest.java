package com.ym.yanaiagent.knowledge;

import com.ym.yanaiagent.service.knowledge.mapper.DocumentChunkMapper;
import com.ym.yanaiagent.service.knowledge.mapper.KnowledgeBaseMapper;
import com.ym.yanaiagent.service.knowledge.mapper.KnowledgeDocumentMapper;
import com.ym.yanaiagent.service.knowledge.model.entity.DocumentChunkEntity;
import com.ym.yanaiagent.service.knowledge.model.entity.KnowledgeBaseEntity;
import com.ym.yanaiagent.service.knowledge.model.entity.KnowledgeDocumentEntity;
import com.ym.yanaiagent.service.knowledge.model.enums.KnowledgeDocumentStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 使用真实 PostgreSQL 验证业务切片雪花 ID 能通过 MyBatis-Plus 持久化。
 */
@SpringBootTest
@ActiveProfiles({"local", "session-postgres"})
@Transactional
class DocumentChunkPersistenceIntegrationTest {

    @Autowired
    private KnowledgeBaseMapper knowledgeBases;

    @Autowired
    private KnowledgeDocumentMapper documents;

    @Autowired
    private DocumentChunkMapper chunks;

    @Test
    void assignsSnowflakeChunkIdAndReadsItBack() {
        OffsetDateTime now = OffsetDateTime.now();
        var knowledgeBase = new KnowledgeBaseEntity();
        knowledgeBase.setName("UUID persistence test");
        knowledgeBase.setCreatedAt(now);
        knowledgeBase.setUpdatedAt(now);
        knowledgeBases.insert(knowledgeBase);

        var document = new KnowledgeDocumentEntity();
        document.setKnowledgeBaseId(knowledgeBase.getId());
        document.setTitle("snowflake-test");
        document.setSourceName("snowflake-test.md");
        document.setContentType("text/markdown");
        document.setFileExtension("md");
        document.setFileSize(12L);
        document.setStatus(KnowledgeDocumentStatus.PROCESSING);
        document.setChunkCount(0);
        document.setCreatedAt(now);
        document.setUpdatedAt(now);
        documents.insert(document);

        var chunk = new DocumentChunkEntity();
        chunk.setKnowledgeBaseId(knowledgeBase.getId());
        chunk.setDocumentId(document.getId());
        chunk.setChunkIndex(0);
        chunk.setSectionTitle("Snowflake");
        chunk.setContent("PostgreSQL BIGINT mapping");
        chunk.setCreatedAt(now);

        assertThat(chunks.insert(chunk)).isOne();
        assertThat(chunk.getId()).isGreaterThan(9_007_199_254_740_991L);
        assertThat(chunks.selectById(chunk.getId()).getId()).isEqualTo(chunk.getId());
    }
}
