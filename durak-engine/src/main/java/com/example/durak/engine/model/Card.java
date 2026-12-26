package com.example.durak.engine.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.Objects;

public final class Card implements Comparable<Card> {

    private final String id;
    private final Suit suit;
    private final Rank rank;

    @JsonCreator
    public Card(
            @JsonProperty("id") String id,
            @JsonProperty("suit") Suit suit,
            @JsonProperty("rank") Rank rank) {
        this.suit = Objects.requireNonNull(suit, "suit must not be null");
        this.rank = Objects.requireNonNull(rank, "rank must not be null");
        this.id = (id == null || id.trim().isEmpty()) ? buildId(suit, rank) : id;
    }

    public static Card of(Suit suit, Rank rank) {
        return new Card(buildId(suit, rank), suit, rank);
    }

    public static String buildId(Suit suit, Rank rank) {
        return suit.name() + "_" + rank.name();
    }

    public String getId() {
        return id;
    }

    public Suit getSuit() {
        return suit;
    }

    public Rank getRank() {
        return rank;
    }

    public boolean beats(Card attackCard, Suit trumpSuit) {
        Objects.requireNonNull(attackCard, "attackCard must not be null");
        Objects.requireNonNull(trumpSuit, "trumpSuit must not be null");
        if (this.suit == attackCard.suit) {
            return this.rank.getStrength() > attackCard.rank.getStrength();
        }
        return this.suit == trumpSuit && attackCard.suit != trumpSuit;
    }

    public int compareWithTrump(Card other, Suit trumpSuit) {
        boolean thisTrump = this.suit == trumpSuit;
        boolean otherTrump = other.suit == trumpSuit;
        if (thisTrump != otherTrump) {
            return thisTrump ? 1 : -1;
        }
        int rankCmp = Integer.compare(this.rank.getStrength(), other.rank.getStrength());
        if (rankCmp != 0) {
            return rankCmp;
        }
        return this.suit.compareTo(other.suit);
    }

    @Override
    public int compareTo(Card other) {
        int suitCmp = this.suit.compareTo(other.suit);
        if (suitCmp != 0) {
            return suitCmp;
        }
        return Integer.compare(this.rank.getStrength(), other.rank.getStrength());
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Card card)) return false;
        return suit == card.suit && rank == card.rank && id.equals(card.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, suit, rank);
    }

    @Override
    public String toString() {
        return rank.getLabel() + suit.getSymbol();
    }
}
