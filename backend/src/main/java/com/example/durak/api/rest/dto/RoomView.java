package com.example.durak.api.rest.dto;

import com.example.durak.engine.model.GameConfig;
import com.example.durak.engine.model.PlayerId;
import com.example.durak.rooms.RoomStatus;

import java.util.List;

public record RoomView(
        String roomCode,
        RoomStatus status,
        PlayerId hostPlayerId,
        GameConfig config,
        List<PublicRoomMember> members
) {
}
