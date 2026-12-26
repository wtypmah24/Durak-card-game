package com.example.durak.engine;

import com.example.durak.engine.actions.GameAction;
import com.example.durak.engine.actions.GameEvent;
import com.example.durak.engine.actions.RecordedAction;
import com.example.durak.engine.model.ActionType;
import com.example.durak.engine.model.Card;
import com.example.durak.engine.model.GameConfig;
import com.example.durak.engine.model.GamePhase;
import com.example.durak.engine.model.PlayerId;
import com.example.durak.engine.model.PlayerSeat;
import com.example.durak.engine.model.Suit;
import com.example.durak.engine.model.TablePair;
import com.example.durak.engine.rules.DurakRules;
import com.example.durak.engine.state.GameResult;
import com.example.durak.engine.state.GameState;
import com.example.durak.engine.state.PlayerHandState;
import com.example.durak.engine.state.PlayerObservation;
import com.example.durak.engine.state.PublicPlayerView;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

public final class DurakEngine {

    private static final int TARGET_HAND_SIZE = 6;
    private static final int RECENT_EVENTS_LIMIT = 25;

    private final ObjectMapper objectMapper;

    public DurakEngine() {
        this.objectMapper = createObjectMapper();
    }

    public static ObjectMapper createObjectMapper() {
        return new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
    }

    public GameState createGame(GameConfig config, List<PlayerSeat> seats, long seed) {
        Objects.requireNonNull(config, "config must not be null");
        Objects.requireNonNull(seats, "seats must not be null");
        if (seats.size() < 2 || seats.size() > config.getMaxPlayers()) {
            throw new IllegalArgumentException(
                    "Player count must be between 2 and " + config.getMaxPlayers() + ", got " + seats.size());
        }

        List<PlayerSeat> orderedSeats = seats.stream()
                .sorted(Comparator.comparingInt(PlayerSeat::getSeatIndex))
                .collect(Collectors.toList());

        List<Card> deck = DurakRules.createShuffledDeck(config.getDeckSize(), seed);
        List<PlayerHandState> players = new ArrayList<>(orderedSeats.size());
        for (PlayerSeat seat : orderedSeats) {
            players.add(new PlayerHandState(
                    seat.getId(),
                    seat.getDisplayName(),
                    seat.getSeatIndex(),
                    seat.isBot(),
                    new ArrayList<>(),
                    false,
                    null
            ));
        }

        Card lastDealt = null;
        for (int round = 0; round < TARGET_HAND_SIZE; round++) {
            for (PlayerHandState player : players) {
                if (!deck.isEmpty()) {
                    lastDealt = deck.remove(0);
                    player.getHand().add(lastDealt);
                }
            }
        }

        Card trumpCard;
        if (!deck.isEmpty()) {
            trumpCard = deck.remove(0);
            deck.add(trumpCard);
        } else {
            trumpCard = lastDealt;
        }
        Suit trumpSuit = Objects.requireNonNull(trumpCard, "trumpCard must not be null").getSuit();

        for (PlayerHandState player : players) {
            player.getHand().sort((a, b) -> a.compareWithTrump(b, trumpSuit));
        }

        PlayerId initialAttackerId = DurakRules.determineInitialAttacker(players, trumpSuit);
        GameState state = new GameState(
                seed,
                config,
                trumpSuit,
                trumpCard,
                deck,
                new ArrayList<>(),
                players,
                new ArrayList<>(),
                initialAttackerId,
                null,
                0,
                false,
                new LinkedHashSet<>(),
                1,
                GamePhase.ATTACKING,
                new ArrayList<>(),
                null,
                false,
                new ArrayList<>(),
                new ArrayList<>(),
                0
        );

        PlayerId initialDefenderId = DurakRules.nextActivePlayerAfter(state, initialAttackerId);
        state.setCurrentDefenderId(initialDefenderId);
        state.setDefenderInitialHandSize(state.requirePlayer(initialDefenderId).getHand().size());

        PlayerHandState attackerState = state.requirePlayer(initialAttackerId);
        PlayerHandState defenderState = state.requirePlayer(initialDefenderId);
        recordEvent(
                state,
                "GAME_STARTED",
                initialAttackerId,
                "Trump is " + trumpSuit.getSymbol() + ". " + attackerState.getDisplayName()
                        + " attacks " + defenderState.getDisplayName() + ".",
                trumpCard,
                null
        );
        return state;
    }

    public PlayerObservation getPlayerObservation(GameState state, PlayerId playerId) {
        Objects.requireNonNull(state, "state must not be null");
        Objects.requireNonNull(playerId, "playerId must not be null");
        PlayerHandState viewer = state.requirePlayer(playerId);

        List<PublicPlayerView> publicPlayers = state.getPlayers().stream()
                .map(p -> new PublicPlayerView(
                        p.getPlayerId(),
                        p.getDisplayName(),
                        p.getSeatIndex(),
                        p.isBot(),
                        p.getHand().size(),
                        p.isFinished(),
                        p.getFinishOrder(),
                        state.getPassedPlayers().contains(p.getPlayerId())
                ))
                .collect(Collectors.toList());

        List<GameAction> legalActions = getLegalActions(state, playerId);
        List<GameEvent> events = state.getEventHistory();
        int fromIndex = Math.max(0, events.size() - RECENT_EVENTS_LIMIT);
        List<GameEvent> recentEvents = Collections.unmodifiableList(new ArrayList<>(events.subList(fromIndex, events.size())));

        return new PlayerObservation(
                playerId,
                state.getConfig(),
                state.getPhase(),
                state.getTrumpSuit(),
                state.getTrumpCard(),
                state.getDeck().size(),
                state.getDiscardPile().size(),
                state.getBoutNumber(),
                DurakRules.computeMaxBoutCards(state),
                Collections.unmodifiableList(new ArrayList<>(viewer.getHand())),
                publicPlayers,
                Collections.unmodifiableList(new ArrayList<>(state.getTable())),
                state.getCurrentAttackerId(),
                state.getCurrentDefenderId(),
                state.isDefenderTaking(),
                legalActions,
                recentEvents,
                getGameResult(state)
        );
    }

    public List<GameAction> getLegalActions(GameState state, PlayerId playerId) {
        return Collections.unmodifiableList(new ArrayList<>(DurakRules.computeLegalActions(state, playerId)));
    }

    public GameState applyAction(GameState currentState, PlayerId playerId, GameAction action) {
        Objects.requireNonNull(currentState, "state must not be null");
        Objects.requireNonNull(playerId, "playerId must not be null");
        Objects.requireNonNull(action, "action must not be null");

        DurakRules.validateAction(currentState, playerId, action);
        GameState next = currentState.copy();
        PlayerHandState actor = next.requirePlayer(playerId);

        int seq = next.getActionHistory().size() + 1;
        next.getActionHistory().add(new RecordedAction(seq, playerId, action, Instant.now()));

        ActionType type = action.type();
        switch (type) {
            case ATTACK -> handleAttack(next, actor, action.card());
            case THROW_IN -> handleThrowIn(next, actor, action.card());
            case DEFEND -> handleDefend(next, actor, action.targetAttackIndex(), action.card());
            case TRANSFER -> handleTransfer(next, actor, action.card());
            case TAKE_CARDS -> handleTakeCards(next, actor);
            case PASS -> handlePass(next, actor);
        }

        checkAutoBoutResolution(next);
        return next;
    }

    public GameResult getGameResult(GameState state) {
        boolean finished = state.getPhase() == GamePhase.FINISHED;
        String summary = "";
        if (finished) {
            if (state.isDraw()) {
                summary = "Game ended in a draw — all remaining players emptied their hands together.";
            } else if (state.getLoserId() != null) {
                PlayerHandState loser = state.requirePlayer(state.getLoserId());
                summary = loser.getDisplayName() + " is the Durak.";
            }
        }
        return new GameResult(
                finished,
                state.isDraw(),
                Collections.unmodifiableList(new ArrayList<>(state.getWinnersOrder())),
                state.getLoserId(),
                summary
        );
    }

    public GameState replayGame(GameConfig config, List<PlayerSeat> seats, long seed, List<RecordedAction> actions) {
        GameState state = createGame(config, seats, seed);
        for (RecordedAction recorded : actions) {
            state = applyAction(state, recorded.getPlayerId(), recorded.getAction());
        }
        return state;
    }

    public String serializeState(GameState state) {
        try {
            return objectMapper.writeValueAsString(state);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize GameState", e);
        }
    }

    public GameState deserializeState(String json) {
        try {
            return objectMapper.readValue(json, GameState.class);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Failed to deserialize GameState", e);
        }
    }

    private void handleAttack(GameState state, PlayerHandState actor, Card card) {
        actor.getHand().remove(card);
        int idx = state.getTable().size();
        state.getTable().add(new TablePair(idx, card, null, actor.getPlayerId(), state.getCurrentDefenderId()));
        state.getPassedPlayers().clear();
        state.setPhase(GamePhase.DEFENDING);
        recordEvent(state, "ATTACK", actor.getPlayerId(),
                actor.getDisplayName() + " attacks with " + card + ".", card, null);
    }

    private void handleThrowIn(GameState state, PlayerHandState actor, Card card) {
        actor.getHand().remove(card);
        int idx = state.getTable().size();
        state.getTable().add(new TablePair(idx, card, null, actor.getPlayerId(), state.getCurrentDefenderId()));
        state.getPassedPlayers().clear();
        if (!state.isDefenderTaking()) {
            state.setPhase(GamePhase.DEFENDING);
        }
        recordEvent(state, "THROW_IN", actor.getPlayerId(),
                actor.getDisplayName() + " throws in " + card + ".", card, null);
    }

    private void handleDefend(GameState state, PlayerHandState defender, int targetIndex, Card defenseCard) {
        defender.getHand().remove(defenseCard);
        TablePair existing = state.getTable().get(targetIndex);
        TablePair updated = existing.withDefense(defenseCard);
        state.getTable().set(targetIndex, updated);
        state.getPassedPlayers().clear();
        if (DurakRules.allTablePairsDefended(state)) {
            state.setPhase(GamePhase.ATTACKING);
        }
        recordEvent(state, "DEFEND", defender.getPlayerId(),
                defender.getDisplayName() + " beats " + existing.attackCard() + " with " + defenseCard + ".",
                defenseCard, existing.attackCard());
    }

    private void handleTransfer(GameState state, PlayerHandState defender, Card transferCard) {
        defender.getHand().remove(transferCard);
        PlayerId nextDefenderId = DurakRules.nextActivePlayerAfter(state, defender.getPlayerId());
        PlayerHandState nextDefender = state.requirePlayer(nextDefenderId);

        List<TablePair> updatedTable = new ArrayList<>(state.getTable().size() + 1);
        for (TablePair pair : state.getTable()) {
            updatedTable.add(pair.withDefender(nextDefenderId));
        }
        updatedTable.add(new TablePair(
                updatedTable.size(),
                transferCard,
                null,
                defender.getPlayerId(),
                nextDefenderId
        ));
        state.getTable().clear();
        state.getTable().addAll(updatedTable);

        state.setCurrentAttackerId(defender.getPlayerId());
        state.setCurrentDefenderId(nextDefenderId);
        state.setDefenderInitialHandSize(nextDefender.getHand().size());
        state.getPassedPlayers().clear();
        state.setPhase(GamePhase.DEFENDING);

        recordEvent(state, "TRANSFER", defender.getPlayerId(),
                defender.getDisplayName() + " transfers with " + transferCard + " to " + nextDefender.getDisplayName() + ".",
                transferCard, null);
    }

    private void handleTakeCards(GameState state, PlayerHandState defender) {
        state.setDefenderTaking(true);
        state.getPassedPlayers().clear();
        state.setPhase(GamePhase.DEFENDER_TAKING);
        recordEvent(state, "TAKE_DECLARED", defender.getPlayerId(),
                defender.getDisplayName() + " decides to take the cards.", null, null);
    }

    private void handlePass(GameState state, PlayerHandState actor) {
        state.getPassedPlayers().add(actor.getPlayerId());
        recordEvent(state, "PASS", actor.getPlayerId(),
                actor.getDisplayName() + " passes.", null, null);
    }

    private void checkAutoBoutResolution(GameState state) {
        if (state.getPhase() == GamePhase.FINISHED || state.getTable().isEmpty()) {
            return;
        }

        boolean readyToResolve;
        int maxBoutCards = DurakRules.computeMaxBoutCards(state);
        List<PlayerId> eligibleWithCards = DurakRules.getEligibleThrowInPlayers(state);

        if (state.isDefenderTaking()) {
            boolean capReached = state.getTable().size() >= maxBoutCards;
            boolean allPassed = eligibleWithCards.stream().allMatch(state.getPassedPlayers()::contains);
            readyToResolve = capReached || eligibleWithCards.isEmpty() || allPassed;
        } else if (DurakRules.allTablePairsDefended(state)) {
            boolean capReached = state.getTable().size() >= maxBoutCards;
            boolean allPassed = eligibleWithCards.stream().allMatch(state.getPassedPlayers()::contains);
            boolean defenderOutAndDeckEmpty = state.getDeck().isEmpty()
                    && state.requirePlayer(state.getCurrentDefenderId()).getHand().isEmpty();
            readyToResolve = capReached || eligibleWithCards.isEmpty() || allPassed || defenderOutAndDeckEmpty;
        } else {
            readyToResolve = false;
        }

        if (readyToResolve) {
            resolveBout(state);
        }
    }

    private void resolveBout(GameState state) {
        PlayerId oldAttackerId = state.getCurrentAttackerId();
        PlayerId oldDefenderId = state.getCurrentDefenderId();
        int oldAttackerPos = DurakRules.seatPositionOf(state, oldAttackerId);
        int oldDefenderPos = DurakRules.seatPositionOf(state, oldDefenderId);
        boolean defenderTook = state.isDefenderTaking();

        if (defenderTook) {
            PlayerHandState defender = state.requirePlayer(oldDefenderId);
            for (TablePair pair : state.getTable()) {
                defender.getHand().add(pair.attackCard());
                if (pair.defenseCard() != null) {
                    defender.getHand().add(pair.defenseCard());
                }
            }
            defender.getHand().sort((a, b) -> a.compareWithTrump(b, state.getTrumpSuit()));
            recordEvent(state, "BOUT_TAKEN", oldDefenderId,
                    defender.getDisplayName() + " picked up " + countTableCards(state) + " cards.", null, null);
        } else {
            for (TablePair pair : state.getTable()) {
                state.getDiscardPile().add(pair.attackCard());
                if (pair.defenseCard() != null) {
                    state.getDiscardPile().add(pair.defenseCard());
                }
            }
            recordEvent(state, "BOUT_DEFENDED", oldDefenderId,
                    state.requirePlayer(oldDefenderId).getDisplayName() + " defended successfully (Bito).", null, null);
        }

        state.getTable().clear();
        state.getPassedPlayers().clear();
        state.setDefenderTaking(false);

        replenishHands(state, oldAttackerPos, oldDefenderId, defenderTook);
        markFinishedPlayers(state, oldAttackerPos);

        List<PlayerHandState> remaining = DurakRules.activePlayers(state);
        if (remaining.size() <= 1) {
            finishGame(state, remaining);
            return;
        }

        PlayerId nextAttackerId;
        if (defenderTook) {
            nextAttackerId = findNextActiveAfterSeat(state, oldDefenderPos);
        } else {
            PlayerHandState oldDefender = state.requirePlayer(oldDefenderId);
            if (!oldDefender.isFinished()) {
                nextAttackerId = oldDefenderId;
            } else {
                nextAttackerId = findNextActiveAfterSeat(state, oldDefenderPos);
            }
        }

        PlayerId nextDefenderId = DurakRules.nextActivePlayerAfter(state, nextAttackerId);
        state.setCurrentAttackerId(nextAttackerId);
        state.setCurrentDefenderId(nextDefenderId);
        state.setDefenderInitialHandSize(state.requirePlayer(nextDefenderId).getHand().size());
        state.setBoutNumber(state.getBoutNumber() + 1);
        state.setPhase(GamePhase.ATTACKING);
    }

    private void replenishHands(GameState state, int attackerPos, PlayerId defenderId, boolean defenderTook) {
        if (state.getDeck().isEmpty()) {
            return;
        }
        List<PlayerHandState> players = state.getPlayers();
        int count = players.size();
        List<PlayerHandState> drawOrder = new ArrayList<>(count);
        for (int offset = 0; offset < count; offset++) {
            PlayerHandState candidate = players.get((attackerPos + offset) % count);
            if (!candidate.isFinished() && !candidate.getPlayerId().equals(defenderId)) {
                drawOrder.add(candidate);
            }
        }
        if (!defenderTook) {
            PlayerHandState defender = state.requirePlayer(defenderId);
            if (!defender.isFinished()) {
                drawOrder.add(defender);
            }
        }

        for (PlayerHandState player : drawOrder) {
            while (player.getHand().size() < TARGET_HAND_SIZE && !state.getDeck().isEmpty()) {
                player.getHand().add(state.getDeck().remove(0));
            }
            player.getHand().sort((a, b) -> a.compareWithTrump(b, state.getTrumpSuit()));
        }
    }

    private void markFinishedPlayers(GameState state, int startPos) {
        if (!state.getDeck().isEmpty()) {
            return;
        }
        List<PlayerHandState> players = state.getPlayers();
        int count = players.size();
        for (int offset = 0; offset < count; offset++) {
            PlayerHandState player = players.get((startPos + offset) % count);
            if (!player.isFinished() && player.getHand().isEmpty()) {
                player.setFinished(true);
                int order = state.getWinnersOrder().size() + 1;
                player.setFinishOrder(order);
                state.getWinnersOrder().add(player.getPlayerId());
                recordEvent(state, "PLAYER_OUT", player.getPlayerId(),
                        player.getDisplayName() + " finished in place #" + order + ".", null, null);
            }
        }
    }

    private void finishGame(GameState state, List<PlayerHandState> remaining) {
        state.setPhase(GamePhase.FINISHED);
        state.setCurrentAttackerId(null);
        state.setCurrentDefenderId(null);
        if (remaining.isEmpty()) {
            state.setDraw(true);
            state.setLoserId(null);
            recordEvent(state, "GAME_OVER", null, "Game ended in a draw.", null, null);
        } else {
            PlayerHandState durak = remaining.get(0);
            state.setDraw(false);
            state.setLoserId(durak.getPlayerId());
            recordEvent(state, "GAME_OVER", durak.getPlayerId(),
                    durak.getDisplayName() + " is the Durak!", null, null);
        }
    }

    private PlayerId findNextActiveAfterSeat(GameState state, int seatPos) {
        List<PlayerHandState> players = state.getPlayers();
        int count = players.size();
        for (int offset = 1; offset <= count; offset++) {
            PlayerHandState candidate = players.get((seatPos + offset) % count);
            if (!candidate.isFinished()) {
                return candidate.getPlayerId();
            }
        }
        return null;
    }

    private int countTableCards(GameState state) {
        int total = 0;
        for (TablePair pair : state.getTable()) {
            total += 1;
            if (pair.defenseCard() != null) {
                total += 1;
            }
        }
        return total;
    }

    private void recordEvent(GameState state, String type, PlayerId actorId, String description, Card card, Card targetCard) {
        int seq = state.nextEventSequence();
        state.getEventHistory().add(new GameEvent(seq, type, actorId, description, card, targetCard));
    }
}
