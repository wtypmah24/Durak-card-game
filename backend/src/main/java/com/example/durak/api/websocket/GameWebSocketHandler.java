package com.example.durak.api.websocket;

import com.example.durak.application.GameRoomService;
import com.example.durak.players.PlayerSession;
import com.example.durak.rooms.RoomException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;

@Component
public class GameWebSocketHandler extends TextWebSocketHandler {

    private final GameRoomService roomService;
    private final GameWebSocketSessionRegistry sessionRegistry;
    private final ObjectMapper objectMapper;

    public GameWebSocketHandler(
            GameRoomService roomService,
            GameWebSocketSessionRegistry sessionRegistry,
            ObjectMapper objectMapper) {
        this.roomService = roomService;
        this.sessionRegistry = sessionRegistry;
        this.objectMapper = objectMapper;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        URI uri = session.getUri();
        if (uri == null) {
            return;
        }
        var params = UriComponentsBuilder.fromUri(uri).build().getQueryParams();
        String roomCode = params.getFirst("roomCode");
        String token = params.getFirst("token");
        if (roomCode != null && token != null) {
            authenticateAndRegister(session, roomCode, token);
        }
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        try {
            WsClientMessage incoming = objectMapper.readValue(message.getPayload(), WsClientMessage.class);
            if (incoming == null || incoming.type() == null) {
                sessionRegistry.sendRaw(session, WsServerMessage.error("INVALID_MESSAGE", "Message type is required."));
                return;
            }

            switch (incoming.type()) {
                case "PING" -> sessionRegistry.sendRaw(session, WsServerMessage.pong());
                case "AUTH" -> authenticateAndRegister(session, incoming.roomCode(), incoming.token());
                case "REQUEST_STATE" -> {
                    var binding = sessionRegistry.getBinding(session);
                    if (binding == null) {
                        sessionRegistry.sendRaw(session, WsServerMessage.error("UNAUTHENTICATED", "Authenticate first."));
                        return;
                    }
                    roomService.handleSocketConnected(binding.roomCode(), binding.playerId());
                }
                case "ACTION" -> {
                    var binding = sessionRegistry.getBinding(session);
                    if (binding == null) {
                        sessionRegistry.sendRaw(session, WsServerMessage.error("UNAUTHENTICATED", "Authenticate first."));
                        return;
                    }
                    String token = incoming.token();
                    if (token == null || token.isBlank()) {
                        sessionRegistry.sendRaw(session, WsServerMessage.error("MISSING_TOKEN", "Session token is required."));
                        return;
                    }
                    roomService.submitAction(binding.roomCode(), token, incoming.action());
                }
                default -> sessionRegistry.sendRaw(session,
                        WsServerMessage.error("UNSUPPORTED_TYPE", "Unsupported message type: " + incoming.type()));
            }
        } catch (RoomException e) {
            sessionRegistry.sendRaw(session, WsServerMessage.error(e.getCode(), e.getMessage()));
        } catch (Exception e) {
            sessionRegistry.sendRaw(session, WsServerMessage.error("BAD_REQUEST", "Malformed WebSocket message."));
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        var binding = sessionRegistry.unregister(session);
        if (binding != null) {
            roomService.handleSocketDisconnected(binding.roomCode(), binding.playerId());
        }
    }

    private void authenticateAndRegister(WebSocketSession session, String roomCode, String token) {
        try {
            PlayerSession player = roomService.authenticateSocket(roomCode, token);
            sessionRegistry.register(roomCode, player.getPlayerId(), session);
            roomService.handleSocketConnected(roomCode, player.getPlayerId());
        } catch (RoomException e) {
            sessionRegistry.sendRaw(session, WsServerMessage.error(e.getCode(), e.getMessage()));
        }
    }
}
