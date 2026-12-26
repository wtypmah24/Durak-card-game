package com.example.durak.engine.rules;

import com.example.durak.engine.actions.GameAction;
import com.example.durak.engine.model.ActionType;
import com.example.durak.engine.model.Card;
import com.example.durak.engine.model.DeckSize;
import com.example.durak.engine.model.GameConfig;
import com.example.durak.engine.model.GameMode;
import com.example.durak.engine.model.GamePhase;
import com.example.durak.engine.model.PlayerId;
import com.example.durak.engine.model.Rank;
import com.example.durak.engine.model.Suit;
import com.example.durak.engine.model.TablePair;
import com.example.durak.engine.model.ThrowInRule;
import com.example.durak.engine.state.GameState;
import com.example.durak.engine.state.PlayerHandState;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

public final class DurakRules {

    private DurakRules() {
    }

    public static List<Card> createOrderedDeck(DeckSize deckSize) {
        List<Card> deck = new ArrayList<>(deckSize.getCount());
        int minStrength = deckSize.getLowestRank().getStrength();
        for (Suit suit : Suit.values()) {
            for (Rank rank : Rank.values()) {
                if (rank.getStrength() >= minStrength) {
                    deck.add(Card.of(suit, rank));
                }
            }
        }
        return deck;
    }

    public static List<Card> createShuffledDeck(DeckSize deckSize, long seed) {
        List<Card> deck = createOrderedDeck(deckSize);
        Collections.shuffle(deck, new Random(seed));
        return deck;
    }

    public static boolean canBeat(Card attackCard, Card defenseCard, Suit trumpSuit) {
        return defenseCard.beats(attackCard, trumpSuit);
    }

    public static PlayerId determineInitialAttacker(List<PlayerHandState> players, Suit trumpSuit) {
        PlayerId chosen = players.get(0).getPlayerId();
        int lowestTrumpStrength = Integer.MAX_VALUE;
        for (PlayerHandState player : players) {
            for (Card card : player.getHand()) {
                if (card.getSuit() == trumpSuit && card.getRank().getStrength() < lowestTrumpStrength) {
                    lowestTrumpStrength = card.getRank().getStrength();
                    chosen = player.getPlayerId();
                }
            }
        }
        return chosen;
    }

    public static int computeMaxBoutCards(GameState state) {
        int boutCap = (state.getBoutNumber() == 1 && state.getConfig().isLimitFirstBoutToFive()) ? 5 : 6;
        return Math.min(boutCap, state.getDefenderInitialHandSize());
    }

    public static boolean allTablePairsDefended(GameState state) {
        return !state.getTable().isEmpty() && state.getTable().stream().allMatch(TablePair::isDefended);
    }

    public static boolean hasUndefendedPair(GameState state) {
        return state.getTable().stream().anyMatch(pair -> !pair.isDefended());
    }

    public static Set<Rank> tableRanks(GameState state) {
        Set<Rank> ranks = new HashSet<>();
        for (TablePair pair : state.getTable()) {
            ranks.add(pair.attackCard().getRank());
            if (pair.defenseCard() != null) {
                ranks.add(pair.defenseCard().getRank());
            }
        }
        return ranks;
    }

    public static List<PlayerHandState> activePlayers(GameState state) {
        List<PlayerHandState> active = new ArrayList<>();
        for (PlayerHandState player : state.getPlayers()) {
            if (!player.isFinished()) {
                active.add(player);
            }
        }
        return active;
    }

    public static PlayerId nextActivePlayerAfter(GameState state, PlayerId fromPlayerId) {
        List<PlayerHandState> players = state.getPlayers();
        int startIndex = -1;
        for (int i = 0; i < players.size(); i++) {
            if (players.get(i).getPlayerId().equals(fromPlayerId)) {
                startIndex = i;
                break;
            }
        }
        if (startIndex < 0) {
            throw new IllegalArgumentException("Player not found: " + fromPlayerId);
        }
        int count = players.size();
        for (int offset = 1; offset <= count; offset++) {
            PlayerHandState candidate = players.get((startIndex + offset) % count);
            if (!candidate.isFinished() && !candidate.getPlayerId().equals(fromPlayerId)) {
                return candidate.getPlayerId();
            }
        }
        return null;
    }

    public static PlayerId nextActiveOrSamePlayerFrom(GameState state, int startSeatPos) {
        List<PlayerHandState> players = state.getPlayers();
        int count = players.size();
        for (int offset = 0; offset < count; offset++) {
            PlayerHandState candidate = players.get((startSeatPos + offset) % count);
            if (!candidate.isFinished()) {
                return candidate.getPlayerId();
            }
        }
        return null;
    }

    public static int seatPositionOf(GameState state, PlayerId playerId) {
        List<PlayerHandState> players = state.getPlayers();
        for (int i = 0; i < players.size(); i++) {
            if (players.get(i).getPlayerId().equals(playerId)) {
                return i;
            }
        }
        return -1;
    }

    public static List<PlayerId> getEligibleThrowInPlayers(GameState state) {
        GameConfig config = state.getConfig();
        PlayerId attackerId = state.getCurrentAttackerId();
        PlayerId defenderId = state.getCurrentDefenderId();
        List<PlayerHandState> players = state.getPlayers();
        int attackerPos = seatPositionOf(state, attackerId);
        if (attackerPos < 0) {
            return Collections.emptyList();
        }

        List<PlayerId> eligible = new ArrayList<>();
        if (config.getThrowInRule() == ThrowInRule.NEIGHBORS_ONLY) {
            PlayerHandState attacker = state.requirePlayer(attackerId);
            if (!attacker.isFinished() && !attacker.getHand().isEmpty()) {
                eligible.add(attackerId);
            }
            PlayerId rightNeighbor = nextActivePlayerAfter(state, defenderId);
            if (rightNeighbor != null && !rightNeighbor.equals(attackerId) && !rightNeighbor.equals(defenderId)) {
                PlayerHandState neighborState = state.requirePlayer(rightNeighbor);
                if (!neighborState.isFinished() && !neighborState.getHand().isEmpty()) {
                    eligible.add(rightNeighbor);
                }
            }
            return eligible;
        }

        int count = players.size();
        for (int offset = 0; offset < count; offset++) {
            PlayerHandState candidate = players.get((attackerPos + offset) % count);
            if (!candidate.isFinished()
                    && !candidate.getPlayerId().equals(defenderId)
                    && !candidate.getHand().isEmpty()) {
                eligible.add(candidate.getPlayerId());
            }
        }
        return eligible;
    }

    public static boolean canTransfer(GameState state, PlayerId defenderId, Card card) {
        if (state.getConfig().getMode() != GameMode.TRANSFER) {
            return false;
        }
        if (!defenderId.equals(state.getCurrentDefenderId())) {
            return false;
        }
        if (state.isDefenderTaking() || state.getTable().isEmpty()) {
            return false;
        }
        for (TablePair pair : state.getTable()) {
            if (pair.isDefended()) {
                return false;
            }
            if (pair.attackCard().getRank() != card.getRank()) {
                return false;
            }
        }
        PlayerId nextDefenderId = nextActivePlayerAfter(state, defenderId);
        if (nextDefenderId == null) {
            return false;
        }
        PlayerHandState nextDefender = state.requirePlayer(nextDefenderId);
        int nextAttackCount = state.getTable().size() + 1;
        int boutCap = (state.getBoutNumber() == 1 && state.getConfig().isLimitFirstBoutToFive()) ? 5 : 6;
        return nextDefender.getHand().size() >= nextAttackCount && nextAttackCount <= boutCap;
    }

    public static List<GameAction> computeLegalActions(GameState state, PlayerId playerId) {
        if (state.getPhase() == GamePhase.FINISHED) {
            return Collections.emptyList();
        }
        PlayerHandState player = state.findPlayer(playerId).orElse(null);
        if (player == null || player.isFinished()) {
            return Collections.emptyList();
        }

        List<GameAction> actions = new ArrayList<>();
        boolean isDefender = playerId.equals(state.getCurrentDefenderId());
        boolean isInitialAttacker = playerId.equals(state.getCurrentAttackerId());
        int maxBoutCards = computeMaxBoutCards(state);

        if (state.getTable().isEmpty()) {
            if (isInitialAttacker && maxBoutCards > 0) {
                for (Card card : player.getHand()) {
                    actions.add(GameAction.attack(card));
                }
            }
            return actions;
        }

        if (isDefender && !state.isDefenderTaking()) {
            List<TablePair> table = state.getTable();
            for (TablePair pair : table) {
                if (!pair.isDefended()) {
                    for (Card card : player.getHand()) {
                        if (canBeat(pair.attackCard(), card, state.getTrumpSuit())) {
                            actions.add(GameAction.defend(pair.index(), card));
                        }
                    }
                }
            }
            if (state.getConfig().getMode() == GameMode.TRANSFER) {
                for (Card card : player.getHand()) {
                    if (canTransfer(state, playerId, card)) {
                        actions.add(GameAction.transfer(card));
                    }
                }
            }
            if (hasUndefendedPair(state)) {
                actions.add(GameAction.takeCards());
            }
            return actions;
        }

        if (!isDefender) {
            List<PlayerId> eligible = getEligibleThrowInPlayers(state);
            if (!eligible.contains(playerId)) {
                return Collections.emptyList();
            }

            if (state.getTable().size() < maxBoutCards) {
                Set<Rank> ranks = tableRanks(state);
                for (Card card : player.getHand()) {
                    if (ranks.contains(card.getRank())) {
                        actions.add(GameAction.throwIn(card));
                    }
                }
            }

            boolean canPass = (state.isDefenderTaking() || allTablePairsDefended(state))
                    && !state.getPassedPlayers().contains(playerId);
            if (canPass) {
                actions.add(GameAction.pass());
            }
        }

        return actions;
    }

    public static void validateAction(GameState state, PlayerId playerId, GameAction action) {
        if (state.getPhase() == GamePhase.FINISHED) {
            throw new IllegalActionException("GAME_FINISHED", "Game has already ended.");
        }
        PlayerHandState player = state.findPlayer(playerId)
                .orElseThrow(() -> new IllegalActionException("UNKNOWN_PLAYER", "Player is not in this game."));
        if (player.isFinished()) {
            throw new IllegalActionException("PLAYER_FINISHED", "Player has already exited the game.");
        }
        if (action == null || action.type() == null) {
            throw new IllegalActionException("INVALID_ACTION", "Action must not be null.");
        }

        ActionType type = action.type();
        if (type == ActionType.ATTACK || type == ActionType.THROW_IN || type == ActionType.DEFEND || type == ActionType.TRANSFER) {
            if (action.card() == null || !player.getHand().contains(action.card())) {
                throw new IllegalActionException("CARD_NOT_IN_HAND", "You do not hold the specified card.");
            }
        }

        List<GameAction> legal = computeLegalActions(state, playerId);
        if (!legal.contains(action)) {
            throw new IllegalActionException("ILLEGAL_ACTION", "Action " + action + " is not legal in the current state.");
        }
    }
}
