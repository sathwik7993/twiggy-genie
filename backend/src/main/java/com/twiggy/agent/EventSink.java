package com.twiggy.agent;

// Where the agent loop reports progress: an SSE stream, or nowhere for /api/chat/sync.
interface EventSink {

    void send(AgentEvent event);

    default boolean closed() {
        return false;
    }
}
