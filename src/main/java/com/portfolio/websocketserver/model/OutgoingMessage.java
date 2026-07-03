package com.portfolio.websocketserver.model;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

/**
 * Message the server sends to one or more clients. Fields are nullable
 * because each event type (welcome, notification, clients_update, error)
 * only populates the ones relevant to it; JsonInclude.NON_NULL keeps the
 * wire format clean instead of sending nulls for unused fields.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record OutgoingMessage(
        String type,
        String clientId,
        String from,
        String text,
        List<String> connectedClients,
        Integer count,
        String message
) {

    public static OutgoingMessage welcome(String clientId, List<String> connectedClients) {
        return new OutgoingMessage("welcome", clientId, null, null, connectedClients, connectedClients.size(), null);
    }

    public static OutgoingMessage notification(String from, String text) {
        return new OutgoingMessage("notification", null, from, text, null, null, null);
    }

    public static OutgoingMessage clientsUpdate(List<String> connectedClients) {
        return new OutgoingMessage("clients_update", null, null, null, connectedClients, connectedClients.size(), null);
    }

    public static OutgoingMessage error(String message) {
        return new OutgoingMessage("error", null, null, null, null, null, message);
    }
}
