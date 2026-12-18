package com.example.durak.engine.state;

import com.example.durak.engine.actions.GameEvent;
import com.example.durak.engine.actions.RecordedAction;
import com.example.durak.engine.model.Card;
import com.example.durak.engine.model.GameConfig;
import com.example.durak.engine.model.GamePhase;
import com.example.durak.engine.model.PlayerId;
import com.example.durak.engine.model.Suit;
import com.example.durak.engine.model.TablePair;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

public final class GameState {

    private final long seed;
    private final GameConfig config;
    private final Suit trumpSuit;
    private final Card trumpCard;
    private final List<Card> deck;
    private final List<Card> discardPile;
    private final List<PlayerHandState> players;
    private final List<TablePair> table;
    private PlayerId currentAttackerId;
    private PlayerId currentDefenderId;
    private int defenderInitialHandSize;
    private boolean defenderTaking;
    private final Set<PlayerId> passedPlayers;
    private int boutNumber;
    private GamePhase phase;
    private final List<PlayerId> winnersOrder;
    private PlayerId loserId;
    private boolean draw;
    private final List<RecordedAction> actionHistory;
    private final List<GameEvent> eventHistory;
    private int eventSequence;

    @JsonCreator
    public GameState(
            @JsonProperty("seed") long seed,
            @JsonProperty("config") GameConfig config,
            @JsonProperty("trumpSuit") Suit trumpSuit,
            @JsonProperty("trumpCard") Card trumpCard,
            @JsonProperty("deck") List<Card> deck,
            @JsonProperty("discardPile") List<Card> discardPile,
            @JsonProperty("players") List<PlayerHandState> players,
            @JsonProperty("table") List<TablePair> table,
            @JsonProperty("currentAttackerId") PlayerId currentAttackerId,
            @JsonProperty("currentDefenderId") PlayerId currentDefenderId,
            @JsonProperty("defenderInitialHandSize") int defenderInitialHandSize,
            @JsonProperty("defenderTaking") boolean defenderTaking,
            @JsonProperty("passedPlayers") Set<PlayerId> passedPlayers,
            @JsonProperty("boutNumber") int boutNumber,
            @JsonProperty("phase") GamePhase phase,
            @JsonProperty("winnersOrder") List<PlayerId> winnersOrder,
            @JsonProperty("loserId") PlayerId loserId,
            @JsonProperty("draw") boolean draw,
            @JsonProperty("actionHistory") List<RecordedAction> actionHistory,
            @JsonProperty("eventHistory") List<GameEvent> eventHistory,
            @JsonProperty("eventSequence") int eventSequence) {
        this.seed = seed;
        this.config = Objects.requireNonNull(config);
        this.trumpSuit = Objects.requireNonNull(trumpSuit);
        this.trumpCard = trumpCard;
        this.deck = deck != null ? new ArrayList<>(deck) : new ArrayList<>();
        this.discardPile = discardPile != null ? new ArrayList<>(discardPile) : new ArrayList<>();
        this.players = players != null ? new ArrayList<>(players) : new ArrayList<>();
        this.table = table != null ? new ArrayList<>(table) : new ArrayList<>();
        this.currentAttackerId = currentAttackerId;
        this.currentDefenderId = currentDefenderId;
        this.defenderInitialHandSize = defenderInitialHandSize;
        this.defenderTaking = defenderTaking;
        this.passedPlayers = passedPlayers != null ? new LinkedHashSet<>(passedPlayers) : new LinkedHashSet<>();
        this.boutNumber = boutNumber;
        this.phase = phase;
        this.winnersOrder = winnersOrder != null ? new ArrayList<>(winnersOrder) : new ArrayList<>();
        this.loserId = loserId;
        this.draw = draw;
        this.actionHistory = actionHistory != null ? new ArrayList<>(actionHistory) : new ArrayList<>();
        this.eventHistory = eventHistory != null ? new ArrayList<>(eventHistory) : new ArrayList<>();
        this.eventSequence = eventSequence;
    }

    public GameState copy() {
        List<PlayerHandState> copiedPlayers = new ArrayList<>(players.size());
        for (PlayerHandState p : players) {
            copiedPlayers.add(p.copy());
        }
        return new GameState(
                seed,
                config,
                trumpSuit,
                trumpCard,
                new ArrayList<>(deck),
                new ArrayList<>(discardPile),
                copiedPlayers,
                new ArrayList<>(table),
                currentAttackerId,
                currentDefenderId,
                defenderInitialHandSize,
                defenderTaking,
                new LinkedHashSet<>(passedPlayers),
                boutNumber,
                phase,
                new ArrayList<>(winnersOrder),
                loserId,
                draw,
                new ArrayList<>(actionHistory),
                new ArrayList<>(eventHistory),
                eventSequence
        );
    }

    public Optional<PlayerHandState> findPlayer(PlayerId playerId) {
        return players.stream().filter(p -> p.getPlayerId().equals(playerId)).findFirst();
    }

    public PlayerHandState requirePlayer(PlayerId playerId) {
        return findPlayer(playerId)
                .orElseThrow(() -> new IllegalArgumentException("Unknown player: " + playerId));
    }

    public long getSeed() {
        return seed;
    }

    public GameConfig getConfig() {
        return config;
    }

    public Suit getTrumpSuit() {
        return trumpSuit;
    }

    public Card getTrumpCard() {
        return trumpCard;
    }

    public List<Card> getDeck() {
        return deck;
    }

    public List<Card> getDiscardPile() {
        return discardPile;
    }

    public List<PlayerHandState> getPlayers() {
        return players;
    }

    public List<TablePair> getTable() {
        return table;
    }

    public PlayerId getCurrentAttackerId() {
        return currentAttackerId;
    }

    public void setCurrentAttackerId(PlayerId currentAttackerId) {
        this.currentAttackerId = currentAttackerId;
    }

    public PlayerId getCurrentDefenderId() {
        return currentDefenderId;
    }

    public void setCurrentDefenderId(PlayerId currentDefenderId) {
        this.currentDefenderId = currentDefenderId;
    }

    public int getDefenderInitialHandSize() {
        return defenderInitialHandSize;
    }

    public void setDefenderInitialHandSize(int defenderInitialHandSize) {
        this.defenderInitialHandSize = defenderInitialHandSize;
    }

    public boolean isDefenderTaking() {
        return defenderTaking;
    }

    public void setDefenderTaking(boolean defenderTaking) {
        this.defenderTaking = defenderTaking;
    }

    public Set<PlayerId> getPassedPlayers() {
        return passedPlayers;
    }

    public int getBoutNumber() {
        return boutNumber;
    }

    public void setBoutNumber(int boutNumber) {
        this.boutNumber = boutNumber;
    }

    public GamePhase getPhase() {
        return phase;
    }

    public void setPhase(GamePhase phase) {
        this.phase = phase;
    }

    public List<PlayerId> getWinnersOrder() {
        return winnersOrder;
    }

    public PlayerId getLoserId() {
        return loserId;
    }

    public void setLoserId(PlayerId loserId) {
        this.loserId = loserId;
    }

    public boolean isDraw() {
        return draw;
    }

    public void setDraw(boolean draw) {
        this.draw = draw;
    }

    public List<RecordedAction> getActionHistory() {
        return actionHistory;
    }

    public List<GameEvent> getEventHistory() {
        return eventHistory;
    }

    public int nextEventSequence() {
        eventSequence += 1;
        return eventSequence;
    }

    public int getEventSequence() {
        return eventSequence;
    }
}
