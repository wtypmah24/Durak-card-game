package com.example.durak.players;

import com.example.durak.engine.model.PlayerId;

import java.time.Instant;

public final class PlayerSession {

    private final PlayerId playerId;
    private final String sessionToken;
    private final String displayName;
    private final boolean bot;
    private volatile boolean connected;
    private volatile Instant lastSeenAt;

    public PlayerSession(PlayerId playerId, String sessionToken, String displayName, boolean bot) {
        this.playerId = playerId;
        this.sessionToken = sessionToken;
        this.displayName = displayName;
        this.bot = bot;
        this.connected = !bot;
        this.lastSeenAt = Instant.now();
    }

    public PlayerId getPlayerId() {
        return playerId;
    }

    public String getSessionToken() {
        return sessionToken;
    }

    public String getDisplayName() {
        return displayName;
    }

    public boolean isBot() {
        return bot;
    }

    public boolean isConnected() {
        return connected;
    }

    public void setConnected(boolean connected) {
        this.connected = connected;
        this.lastSeenAt = Instant.now();
    }

    public Instant getLastSeenAt() {
        return lastSeenAt;
    }

    public void touch() {
        this.lastSeenAt = Instant.now();
    }
}
