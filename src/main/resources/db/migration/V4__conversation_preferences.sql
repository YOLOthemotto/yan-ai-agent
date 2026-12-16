ALTER TABLE conversations ADD COLUMN mode VARCHAR(24);
ALTER TABLE conversations ADD COLUMN title_state VARCHAR(12) NOT NULL DEFAULT 'MANUAL';
COMMENT ON COLUMN conversations.mode IS '会话教练模式，NULL 表示跟随默认';
COMMENT ON COLUMN conversations.title_state IS '标题状态：NEW 未命名，PENDING 正在生成，DONE 自动完成，MANUAL 手动指定';
UPDATE conversations SET title_state = 'NEW'
WHERE title = '新对话' AND NOT EXISTS (SELECT 1 FROM messages WHERE conversation_id = conversations.id);
