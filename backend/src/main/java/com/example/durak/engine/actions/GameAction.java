package com.example.durak.engine.actions;

import com.example.durak.engine.model.ActionType;
import com.example.durak.engine.model.Card;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.Objects;

public record GameAction(ActionType type, Card card, Integer targetAttackIndex) {

    @JsonCreator
    public GameAction(
            @JsonProperty("type") ActionType type,
            @JsonProperty("card") Card card,
            @JsonProperty("targetAttackIndex") Integer targetAttackIndex) {
        this.type = Objects.requireNonNull(type, "type must not be null");
        this.card = card;
        this.targetAttackIndex = targetAttackIndex;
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
        if (!(o instanceof GameAction(ActionType type1, Card card1, Integer attackIndex))) return false;
        return type == type1
                && Objects.equals(card, card1)
                && Objects.equals(targetAttackIndex, attackIndex);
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
