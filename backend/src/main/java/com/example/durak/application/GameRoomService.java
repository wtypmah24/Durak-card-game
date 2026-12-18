package com.example.durak.application;

import com.example.durak.ai.BotPlayerService;
import com.example.durak.api.rest.dto.CreateRoomRequest;
import com.example.durak.api.rest.dto.JoinRoomRequest;
import com.example.durak.api.rest.dto.JoinRoomResponse;
import com.example.durak.api.rest.dto.PublicRoomMember;
import com.example.durak.api.rest.dto.RoomView;
import com.example.durak.api.rest.dto.UpdateConfigRequest;
import com.example.durak.api.websocket.GameWebSocketSessionRegistry;
import com.example.durak.api.websocket.WsServerMessage;
import com.example.durak.engine.DurakEngine;
import com.example.durak.engine.actions.GameAction;
import com.example.durak.engine.model.GameConfig;
import com.example.durak.engine.model.GamePhase;
import com.example.durak.engine.model.PlayerId;
import com.example.durak.engine.model.PlayerSeat;
import com.example.durak.engine.rules.IllegalActionException;
import com.example.durak.engine.state.GameState;
import com.example.durak.engine.state.PlayerObservation;
import com.example.durak.players.PlayerIdentityService;
import com.example.durak.players.PlayerSession;
import com.example.durak.rooms.Room;
import com.example.durak.rooms.RoomException;
import com.example.durak.rooms.RoomRepository;
import com.example.durak.rooms.RoomStatus;
import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

@Service
public class GameRoomService {

    private static final String CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    private final RoomRepository roomRepository;
    private final PlayerIdentityService identityService;
    private final DurakEngine engine;
    private final BotPlayerService botService;
    private final GameWebSocketSessionRegistry sessionRegistry;
    private final long botTurnDelayMs;
    private final SecureRandom random = new SecureRandom();
    private final ScheduledExecutorService botExecutor = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "durak-bot-scheduler");
        t.setDaemon(true);
        return t;
    });

    public GameRoomService(
            RoomRepository roomRepository,
            PlayerIdentityService identityService,
            DurakEngine engine,
            BotPlayerService botService,
            GameWebSocketSessionRegistry sessionRegistry,
            @Value("${durak.bot-turn-delay-ms:650}") long botTurnDelayMs) {
        this.roomRepository = roomRepository;
        this.identityService = identityService;
        this.engine = engine;
        this.botService = botService;
        this.sessionRegistry = sessionRegistry;
        this.botTurnDelayMs = botTurnDelayMs;
    }

    @PreDestroy
    public void shutdown() {
        botExecutor.shutdownNow();
    }

    public JoinRoomResponse createRoom(CreateRoomRequest request) {
        PlayerSession hostSession;
        try {
            hostSession = identityService.createHumanSession(request.displayName());
        } catch (IllegalArgumentException e) {
            throw new RoomException(HttpStatus.BAD_REQUEST, "INVALID_NAME", e.getMessage());
        }

        GameConfig config = new GameConfig(
                request.mode(),
                request.deckSize(),
                request.maxPlayers(),
                request.limitFirstBoutToFive(),
                request.throwInRule()
        );

        String code = generateUniqueRoomCode();
        Room room = new Room(code, hostSession.getPlayerId(), config);
        room.getMembers().add(hostSession);
        roomRepository.save(room);

        return new JoinRoomResponse(toRoomView(room), hostSession.getPlayerId(), hostSession.getSessionToken());
    }

    public JoinRoomResponse joinRoom(String roomCode, JoinRoomRequest request) {
        Room room = requireRoom(roomCode);
        room.getLock().lock();
        try {
            if (request != null && request.sessionToken() != null && !request.sessionToken().isBlank()) {
                Optional<PlayerSession> existing = findMemberByToken(room, request.sessionToken());
                if (existing.isPresent()) {
                    PlayerSession session = existing.get();
                    session.setConnected(true);
                    RoomView view = toRoomView(room);
                    sessionRegistry.broadcastToRoom(room.getRoomCode(), WsServerMessage.roomUpdated(view));
                    return new JoinRoomResponse(view, session.getPlayerId(), session.getSessionToken());
                }
            }

            if (room.getStatus() != RoomStatus.LOBBY) {
                throw new RoomException(HttpStatus.CONFLICT, "GAME_ALREADY_STARTED",
                        "Cannot join a room after the game has started.");
            }
            if (room.getMembers().size() >= room.getConfig().getMaxPlayers()) {
                throw new RoomException(HttpStatus.CONFLICT, "ROOM_FULL", "This room has reached maximum capacity.");
            }

            String displayName = request != null ? request.displayName() : null;
            PlayerSession newSession;
            try {
                newSession = identityService.createHumanSession(displayName);
            } catch (IllegalArgumentException e) {
                throw new RoomException(HttpStatus.BAD_REQUEST, "INVALID_NAME", e.getMessage());
            }

            boolean duplicateName = room.getMembers().stream()
                    .anyMatch(m -> m.getDisplayName().equalsIgnoreCase(newSession.getDisplayName()));
            if (duplicateName) {
                throw new RoomException(HttpStatus.CONFLICT, "NAME_TAKEN",
                        "A player with that display name is already in the room.");
            }

            room.getMembers().add(newSession);
            RoomView view = toRoomView(room);
            sessionRegistry.broadcastToRoom(room.getRoomCode(), WsServerMessage.roomUpdated(view));
            return new JoinRoomResponse(view, newSession.getPlayerId(), newSession.getSessionToken());
        } finally {
            room.getLock().unlock();
        }
    }

    public RoomView getRoomView(String roomCode) {
        Room room = requireRoom(roomCode);
        room.getLock().lock();
        try {
            return toRoomView(room);
        } finally {
            room.getLock().unlock();
        }
    }

    public RoomView updateConfig(String roomCode, String token, UpdateConfigRequest request) {
        Room room = requireRoom(roomCode);
        room.getLock().lock();
        try {
            PlayerSession caller = requireMemberByToken(room, token);
            requireHost(room, caller);
            if (room.getStatus() != RoomStatus.LOBBY) {
                throw new RoomException(HttpStatus.CONFLICT, "INVALID_STATUS",
                        "Rules can only be modified while in the lobby.");
            }
            if (request.maxPlayers() < room.getMembers().size()) {
                throw new RoomException(HttpStatus.CONFLICT, "TOO_MANY_PLAYERS",
                        "Max players cannot be less than current player count.");
            }
            room.setConfig(new GameConfig(
                    request.mode(),
                    request.deckSize(),
                    request.maxPlayers(),
                    request.limitFirstBoutToFive(),
                    request.throwInRule()
            ));
            RoomView view = toRoomView(room);
            sessionRegistry.broadcastToRoom(room.getRoomCode(), WsServerMessage.roomUpdated(view));
            return view;
        } finally {
            room.getLock().unlock();
        }
    }

    public RoomView addBot(String roomCode, String token) {
        Room room = requireRoom(roomCode);
        room.getLock().lock();
        try {
            PlayerSession caller = requireMemberByToken(room, token);
            requireHost(room, caller);
            if (room.getStatus() != RoomStatus.LOBBY) {
                throw new RoomException(HttpStatus.CONFLICT, "INVALID_STATUS",
                        "Bots can only be added in the lobby.");
            }
            if (room.getMembers().size() >= room.getConfig().getMaxPlayers()) {
                throw new RoomException(HttpStatus.CONFLICT, "ROOM_FULL", "Room is already full.");
            }
            int botIndex = (int) room.getMembers().stream().filter(PlayerSession::isBot).count() + 1;
            room.getMembers().add(identityService.createBotSession(botIndex));
            RoomView view = toRoomView(room);
            sessionRegistry.broadcastToRoom(room.getRoomCode(), WsServerMessage.roomUpdated(view));
            return view;
        } finally {
            room.getLock().unlock();
        }
    }

    public RoomView startGame(String roomCode, String token) {
        Room room = requireRoom(roomCode);
        room.getLock().lock();
        try {
            PlayerSession caller = requireMemberByToken(room, token);
            requireHost(room, caller);
            if (room.getStatus() != RoomStatus.LOBBY) {
                throw new RoomException(HttpStatus.CONFLICT, "GAME_ALREADY_STARTED", "Game is already in progress.");
            }
            if (room.getMembers().size() < 2) {
                throw new RoomException(HttpStatus.CONFLICT, "NOT_ENOUGH_PLAYERS",
                        "At least 2 players are required to start a Durak match.");
            }

            List<PlayerSeat> seats = new ArrayList<>(room.getMembers().size());
            for (int i = 0; i < room.getMembers().size(); i++) {
                PlayerSession m = room.getMembers().get(i);
                seats.add(new PlayerSeat(m.getPlayerId(), m.getDisplayName(), i, m.isBot()));
            }

            long seed = random.nextLong();
            GameState gameState = engine.createGame(room.getConfig(), seats, seed);
            room.setGameState(gameState);
            room.setStatus(RoomStatus.IN_GAME);

            RoomView view = toRoomView(room);
            sessionRegistry.broadcastToRoom(room.getRoomCode(), WsServerMessage.roomUpdated(view));
            broadcastAllObservations(room);
            scheduleBotMoveIfNeeded(room.getRoomCode());
            return view;
        } finally {
            room.getLock().unlock();
        }
    }

    public RoomView rematch(String roomCode, String token) {
        Room room = requireRoom(roomCode);
        room.getLock().lock();
        try {
            PlayerSession caller = requireMemberByToken(room, token);
            requireHost(room, caller);
            room.setGameState(null);
            room.setStatus(RoomStatus.LOBBY);
            RoomView view = toRoomView(room);
            sessionRegistry.broadcastToRoom(room.getRoomCode(), WsServerMessage.roomUpdated(view));
            return view;
        } finally {
            room.getLock().unlock();
        }
    }

    public RoomView leaveRoom(String roomCode, String token) {
        Room room = requireRoom(roomCode);
        room.getLock().lock();
        try {
            PlayerSession caller = requireMemberByToken(room, token);
            if (room.getStatus() == RoomStatus.LOBBY) {
                room.getMembers().removeIf(m -> m.getPlayerId().equals(caller.getPlayerId()));
                boolean anyHumansLeft = room.getMembers().stream().anyMatch(m -> !m.isBot());
                if (!anyHumansLeft) {
                    roomRepository.deleteByCode(room.getRoomCode());
                    return new RoomView(room.getRoomCode(), RoomStatus.FINISHED, null, room.getConfig(), List.of());
                }
                if (caller.getPlayerId().equals(room.getHostPlayerId())) {
                    room.getMembers().stream()
                            .filter(m -> !m.isBot())
                            .findFirst()
                            .ifPresent(nextHost -> room.setHostPlayerId(nextHost.getPlayerId()));
                }
                RoomView view = toRoomView(room);
                sessionRegistry.broadcastToRoom(room.getRoomCode(), WsServerMessage.roomUpdated(view));
                return view;
            } else {
                caller.setConnected(false);
                RoomView view = toRoomView(room);
                sessionRegistry.broadcastToRoom(room.getRoomCode(), WsServerMessage.roomUpdated(view));
                return view;
            }
        } finally {
            room.getLock().unlock();
        }
    }

    public PlayerObservation getPlayerObservation(String roomCode, String token) {
        Room room = requireRoom(roomCode);
        room.getLock().lock();
        try {
            PlayerSession caller = requireMemberByToken(room, token);
            if (room.getGameState() == null) {
                throw new RoomException(HttpStatus.CONFLICT, "GAME_NOT_STARTED", "The game has not started yet.");
            }
            return engine.getPlayerObservation(room.getGameState(), caller.getPlayerId());
        } finally {
            room.getLock().unlock();
        }
    }

    public PlayerObservation submitAction(String roomCode, String token, GameAction action) {
        Room room = requireRoom(roomCode);
        room.getLock().lock();
        try {
            PlayerSession caller = requireMemberByToken(room, token);
            if (room.getGameState() == null || room.getStatus() == RoomStatus.LOBBY) {
                throw new RoomException(HttpStatus.CONFLICT, "GAME_NOT_STARTED", "The game has not started yet.");
            }
            GameState updated;
            try {
                updated = engine.applyAction(room.getGameState(), caller.getPlayerId(), action);
            } catch (IllegalActionException e) {
                throw new RoomException(HttpStatus.BAD_REQUEST, e.getCode(), e.getMessage());
            }

            room.setGameState(updated);
            if (updated.getPhase() == GamePhase.FINISHED) {
                room.setStatus(RoomStatus.FINISHED);
                sessionRegistry.broadcastToRoom(room.getRoomCode(), WsServerMessage.roomUpdated(toRoomView(room)));
            }

            broadcastAllObservations(room);
            scheduleBotMoveIfNeeded(room.getRoomCode());
            return engine.getPlayerObservation(updated, caller.getPlayerId());
        } finally {
            room.getLock().unlock();
        }
    }

    public PlayerSession authenticateSocket(String roomCode, String token) {
        Room room = requireRoom(roomCode);
        room.getLock().lock();
        try {
            PlayerSession session = requireMemberByToken(room, token);
            session.setConnected(true);
            return session;
        } finally {
            room.getLock().unlock();
        }
    }

    public void handleSocketConnected(String roomCode, PlayerId playerId) {
        roomRepository.findByCode(roomCode).ifPresent(room -> {
            room.getLock().lock();
            try {
                room.findMember(playerId).ifPresent(s -> s.setConnected(true));
                RoomView view = toRoomView(room);
                sessionRegistry.broadcastToRoom(room.getRoomCode(), WsServerMessage.roomUpdated(view));
                if (room.getGameState() != null) {
                    PlayerObservation obs = engine.getPlayerObservation(room.getGameState(), playerId);
                    sessionRegistry.sendToPlayer(room.getRoomCode(), playerId, WsServerMessage.gameState(obs));
                }
            } finally {
                room.getLock().unlock();
            }
        });
    }

    public void handleSocketDisconnected(String roomCode, PlayerId playerId) {
        roomRepository.findByCode(roomCode).ifPresent(room -> {
            room.getLock().lock();
            try {
                room.findMember(playerId).ifPresent(s -> s.setConnected(false));
                sessionRegistry.broadcastToRoom(room.getRoomCode(), WsServerMessage.roomUpdated(toRoomView(room)));
            } finally {
                room.getLock().unlock();
            }
        });
    }

    private void scheduleBotMoveIfNeeded(String roomCode) {
        botExecutor.schedule(() -> executeNextBotTurn(roomCode), botTurnDelayMs, TimeUnit.MILLISECONDS);
    }

    private void executeNextBotTurn(String roomCode) {
        Optional<Room> maybeRoom = roomRepository.findByCode(roomCode);
        if (maybeRoom.isEmpty()) {
            return;
        }
        Room room = maybeRoom.get();
        boolean scheduleAnother = false;
        room.getLock().lock();
        try {
            if (room.getGameState() == null || room.getGameState().getPhase() == GamePhase.FINISHED) {
                return;
            }
            Optional<BotPlayerService.BotMove> move = botService.chooseNextBotMove(room.getGameState());
            if (move.isEmpty()) {
                return;
            }
            GameState updated = engine.applyAction(room.getGameState(), move.get().botId(), move.get().action());
            room.setGameState(updated);
            if (updated.getPhase() == GamePhase.FINISHED) {
                room.setStatus(RoomStatus.FINISHED);
                sessionRegistry.broadcastToRoom(room.getRoomCode(), WsServerMessage.roomUpdated(toRoomView(room)));
            }
            broadcastAllObservations(room);
            scheduleAnother = updated.getPhase() != GamePhase.FINISHED
                    && botService.chooseNextBotMove(updated).isPresent();
        } finally {
            room.getLock().unlock();
        }
        if (scheduleAnother) {
            scheduleBotMoveIfNeeded(roomCode);
        }
    }

    private void broadcastAllObservations(Room room) {
        GameState state = room.getGameState();
        if (state == null) {
            return;
        }
        for (PlayerSession member : room.getMembers()) {
            if (!member.isBot()) {
                PlayerObservation obs = engine.getPlayerObservation(state, member.getPlayerId());
                sessionRegistry.sendToPlayer(room.getRoomCode(), member.getPlayerId(), WsServerMessage.gameState(obs));
            }
        }
    }

    private Room requireRoom(String roomCode) {
        return roomRepository.findByCode(roomCode)
                .orElseThrow(() -> new RoomException(HttpStatus.NOT_FOUND, "ROOM_NOT_FOUND",
                        "No room found with code " + roomCode + "."));
    }

    private Optional<PlayerSession> findMemberByToken(Room room, String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        return room.getMembers().stream()
                .filter(m -> !m.isBot() && identityService.tokensMatch(m.getSessionToken(), token))
                .findFirst();
    }

    private PlayerSession requireMemberByToken(Room room, String token) {
        return findMemberByToken(room, token)
                .orElseThrow(() -> new RoomException(HttpStatus.UNAUTHORIZED, "INVALID_SESSION",
                        "Invalid or expired player session token."));
    }

    private void requireHost(Room room, PlayerSession caller) {
        if (!caller.getPlayerId().equals(room.getHostPlayerId())) {
            throw new RoomException(HttpStatus.FORBIDDEN, "HOST_REQUIRED",
                    "Only the room host can perform this action.");
        }
    }

    private RoomView toRoomView(Room room) {
        List<PublicRoomMember> members = new ArrayList<>(room.getMembers().size());
        for (int i = 0; i < room.getMembers().size(); i++) {
            PlayerSession m = room.getMembers().get(i);
            members.add(new PublicRoomMember(
                    m.getPlayerId(),
                    m.getDisplayName(),
                    i,
                    m.getPlayerId().equals(room.getHostPlayerId()),
                    m.isBot(),
                    m.isConnected()
            ));
        }
        return new RoomView(room.getRoomCode(), room.getStatus(), room.getHostPlayerId(), room.getConfig(), members);
    }

    private String generateUniqueRoomCode() {
        for (int attempt = 0; attempt < 25; attempt++) {
            StringBuilder sb = new StringBuilder(6);
            for (int i = 0; i < 6; i++) {
                sb.append(CODE_ALPHABET.charAt(random.nextInt(CODE_ALPHABET.length())));
            }
            String candidate = sb.toString();
            if (!roomRepository.existsByCode(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("Unable to allocate unique room code");
    }
}
