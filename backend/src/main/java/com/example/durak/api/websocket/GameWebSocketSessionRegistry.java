package com.example.durak.api.websocket;

import com.example.durak.engine.model.PlayerId;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.io.IOException;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class GameWebSocketSessionRegistry {

    private static final Logger log = LoggerFactory.getLogger(GameWebSocketSessionRegistry.class);

    private final ObjectMapper objectMapper;
    private final Map<String, Map<PlayerId, WebSocketSession>> roomSessions = new ConcurrentHashMap<>();
    private final Map<String, SessionBinding> bindingsBySessionId = new ConcurrentHashMap<>();

    public GameWebSocketSessionRegistry(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public void register(String roomCode, PlayerId playerId, WebSocketSession session) {
        String code = normalize(roomCode);
        roomSessions.computeIfAbsent(code, k -> new ConcurrentHashMap<>()).put(playerId, session);
        bindingsBySessionId.put(session.getId(), new SessionBinding(code, playerId));
    }

    public SessionBinding unregister(WebSocketSession session) {
        SessionBinding binding = bindingsBySessionId.remove(session.getId());
        if (binding != null) {
            Map<PlayerId, WebSocketSession> map = roomSessions.get(binding.roomCode());
            if (map != null) {
                map.remove(binding.playerId(), session);
                if (map.isEmpty()) {
                    roomSessions.remove(binding.roomCode());
                }
            }
        }
        return binding;
    }

    public SessionBinding getBinding(WebSocketSession session) {
        return bindingsBySessionId.get(session.getId());
    }

    public void sendToPlayer(String roomCode, PlayerId playerId, WsServerMessage message) {
        Map<PlayerId, WebSocketSession> map = roomSessions.get(normalize(roomCode));
        if (map == null) {
            return;
        }
        WebSocketSession session = map.get(playerId);
        if (session != null && session.isOpen()) {
            sendRaw(session, message);
        }
    }

    public void broadcastToRoom(String roomCode, WsServerMessage message) {
        Map<PlayerId, WebSocketSession> map = roomSessions.get(normalize(roomCode));
        if (map == null) {
            return;
        }
        for (WebSocketSession session : map.values()) {
            if (session.isOpen()) {
                sendRaw(session, message);
            }
        }
    }

    public void sendRaw(WebSocketSession session, WsServerMessage message) {
        try {
            String payload = objectMapper.writeValueAsString(message);
            synchronized (session) {
                if (session.isOpen()) {
                    session.sendMessage(new TextMessage(payload));
                }
            }
        } catch (IOException e) {
            log.debug("Failed sending WebSocket message to session {}: {}", session.getId(), e.getMessage());
        }
    }

    private String normalize(String code) {
        return code.trim().toUpperCase(Locale.ROOT);
    }

    public record SessionBinding(String roomCode, PlayerId playerId) {
    }
}
