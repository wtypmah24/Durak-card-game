package com.example.durak.engine;

import com.example.durak.engine.actions.GameAction;
import com.example.durak.engine.model.Card;
import com.example.durak.engine.model.DeckSize;
import com.example.durak.engine.model.GameConfig;
import com.example.durak.engine.model.GameMode;
import com.example.durak.engine.model.GamePhase;
import com.example.durak.engine.model.PlayerId;
import com.example.durak.engine.model.PlayerSeat;
import com.example.durak.engine.model.Rank;
import com.example.durak.engine.model.Suit;
import com.example.durak.engine.model.ThrowInRule;
import com.example.durak.engine.rules.DurakRules;
import com.example.durak.engine.rules.IllegalActionException;
import com.example.durak.engine.simulation.SimulationHarness;
import com.example.durak.engine.state.GameResult;
import com.example.durak.engine.state.GameState;
import com.example.durak.engine.state.PlayerHandState;
import com.example.durak.engine.state.PlayerObservation;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class DurakEngineTest {

    private DurakEngine engine;
    private ObjectMapper mapper;

    @BeforeEach
    void setUp() {
        engine = new DurakEngine();
        mapper = DurakEngine.createObjectMapper();
    }

    private List<PlayerSeat> seats(int count) {
        return java.util.stream.IntStream.range(0, count)
                .mapToObj(i -> new PlayerSeat(PlayerId.of("p" + (i + 1)), "Player " + (i + 1), i, false))
                .collect(Collectors.toList());
    }

    @Test
    void createGameIsDeterministicForSameSeed() {
        GameConfig config = GameConfig.defaults();
        GameState s1 = engine.createGame(config, seats(3), 42L);
        GameState s2 = engine.createGame(config, seats(3), 42L);

        assertEquals(s1.getTrumpSuit(), s2.getTrumpSuit());
        assertEquals(s1.getTrumpCard(), s2.getTrumpCard());
        assertEquals(s1.getCurrentAttackerId(), s2.getCurrentAttackerId());
        assertEquals(s1.getCurrentDefenderId(), s2.getCurrentDefenderId());
        assertEquals(s1.getDeck(), s2.getDeck());
        for (int i = 0; i < 3; i++) {
            assertEquals(s1.getPlayers().get(i).getHand(), s2.getPlayers().get(i).getHand());
        }
        SimulationHarness.verifyCardConservation(s1);
    }

    @Test
    void sixPlayersWith36CardDeckDealsAllCardsCleanly() {
        GameConfig config = new GameConfig(GameMode.THROW_IN, DeckSize.THIRTY_SIX, 6, true, ThrowInRule.ANY_ACTIVE_PLAYER);
        GameState state = engine.createGame(config, seats(6), 99L);

        assertEquals(0, state.getDeck().size());
        assertNotNull(state.getTrumpCard());
        assertNotNull(state.getTrumpSuit());
        for (PlayerHandState p : state.getPlayers()) {
            assertEquals(6, p.getHand().size());
        }
        SimulationHarness.verifyCardConservation(state);
    }

    @Test
    void cardBeatingRespectsSuitAndTrump() {
        Card sevenClubs = Card.of(Suit.CLUBS, Rank.SEVEN);
        Card nineClubs = Card.of(Suit.CLUBS, Rank.NINE);
        Card aceDiamonds = Card.of(Suit.DIAMONDS, Rank.ACE);
        Card sixSpades = Card.of(Suit.SPADES, Rank.SIX);
        Card sevenSpades = Card.of(Suit.SPADES, Rank.SEVEN);

        assertTrue(DurakRules.canBeat(sevenClubs, nineClubs, Suit.SPADES));
        assertFalse(DurakRules.canBeat(nineClubs, sevenClubs, Suit.SPADES));
        assertFalse(DurakRules.canBeat(sevenClubs, aceDiamonds, Suit.SPADES));
        assertTrue(DurakRules.canBeat(aceDiamonds, sixSpades, Suit.SPADES));
        assertFalse(DurakRules.canBeat(sevenSpades, sixSpades, Suit.SPADES));
        assertTrue(DurakRules.canBeat(sixSpades, sevenSpades, Suit.SPADES));
    }

    @Test
    void rejectsIllegalActionsAndOutOfTurnMoves() {
        GameConfig config = GameConfig.defaults();
        GameState state = engine.createGame(config, seats(3), 12345L);
        PlayerId attacker = state.getCurrentAttackerId();
        PlayerId defender = state.getCurrentDefenderId();

        // Defender cannot attack on empty table
        Card defenderCard = state.requirePlayer(defender).getHand().get(0);
        assertThrows(IllegalActionException.class,
                () -> engine.applyAction(state, defender, GameAction.attack(defenderCard)));

        // Attacker cannot play a card they do not own
        assertThrows(IllegalActionException.class,
                () -> engine.applyAction(state, attacker, GameAction.attack(defenderCard)));

        // Attacker cannot pass on an empty table
        assertThrows(IllegalActionException.class,
                () -> engine.applyAction(state, attacker, GameAction.pass()));
    }

    @Test
    void perevodnoyTransferMovesDefenseClockwise() {
        GameConfig config = new GameConfig(GameMode.TRANSFER, DeckSize.THIRTY_SIX, 3, true, ThrowInRule.ANY_ACTIVE_PLAYER);
        List<PlayerHandState> players = List.of(
                new PlayerHandState(PlayerId.of("p1"), "P1", 0, false,
                        List.of(Card.of(Suit.CLUBS, Rank.SEVEN), Card.of(Suit.HEARTS, Rank.NINE)), false, null),
                new PlayerHandState(PlayerId.of("p2"), "P2", 1, false,
                        List.of(Card.of(Suit.DIAMONDS, Rank.SEVEN), Card.of(Suit.CLUBS, Rank.ACE)), false, null),
                new PlayerHandState(PlayerId.of("p3"), "P3", 2, false,
                        List.of(Card.of(Suit.SPADES, Rank.KING), Card.of(Suit.HEARTS, Rank.KING)), false, null)
        );

        GameState state = new GameState(
                1L,
                config,
                Suit.SPADES,
                Card.of(Suit.SPADES, Rank.SIX),
                List.of(Card.of(Suit.HEARTS, Rank.TEN), Card.of(Suit.SPADES, Rank.SIX)),
                List.of(),
                players,
                List.of(),
                PlayerId.of("p1"),
                PlayerId.of("p2"),
                2,
                false,
                new LinkedHashSet<>(),
                1,
                GamePhase.ATTACKING,
                List.of(),
                null,
                false,
                List.of(),
                List.of(),
                0
        );

        state = engine.applyAction(state, PlayerId.of("p1"), GameAction.attack(Card.of(Suit.CLUBS, Rank.SEVEN)));
        state = engine.applyAction(state, PlayerId.of("p2"), GameAction.transfer(Card.of(Suit.DIAMONDS, Rank.SEVEN)));

        assertEquals(PlayerId.of("p3"), state.getCurrentDefenderId());
        assertEquals(PlayerId.of("p2"), state.getCurrentAttackerId());
        assertEquals(2, state.getTable().size());
        assertEquals(2, state.getDefenderInitialHandSize());

        // Now p3 cannot transfer if p1 only has 1 card left and transfer would require 3 cards!
        assertFalse(DurakRules.canTransfer(state, PlayerId.of("p3"), Card.of(Suit.HEARTS, Rank.SEVEN)));
    }

    @Test
    void defenderTakingGivesThrowInChanceAndSkipsDefenderNextTurn() {
        GameConfig config = new GameConfig(GameMode.THROW_IN, DeckSize.THIRTY_SIX, 3, true, ThrowInRule.ANY_ACTIVE_PLAYER);
        List<PlayerHandState> players = List.of(
                new PlayerHandState(PlayerId.of("p1"), "P1", 0, false,
                        List.of(Card.of(Suit.CLUBS, Rank.SEVEN), Card.of(Suit.DIAMONDS, Rank.SEVEN), Card.of(Suit.HEARTS, Rank.EIGHT)), false, null),
                new PlayerHandState(PlayerId.of("p2"), "P2", 1, false,
                        List.of(Card.of(Suit.HEARTS, Rank.SIX), Card.of(Suit.CLUBS, Rank.SIX)), false, null),
                new PlayerHandState(PlayerId.of("p3"), "P3", 2, false,
                        List.of(Card.of(Suit.SPADES, Rank.SEVEN), Card.of(Suit.HEARTS, Rank.ACE)), false, null)
        );

        GameState state = new GameState(
                1L,
                config,
                Suit.SPADES,
                Card.of(Suit.SPADES, Rank.SIX),
                List.of(Card.of(Suit.DIAMONDS, Rank.KING), Card.of(Suit.DIAMONDS, Rank.ACE), Card.of(Suit.SPADES, Rank.SIX)),
                List.of(),
                players,
                List.of(),
                PlayerId.of("p1"),
                PlayerId.of("p2"),
                2,
                false,
                new LinkedHashSet<>(),
                1,
                GamePhase.ATTACKING,
                List.of(),
                null,
                false,
                List.of(),
                List.of(),
                0
        );

        state = engine.applyAction(state, PlayerId.of("p1"), GameAction.attack(Card.of(Suit.CLUBS, Rank.SEVEN)));
        state = engine.applyAction(state, PlayerId.of("p2"), GameAction.takeCards());
        assertTrue(state.isDefenderTaking());
        assertEquals(GamePhase.DEFENDER_TAKING, state.getPhase());

        // P1 throws in matching 7♦ (up to max 2 cards because defender started with 2 cards!)
        state = engine.applyAction(state, PlayerId.of("p1"), GameAction.throwIn(Card.of(Suit.DIAMONDS, Rank.SEVEN)));

        // Cap of 2 reached -> bout resolved automatically, P2 took both 7s (now 4 cards), P3 becomes next attacker!
        assertEquals(4, state.requirePlayer(PlayerId.of("p2")).getHand().size());
        assertEquals(PlayerId.of("p3"), state.getCurrentAttackerId());
        assertEquals(PlayerId.of("p1"), state.getCurrentDefenderId());
    }

    @Test
    void observationNeverExposesOtherPlayersCardsOrDeckOrder() throws Exception {
        GameConfig config = GameConfig.defaults();
        GameState state = engine.createGame(config, seats(3), 777L);

        PlayerObservation obs = engine.getPlayerObservation(state, PlayerId.of("p1"));
        String json = mapper.writeValueAsString(obs);

        assertEquals(6, obs.getHand().size());
        // No card from p2 or p3 or deck should appear in p1's serialized observation JSON
        Set<Card> hiddenCards = new LinkedHashSet<>();
        hiddenCards.addAll(state.requirePlayer(PlayerId.of("p2")).getHand());
        hiddenCards.addAll(state.requirePlayer(PlayerId.of("p3")).getHand());
        for (int i = 0; i < state.getDeck().size() - 1; i++) {
            // last card of deck is trumpCard, which IS public
            hiddenCards.add(state.getDeck().get(i));
        }
        for (Card hidden : hiddenCards) {
            assertFalse(json.contains("\"" + hidden.getId() + "\""),
                    "Hidden card leaked in observation JSON: " + hidden.getId());
        }
    }

    @Test
    void serializationAndReplayProduceIdenticalFinalState() {
        GameConfig config = new GameConfig(GameMode.TRANSFER, DeckSize.THIRTY_SIX, 4, true, ThrowInRule.ANY_ACTIVE_PLAYER);
        SimulationHarness harness = new SimulationHarness(engine);
        GameState finished = harness.runDeterministicBotGame(config, 4, 2026L, 2000);

        assertEquals(GamePhase.FINISHED, finished.getPhase());
        String serialized = engine.serializeState(finished);
        GameState deserialized = engine.deserializeState(serialized);
        assertEquals(finished.getLoserId(), deserialized.getLoserId());
        assertEquals(finished.getWinnersOrder(), deserialized.getWinnersOrder());
        assertEquals(finished.getDiscardPile(), deserialized.getDiscardPile());

        List<PlayerSeat> botSeats = List.of(
                new PlayerSeat(PlayerId.of("bot-1"), "Bot 1", 0, true),
                new PlayerSeat(PlayerId.of("bot-2"), "Bot 2", 1, true),
                new PlayerSeat(PlayerId.of("bot-3"), "Bot 3", 2, true),
                new PlayerSeat(PlayerId.of("bot-4"), "Bot 4", 3, true)
        );
        GameState replayed = engine.replayGame(config, botSeats, 2026L, finished.getActionHistory());
        assertEquals(finished.getPhase(), replayed.getPhase());
        assertEquals(finished.getLoserId(), replayed.getLoserId());
        assertEquals(finished.getWinnersOrder(), replayed.getWinnersOrder());
        assertEquals(finished.getBoutNumber(), replayed.getBoutNumber());
    }

    @Test
    void simulationCompletesCleanlyAcrossModesDeckSizesAndPlayerCounts() {
        SimulationHarness harness = new SimulationHarness(engine);
        for (GameMode mode : GameMode.values()) {
            for (DeckSize deckSize : DeckSize.values()) {
                for (int players : List.of(2, 4, 6)) {
                    GameConfig config = new GameConfig(mode, deckSize, players, true, ThrowInRule.ANY_ACTIVE_PLAYER);
                    GameState resultState = harness.runDeterministicBotGame(config, players, 100L + players, 4000);
                    GameResult result = engine.getGameResult(resultState);
                    assertTrue(result.isFinished(),
                            "Expected finished game for " + mode + " " + deckSize + " " + players + "p");
                    if (!result.isDraw()) {
                        assertNotNull(result.getLoserId());
                    }
                    SimulationHarness.verifyCardConservation(resultState);
                }
            }
        }
    }
}
