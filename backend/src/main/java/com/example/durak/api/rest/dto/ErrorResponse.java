package com.example.durak.api.rest.dto;

public record ErrorResponse(
        String code,
        String message
) {
}
