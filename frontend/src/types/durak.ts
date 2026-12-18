export type Suit = 'CLUBS' | 'DIAMONDS' | 'HEARTS' | 'SPADES';

export type Rank =
  | 'TWO'
  | 'THREE'
  | 'FOUR'
  | 'FIVE'
  | 'SIX'
  | 'SEVEN'
  | 'EIGHT'
  | 'NINE'
  | 'TEN'
  | 'JACK'
  | 'QUEEN'
  | 'KING'
  | 'ACE';

export interface Card {
  id: string;
  suit: Suit;
  rank: Rank;
}

export type GameMode = 'THROW_IN' | 'TRANSFER';
export type DeckSize = 'THIRTY_SIX' | 'FIFTY_TWO';
export type ThrowInRule = 'ANY_ACTIVE_PLAYER' | 'NEIGHBORS_ONLY';
export type RoomStatus = 'LOBBY' | 'IN_GAME' | 'FINISHED';
export type GamePhase = 'ATTACKING' | 'DEFENDING' | 'DEFENDER_TAKING' | 'FINISHED';
export type ActionType = 'ATTACK' | 'THROW_IN' | 'DEFEND' | 'TRANSFER' | 'TAKE_CARDS' | 'PASS';

export interface GameConfig {
  mode: GameMode;
  deckSize: DeckSize;
  maxPlayers: number;
  limitFirstBoutToFive: boolean;
  throwInRule: ThrowInRule;
}

export interface PublicRoomMember {
  playerId: string;
  displayName: string;
  seatIndex: number;
  host: boolean;
  bot: boolean;
  connected: boolean;
}

export interface RoomView {
  roomCode: string;
  status: RoomStatus;
  hostPlayerId: string | null;
  config: GameConfig;
  members: PublicRoomMember[];
}

export interface JoinRoomResponse {
  room: RoomView;
  playerId: string;
  sessionToken: string;
}

export interface TablePair {
  index: number;
  attackCard: Card;
  defenseCard: Card | null;
  attackerId: string;
  defenderId: string;
}

export interface PublicPlayerView {
  playerId: string;
  displayName: string;
  seatIndex: number;
  bot: boolean;
  cardCount: number;
  finished: boolean;
  finishOrder: number | null;
  passed: boolean;
}

export interface GameAction {
  type: ActionType;
  card?: Card | null;
  targetAttackIndex?: number | null;
}

export interface GameEvent {
  sequence: number;
  type: string;
  actorId: string | null;
  description: string;
  card: Card | null;
  targetCard: Card | null;
}

export interface GameResult {
  finished: boolean;
  draw: boolean;
  winnersOrder: string[];
  loserId: string | null;
  summary: string;
}

export interface PlayerObservation {
  viewerId: string;
  config: GameConfig;
  phase: GamePhase;
  trumpSuit: Suit;
  trumpCard: Card | null;
  deckRemaining: number;
  discardCount: number;
  boutNumber: number;
  maxBoutCards: number;
  hand: Card[];
  players: PublicPlayerView[];
  table: TablePair[];
  currentAttackerId: string | null;
  currentDefenderId: string | null;
  defenderTaking: boolean;
  legalActions: GameAction[];
  recentEvents: GameEvent[];
  result: GameResult;
}

export interface WsServerMessage {
  type: 'ROOM_UPDATED' | 'GAME_STATE' | 'ERROR' | 'PONG';
  room?: RoomView | null;
  observation?: PlayerObservation | null;
  errorCode?: string | null;
  errorMessage?: string | null;
}

export interface CreateRoomPayload {
  displayName: string;
  mode: GameMode;
  deckSize: DeckSize;
  maxPlayers: number;
  limitFirstBoutToFive: boolean;
  throwInRule: ThrowInRule;
}
