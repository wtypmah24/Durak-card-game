import {useCallback, useEffect, useRef, useState} from 'react';
import {durakApi} from '../services/api';
import type {
    CreateRoomPayload,
    GameAction,
    GameConfig,
    PlayerObservation,
    RoomView,
    WsServerMessage,
} from '../types/durak';

export interface PlayerSessionInfo {
    roomCode: string;
    playerId: string;
    sessionToken: string;
    displayName: string;
}

export type ConnectionState = 'disconnected' | 'connecting' | 'connected' | 'reconnecting';

export function useDurakRoom() {
    const [session, setSession] = useState<PlayerSessionInfo | null>(null);
    const [room, setRoom] = useState<RoomView | null>(null);
    const [observation, setObservation] = useState<PlayerObservation | null>(null);
    const [connectionState, setConnectionState] = useState<ConnectionState>('disconnected');
    const [error, setError] = useState<string | null>(null);
    const [busy, setBusy] = useState(false);

    const wsRef = useRef<WebSocket | null>(null);
    const reconnectTimerRef = useRef<number | null>(null);
    const intentionalCloseRef = useRef(false);

    const clearError = useCallback(() => setError(null), []);

    const disconnectSocket = useCallback(() => {
        intentionalCloseRef.current = true;
        if (reconnectTimerRef.current !== null) {
            window.clearTimeout(reconnectTimerRef.current);
            reconnectTimerRef.current = null;
        }
        if (wsRef.current) {
            wsRef.current.close();
            wsRef.current = null;
        }
        setConnectionState('disconnected');
    }, []);

    useEffect(() => {
        if (!session) {
            disconnectSocket();
            return;
        }

        let cancelled = false;
        let attempt = 0;
        let pingInterval: number | null = null;
        intentionalCloseRef.current = false;

        const connect = () => {
            if (cancelled) return;
            setConnectionState(attempt === 0 ? 'connecting' : 'reconnecting');

            const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
            const url = `${protocol}//${window.location.host}/durak/ws/game?roomCode=${encodeURIComponent(
                session.roomCode
            )}&token=${encodeURIComponent(session.sessionToken)}`;

            const socket = new WebSocket(url);
            wsRef.current = socket;

            socket.onopen = () => {
                if (cancelled) {
                    socket.close();
                    return;
                }
                attempt = 0;
                setConnectionState('connected');
                pingInterval = window.setInterval(() => {
                    if (socket.readyState === WebSocket.OPEN) {
                        socket.send(JSON.stringify({type: 'PING'}));
                    }
                }, 25000);
            };

            socket.onmessage = (event) => {
                try {
                    const msg = JSON.parse(event.data) as WsServerMessage;
                    if (msg.type === 'ROOM_UPDATED' && msg.room) {
                        setRoom(msg.room);
                        if (msg.room.status === 'LOBBY') {
                            setObservation(null);
                        }
                    } else if (msg.type === 'GAME_STATE' && msg.observation) {
                        setObservation(msg.observation);
                    } else if (msg.type === 'ERROR' && msg.errorMessage) {
                        setError(msg.errorMessage);
                    }
                } catch {
                    // ignore unparseable frame
                }
            };

            socket.onclose = () => {
                if (pingInterval !== null) {
                    window.clearInterval(pingInterval);
                    pingInterval = null;
                }
                if (cancelled || intentionalCloseRef.current) {
                    setConnectionState('disconnected');
                    return;
                }
                setConnectionState('reconnecting');
                const delay = Math.min(4000, 800 * Math.pow(1.5, attempt));
                attempt += 1;
                reconnectTimerRef.current = window.setTimeout(connect, delay);
            };

            socket.onerror = () => {
                // onclose handles reconnect
            };
        };

        connect();

        return () => {
            cancelled = true;
            if (pingInterval !== null) {
                window.clearInterval(pingInterval);
            }
            if (reconnectTimerRef.current !== null) {
                window.clearTimeout(reconnectTimerRef.current);
            }
            if (wsRef.current) {
                wsRef.current.close();
                wsRef.current = null;
            }
        };
    }, [session, disconnectSocket]);

    const createRoom = useCallback(async (payload: CreateRoomPayload) => {
        setBusy(true);
        setError(null);
        try {
            const res = await durakApi.createRoom(payload);
            setRoom(res.room);
            setObservation(null);
            setSession({
                roomCode: res.room.roomCode,
                playerId: res.playerId,
                sessionToken: res.sessionToken,
                displayName: payload.displayName.trim(),
            });
            return res;
        } catch (err) {
            const msg = err instanceof Error ? err.message : 'Unable to create room.';
            setError(msg);
            throw err;
        } finally {
            setBusy(false);
        }
    }, []);

    const joinRoom = useCallback(async (roomCode: string, displayName: string, existingToken?: string) => {
        setBusy(true);
        setError(null);
        try {
            const res = await durakApi.joinRoom(roomCode, displayName, existingToken);
            setRoom(res.room);
            setSession({
                roomCode: res.room.roomCode,
                playerId: res.playerId,
                sessionToken: res.sessionToken,
                displayName: displayName.trim() || 'Player',
            });
            if (res.room.status !== 'LOBBY') {
                const obs = await durakApi.getState(res.room.roomCode, res.sessionToken);
                setObservation(obs);
            } else {
                setObservation(null);
            }
            return res;
        } catch (err) {
            const msg = err instanceof Error ? err.message : 'Unable to join room.';
            setError(msg);
            throw err;
        } finally {
            setBusy(false);
        }
    }, []);

    const updateConfig = useCallback(
        async (config: GameConfig) => {
            if (!session) return;
            setBusy(true);
            setError(null);
            try {
                const updated = await durakApi.updateConfig(session.roomCode, session.sessionToken, config);
                setRoom(updated);
            } catch (err) {
                setError(err instanceof Error ? err.message : 'Unable to update rules.');
            } finally {
                setBusy(false);
            }
        },
        [session]
    );

    const addBot = useCallback(async () => {
        if (!session) return;
        setBusy(true);
        setError(null);
        try {
            const updated = await durakApi.addBot(session.roomCode, session.sessionToken);
            setRoom(updated);
        } catch (err) {
            setError(err instanceof Error ? err.message : 'Unable to add bot.');
        } finally {
            setBusy(false);
        }
    }, [session]);

    const startGame = useCallback(async () => {
        if (!session) return;
        setBusy(true);
        setError(null);
        try {
            const updated = await durakApi.startGame(session.roomCode, session.sessionToken);
            setRoom(updated);
            const obs = await durakApi.getState(session.roomCode, session.sessionToken);
            setObservation(obs);
        } catch (err) {
            setError(err instanceof Error ? err.message : 'Unable to start game.');
        } finally {
            setBusy(false);
        }
    }, [session]);

    const rematch = useCallback(async () => {
        if (!session) return;
        setBusy(true);
        setError(null);
        try {
            const updated = await durakApi.rematch(session.roomCode, session.sessionToken);
            setRoom(updated);
            setObservation(null);
        } catch (err) {
            setError(err instanceof Error ? err.message : 'Unable to return to lobby.');
        } finally {
            setBusy(false);
        }
    }, [session]);

    const leaveRoom = useCallback(async () => {
        const active = session;
        disconnectSocket();
        setSession(null);
        setRoom(null);
        setObservation(null);
        setError(null);
        if (active) {
            try {
                await durakApi.leaveRoom(active.roomCode, active.sessionToken);
            } catch {
                // ignore leave failure after local exit
            }
        }
    }, [session, disconnectSocket]);

    const submitAction = useCallback(
        async (action: GameAction) => {
            if (!session) return;
            setError(null);
            const socket = wsRef.current;
            if (socket && socket.readyState === WebSocket.OPEN) {
                socket.send(
                    JSON.stringify({
                        type: 'ACTION',
                        roomCode: session.roomCode,
                        token: session.sessionToken,
                        action,
                    })
                );
                return;
            }
            try {
                const obs = await durakApi.submitAction(session.roomCode, session.sessionToken, action);
                setObservation(obs);
            } catch (err) {
                setError(err instanceof Error ? err.message : 'Action rejected.');
            }
        },
        [session]
    );

    return {
        session,
        room,
        observation,
        connectionState,
        error,
        busy,
        clearError,
        createRoom,
        joinRoom,
        updateConfig,
        addBot,
        startGame,
        rematch,
        leaveRoom,
        submitAction,
    };
}
