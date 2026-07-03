package com.portfolio.websocketserver.model;

/**
 * Message a client sends to the server.
 * targetId is only required when type is DIRECT.
 */
public record IncomingMessage(MessageType type, String targetId, String text) {
}
