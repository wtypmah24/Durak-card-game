package com.example.durak.engine.model;

public enum DeckSize {
    THIRTY_SIX(36, Rank.SIX),
    FIFTY_TWO(52, Rank.TWO);

    private final int count;
    private final Rank lowestRank;

    DeckSize(int count, Rank lowestRank) {
        this.count = count;
        this.lowestRank = lowestRank;
    }

    public int getCount() {
        return count;
    }

    public Rank getLowestRank() {
        return lowestRank;
    }
}
