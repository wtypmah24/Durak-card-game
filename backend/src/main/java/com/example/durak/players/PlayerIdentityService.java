package com.example.durak.players;

import com.example.durak.engine.model.PlayerId;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.UUID;

@Service
public class PlayerIdentityService {

    private final SecureRandom secureRandom = new SecureRandom();

    public PlayerSession createHumanSession(String displayName) {
        String sanitized = sanitizeDisplayName(displayName);
        PlayerId playerId = PlayerId.of("p-" + UUID.randomUUID().toString().substring(0, 8));
        byte[] bytes = new byte[24];
        secureRandom.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        return new PlayerSession(playerId, token, sanitized, false);
    }

    public PlayerSession createBotSession(int botNumber) {
        PlayerId playerId = PlayerId.of("bot-" + UUID.randomUUID().toString().substring(0, 6));
        return new PlayerSession(playerId, "", "Bot " + botNumber, true);
    }

    public boolean tokensMatch(String expected, String provided) {
        if (expected == null || expected.isEmpty() || provided == null || provided.isEmpty()) {
            return false;
        }
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                provided.getBytes(StandardCharsets.UTF_8)
        );
    }

    public String sanitizeDisplayName(String raw) {
        if (raw == null) {
            throw new IllegalArgumentException("Display name is required.");
        }
        String trimmed = raw.trim().replaceAll("\\s+", " ");
        if (trimmed.length() < 2 || trimmed.length() > 24) {
            throw new IllegalArgumentException("Display name must be between 2 and 24 characters.");
        }
        return trimmed;
    }
}
