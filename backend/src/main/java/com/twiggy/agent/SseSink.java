package com.twiggy.agent;

import org.springframework.http.MediaType;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;

final class SseSink implements EventSink {

    private final SseEmitter emitter;
    private volatile boolean closed;

    SseSink(SseEmitter emitter) {
        this.emitter = emitter;
        emitter.onCompletion(() -> closed = true);
        emitter.onError(e -> closed = true);
        emitter.onTimeout(() -> closed = true);
    }

    @Override
    public void send(AgentEvent event) {
        if (closed) return;
        try {
            emitter.send(SseEmitter.event().name(event.name()).data(event.data(), MediaType.APPLICATION_JSON));
        } catch (IOException | IllegalStateException e) {
            closed = true; // the browser went away; the loop checks this and stops
        }
    }

    @Override
    public boolean closed() {
        return closed;
    }

    void finish() {
        emitter.complete();
    }
}
