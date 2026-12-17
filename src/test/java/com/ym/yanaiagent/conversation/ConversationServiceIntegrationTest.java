package com.ym.yanaiagent.conversation;

import com.ym.yanaiagent.model.enums.MessageRole;
import com.ym.yanaiagent.model.enums.CoachMode;
import com.ym.yanaiagent.service.knowledge.model.vo.KnowledgeCitation;
import com.ym.yanaiagent.service.conversation.mapper.ConversationMapper;
import com.ym.yanaiagent.service.conversation.model.dto.CreateConversationRequest;
import com.ym.yanaiagent.service.conversation.model.enums.MessageStatus;
import com.ym.yanaiagent.service.conversation.model.vo.ConversationResponse;
import com.ym.yanaiagent.service.conversation.service.ConversationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles({"local", "session-postgres"})
@Transactional
class ConversationServiceIntegrationTest {

    @Autowired
    private ConversationService conversations;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ConversationMapper mapper;

    @Test
    void protectsManualTitleAndKeepsModesSeparate() {
        var id = conversations.create(new CreateConversationRequest(null)).id();
        var other = conversations.create(new CreateConversationRequest(null)).id();
        conversations.startTurn(id, "第一行\n第二行", CoachMode.TUTOR);
        assertThat(conversations.get(id).title()).isEqualTo("第一行 第二行");
        assertThat(conversations.get(id).titlePending()).isTrue();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT status || ':' || mode || ':' || title_state FROM conversations WHERE id = ?",
                String.class, id)).isEqualTo("active:TUTOR:PENDING");
        assertThat(jdbcTemplate.queryForList(
                "SELECT role || ':' || status FROM messages WHERE conversation_id = ? ORDER BY sequence",
                String.class, id)).containsExactly("user:completed", "assistant:streaming");
        conversations.changeMode(id, CoachMode.INTERVIEW);
        assertThat(conversations.startTurn(id, "追问", null).mode()).isEqualTo(CoachMode.INTERVIEW);
        assertThat(conversations.get(id).title()).isEqualTo("第一行 第二行");
        conversations.rename(id, "新对话");
        assertThat(mapper.completeTitle(id, "迟到的标题")).isZero();
        assertThat(conversations.get(other).mode()).isNull();
        conversations.changeMode(id, null);
        assertThat(conversations.get(id).mode()).isNull();
        conversations.startTurn(other, "首问", null);
        assertThat(mapper.completeTitle(other, "标题")).isOne();
        assertThat(conversations.get(other).title()).isEqualTo("标题");
        assertThat(mapper.completeTitle(other, "重复回写")).isZero();
        assertThat(conversations.get(other).titlePending()).isFalse();
    }

    @Test
    void persistsConversationAndMessagesWithStringSafeSnowflakeIds() {
        var created = conversations.create(new CreateConversationRequest("Spring AI 学习"));
        assertThat(created.id()).isGreaterThan(9_007_199_254_740_991L);
        assertThat(ConversationResponse.from(created).id()).isEqualTo(created.id().toString());

        var turn = conversations.startTurn(created.id(), "什么是 Session API？", null);
        var citation = new KnowledgeCitation(
                "77", "2133566171625025538", "Session 文档", "session.md",
                4, "Session", 2, 0.87, "Session API 管理上下文");
        conversations.finishAssistantMessage(
                turn.assistantMessageId(), "会话上下文管理 API", MessageStatus.COMPLETED, List.of(citation));

        var messages = conversations.messages(created.id());
        assertThat(messages).hasSize(2);
        assertThat(messages.get(0).role()).isEqualTo(MessageRole.USER);
        assertThat(messages.get(1).content()).isEqualTo("会话上下文管理 API");
        assertThat(messages.get(1).id()).matches("\\d+");
        assertThat(messages.get(1).conversationId()).isEqualTo(created.id().toString());
        assertThat(messages.get(1).sources()).containsExactly(citation);

        conversations.delete(created.id());
        assertThatThrownBy(() -> conversations.get(created.id()))
                .isInstanceOf(com.ym.yanaiagent.exception.BusinessException.class);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT is_deleted FROM conversations WHERE id = ?", Boolean.class, created.id())).isTrue();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM messages WHERE conversation_id = ?", Long.class, created.id())).isEqualTo(2L);
    }
}
