package com.example.durak.engine.simulation;

import com.example.durak.engine.DurakEngine;
import com.example.durak.engine.actions.GameAction;
import com.example.durak.engine.model.ActionType;
import com.example.durak.engine.model.Card;
import com.example.durak.engine.model.GameConfig;
import com.example.durak.engine.model.GamePhase;
import com.example.durak.engine.model.PlayerId;
import com.example.durak.engine.model.PlayerSeat;
import com.example.durak.engine.model.Suit;
import com.example.durak.engine.state.GameResult;
import com.example.durak.engine.state.GameState;
import com.example.durak.engine.state.PlayerHandState;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public final class SimulationHarness {

    private final DurakEngine engine;

    public SimulationHarness(DurakEngine engine) {
        this.engine = engine;
    }

    public GameState runDeterministicBotGame(GameConfig config, int playerCount, long seed, int maxSteps) {
        List<PlayerSeat> seats = new ArrayList<>(playerCount);
        for (int i = 0; i < playerCount; i++) {
            seats.add(new PlayerSeat(PlayerId.of("bot-" + (i + 1)), "Bot " + (i + 1), i, true));
        }

        GameState state = engine.createGame(config, seats, seed);
        verifyCardConservation(state);

        int steps = 0;
        while (state.getPhase() != GamePhase.FINISHED && steps < maxSteps) {
            boolean acted = false;
            for (PlayerHandState player : state.getPlayers()) {
                List<GameAction> legal = engine.getLegalActions(state, player.getPlayerId());
                if (!legal.isEmpty()) {
                    GameAction chosen = pickSmartAction(state, legal);
                    state = engine.applyAction(state, player.getPlayerId(), chosen);
                    verifyCardConservation(state);
                    acted = true;
                    steps++;
                    break;
                }
            }
            if (!acted) {
                throw new IllegalStateException("Stalled simulation with no legal actions at step " + steps);
            }
        }
        return state;
    }

    public GameAction pickSmartAction(GameState state, List<GameAction> legal) {
        Suit trump = state.getTrumpSuit();
        // Prefer attacking/throwing-in/defending with lowest non-trump card before passing or taking.
        List<GameAction> cardMoves = legal.stream()
                .filter(a -> a.type() == ActionType.ATTACK
                        || a.type() == ActionType.DEFEND
                        || a.type() == ActionType.TRANSFER)
                .sorted((a, b) -> a.card().compareWithTrump(b.card(), trump))
                .collect(Collectors.toList());
        if (!cardMoves.isEmpty()) {
            return cardMoves.get(0);
        }

        // Throw in only non-trumps when deck still has cards, or any card in endgame.
        List<GameAction> throwIns = legal.stream()
                .filter(a -> a.type() == ActionType.THROW_IN)
                .filter(a -> state.getDeck().isEmpty() || a.card().getSuit() != trump)
                .sorted((a, b) -> a.card().compareWithTrump(b.card(), trump))
                .collect(Collectors.toList());
        if (!throwIns.isEmpty()) {
            return throwIns.get(0);
        }

        for (GameAction action : legal) {
            if (action.type() == ActionType.PASS) {
                return action;
            }
        }
        return legal.get(0);
    }

    public static void verifyCardConservation(GameState state) {
        Set<Card> seen = new HashSet<>();
        int count = 0;

        for (Card c : state.getDeck()) {
            if (!seen.add(c)) {
                throw new IllegalStateException("Duplicate card in deck: " + c);
            }
            count++;
        }
        for (Card c : state.getDiscardPile()) {
            if (!seen.add(c)) {
                throw new IllegalStateException("Duplicate card in discardPile: " + c);
            }
            count++;
        }
        for (PlayerHandState p : state.getPlayers()) {
            for (Card c : p.getHand()) {
                if (!seen.add(c)) {
                    throw new IllegalStateException("Duplicate card in player hand: " + c);
                }
                count++;
            }
        }
        for (var pair : state.getTable()) {
            if (!seen.add(pair.attackCard())) {
                throw new IllegalStateException("Duplicate attack card on table: " + pair.attackCard());
            }
            count++;
            if (pair.defenseCard() != null) {
                if (!seen.add(pair.defenseCard())) {
                    throw new IllegalStateException("Duplicate defense card on table: " + pair.defenseCard());
                }
                count++;
            }
        }

        int expected = state.getConfig().getDeckSize().getCount();
        if (count != expected) {
            throw new IllegalStateException("Card conservation violated: expected " + expected + ", found " + count);
        }
    }

    public GameResult getResult(GameState state) {
        return engine.getGameResult(state);
    }
}
