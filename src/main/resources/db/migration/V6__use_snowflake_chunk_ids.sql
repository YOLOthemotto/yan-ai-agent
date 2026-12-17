DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM document_chunks) THEN
        RAISE EXCEPTION
            'V6 cannot convert existing UUID chunk rows automatically; migrate their metadata before retrying';
    END IF;
END
$$;

ALTER TABLE document_chunks DROP CONSTRAINT document_chunks_pkey;
ALTER TABLE document_chunks DROP COLUMN id;
ALTER TABLE document_chunks ADD COLUMN id BIGINT PRIMARY KEY;

COMMENT ON COLUMN document_chunks.id IS 'MyBatis-Plus 雪花算法生成的业务切片 ID';
