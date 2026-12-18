package com.example.durak.api.rest.dto;

public record JoinRoomRequest(
        String displayName,
        String sessionToken
) {
}
