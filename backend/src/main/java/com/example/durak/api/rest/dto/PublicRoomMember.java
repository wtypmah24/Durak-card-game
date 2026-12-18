package com.example.durak.api.rest.dto;

import com.example.durak.engine.model.PlayerId;

public record PublicRoomMember(
        PlayerId playerId,
        String displayName,
        int seatIndex,
        boolean host,
        boolean bot,
        boolean connected
) {
}
