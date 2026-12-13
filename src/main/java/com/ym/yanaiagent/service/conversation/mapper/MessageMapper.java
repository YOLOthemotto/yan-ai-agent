package com.ym.yanaiagent.service.conversation.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ym.yanaiagent.service.conversation.model.entity.MessageEntity;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface MessageMapper extends BaseMapper<MessageEntity> {
}
