package com.example.durak.application;

import com.example.durak.api.rest.dto.CreateRoomRequest;
import com.example.durak.api.rest.dto.JoinRoomRequest;
import com.example.durak.api.rest.dto.JoinRoomResponse;
import com.example.durak.api.rest.dto.RoomView;
import com.example.durak.engine.actions.GameAction;
import com.example.durak.engine.model.DeckSize;
import com.example.durak.engine.model.GameMode;
import com.example.durak.engine.model.ThrowInRule;
import com.example.durak.engine.state.PlayerObservation;
import com.example.durak.rooms.RoomException;
import com.example.durak.rooms.RoomStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class GameRoomServiceIntegrationTest {

    @Autowired
    private GameRoomService roomService;

    @Test
    void fullRoomLifecycleCreateJoinReconnectStartAndPlay() {
        JoinRoomResponse hostJoin = roomService.createRoom(new CreateRoomRequest(
                "Alice",
                GameMode.THROW_IN,
                DeckSize.THIRTY_SIX,
                2,
                true,
                ThrowInRule.ANY_ACTIVE_PLAYER
        ));

        String roomCode = hostJoin.room().roomCode();
        assertEquals(RoomStatus.LOBBY, hostJoin.room().status());
        assertEquals(1, hostJoin.room().members().size());

        // Second player joins
        JoinRoomResponse guestJoin = roomService.joinRoom(roomCode, new JoinRoomRequest("Bob", null));
        assertEquals(2, guestJoin.room().members().size());

        // Third player rejected because capacity is 2
        assertThrows(RoomException.class,
                () -> roomService.joinRoom(roomCode, new JoinRoomRequest("Charlie", null)));

        // Non-host cannot start
        assertThrows(RoomException.class,
                () -> roomService.startGame(roomCode, guestJoin.sessionToken()));

        // Host starts game
        RoomView started = roomService.startGame(roomCode, hostJoin.sessionToken());
        assertEquals(RoomStatus.IN_GAME, started.status());

        // Each player sees only their own observation
        PlayerObservation aliceObs = roomService.getPlayerObservation(roomCode, hostJoin.sessionToken());
        PlayerObservation bobObs = roomService.getPlayerObservation(roomCode, guestJoin.sessionToken());
        assertEquals(hostJoin.playerId(), aliceObs.getViewerId());
        assertEquals(guestJoin.playerId(), bobObs.getViewerId());
        assertEquals(6, aliceObs.getHand().size());
        assertEquals(6, bobObs.getHand().size());

        // Reconnect using existing token preserves identity
        JoinRoomResponse reconnected = roomService.joinRoom(roomCode, new JoinRoomRequest(null, guestJoin.sessionToken()));
        assertEquals(guestJoin.playerId(), reconnected.playerId());

        // Invalid token rejected
        assertThrows(RoomException.class,
                () -> roomService.getPlayerObservation(roomCode, "invalid-token"));

        // Active attacker submits a legal attack action
        String attackerToken = aliceObs.getCurrentAttackerId().equals(hostJoin.playerId())
                ? hostJoin.sessionToken()
                : guestJoin.sessionToken();
        PlayerObservation attackerObs = attackerToken.equals(hostJoin.sessionToken()) ? aliceObs : bobObs;
        GameAction firstLegal = attackerObs.getLegalActions().get(0);

        PlayerObservation afterAttack = roomService.submitAction(roomCode, attackerToken, firstLegal);
        assertEquals(1, afterAttack.getTable().size());
        assertEquals(5, afterAttack.getHand().size());
    }
}
