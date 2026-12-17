package com.ym.yanaiagent.service.knowledge.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ym.yanaiagent.service.knowledge.model.entity.KnowledgeDocumentEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 文档处理状态 Mapper。
 */
@Mapper
public interface KnowledgeDocumentMapper extends BaseMapper<KnowledgeDocumentEntity> {
}
