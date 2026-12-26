package com.example.durak.ai;

import com.example.durak.engine.DurakEngine;
import com.example.durak.engine.actions.GameAction;
import com.example.durak.engine.model.ActionType;
import com.example.durak.engine.model.Card;
import com.example.durak.engine.model.GamePhase;
import com.example.durak.engine.model.PlayerId;
import com.example.durak.engine.model.Suit;
import com.example.durak.engine.state.GameState;
import com.example.durak.engine.state.PlayerHandState;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

public class BotPlayerService {

    private final DurakEngine engine;

    public BotPlayerService(DurakEngine engine) {
        this.engine = engine;
    }

    public Optional<BotMove> chooseNextBotMove(GameState state) {
        if (state == null || state.getPhase() == GamePhase.FINISHED) {
            return Optional.empty();
        }

        // Prioritize defender or initial attacker first, then other eligible bots.
        List<PlayerHandState> orderedCandidates = state.getPlayers().stream()
                .filter(PlayerHandState::isBot)
                .filter(p -> !p.isFinished())
                .sorted((a, b) -> Integer.compare(priority(state, a.getPlayerId()), priority(state, b.getPlayerId())))
                .collect(Collectors.toList());

        for (PlayerHandState bot : orderedCandidates) {
            List<GameAction> legal = engine.getLegalActions(state, bot.getPlayerId());
            if (!legal.isEmpty()) {
                GameAction chosen = selectAction(state, bot, legal);
                return Optional.of(new BotMove(bot.getPlayerId(), chosen));
            }
        }
        return Optional.empty();
    }

    private int priority(GameState state, PlayerId playerId) {
        if (playerId.equals(state.getCurrentDefenderId())) return 0;
        if (playerId.equals(state.getCurrentAttackerId())) return 1;
        return 2;
    }

    private GameAction selectAction(GameState state, PlayerHandState bot, List<GameAction> legal) {
        Suit trump = state.getTrumpSuit();
        boolean endgame = state.getDeck().isEmpty();

        // 1. In Perevodnoy, transfer with a non-trump if available (or trump only in endgame)
        List<GameAction> transfers = legal.stream()
                .filter(a -> a.type() == ActionType.TRANSFER)
                .filter(a -> endgame || a.card().getSuit() != trump)
                .sorted((a, b) -> a.card().compareWithTrump(b.card(), trump))
                .collect(Collectors.toList());
        if (!transfers.isEmpty()) {
            return transfers.get(0);
        }

        // 2. Attack or defend with lowest valid card (preferring non-trumps)
        List<GameAction> primary = legal.stream()
                .filter(a -> a.type() == ActionType.ATTACK || a.type() == ActionType.DEFEND)
                .sorted((a, b) -> a.card().compareWithTrump(b.card(), trump))
                .collect(Collectors.toList());
        if (!primary.isEmpty()) {
            GameAction best = primary.get(0);
            // If defending against a low card with a high trump early game, consider taking if hand is small
            if (best.type() == ActionType.DEFEND
                    && !endgame
                    && best.card().getSuit() == trump
                    && best.card().getRank().getStrength() >= 12
                    && state.getDeck().size() > 10
                    && bot.getHand().size() <= 3) {
                for (GameAction a : legal) {
                    if (a.type() == ActionType.TAKE_CARDS) {
                        return a;
                    }
                }
            }
            return best;
        }

        // 3. Throw in non-trump cards (or any card in endgame, avoiding dumping high trumps while defender takes)
        List<GameAction> throwIns = legal.stream()
                .filter(a -> a.type() == ActionType.THROW_IN)
                .filter(a -> {
                    Card c = a.card();
                    if (c.getSuit() != trump) return true;
                    return endgame && c.getRank().getStrength() <= 10;
                })
                .sorted((a, b) -> a.card().compareWithTrump(b.card(), trump))
                .collect(Collectors.toList());
        if (!throwIns.isEmpty()) {
            return throwIns.get(0);
        }

        // 4. Pass when allowed, otherwise take
        for (GameAction a : legal) {
            if (a.type() == ActionType.PASS) {
                return a;
            }
        }
        return legal.get(0);
    }

    public static final class BotMove {
        private final PlayerId botId;
        private final GameAction action;

        public BotMove(PlayerId botId, GameAction action) {
            this.botId = botId;
            this.action = action;
        }

        public PlayerId getBotId() {
            return botId;
        }

        public GameAction getAction() {
            return action;
        }

        public PlayerId botId() {
            return botId;
        }

        public GameAction action() {
            return action;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof BotMove other)) return false;
            return java.util.Objects.equals(botId, other.botId)
                    && java.util.Objects.equals(action, other.action);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(botId, action);
        }

        @Override
        public String toString() {
            return "BotMove[botId=" + botId + ", action=" + action + "]";
        }
    }
}
