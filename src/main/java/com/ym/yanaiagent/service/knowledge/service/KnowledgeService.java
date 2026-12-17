package com.ym.yanaiagent.service.knowledge.service;

import com.ym.yanaiagent.service.knowledge.model.dto.CreateKnowledgeBaseRequest;
import com.ym.yanaiagent.service.knowledge.model.dto.KnowledgeSearchRequest;
import com.ym.yanaiagent.service.knowledge.model.vo.KnowledgeBase;
import com.ym.yanaiagent.service.knowledge.model.vo.KnowledgeDocument;
import com.ym.yanaiagent.service.knowledge.model.vo.KnowledgeRetrieval;
import com.ym.yanaiagent.service.knowledge.model.vo.KnowledgeSearchResult;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 个人知识库元数据、文档入库和语义检索服务。
 */
public interface KnowledgeService {

    /**
     * 创建知识库。
     *
     * @param request 名称和说明
     * @return 已创建的知识库
     */
    KnowledgeBase create(CreateKnowledgeBaseRequest request);

    /**
     * 按最近更新时间读取知识库。
     *
     * @return 当前知识库列表
     */
    List<KnowledgeBase> list();

    /**
     * 上传并同步完成文档解析、切片和向量化。
     *
     * @param knowledgeBaseId 所属知识库
     * @param file 上传文件
     * @return completed 状态的文档
     */
    KnowledgeDocument upload(Long knowledgeBaseId, MultipartFile file);

    /**
     * 查询知识库中的文档状态。
     *
     * @param knowledgeBaseId 知识库 ID
     * @return 按更新时间倒序的文档
     */
    List<KnowledgeDocument> documents(Long knowledgeBaseId);

    /**
     * 删除文档的业务记录、文件和所有向量。
     *
     * @param knowledgeBaseId 知识库 ID
     * @param documentId 文档 ID
     */
    void deleteDocument(Long knowledgeBaseId, Long documentId);

    /**
     * 在指定知识库内执行服务端过滤的语义检索。
     *
     * @param knowledgeBaseId 知识库 ID
     * @param request 检索参数
     * @return 真实检索引用
     */
    KnowledgeSearchResult search(Long knowledgeBaseId, KnowledgeSearchRequest request);

    /**
     * 为聊天生成可注入 Prompt 的资料上下文。
     *
     * @param knowledgeBaseId 知识库 ID
     * @param query 本轮用户问题
     * @return 引用和 Prompt 上下文
     */
    KnowledgeRetrieval retrieve(Long knowledgeBaseId, String query);
}
