CREATE TABLE conversations (
    id UUID PRIMARY KEY,
    session_id VARCHAR(128) NOT NULL UNIQUE,
    title VARCHAR(160) NOT NULL,
    status VARCHAR(24) NOT NULL DEFAULT 'active',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted_at TIMESTAMPTZ,
    CONSTRAINT conversations_status_check CHECK (status IN ('active', 'archived'))
);

CREATE INDEX conversations_active_updated_idx
    ON conversations (deleted_at, updated_at DESC, id);

CREATE TABLE messages (
    id UUID PRIMARY KEY,
    conversation_id UUID NOT NULL REFERENCES conversations (id),
    sequence BIGINT NOT NULL,
    role VARCHAR(16) NOT NULL,
    content TEXT NOT NULL DEFAULT '',
    status VARCHAR(24) NOT NULL,
    metadata TEXT NOT NULL DEFAULT '{}',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT messages_role_check CHECK (role IN ('user', 'assistant')),
    CONSTRAINT messages_status_check CHECK (status IN ('streaming', 'completed', 'failed', 'stopped')),
    CONSTRAINT messages_sequence_unique UNIQUE (conversation_id, sequence)
);

CREATE INDEX messages_conversation_sequence_idx ON messages (conversation_id, sequence);

COMMENT ON TABLE conversations IS '业务会话元数据；Spring AI 对话上下文由 Session API 独立管理';
COMMENT ON COLUMN conversations.id IS '业务会话 UUID，也是前端使用的会话标识';
COMMENT ON COLUMN conversations.session_id IS '映射到 Spring AI Session 的标识，不暴露给前端';
COMMENT ON COLUMN conversations.title IS '会话标题';
COMMENT ON COLUMN conversations.status IS '业务状态：active（正常）或 archived（归档）';
COMMENT ON COLUMN conversations.created_at IS '会话创建时间';
COMMENT ON COLUMN conversations.updated_at IS '最后一次会话活动时间';
COMMENT ON COLUMN conversations.deleted_at IS '软删除时间；为空表示未删除';

COMMENT ON TABLE messages IS '业务消息记录，用于会话列表展示和历史恢复';
COMMENT ON COLUMN messages.id IS '消息 UUID';
COMMENT ON COLUMN messages.conversation_id IS '所属业务会话 UUID';
COMMENT ON COLUMN messages.sequence IS '会话内单调递增的消息顺序号';
COMMENT ON COLUMN messages.role IS '消息角色：user 或 assistant';
COMMENT ON COLUMN messages.content IS '消息文本内容';
COMMENT ON COLUMN messages.status IS '消息状态：streaming、completed、failed 或 stopped';
COMMENT ON COLUMN messages.metadata IS '扩展元数据 JSON 文本';
COMMENT ON COLUMN messages.created_at IS '消息创建时间';
