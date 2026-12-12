package com.ym.yanaiagent.controller.chat;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import reactor.core.publisher.Sinks;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

class ChatSseWriterTest {

    @Test
    void disconnectBeforeFirstDeltaCancelsOnlyThatRequest() {
        var first = mock(SseEmitter.class);
        var chunks = Sinks.many().multicast().<String>directBestEffort();
        chunks.asFlux().subscribe(new ChatSseWriter(first, "first"));
        chunks.asFlux().subscribe(new ChatSseWriter(new SseEmitter(), "second"));
        assertThat(chunks.currentSubscriberCount()).isEqualTo(2);

        var completion = ArgumentCaptor.forClass(Runnable.class);
        verify(first).onCompletion(completion.capture());
        completion.getValue().run();
        assertThat(chunks.currentSubscriberCount()).isOne();
        chunks.tryEmitComplete();
    }

    @Test
    void writeFailureCancelsUpstreamAndDoesNotSendAnotherEvent() throws IOException {
        var emitter = mock(SseEmitter.class);
        doNothing().doThrow(new IOException("disconnected")).when(emitter)
                .send(any(SseEmitter.SseEventBuilder.class));
        var chunks = Sinks.many().unicast().<String>onBackpressureBuffer();
        chunks.asFlux().subscribe(new ChatSseWriter(emitter, "req"));
        assertThat(chunks.currentSubscriberCount()).isOne();

        chunks.tryEmitNext("第一段");
        assertThat(chunks.currentSubscriberCount()).isZero();
        verify(emitter, times(2)).send(any(SseEmitter.SseEventBuilder.class));
    }
}
