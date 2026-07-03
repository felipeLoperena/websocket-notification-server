# Real-Time WebSocket Notification Server

A backend service built with Java and Spring Boot that implements a WebSocket server for real-time notifications. Clients connect, receive a unique ID, and can broadcast a message to everyone or send one directly to a specific connected client. Connection and disconnection events are tracked and reflected to all clients live.

## Main features

- Accepts multiple concurrent WebSocket connections, each assigned a unique client ID
- Broadcasts a message to every connected client
- Sends a direct message to one specific client by ID
- Tracks connected clients and pushes a live count/list on every connect and disconnect
- Handles malformed messages and abrupt disconnects gracefully, without crashing or leaking connections
- Structured, timestamped logging of connects, disconnects, broadcasts, and errors
- Includes a demo HTML client for manual, no-setup testing

## Tech stack

Java 21, Spring Boot 3, Spring WebSocket, Maven

## Architecture overview

```
Browser / test client
        │  ws://host:8080/ws/notifications
        ▼
┌───────────────────────────────────────┐
│              Spring Boot                │
│                                          │
│  WebSocketConfig                        │  registers the endpoint
│        │                                │
│  NotificationWebSocketHandler           │  parses messages, routes broadcast/direct
│        │                                │
│  ConnectionManager                      │  in-memory map of clientId -> WebSocketSession
└───────────────────────────────────────┘
```

- **ConnectionManager** holds connections in a `ConcurrentHashMap`. There's no database — connections are inherently ephemeral, so persisting them would add nothing real.
- **NotificationWebSocketHandler** is the single entry point for the WebSocket lifecycle: on connect it registers the client and sends a `welcome` event, on message it validates and routes `broadcast`/`direct` requests, on disconnect it deregisters the client and notifies everyone else.
- No authentication is implemented. This project demonstrates connection lifecycle and messaging mechanics, not identity/authorization — see "Future improvements" below.

## How to run locally

Requirements: Java 21+, Maven (or use the included `./mvnw` wrapper if you add one).

```bash
mvn spring-boot:run
```

The server starts on `http://localhost:8080` by default (configurable via the `PORT` environment variable). The demo client is served at the same address.

## How to test the WebSocket connection

**Option 1 — demo HTML client (recommended)**

1. Start the server.
2. Open `http://localhost:8080` in a browser.
3. Open it again in a second tab (or a different browser). Each tab connects as its own client and appears in the other tab's "Connected clients" list.
4. Type a message under "Broadcast to everyone" and click **Broadcast** — it appears in every open tab.
5. Pick a specific client under "Send to a specific client" and send a direct message — only that tab receives it.
6. Close a tab and watch the client count update live in the remaining tabs.

**Option 2 — command line (`websocat` or `wscat`)**

```bash
# using websocat
websocat ws://localhost:8080/ws/notifications

# using wscat (npm install -g wscat)
wscat -c ws://localhost:8080/ws/notifications
```

Once connected, send a JSON message directly:

```json
{"type": "broadcast", "text": "Hello from the CLI"}
```

## Example messages

Client → server:

```json
{"type": "broadcast", "text": "Deployment finished successfully"}
```

```json
{"type": "direct", "targetId": "client-2", "text": "Hey, just for you"}
```

Server → client:

```json
{"type": "welcome", "clientId": "client-1", "connectedClients": ["client-1"], "count": 1}
```

```json
{"type": "notification", "from": "client-1", "text": "Deployment finished successfully"}
```

```json
{"type": "clients_update", "connectedClients": ["client-1", "client-2"], "count": 2}
```

```json
{"type": "error", "message": "Client 'client-99' is not connected."}
```

## Possible future improvements

- Optional authentication (e.g. token-based) if the server were exposed publicly
- Persisting missed notifications for clients that reconnect (would justify adding a database)
- Message delivery acknowledgements
- Horizontal scaling via a shared pub/sub backend (e.g. Redis) if run behind multiple instances

## What this project demonstrates technically

- Real-time, bidirectional communication over WebSockets
- Correct connection lifecycle handling (connect, message, error, disconnect) without leaking state
- Concurrency-safe shared state (`ConcurrentHashMap`) across multiple simultaneous connections
- A clean, typed message protocol (Java records + Jackson) instead of ad hoc string parsing
- Deliberate scope control: no database, auth, or framework beyond what the feature actually needs
