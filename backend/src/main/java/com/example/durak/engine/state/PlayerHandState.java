package com.example.durak.engine.state;

import com.example.durak.engine.model.Card;
import com.example.durak.engine.model.PlayerId;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class PlayerHandState {

    private final PlayerId playerId;
    private final String displayName;
    private final int seatIndex;
    private final boolean bot;
    private final List<Card> hand;
    private boolean finished;
    private Integer finishOrder;

    @JsonCreator
    public PlayerHandState(
            @JsonProperty("playerId") PlayerId playerId,
            @JsonProperty("displayName") String displayName,
            @JsonProperty("seatIndex") int seatIndex,
            @JsonProperty("bot") boolean bot,
            @JsonProperty("hand") List<Card> hand,
            @JsonProperty("finished") boolean finished,
            @JsonProperty("finishOrder") Integer finishOrder) {
        this.playerId = Objects.requireNonNull(playerId);
        this.displayName = Objects.requireNonNull(displayName);
        this.seatIndex = seatIndex;
        this.bot = bot;
        this.hand = hand != null ? new ArrayList<>(hand) : new ArrayList<>();
        this.finished = finished;
        this.finishOrder = finishOrder;
    }

    public PlayerHandState copy() {
        return new PlayerHandState(playerId, displayName, seatIndex, bot, new ArrayList<>(hand), finished, finishOrder);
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

    public List<Card> getHand() {
        return hand;
    }

    public boolean isFinished() {
        return finished;
    }

    public void setFinished(boolean finished) {
        this.finished = finished;
    }

    public Integer getFinishOrder() {
        return finishOrder;
    }

    public void setFinishOrder(Integer finishOrder) {
        this.finishOrder = finishOrder;
    }
}
