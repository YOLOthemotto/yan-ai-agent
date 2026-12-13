CREATE TABLE conversation_id_migration (
    old_id UUID PRIMARY KEY,
    new_id BIGINT NOT NULL UNIQUE
);

INSERT INTO conversation_id_migration (old_id, new_id)
SELECT id, ROW_NUMBER() OVER (ORDER BY created_at, id)
FROM conversations;

ALTER TABLE conversations ADD COLUMN id_snowflake BIGINT;
UPDATE conversations SET id_snowflake = (
    SELECT new_id FROM conversation_id_migration WHERE old_id = conversations.id
);

CREATE TABLE message_id_migration (
    old_id UUID PRIMARY KEY,
    new_id BIGINT NOT NULL UNIQUE
);
INSERT INTO message_id_migration (old_id, new_id)
SELECT id, ROW_NUMBER() OVER (ORDER BY created_at, id) FROM messages;

ALTER TABLE messages ADD COLUMN id_snowflake BIGINT;
ALTER TABLE messages ADD COLUMN conversation_id_snowflake BIGINT;
UPDATE messages SET id_snowflake = (
    SELECT new_id FROM message_id_migration WHERE old_id = messages.id
);
UPDATE messages SET conversation_id_snowflake = (
    SELECT new_id FROM conversation_id_migration WHERE old_id = messages.conversation_id
);

DROP INDEX messages_conversation_sequence_idx;
DROP INDEX conversations_active_updated_idx;
ALTER TABLE messages DROP CONSTRAINT messages_sequence_unique;
ALTER TABLE messages DROP CONSTRAINT messages_conversation_id_fkey;
ALTER TABLE messages DROP CONSTRAINT messages_pkey;
ALTER TABLE conversations DROP CONSTRAINT conversations_pkey;

ALTER TABLE messages DROP COLUMN id;
ALTER TABLE messages RENAME COLUMN id_snowflake TO id;
ALTER TABLE messages DROP COLUMN conversation_id;
ALTER TABLE messages RENAME COLUMN conversation_id_snowflake TO conversation_id;
ALTER TABLE conversations DROP COLUMN id;
ALTER TABLE conversations RENAME COLUMN id_snowflake TO id;

ALTER TABLE conversations ADD CONSTRAINT conversations_pkey PRIMARY KEY (id);
ALTER TABLE messages ADD CONSTRAINT messages_pkey PRIMARY KEY (id);
ALTER TABLE messages ADD CONSTRAINT messages_conversation_id_fkey
    FOREIGN KEY (conversation_id) REFERENCES conversations (id);
ALTER TABLE messages ADD CONSTRAINT messages_sequence_unique UNIQUE (conversation_id, sequence);
CREATE INDEX conversations_active_updated_idx ON conversations (deleted_at, updated_at DESC, id);
CREATE INDEX messages_conversation_sequence_idx ON messages (conversation_id, sequence);
DROP TABLE message_id_migration;
DROP TABLE conversation_id_migration;

COMMENT ON COLUMN conversations.id IS '业务会话雪花算法 ID，也是前端会话标识';
COMMENT ON COLUMN messages.id IS '消息雪花算法 ID';
COMMENT ON COLUMN messages.conversation_id IS '所属业务会话雪花算法 ID';
