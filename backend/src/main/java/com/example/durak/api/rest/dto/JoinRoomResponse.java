package com.example.durak.api.rest.dto;

import com.example.durak.engine.model.PlayerId;

public record JoinRoomResponse(
        RoomView room,
        PlayerId playerId,
        String sessionToken
) {
}
