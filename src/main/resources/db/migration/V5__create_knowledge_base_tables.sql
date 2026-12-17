CREATE TABLE knowledge_bases (
    id BIGINT PRIMARY KEY,
    name VARCHAR(120) NOT NULL,
    description VARCHAR(500),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE knowledge_documents (
    id BIGINT PRIMARY KEY,
    knowledge_base_id BIGINT NOT NULL REFERENCES knowledge_bases (id) ON DELETE CASCADE,
    title VARCHAR(200) NOT NULL,
    source_name VARCHAR(255) NOT NULL,
    content_type VARCHAR(100) NOT NULL,
    file_extension VARCHAR(16) NOT NULL,
    file_size BIGINT NOT NULL,
    storage_path VARCHAR(500),
    status VARCHAR(24) NOT NULL,
    failure_reason VARCHAR(2000),
    chunk_count INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMPTZ,
    CONSTRAINT knowledge_documents_status_check CHECK (status IN ('processing', 'completed', 'failed'))
);

CREATE TABLE document_chunks (
    id UUID PRIMARY KEY,
    knowledge_base_id BIGINT NOT NULL REFERENCES knowledge_bases (id) ON DELETE CASCADE,
    document_id BIGINT NOT NULL REFERENCES knowledge_documents (id) ON DELETE CASCADE,
    chunk_index INTEGER NOT NULL,
    page_number INTEGER,
    section_title VARCHAR(300) NOT NULL,
    content TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT document_chunks_document_index_unique UNIQUE (document_id, chunk_index)
);

CREATE INDEX knowledge_documents_base_updated_idx
    ON knowledge_documents (knowledge_base_id, updated_at DESC, id);
CREATE INDEX document_chunks_knowledge_base_document_idx
    ON document_chunks (knowledge_base_id, document_id, chunk_index);

COMMENT ON TABLE knowledge_bases IS '个人知识库元数据';
COMMENT ON TABLE knowledge_documents IS '上传文档及解析、向量化处理状态';
COMMENT ON TABLE document_chunks IS '可追溯的文档切片；Embedding 向量由 pgvector vector_store 管理';
COMMENT ON COLUMN knowledge_documents.status IS '处理状态：processing、completed 或 failed';
COMMENT ON COLUMN knowledge_documents.failure_reason IS '不包含敏感实现细节的处理失败原因';
COMMENT ON COLUMN document_chunks.id IS '与 pgvector Document ID 对应的 Chunk UUID';
