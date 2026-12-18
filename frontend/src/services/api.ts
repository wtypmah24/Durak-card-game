import type {
  CreateRoomPayload,
  GameAction,
  GameConfig,
  JoinRoomResponse,
  PlayerObservation,
  RoomView,
} from '../types/durak';

async function request<T>(url: string, options: RequestInit = {}): Promise<T> {
  const response = await fetch(url, {
    ...options,
    headers: {
      'Content-Type': 'application/json',
      ...(options.headers || {}),
    },
  });

  if (!response.ok) {
    let message = `Request failed (${response.status})`;
    try {
      const data = await response.json();
      if (data && typeof data.message === 'string') {
        message = data.message;
      }
    } catch {
      // ignore non-JSON body
    }
    throw new Error(message);
  }

  return (await response.json()) as T;
}

export const durakApi = {
  createRoom(payload: CreateRoomPayload): Promise<JoinRoomResponse> {
    return request<JoinRoomResponse>('/api/rooms', {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },

  joinRoom(roomCode: string, displayName?: string, sessionToken?: string): Promise<JoinRoomResponse> {
    return request<JoinRoomResponse>(`/api/rooms/${encodeURIComponent(roomCode.trim().toUpperCase())}/join`, {
      method: 'POST',
      body: JSON.stringify({ displayName, sessionToken }),
    });
  },

  getRoom(roomCode: string): Promise<RoomView> {
    return request<RoomView>(`/api/rooms/${encodeURIComponent(roomCode.trim().toUpperCase())}`);
  },

  updateConfig(roomCode: string, token: string, config: GameConfig): Promise<RoomView> {
    return request<RoomView>(`/api/rooms/${encodeURIComponent(roomCode)}/config`, {
      method: 'POST',
      headers: { 'X-Player-Token': token },
      body: JSON.stringify(config),
    });
  },

  addBot(roomCode: string, token: string): Promise<RoomView> {
    return request<RoomView>(`/api/rooms/${encodeURIComponent(roomCode)}/bots`, {
      method: 'POST',
      headers: { 'X-Player-Token': token },
    });
  },

  startGame(roomCode: string, token: string): Promise<RoomView> {
    return request<RoomView>(`/api/rooms/${encodeURIComponent(roomCode)}/start`, {
      method: 'POST',
      headers: { 'X-Player-Token': token },
    });
  },

  rematch(roomCode: string, token: string): Promise<RoomView> {
    return request<RoomView>(`/api/rooms/${encodeURIComponent(roomCode)}/rematch`, {
      method: 'POST',
      headers: { 'X-Player-Token': token },
    });
  },

  leaveRoom(roomCode: string, token: string): Promise<RoomView> {
    return request<RoomView>(`/api/rooms/${encodeURIComponent(roomCode)}/leave`, {
      method: 'POST',
      headers: { 'X-Player-Token': token },
    });
  },

  getState(roomCode: string, token: string): Promise<PlayerObservation> {
    return request<PlayerObservation>(`/api/rooms/${encodeURIComponent(roomCode)}/state`, {
      headers: { 'X-Player-Token': token },
    });
  },

  submitAction(roomCode: string, token: string, action: GameAction): Promise<PlayerObservation> {
    return request<PlayerObservation>(`/api/rooms/${encodeURIComponent(roomCode)}/action`, {
      method: 'POST',
      headers: { 'X-Player-Token': token },
      body: JSON.stringify({ action }),
    });
  },
};
