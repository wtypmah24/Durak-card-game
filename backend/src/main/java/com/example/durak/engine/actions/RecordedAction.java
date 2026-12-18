package com.example.durak.engine.actions;

import com.example.durak.engine.model.PlayerId;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.Instant;
import java.util.Objects;

public final class RecordedAction {

    private final int sequence;
    private final PlayerId playerId;
    private final GameAction action;
    private final Instant timestamp;

    @JsonCreator
    public RecordedAction(
            @JsonProperty("sequence") int sequence,
            @JsonProperty("playerId") PlayerId playerId,
            @JsonProperty("action") GameAction action,
            @JsonProperty("timestamp") Instant timestamp) {
        this.sequence = sequence;
        this.playerId = Objects.requireNonNull(playerId);
        this.action = Objects.requireNonNull(action);
        this.timestamp = timestamp != null ? timestamp : Instant.now();
    }

    public int getSequence() {
        return sequence;
    }

    public PlayerId getPlayerId() {
        return playerId;
    }

    public GameAction getAction() {
        return action;
    }

    public Instant getTimestamp() {
        return timestamp;
    }
}
