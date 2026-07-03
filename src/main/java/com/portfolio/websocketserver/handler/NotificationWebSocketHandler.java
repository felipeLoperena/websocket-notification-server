package com.portfolio.websocketserver.handler;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.portfolio.websocketserver.manager.ConnectionManager;
import com.portfolio.websocketserver.model.IncomingMessage;
import com.portfolio.websocketserver.model.OutgoingMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;

/**
 * Core WebSocket handler: assigns client IDs, routes broadcast/direct
 * messages, and keeps every connected client informed of who else is online.
 */
@Component
public class NotificationWebSocketHandler extends TextWebSocketHandler {

    private static final Logger log = LoggerFactory.getLogger(NotificationWebSocketHandler.class);
    private static final String CLIENT_ID_ATTRIBUTE = "clientId";

    private final ConnectionManager connectionManager;
    private final ObjectMapper objectMapper;

    public NotificationWebSocketHandler(ConnectionManager connectionManager, ObjectMapper objectMapper) {
        this.connectionManager = connectionManager;
        this.objectMapper = objectMapper;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws IOException {
        String clientId = connectionManager.register(session);
        session.getAttributes().put(CLIENT_ID_ATTRIBUTE, clientId);
        log.info("Client connected: {} (total connected: {})", clientId, connectionManager.count());

        session.sendMessage(toTextMessage(OutgoingMessage.welcome(clientId, connectionManager.connectedClientIds())));
        connectionManager.broadcast(toTextMessage(OutgoingMessage.clientsUpdate(connectionManager.connectedClientIds())));
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws IOException {
        String clientId = clientId(session);
        IncomingMessage incoming;
        try {
            incoming = objectMapper.readValue(message.getPayload(), IncomingMessage.class);
        } catch (JsonProcessingException e) {
            log.warn("Received malformed message from {}", clientId);
            session.sendMessage(toTextMessage(OutgoingMessage.error("Invalid message format. Expected JSON with a 'type' field.")));
            return;
        }

        if (incoming.type() == null) {
            session.sendMessage(toTextMessage(OutgoingMessage.error("Missing 'type' field. Use 'broadcast' or 'direct'.")));
            return;
        }

        switch (incoming.type()) {
            case BROADCAST -> handleBroadcast(clientId, incoming, session);
            case DIRECT -> handleDirect(clientId, incoming, session);
        }
    }

    private void handleBroadcast(String senderId, IncomingMessage incoming, WebSocketSession session) throws IOException {
        if (incoming.text() == null || incoming.text().isBlank()) {
            session.sendMessage(toTextMessage(OutgoingMessage.error("Broadcast requires a non-empty 'text' field.")));
            return;
        }
        log.info("Broadcasting message from {}", senderId);
        connectionManager.broadcast(toTextMessage(OutgoingMessage.notification(senderId, incoming.text())));
    }

    private void handleDirect(String senderId, IncomingMessage incoming, WebSocketSession session) throws IOException {
        if (incoming.targetId() == null || incoming.text() == null || incoming.text().isBlank()) {
            session.sendMessage(toTextMessage(OutgoingMessage.error("Direct message requires 'targetId' and non-empty 'text' fields.")));
            return;
        }
        var target = connectionManager.get(incoming.targetId());
        if (target.isEmpty()) {
            session.sendMessage(toTextMessage(OutgoingMessage.error("Client '" + incoming.targetId() + "' is not connected.")));
            return;
        }
        log.info("Sending direct message from {} to {}", senderId, incoming.targetId());
        target.get().sendMessage(toTextMessage(OutgoingMessage.notification(senderId, incoming.text())));
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        String clientId = clientId(session);
        connectionManager.remove(clientId);
        log.info("Client disconnected: {} (total connected: {})", clientId, connectionManager.count());
        connectionManager.broadcast(toTextMessage(OutgoingMessage.clientsUpdate(connectionManager.connectedClientIds())));
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) throws IOException {
        log.warn("Transport error on session {}: {}", session.getId(), exception.getMessage());
        if (session.isOpen()) {
            session.close(CloseStatus.SERVER_ERROR);
        }
    }

    private String clientId(WebSocketSession session) {
        return (String) session.getAttributes().get(CLIENT_ID_ATTRIBUTE);
    }

    private TextMessage toTextMessage(OutgoingMessage outgoing) {
        try {
            return new TextMessage(objectMapper.writeValueAsString(outgoing));
        } catch (JsonProcessingException e) {
            // Only happens if OutgoingMessage itself is unserializable, which
            // would be a programming error rather than a runtime condition.
            throw new IllegalStateException("Failed to serialize outgoing message", e);
        }
    }
}
