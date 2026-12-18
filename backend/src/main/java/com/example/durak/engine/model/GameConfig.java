package com.example.durak.engine.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.Objects;

public final class GameConfig {

    private final GameMode mode;
    private final DeckSize deckSize;
    private final int maxPlayers;
    private final boolean limitFirstBoutToFive;
    private final ThrowInRule throwInRule;

    @JsonCreator
    public GameConfig(
            @JsonProperty("mode") GameMode mode,
            @JsonProperty("deckSize") DeckSize deckSize,
            @JsonProperty("maxPlayers") int maxPlayers,
            @JsonProperty("limitFirstBoutToFive") boolean limitFirstBoutToFive,
            @JsonProperty("throwInRule") ThrowInRule throwInRule) {
        this.mode = Objects.requireNonNull(mode, "mode must not be null");
        this.deckSize = Objects.requireNonNull(deckSize, "deckSize must not be null");
        if (maxPlayers < 2 || maxPlayers > 6) {
            throw new IllegalArgumentException("maxPlayers must be between 2 and 6");
        }
        this.maxPlayers = maxPlayers;
        this.limitFirstBoutToFive = limitFirstBoutToFive;
        this.throwInRule = throwInRule != null ? throwInRule : ThrowInRule.ANY_ACTIVE_PLAYER;
    }

    public static GameConfig defaults() {
        return new GameConfig(
                GameMode.THROW_IN,
                DeckSize.THIRTY_SIX,
                4,
                true,
                ThrowInRule.ANY_ACTIVE_PLAYER
        );
    }

    public GameMode getMode() {
        return mode;
    }

    public DeckSize getDeckSize() {
        return deckSize;
    }

    public int getMaxPlayers() {
        return maxPlayers;
    }

    public boolean isLimitFirstBoutToFive() {
        return limitFirstBoutToFive;
    }

    public ThrowInRule getThrowInRule() {
        return throwInRule;
    }
}
