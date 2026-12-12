package com.ym.yanaiagent.service.chat.impl;

import com.ym.yanaiagent.exception.ChatModelUnavailableException;
import com.ym.yanaiagent.service.chat.LearningCoachChatService;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class LearningCoachChatServiceImplTest {

    // 只替换模型，保留真实 ChatClient 的流式文本提取逻辑。
    private final ChatModel model = mock(ChatModel.class);
    private final LearningCoachChatService service;

    LearningCoachChatServiceImplTest() {
        when(model.getOptions()).thenCallRealMethod();
        service = new LearningCoachChatServiceImpl(ChatClient.builder(model), Duration.ofSeconds(5));
    }

    @Test
    void isolatesOverlappingAnswersAndPreservesMarkdownWhitespace() throws Exception {
        var first = Sinks.many().unicast().<ChatResponse>onBackpressureBuffer();
        var second = Sinks.many().unicast().<ChatResponse>onBackpressureBuffer();
        when(model.stream(any(Prompt.class))).thenAnswer(call -> {
            Prompt prompt = call.getArgument(0);
            return prompt.getUserMessage().getText().equals("A") ? first.asFlux() : second.asFlux();
        });
        var answerA = service.streamReply("A", "req-a").collectList().toFuture();
        var answerB = service.streamReply("B", "req-b").collectList().toFuture();
        first.tryEmitNext(chunk("```java"));
        second.tryEmitNext(chunk("另一个回答"));
        first.tryEmitNext(chunk("\n  "));
        second.tryEmitComplete();
        first.tryEmitNext(chunk("return;\n```"));
        first.tryEmitComplete();

        assertThat(answerA.get()).containsExactly("```java", "\n  ", "return;\n```");
        assertThat(answerB.get()).containsExactly("另一个回答");
    }

    @Test
    void rejectsEmptyAndWhitespaceOnlyAnswers() {
        for (Flux<ChatResponse> response : List.of(Flux.<ChatResponse>empty(), Flux.just(chunk(" \n")))) {
            when(model.stream(any(Prompt.class))).thenReturn(response);
            assertThatThrownBy(() -> service.streamReply("问题", "req-empty").blockLast(Duration.ofSeconds(2)))
                    .isInstanceOfSatisfying(ChatModelUnavailableException.class,
                            error -> assertThat(error.getRequestId()).isEqualTo("req-empty"));
        }
    }

    @Test
    void wrapsModelFailureAfterPartialOutputWithoutLeakingDetails() {
        when(model.stream(any(Prompt.class))).thenReturn(Flux.just(chunk("开头"))
                .concatWith(Flux.error(new IllegalStateException("provider details"))));

        var signals = service.streamReply("问题", "req-failed").materialize().collectList()
                .block(Duration.ofSeconds(2));
        assertThat(signals).hasSize(2);
        assertThat(signals.getFirst().get()).isEqualTo("开头");
        assertThat(signals.getLast().getThrowable()).isInstanceOfSatisfying(ChatModelUnavailableException.class, error -> {
            assertThat(error.getRequestId()).isEqualTo("req-failed");
            assertThat(error.getMessage()).doesNotContain("provider details");
        });
    }

    @Test
    void idleTimeoutCancelsModelAndReportsSafeError() {
        AtomicBoolean cancelled = new AtomicBoolean();
        when(model.stream(any(Prompt.class))).thenReturn(Flux.<ChatResponse>never()
                .doOnCancel(() -> cancelled.set(true)));
        var impatient = new LearningCoachChatServiceImpl(ChatClient.builder(model), Duration.ofMillis(100));
        assertThatThrownBy(() -> impatient.streamReply("问题", "req-idle").blockLast(Duration.ofSeconds(2)))
                .isInstanceOf(ChatModelUnavailableException.class);
        assertThat(cancelled).isTrue();
    }

    @Test
    void cancellingAfterFirstChunkStopsTheModel() {
        AtomicBoolean cancelled = new AtomicBoolean();
        when(model.stream(any(Prompt.class))).thenReturn(Flux.just(chunk("第一段"))
                .concatWith(Flux.never()).doOnCancel(() -> cancelled.set(true)));

        assertThat(service.streamReply("问题", "req-stop").take(1).blockLast(Duration.ofSeconds(2)))
                .isEqualTo("第一段");
        assertThat(cancelled).isTrue();
    }

    private static ChatResponse chunk(String text) {
        return new ChatResponse(List.of(new Generation(new AssistantMessage(text))));
    }
}
