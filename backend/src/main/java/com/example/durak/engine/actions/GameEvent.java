package com.example.durak.engine.actions;

import com.example.durak.engine.model.Card;
import com.example.durak.engine.model.PlayerId;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

public record GameEvent(
        int sequence,
        String type,
        PlayerId actorId,
        String description,
        Card card,
        Card targetCard
) {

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
}
