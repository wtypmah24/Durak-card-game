package com.example.durak.engine.actions;

import com.example.durak.engine.model.Card;
import com.example.durak.engine.model.PlayerId;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.Objects;

public final class GameEvent {

    private final int sequence;
    private final String type;
    private final PlayerId actorId;
    private final String description;
    private final Card card;
    private final Card targetCard;

    @JsonCreator
    public GameEvent(
            @JsonProperty("sequence") int sequence,
            @JsonProperty("type") String type,
            @JsonProperty("actorId") PlayerId actorId,
            @JsonProperty("description") String description,
            @JsonProperty("card") Card card,
            @JsonProperty("targetCard") Card targetCard) {
        this.sequence = sequence;
        this.type = type;
        this.actorId = actorId;
        this.description = description;
        this.card = card;
        this.targetCard = targetCard;
    }

    public int getSequence() {
        return sequence;
    }

    public String getType() {
        return type;
    }

    public PlayerId getActorId() {
        return actorId;
    }

    public String getDescription() {
        return description;
    }

    public Card getCard() {
        return card;
    }

    public Card getTargetCard() {
        return targetCard;
    }

    // Legacy record-style accessors preserved for compatibility
    public int sequence() {
        return sequence;
    }

    public String type() {
        return type;
    }

    public PlayerId actorId() {
        return actorId;
    }

    public String description() {
        return description;
    }

    public Card card() {
        return card;
    }

    public Card targetCard() {
        return targetCard;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof GameEvent other)) return false;
        return sequence == other.sequence
                && Objects.equals(type, other.type)
                && Objects.equals(actorId, other.actorId)
                && Objects.equals(description, other.description)
                && Objects.equals(card, other.card)
                && Objects.equals(targetCard, other.targetCard);
    }

    @Override
    public int hashCode() {
        return Objects.hash(sequence, type, actorId, description, card, targetCard);
    }

    @Override
    public String toString() {
        return "GameEvent[sequence=" + sequence
                + ", type=" + type
                + ", actorId=" + actorId
                + ", description=" + description
                + ", card=" + card
                + ", targetCard=" + targetCard + "]";
    }
}
