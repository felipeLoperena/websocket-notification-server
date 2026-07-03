package com.portfolio.websocketserver.manager;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Tracks connected WebSocket sessions in memory. No persistence is needed
 * since connections and their state are only ever meaningful while live.
 */
@Component
public class ConnectionManager {

    private static final Logger log = LoggerFactory.getLogger(ConnectionManager.class);

    private final Map<String, WebSocketSession> sessions = new ConcurrentHashMap<>();
    private final AtomicInteger idSequence = new AtomicInteger(0);

    public String register(WebSocketSession session) {
        String clientId = "client-" + idSequence.incrementAndGet();
        sessions.put(clientId, session);
        return clientId;
    }

    public void remove(String clientId) {
        sessions.remove(clientId);
    }

    public Optional<WebSocketSession> get(String clientId) {
        return Optional.ofNullable(sessions.get(clientId));
    }

    public List<String> connectedClientIds() {
        return List.copyOf(sessions.keySet());
    }

    public int count() {
        return sessions.size();
    }

    /**
     * Sends to every connected session, skipping any that fail so one dead
     * socket can't stop the rest of the broadcast.
     */
    public void broadcast(TextMessage message) {
        sessions.forEach((clientId, session) -> {
            if (session.isOpen()) {
                try {
                    session.sendMessage(message);
                } catch (IOException e) {
                    log.warn("Failed to send message to {}, dropping connection", clientId);
                    sessions.remove(clientId);
                }
            }
        });
    }
}
