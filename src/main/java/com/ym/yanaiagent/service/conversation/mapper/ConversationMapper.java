package com.ym.yanaiagent.service.conversation.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ym.yanaiagent.service.conversation.model.entity.ConversationEntity;
import org.apache.ibatis.annotations.Mapper;
import com.ym.yanaiagent.model.enums.CoachMode;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface ConversationMapper extends BaseMapper<ConversationEntity> {
    List<ConversationEntity> selectActivePage(@Param("offset") int offset, @Param("limit") int limit);

    ConversationEntity selectActiveForUpdate(@Param("id") Long id);

    Long selectLatestSequence(@Param("conversationId") Long conversationId);
    int setMode(@Param("id") Long id, @Param("mode") CoachMode mode);

    int completeTitle(@Param("id") Long id, @Param("title") String title);
}
