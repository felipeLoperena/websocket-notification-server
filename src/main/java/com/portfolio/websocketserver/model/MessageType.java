package com.portfolio.websocketserver.model;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Actions a client can request. Server-originated event types (welcome,
 * notification, clients_update, error) are plain strings on OutgoingMessage
 * since clients never need to send those back.
 */
public enum MessageType {
    @JsonProperty("broadcast")
    BROADCAST,

    @JsonProperty("direct")
    DIRECT
}
