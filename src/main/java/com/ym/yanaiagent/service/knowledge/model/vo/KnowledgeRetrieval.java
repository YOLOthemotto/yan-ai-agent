package com.ym.yanaiagent.service.knowledge.model.vo;

import java.util.List;

/**
 * 检索出的真实引用和仅供模型消费的资料上下文。
 *
 * @param citations 可返回给客户端的引用
 * @param promptContext 写入模型 Prompt 的检索内容
 */
public record KnowledgeRetrieval(List<KnowledgeCitation> citations, String promptContext) {

    /**
     * 创建没有检索结果的安全上下文。
     *
     * @return 引用列表为空、明确告知模型无资料的上下文
     */
    public static KnowledgeRetrieval empty() {
        return new KnowledgeRetrieval(List.of(), "当前选择的知识库没有检索到可用资料。");
    }
}
