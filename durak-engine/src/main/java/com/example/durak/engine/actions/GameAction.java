package com.example.durak.engine.actions;

import com.example.durak.engine.model.ActionType;
import com.example.durak.engine.model.Card;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.Objects;

public final class GameAction {

    private final ActionType type;
    private final Card card;
    private final Integer targetAttackIndex;

    @JsonCreator
    public GameAction(
            @JsonProperty("type") ActionType type,
            @JsonProperty("card") Card card,
            @JsonProperty("targetAttackIndex") Integer targetAttackIndex) {
        this.type = Objects.requireNonNull(type, "type must not be null");
        this.card = card;
        this.targetAttackIndex = targetAttackIndex;
    }

    public ActionType getType() {
        return type;
    }

    public Card getCard() {
        return card;
    }

    public Integer getTargetAttackIndex() {
        return targetAttackIndex;
    }

    // Legacy record-style accessors preserved for compatibility
    public ActionType type() {
        return type;
    }

    public Card card() {
        return card;
    }

    public Integer targetAttackIndex() {
        return targetAttackIndex;
    }

    public static GameAction attack(Card card) {
        return new GameAction(ActionType.ATTACK, Objects.requireNonNull(card), null);
    }

    public static GameAction throwIn(Card card) {
        return new GameAction(ActionType.THROW_IN, Objects.requireNonNull(card), null);
    }

    public static GameAction defend(int targetAttackIndex, Card card) {
        return new GameAction(ActionType.DEFEND, Objects.requireNonNull(card), targetAttackIndex);
    }

    public static GameAction transfer(Card card) {
        return new GameAction(ActionType.TRANSFER, Objects.requireNonNull(card), null);
    }

    public static GameAction takeCards() {
        return new GameAction(ActionType.TAKE_CARDS, null, null);
    }

    public static GameAction pass() {
        return new GameAction(ActionType.PASS, null, null);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof GameAction other)) return false;
        return type == other.type
                && Objects.equals(card, other.card)
                && Objects.equals(targetAttackIndex, other.targetAttackIndex);
    }

    @Override
    public int hashCode() {
        return Objects.hash(type, card, targetAttackIndex);
    }

    @Override
    public String toString() {
        return switch (type) {
            case ATTACK, THROW_IN, TRANSFER -> type.name() + "(" + card + ")";
            case DEFEND -> "DEFEND(#" + targetAttackIndex + ", " + card + ")";
            case TAKE_CARDS, PASS -> type.name();
        };
    }
}
