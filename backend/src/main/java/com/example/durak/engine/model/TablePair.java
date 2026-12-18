package com.example.durak.engine.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.Objects;

public record TablePair(
        int index,
        Card attackCard,
        Card defenseCard,
        PlayerId attackerId,
        PlayerId defenderId
) {

    @JsonCreator
    public TablePair(
            @JsonProperty("index") int index,
            @JsonProperty("attackCard") Card attackCard,
            @JsonProperty("defenseCard") Card defenseCard,
            @JsonProperty("attackerId") PlayerId attackerId,
            @JsonProperty("defenderId") PlayerId defenderId) {
        this.index = index;
        this.attackCard = Objects.requireNonNull(attackCard, "attackCard must not be null");
        this.defenseCard = defenseCard;
        this.attackerId = Objects.requireNonNull(attackerId, "attackerId must not be null");
        this.defenderId = Objects.requireNonNull(defenderId, "defenderId must not be null");
    }

    public boolean isDefended() {
        return defenseCard != null;
    }

    public TablePair withDefense(Card defenseCard) {
        return new TablePair(index, attackCard, defenseCard, attackerId, defenderId);
    }

    public TablePair withDefender(PlayerId newDefenderId) {
        return new TablePair(index, attackCard, defenseCard, attackerId, newDefenderId);
    }
}
