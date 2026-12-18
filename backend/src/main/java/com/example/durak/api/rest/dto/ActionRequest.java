package com.example.durak.api.rest.dto;

import com.example.durak.engine.actions.GameAction;
import jakarta.validation.constraints.NotNull;

public record ActionRequest(
        @NotNull GameAction action
) {
}
