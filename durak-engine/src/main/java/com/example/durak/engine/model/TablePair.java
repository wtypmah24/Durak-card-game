package com.example.durak.engine.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.Objects;

public final class TablePair {

    private final int index;
    private final Card attackCard;
    private final Card defenseCard;
    private final PlayerId attackerId;
    private final PlayerId defenderId;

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

    public int getIndex() {
        return index;
    }

    public Card getAttackCard() {
        return attackCard;
    }

    public Card getDefenseCard() {
        return defenseCard;
    }

    public PlayerId getAttackerId() {
        return attackerId;
    }

    public PlayerId getDefenderId() {
        return defenderId;
    }

    // Legacy record-style accessors preserved for compatibility
    public int index() {
        return index;
    }

    public Card attackCard() {
        return attackCard;
    }

    public Card defenseCard() {
        return defenseCard;
    }

    public PlayerId attackerId() {
        return attackerId;
    }

    public PlayerId defenderId() {
        return defenderId;
    }

    @JsonIgnore
    public boolean isDefended() {
        return defenseCard != null;
    }

    public TablePair withDefense(Card defenseCard) {
        return new TablePair(index, attackCard, defenseCard, attackerId, defenderId);
    }

    public TablePair withDefender(PlayerId newDefenderId) {
        return new TablePair(index, attackCard, defenseCard, attackerId, newDefenderId);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof TablePair other)) return false;
        return index == other.index
                && Objects.equals(attackCard, other.attackCard)
                && Objects.equals(defenseCard, other.defenseCard)
                && Objects.equals(attackerId, other.attackerId)
                && Objects.equals(defenderId, other.defenderId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(index, attackCard, defenseCard, attackerId, defenderId);
    }

    @Override
    public String toString() {
        return "TablePair[index=" + index
                + ", attackCard=" + attackCard
                + ", defenseCard=" + defenseCard
                + ", attackerId=" + attackerId
                + ", defenderId=" + defenderId + "]";
    }
}
