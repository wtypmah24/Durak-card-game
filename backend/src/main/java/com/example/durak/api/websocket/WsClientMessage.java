package com.example.durak.api.websocket;

import com.example.durak.engine.actions.GameAction;

public record WsClientMessage(
        String type,
        String roomCode,
        String token,
        GameAction action
) {
}
