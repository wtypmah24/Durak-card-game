package com.example.durak.rooms;

import org.springframework.stereotype.Repository;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Repository
public class InMemoryRoomRepository implements RoomRepository {

    private final Map<String, Room> rooms = new ConcurrentHashMap<>();

    @Override
    public Room save(Room room) {
        rooms.put(normalize(room.getRoomCode()), room);
        return room;
    }

    @Override
    public Optional<Room> findByCode(String roomCode) {
        if (roomCode == null || roomCode.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(rooms.get(normalize(roomCode)));
    }

    @Override
    public boolean existsByCode(String roomCode) {
        return roomCode != null && rooms.containsKey(normalize(roomCode));
    }

    @Override
    public void deleteByCode(String roomCode) {
        if (roomCode != null) {
            rooms.remove(normalize(roomCode));
        }
    }

    private String normalize(String code) {
        return code.trim().toUpperCase(Locale.ROOT);
    }
}
