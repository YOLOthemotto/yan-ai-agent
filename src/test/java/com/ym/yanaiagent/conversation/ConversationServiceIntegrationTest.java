package com.ym.yanaiagent.conversation;

import com.ym.yanaiagent.model.enums.MessageRole;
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

    @Test
    void persistsConversationAndMessagesWithStringSafeSnowflakeIds() {
        var created = conversations.create(new CreateConversationRequest("Spring AI 学习"));
        assertThat(created.id()).isGreaterThan(9_007_199_254_740_991L);
        assertThat(ConversationResponse.from(created).id()).isEqualTo(created.id().toString());

        var turn = conversations.startTurn(created.id(), "什么是 Session API？");
        conversations.finishAssistantMessage(turn.assistantMessageId(), "会话上下文管理 API", MessageStatus.COMPLETED);

        var messages = conversations.messages(created.id());
        assertThat(messages).hasSize(2);
        assertThat(messages.get(0).role()).isEqualTo(MessageRole.USER);
        assertThat(messages.get(1).content()).isEqualTo("会话上下文管理 API");
        assertThat(messages.get(1).id()).matches("\\d+");
        assertThat(messages.get(1).conversationId()).isEqualTo(created.id().toString());

        conversations.delete(created.id());
        assertThatThrownBy(() -> conversations.get(created.id()))
                .isInstanceOf(com.ym.yanaiagent.exception.BusinessException.class);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT is_deleted FROM conversations WHERE id = ?", Boolean.class, created.id())).isTrue();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM messages WHERE conversation_id = ?", Long.class, created.id())).isEqualTo(2L);
    }
}
