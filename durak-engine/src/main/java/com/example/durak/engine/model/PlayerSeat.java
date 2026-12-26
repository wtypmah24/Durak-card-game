package com.example.durak.engine.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.Objects;

public final class PlayerSeat {

    private final PlayerId id;
    private final String displayName;
    private final int seatIndex;
    private final boolean bot;

    @JsonCreator
    public PlayerSeat(
            @JsonProperty("id") PlayerId id,
            @JsonProperty("displayName") String displayName,
            @JsonProperty("seatIndex") int seatIndex,
            @JsonProperty("bot") boolean bot) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.displayName = Objects.requireNonNull(displayName, "displayName must not be null");
        this.seatIndex = seatIndex;
        this.bot = bot;
    }

    public PlayerId getId() {
        return id;
    }

    public String getDisplayName() {
        return displayName;
    }

    public int getSeatIndex() {
        return seatIndex;
    }

    public boolean isBot() {
        return bot;
    }
}
