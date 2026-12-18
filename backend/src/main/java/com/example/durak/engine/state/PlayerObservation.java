package com.example.durak.engine.state;

import com.example.durak.engine.actions.GameAction;
import com.example.durak.engine.actions.GameEvent;
import com.example.durak.engine.model.Card;
import com.example.durak.engine.model.GameConfig;
import com.example.durak.engine.model.GamePhase;
import com.example.durak.engine.model.PlayerId;
import com.example.durak.engine.model.Suit;
import com.example.durak.engine.model.TablePair;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

public final class PlayerObservation {

    private final PlayerId viewerId;
    private final GameConfig config;
    private final GamePhase phase;
    private final Suit trumpSuit;
    private final Card trumpCard;
    private final int deckRemaining;
    private final int discardCount;
    private final int boutNumber;
    private final int maxBoutCards;
    private final List<Card> hand;
    private final List<PublicPlayerView> players;
    private final List<TablePair> table;
    private final PlayerId currentAttackerId;
    private final PlayerId currentDefenderId;
    private final boolean defenderTaking;
    private final List<GameAction> legalActions;
    private final List<GameEvent> recentEvents;
    private final GameResult result;

    @JsonCreator
    public PlayerObservation(
            @JsonProperty("viewerId") PlayerId viewerId,
            @JsonProperty("config") GameConfig config,
            @JsonProperty("phase") GamePhase phase,
            @JsonProperty("trumpSuit") Suit trumpSuit,
            @JsonProperty("trumpCard") Card trumpCard,
            @JsonProperty("deckRemaining") int deckRemaining,
            @JsonProperty("discardCount") int discardCount,
            @JsonProperty("boutNumber") int boutNumber,
            @JsonProperty("maxBoutCards") int maxBoutCards,
            @JsonProperty("hand") List<Card> hand,
            @JsonProperty("players") List<PublicPlayerView> players,
            @JsonProperty("table") List<TablePair> table,
            @JsonProperty("currentAttackerId") PlayerId currentAttackerId,
            @JsonProperty("currentDefenderId") PlayerId currentDefenderId,
            @JsonProperty("defenderTaking") boolean defenderTaking,
            @JsonProperty("legalActions") List<GameAction> legalActions,
            @JsonProperty("recentEvents") List<GameEvent> recentEvents,
            @JsonProperty("result") GameResult result) {
        this.viewerId = viewerId;
        this.config = config;
        this.phase = phase;
        this.trumpSuit = trumpSuit;
        this.trumpCard = trumpCard;
        this.deckRemaining = deckRemaining;
        this.discardCount = discardCount;
        this.boutNumber = boutNumber;
        this.maxBoutCards = maxBoutCards;
        this.hand = hand != null ? List.copyOf(hand) : List.of();
        this.players = players != null ? List.copyOf(players) : List.of();
        this.table = table != null ? List.copyOf(table) : List.of();
        this.currentAttackerId = currentAttackerId;
        this.currentDefenderId = currentDefenderId;
        this.defenderTaking = defenderTaking;
        this.legalActions = legalActions != null ? List.copyOf(legalActions) : List.of();
        this.recentEvents = recentEvents != null ? List.copyOf(recentEvents) : List.of();
        this.result = result;
    }

    public PlayerId getViewerId() {
        return viewerId;
    }

    public GameConfig getConfig() {
        return config;
    }

    public GamePhase getPhase() {
        return phase;
    }

    public Suit getTrumpSuit() {
        return trumpSuit;
    }

    public Card getTrumpCard() {
        return trumpCard;
    }

    public int getDeckRemaining() {
        return deckRemaining;
    }

    public int getDiscardCount() {
        return discardCount;
    }

    public int getBoutNumber() {
        return boutNumber;
    }

    public int getMaxBoutCards() {
        return maxBoutCards;
    }

    public List<Card> getHand() {
        return hand;
    }

    public List<PublicPlayerView> getPlayers() {
        return players;
    }

    public List<TablePair> getTable() {
        return table;
    }

    public PlayerId getCurrentAttackerId() {
        return currentAttackerId;
    }

    public PlayerId getCurrentDefenderId() {
        return currentDefenderId;
    }

    public boolean isDefenderTaking() {
        return defenderTaking;
    }

    public List<GameAction> getLegalActions() {
        return legalActions;
    }

    public List<GameEvent> getRecentEvents() {
        return recentEvents;
    }

    public GameResult getResult() {
        return result;
    }
}
