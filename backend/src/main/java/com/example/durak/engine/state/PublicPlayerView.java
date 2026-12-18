package com.example.durak.engine.state;

import com.example.durak.engine.model.PlayerId;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

public final class PublicPlayerView {

    private final PlayerId playerId;
    private final String displayName;
    private final int seatIndex;
    private final boolean bot;
    private final int cardCount;
    private final boolean finished;
    private final Integer finishOrder;
    private final boolean passed;

    @JsonCreator
    public PublicPlayerView(
            @JsonProperty("playerId") PlayerId playerId,
            @JsonProperty("displayName") String displayName,
            @JsonProperty("seatIndex") int seatIndex,
            @JsonProperty("bot") boolean bot,
            @JsonProperty("cardCount") int cardCount,
            @JsonProperty("finished") boolean finished,
            @JsonProperty("finishOrder") Integer finishOrder,
            @JsonProperty("passed") boolean passed) {
        this.playerId = playerId;
        this.displayName = displayName;
        this.seatIndex = seatIndex;
        this.bot = bot;
        this.cardCount = cardCount;
        this.finished = finished;
        this.finishOrder = finishOrder;
        this.passed = passed;
    }

    public PlayerId getPlayerId() {
        return playerId;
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

    public int getCardCount() {
        return cardCount;
    }

    public boolean isFinished() {
        return finished;
    }

    public Integer getFinishOrder() {
        return finishOrder;
    }

    public boolean isPassed() {
        return passed;
    }
}
