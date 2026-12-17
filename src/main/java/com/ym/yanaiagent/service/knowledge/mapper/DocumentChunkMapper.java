package com.ym.yanaiagent.service.knowledge.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ym.yanaiagent.service.knowledge.model.entity.DocumentChunkEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 可追溯文档切片 Mapper。
 */
@Mapper
public interface DocumentChunkMapper extends BaseMapper<DocumentChunkEntity> {
}
