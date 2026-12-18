package com.example.durak.api.websocket;

import com.example.durak.api.rest.dto.RoomView;
import com.example.durak.engine.state.PlayerObservation;

public record WsServerMessage(
        String type,
        RoomView room,
        PlayerObservation observation,
        String errorCode,
        String errorMessage
) {
    public static WsServerMessage roomUpdated(RoomView room) {
        return new WsServerMessage("ROOM_UPDATED", room, null, null, null);
    }

    public static WsServerMessage gameState(PlayerObservation observation) {
        return new WsServerMessage("GAME_STATE", null, observation, null, null);
    }

    public static WsServerMessage error(String code, String message) {
        return new WsServerMessage("ERROR", null, null, code, message);
    }

    public static WsServerMessage pong() {
        return new WsServerMessage("PONG", null, null, null, null);
    }
}
