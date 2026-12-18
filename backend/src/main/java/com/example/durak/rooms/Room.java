package com.example.durak.rooms;

import com.example.durak.engine.model.GameConfig;
import com.example.durak.engine.model.PlayerId;
import com.example.durak.engine.state.GameState;
import com.example.durak.players.PlayerSession;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.locks.ReentrantLock;

public final class Room {

    private final String roomCode;
    private final Instant createdAt;
    private final ReentrantLock lock = new ReentrantLock();
    private final List<PlayerSession> members = new ArrayList<>();

    private PlayerId hostPlayerId;
    private GameConfig config;
    private RoomStatus status;
    private GameState gameState;

    public Room(String roomCode, PlayerId hostPlayerId, GameConfig config) {
        this.roomCode = roomCode;
        this.hostPlayerId = hostPlayerId;
        this.config = config;
        this.status = RoomStatus.LOBBY;
        this.createdAt = Instant.now();
    }

    public ReentrantLock getLock() {
        return lock;
    }

    public String getRoomCode() {
        return roomCode;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public PlayerId getHostPlayerId() {
        return hostPlayerId;
    }

    public void setHostPlayerId(PlayerId hostPlayerId) {
        this.hostPlayerId = hostPlayerId;
    }

    public GameConfig getConfig() {
        return config;
    }

    public void setConfig(GameConfig config) {
        this.config = config;
    }

    public RoomStatus getStatus() {
        return status;
    }

    public void setStatus(RoomStatus status) {
        this.status = status;
    }

    public GameState getGameState() {
        return gameState;
    }

    public void setGameState(GameState gameState) {
        this.gameState = gameState;
    }

    public List<PlayerSession> getMembers() {
        return members;
    }

    public Optional<PlayerSession> findMember(PlayerId playerId) {
        return members.stream().filter(m -> m.getPlayerId().equals(playerId)).findFirst();
    }
}
