ALTER TABLE conversations
    ADD COLUMN is_deleted BOOLEAN NOT NULL DEFAULT FALSE;

UPDATE conversations
SET is_deleted = deleted_at IS NOT NULL;

DROP INDEX conversations_active_updated_idx;

ALTER TABLE conversations
    DROP COLUMN deleted_at;

CREATE INDEX conversations_active_updated_idx
    ON conversations (is_deleted, updated_at DESC, id);

COMMENT ON COLUMN conversations.is_deleted IS '逻辑删除标记：false 表示未删除，true 表示已删除';
