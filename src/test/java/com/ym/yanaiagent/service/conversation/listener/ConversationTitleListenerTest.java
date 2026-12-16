package com.ym.yanaiagent.service.conversation.listener;

import com.ym.yanaiagent.service.conversation.event.FirstQuestionEvent;

import com.ym.yanaiagent.service.conversation.mapper.ConversationMapper;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;

import java.util.List;

import static org.mockito.Mockito.*;

class ConversationTitleListenerTest {
    @Test
    void savesSummaryOrFallbackWithoutCallingAnExternalModel() {
        ChatModel model = mock(ChatModel.class);
        when(model.getOptions()).thenCallRealMethod();
        ConversationMapper mapper = mock(ConversationMapper.class);
        when(model.call(any(Prompt.class)))
                .thenReturn(new ChatResponse(List.of(new Generation(new AssistantMessage("  索引设计  ")))))
                .thenThrow(new IllegalStateException());
        var titles = new ConversationTitleListener(ChatClient.builder(model), mapper);
        titles.generate(new FirstQuestionEvent(1L, "怎么建索引？", "怎么建索引？"));
        verify(mapper, timeout(3000)).completeTitle(1L, "索引设计");
        titles.generate(new FirstQuestionEvent(2L, "第二个问题", "备用标题"));
        verify(mapper, timeout(3000)).completeTitle(2L, "备用标题");
    }
}
