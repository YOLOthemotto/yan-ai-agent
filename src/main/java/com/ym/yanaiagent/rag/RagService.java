package com.ym.yanaiagent.rag;

import org.springframework.ai.document.Document;

import java.util.List;

/**
 * 文档入库与语义检索。
 */
public interface RagService {

    /**
     * @param documents 要写入向量库的文档
     */
    void addDocuments(List<Document> documents);

    /**
     * @param query 检索文本
     * @return 相似度最高的至多三条文档
     */
    List<Document> search(String query);
}
