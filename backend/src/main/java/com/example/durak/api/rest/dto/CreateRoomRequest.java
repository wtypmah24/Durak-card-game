package com.example.durak.api.rest.dto;

import com.example.durak.engine.model.DeckSize;
import com.example.durak.engine.model.GameMode;
import com.example.durak.engine.model.ThrowInRule;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record CreateRoomRequest(
        @NotBlank String displayName,
        @NotNull GameMode mode,
        @NotNull DeckSize deckSize,
        @Min(2) @Max(6) int maxPlayers,
        boolean limitFirstBoutToFive,
        ThrowInRule throwInRule
) {
}
