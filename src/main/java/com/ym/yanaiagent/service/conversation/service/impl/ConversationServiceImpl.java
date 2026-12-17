package com.ym.yanaiagent.service.conversation.service.impl;

import com.ym.yanaiagent.service.conversation.event.FirstQuestionEvent;
import com.ym.yanaiagent.service.conversation.support.ConversationTitles;
import com.ym.yanaiagent.service.conversation.model.vo.StartedTurn;
import com.ym.yanaiagent.service.conversation.model.enums.TitleState;
import com.ym.yanaiagent.service.knowledge.model.vo.KnowledgeCitation;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.ym.yanaiagent.service.conversation.model.dto.CreateConversationRequest;
import com.ym.yanaiagent.model.enums.MessageRole;
import com.ym.yanaiagent.service.conversation.model.enums.ConversationStatus;
import com.ym.yanaiagent.service.conversation.model.enums.MessageStatus;
import com.ym.yanaiagent.service.conversation.mapper.ConversationMapper;
import com.ym.yanaiagent.service.conversation.mapper.MessageMapper;
import com.ym.yanaiagent.service.conversation.model.vo.Conversation;
import com.ym.yanaiagent.service.conversation.model.entity.ConversationEntity;
import com.ym.yanaiagent.service.conversation.model.vo.ConversationMessage;
import com.ym.yanaiagent.service.conversation.model.entity.MessageEntity;
import com.ym.yanaiagent.service.conversation.service.ConversationService;
import org.springframework.ai.session.SessionService;
import com.ym.yanaiagent.exception.BusinessException;
import com.ym.yanaiagent.exception.ErrorCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import com.ym.yanaiagent.model.enums.CoachMode;
import org.springframework.context.ApplicationEventPublisher;
import java.util.UUID;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class ConversationServiceImpl implements ConversationService {

    private static final String DEFAULT_TITLE = "新对话";

    private final ConversationMapper conversations;
    private final MessageMapper messages;
    private final SessionService sessionService;
    private final ApplicationEventPublisher events;

    public ConversationServiceImpl(ConversationMapper conversations, MessageMapper messages,
                                   SessionService sessionService, ApplicationEventPublisher events) {
        this.events = events;
        this.conversations = conversations;
        this.messages = messages;
        this.sessionService = sessionService;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Conversation> list(int offset, int limit) {
        return conversations.selectActivePage(offset, limit + 1).stream().map(this::toConversation).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Conversation get(Long id) {
        return toConversation(requireConversation(id));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ConversationMessage> messages(Long id) {
        requireConversation(id);
        return messages.selectList(Wrappers.<MessageEntity>lambdaQuery()
                        .eq(MessageEntity::getConversationId, id)
                        .orderByAsc(MessageEntity::getSequence))
                .stream().map(this::toMessage).toList();
    }

    @Override
    @Transactional
    public Conversation create(CreateConversationRequest request) {
        ConversationEntity entity = new ConversationEntity();
        entity.setSessionId(UUID.randomUUID().toString());
        entity.setTitle(StringUtils.hasText(request.title()) ? request.title().trim() : DEFAULT_TITLE);
        entity.setTitleState(StringUtils.hasText(request.title()) ? TitleState.MANUAL : TitleState.NEW);
        entity.setStatus(ConversationStatus.ACTIVE);
        entity.setCreatedAt(now());
        entity.setUpdatedAt(now());
        conversations.insert(entity);
        return toConversation(entity);
    }

    @Override
    @Transactional
    public Conversation rename(Long id, String title) {
        ConversationEntity entity = requireConversationForUpdate(id);
        entity.setTitleState(TitleState.MANUAL);
        entity.setTitle(title.trim());
        entity.setUpdatedAt(now());
        conversations.updateById(entity);
        return toConversation(entity);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        ConversationEntity entity = requireConversationForUpdate(id);
        sessionService.delete(entity.getSessionId());
        conversations.deleteById(id);
    }

    @Override
    @Transactional
    public Conversation changeMode(Long id, CoachMode mode) {
        ConversationEntity entity = requireConversationForUpdate(id);
        conversations.setMode(id, mode);
        entity.setMode(mode);
        return toConversation(entity);
    }

    @Override
    @Transactional
    public StartedTurn startTurn(Long id, String prompt, CoachMode mode) {
        ConversationEntity conversation = requireConversationForUpdate(id);
        long sequence = conversations.selectLatestSequence(id);
        if (mode != null) conversation.setMode(mode);
        if (sequence == 0 && conversation.getTitleState() == TitleState.NEW) {
            String fallback = ConversationTitles.shorten(prompt);
            conversation.setTitle(fallback);
            conversation.setTitleState(TitleState.PENDING);
            events.publishEvent(new FirstQuestionEvent(id, prompt, fallback));
        }

        MessageEntity userMessage = new MessageEntity();
        userMessage.setConversationId(id);
        userMessage.setSequence(++sequence);
        userMessage.setRole(MessageRole.USER);
        userMessage.setContent(prompt);
        userMessage.setStatus(MessageStatus.COMPLETED);
        userMessage.setMetadata("{}");
        userMessage.setCreatedAt(now());
        messages.insert(userMessage);

        MessageEntity assistantMessage = new MessageEntity();
        assistantMessage.setConversationId(id);
        assistantMessage.setSequence(++sequence);
        assistantMessage.setRole(MessageRole.ASSISTANT);
        assistantMessage.setContent("");
        assistantMessage.setStatus(MessageStatus.STREAMING);
        assistantMessage.setMetadata("{}");
        assistantMessage.setCreatedAt(now());
        messages.insert(assistantMessage);

        conversation.setUpdatedAt(now());
        conversations.updateById(conversation);
        return new StartedTurn(conversation.getSessionId(), assistantMessage.getId(), conversation.getMode());
    }

    @Override
    @Transactional
    public void finishAssistantMessage(Long messageId, String content, MessageStatus status,
                                       List<KnowledgeCitation> sources) {
        MessageEntity message = messages.selectById(messageId);
        if (message == null) {
            return;
        }
        message.setContent(content);
        message.setStatus(status);
        message.setMetadata(metadata(sources));
        messages.updateById(message);
    }

    private ConversationEntity requireConversation(Long id) {
        ConversationEntity entity = conversations.selectById(id);
        if (entity == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR, "会话不存在或已删除");
        }
        return entity;
    }

    private ConversationEntity requireConversationForUpdate(Long id) {
        ConversationEntity entity = conversations.selectActiveForUpdate(id);
        if (entity == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR, "会话不存在或已删除");
        }
        return entity;
    }

    private Conversation toConversation(ConversationEntity entity) {
        return new Conversation(entity.getId(), entity.getSessionId(), entity.getTitle(), entity.getStatus(),
                entity.getMode(), entity.getTitleState() == TitleState.PENDING, entity.getCreatedAt(), entity.getUpdatedAt());
    }

    private ConversationMessage toMessage(MessageEntity entity) {
        return new ConversationMessage(entity.getId().toString(), entity.getConversationId().toString(),
                entity.getSequence(), entity.getRole(), entity.getContent(),
                entity.getStatus(), entity.getCreatedAt(), sources(entity.getMetadata()));
    }

    private String metadata(List<KnowledgeCitation> sources) {
        if (sources == null || sources.isEmpty()) {
            return "{}";
        }
        try {
            return JsonMapper.shared().writeValueAsString(new ConversationMessageMetadata(List.copyOf(sources)));
        } catch (JacksonException exception) {
            throw new IllegalStateException("Cannot serialize conversation message citations", exception);
        }
    }

    private List<KnowledgeCitation> sources(String metadata) {
        if (metadata == null || "{}".equals(metadata)) {
            return List.of();
        }
        try {
            ConversationMessageMetadata value = JsonMapper.shared()
                    .readValue(metadata, ConversationMessageMetadata.class);
            return value == null || value.sources() == null ? List.of() : List.copyOf(value.sources());
        } catch (JacksonException exception) {
            log.warn("Invalid conversation message metadata: message metadata will omit citations");
            return List.of();
        }
    }

    private static OffsetDateTime now() {
        return OffsetDateTime.now(ZoneOffset.UTC);
    }

    private record ConversationMessageMetadata(List<KnowledgeCitation> sources) {
    }
}
