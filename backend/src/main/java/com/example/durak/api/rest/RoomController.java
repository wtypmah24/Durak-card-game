package com.example.durak.api.rest;

import com.example.durak.api.rest.dto.ActionRequest;
import com.example.durak.api.rest.dto.CreateRoomRequest;
import com.example.durak.api.rest.dto.JoinRoomRequest;
import com.example.durak.api.rest.dto.JoinRoomResponse;
import com.example.durak.api.rest.dto.RoomView;
import com.example.durak.api.rest.dto.UpdateConfigRequest;
import com.example.durak.application.GameRoomService;
import com.example.durak.engine.state.PlayerObservation;
import com.example.durak.rooms.RoomException;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/rooms")
public class RoomController {

    private final GameRoomService roomService;

    public RoomController(GameRoomService roomService) {
        this.roomService = roomService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public JoinRoomResponse createRoom(@Valid @RequestBody CreateRoomRequest request) {
        return roomService.createRoom(request);
    }

    @PostMapping("/{roomCode}/join")
    public JoinRoomResponse joinRoom(
            @PathVariable String roomCode,
            @RequestBody(required = false) JoinRoomRequest request) {
        return roomService.joinRoom(roomCode, request);
    }

    @GetMapping("/{roomCode}")
    public RoomView getRoom(@PathVariable String roomCode) {
        return roomService.getRoomView(roomCode);
    }

    @PostMapping("/{roomCode}/config")
    public RoomView updateConfig(
            @PathVariable String roomCode,
            @RequestHeader(value = "X-Player-Token", required = false) String playerToken,
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @Valid @RequestBody UpdateConfigRequest request) {
        return roomService.updateConfig(roomCode, extractToken(playerToken, authorization), request);
    }

    @PostMapping("/{roomCode}/bots")
    public RoomView addBot(
            @PathVariable String roomCode,
            @RequestHeader(value = "X-Player-Token", required = false) String playerToken,
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        return roomService.addBot(roomCode, extractToken(playerToken, authorization));
    }

    @PostMapping("/{roomCode}/start")
    public RoomView startGame(
            @PathVariable String roomCode,
            @RequestHeader(value = "X-Player-Token", required = false) String playerToken,
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        return roomService.startGame(roomCode, extractToken(playerToken, authorization));
    }

    @PostMapping("/{roomCode}/rematch")
    public RoomView rematch(
            @PathVariable String roomCode,
            @RequestHeader(value = "X-Player-Token", required = false) String playerToken,
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        return roomService.rematch(roomCode, extractToken(playerToken, authorization));
    }

    @PostMapping("/{roomCode}/leave")
    public RoomView leaveRoom(
            @PathVariable String roomCode,
            @RequestHeader(value = "X-Player-Token", required = false) String playerToken,
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        return roomService.leaveRoom(roomCode, extractToken(playerToken, authorization));
    }

    @GetMapping("/{roomCode}/state")
    public PlayerObservation getState(
            @PathVariable String roomCode,
            @RequestHeader(value = "X-Player-Token", required = false) String playerToken,
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        return roomService.getPlayerObservation(roomCode, extractToken(playerToken, authorization));
    }

    @PostMapping("/{roomCode}/action")
    public PlayerObservation submitAction(
            @PathVariable String roomCode,
            @RequestHeader(value = "X-Player-Token", required = false) String playerToken,
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @Valid @RequestBody ActionRequest request) {
        return roomService.submitAction(roomCode, extractToken(playerToken, authorization), request.action());
    }

    private String extractToken(String playerToken, String authorization) {
        if (playerToken != null && !playerToken.isBlank()) {
            return playerToken.trim();
        }
        if (authorization != null && authorization.startsWith("Bearer ")) {
            return authorization.substring(7).trim();
        }
        throw new RoomException(HttpStatus.UNAUTHORIZED, "MISSING_TOKEN", "Player session token is required.");
    }
}
