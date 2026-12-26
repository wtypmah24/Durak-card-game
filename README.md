# Durak Salon — Multiplayer Card Game

A full-stack, server-authoritative multiplayer Durak card game supporting **Throw-in** and **Transfer** modes, **2–6 players**, **36- or 52-card decks**, real-time WebSocket gameplay, optional automated bot seats, and deterministic engine simulations.

## Architecture

There are three primary modules packaged into a single Spring Boot executable server (plus a shared pure-Java engine reused by Android):

- **`durak-engine/`** — Java 17, framework-free pure Java, Jackson, JUnit 5.
  - `com.example.durak.engine` & `com.example.durak.ai` — Standalone, Spring-independent Durak game engine (`DurakEngine`, `DurakRules`, `BotPlayerService`, `SimulationHarness`), supporting deterministic seeded games, replay from action history, JSON serialization, and hidden-information `PlayerObservation` projections.
- **`backend/`** — Java 21, Spring Boot 3.4, Maven, Spring Web, Spring WebSocket, Jackson, JUnit 5.
  - Depends on `com.example:durak-engine` and wires `DurakEngine` / `BotPlayerService` beans in `EngineConfiguration`.
  - `com.example.durak.rooms` / `players` / `application` — Room management behind a `RoomRepository` interface (currently `InMemoryRoomRepository` for zero-dependency setup), token-based player identity, reconnection handling, and bot scheduling.
  - `com.example.durak.api` — REST endpoints (`/api/rooms/**`) and raw JSON WebSocket handler (`/ws/game`).
- **`frontend/`** — React 19, TypeScript, Vite, and native CSS (`src/styles/durak.css`) with minimal dependencies (`react`, `react-dom`).
- **`docker/` & `docker-compose.yml`** — Multi-stage Docker build executing the Maven + Vite build and running the single Spring Boot JAR.

## Build & Run with Maven (Production Unified Server)

`backend/pom.xml` uses `frontend-maven-plugin` during the `generate-resources` phase to install Node/npm, install frontend dependencies, build the Vite bundle in `frontend/`, and copy the output into `target/classes/static` during `process-resources`.

Because both `package` and `spring-boot:run` execute `generate-resources` and `process-resources` automatically:

```bash
mvn clean package
java -jar backend/target/durak.jar
```

Or run directly via Maven:

```bash
mvn install -DskipTests
mvn -pl backend spring-boot:run
```

Then open `http://localhost:8080/`.

### Running Backend & Engine Tests

```bash
mvn test
```

If you want to run only Java tests without rebuilding the frontend:

```bash
mvn test -Dfrontend.skip=true
```

## Run with Docker Compose

```bash
docker compose up --build
```

The unified server runs on `http://localhost:8080/` (configurable via `PORT` in `.env`).

## REST API & WebSocket Endpoints

- `POST /api/rooms` — Create a room and receive host `playerId` + `sessionToken`
- `POST /api/rooms/{roomCode}/join` — Join a lobby or reconnect with an existing `sessionToken`
- `GET /api/rooms/{roomCode}` — Public room metadata and seat list
- `POST /api/rooms/{roomCode}/config` — Update lobby rules (host only)
- `POST /api/rooms/{roomCode}/bots` — Add an automated bot seat in lobby (host only)
- `POST /api/rooms/{roomCode}/start` — Deal cards and start the match (host only)
- `POST /api/rooms/{roomCode}/rematch` — Return finished room to lobby (host only)
- `POST /api/rooms/{roomCode}/leave` — Leave lobby or mark disconnected
- `GET /api/rooms/{roomCode}/state` — Fetch caller's `PlayerObservation` (`X-Player-Token` header)
- `POST /api/rooms/{roomCode}/action` — Submit a `GameAction` (`X-Player-Token` header)
- `WS /ws/game?roomCode={code}&token={token}` — Real-time `ROOM_UPDATED` and per-player `GAME_STATE` observations

## Persistence Scope & Limitations

Rooms and active matches are stored in `InMemoryRoomRepository`. Restarting the server clears active rooms. The `RoomRepository` interface isolates room storage so a persistent store (PostgreSQL, Redis, or Firestore) can be plugged in without modifying `com.example.durak.engine` or the frontend.
