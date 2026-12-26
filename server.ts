import crypto from 'node:crypto';
import http from 'node:http';
import path from 'node:path';
import express, { type Request, type Response } from 'express';
import { createServer as createViteServer } from 'vite';
import { WebSocket, WebSocketServer } from 'ws';
import type {
  Card,
  CreateRoomPayload,
  DeckSize,
  GameAction,
  GameConfig,
  GameEvent,
  GamePhase,
  GameResult,
  PlayerObservation,
  PublicPlayerView,
  Rank,
  RoomStatus,
  RoomView,
  Suit,
  TablePair,
} from './frontend/src/types/durak.ts';

const SUITS: Suit[] = ['CLUBS', 'DIAMONDS', 'HEARTS', 'SPADES'];
const API_BASE = `${import.meta.env.BASE_URL}api`;
const SUIT_SYMBOLS: Record<Suit, string> = {
  CLUBS: '♣',
  DIAMONDS: '♦',
  HEARTS: '♥',
  SPADES: '♠',
};
const RANK_ORDER: Rank[] = [
  'TWO',
  'THREE',
  'FOUR',
  'FIVE',
  'SIX',
  'SEVEN',
  'EIGHT',
  'NINE',
  'TEN',
  'JACK',
  'QUEEN',
  'KING',
  'ACE',
];
const RANK_STRENGTH: Record<Rank, number> = {
  TWO: 2,
  THREE: 3,
  FOUR: 4,
  FIVE: 5,
  SIX: 6,
  SEVEN: 7,
  EIGHT: 8,
  NINE: 9,
  TEN: 10,
  JACK: 11,
  QUEEN: 12,
  KING: 13,
  ACE: 14,
};
const RANK_LABEL: Record<Rank, string> = {
  TWO: '2',
  THREE: '3',
  FOUR: '4',
  FIVE: '5',
  SIX: '6',
  SEVEN: '7',
  EIGHT: '8',
  NINE: '9',
  TEN: '10',
  JACK: 'J',
  QUEEN: 'Q',
  KING: 'K',
  ACE: 'A',
};

interface PlayerHandState {
  playerId: string;
  displayName: string;
  seatIndex: number;
  bot: boolean;
  hand: Card[];
  finished: boolean;
  finishOrder: number | null;
}

interface InternalGameState {
  config: GameConfig;
  trumpSuit: Suit;
  trumpCard: Card;
  deck: Card[];
  discardPile: Card[];
  players: PlayerHandState[];
  table: TablePair[];
  currentAttackerId: string | null;
  currentDefenderId: string | null;
  defenderInitialHandSize: number;
  defenderTaking: boolean;
  passedPlayers: Set<string>;
  boutNumber: number;
  phase: GamePhase;
  winnersOrder: string[];
  loserId: string | null;
  draw: boolean;
  eventHistory: GameEvent[];
  eventSequence: number;
}

interface PlayerSession {
  playerId: string;
  sessionToken: string;
  displayName: string;
  bot: boolean;
  connected: boolean;
}

interface RoomRecord {
  roomCode: string;
  hostPlayerId: string;
  config: GameConfig;
  status: RoomStatus;
  members: PlayerSession[];
  gameState: InternalGameState | null;
}

function cardLabel(card: Card): string {
  return `${RANK_LABEL[card.rank]}${SUIT_SYMBOLS[card.suit]}`;
}

function compareWithTrump(a: Card, b: Card, trump: Suit): number {
  const aT = a.suit === trump;
  const bT = b.suit === trump;
  if (aT !== bT) return aT ? 1 : -1;
  const r = RANK_STRENGTH[a.rank] - RANK_STRENGTH[b.rank];
  return r !== 0 ? r : a.suit.localeCompare(b.suit);
}

function canBeat(attack: Card, defense: Card, trump: Suit): boolean {
  if (defense.suit === attack.suit) {
    return RANK_STRENGTH[defense.rank] > RANK_STRENGTH[attack.rank];
  }
  return defense.suit === trump && attack.suit !== trump;
}

function createDeck(deckSize: DeckSize): Card[] {
  const minStrength = deckSize === 'THIRTY_SIX' ? 6 : 2;
  const cards: Card[] = [];
  for (const suit of SUITS) {
    for (const rank of RANK_ORDER) {
      if (RANK_STRENGTH[rank] >= minStrength) {
        cards.push({ id: `${suit}_${rank}`, suit, rank });
      }
    }
  }
  for (let i = cards.length - 1; i > 0; i--) {
    const j = crypto.randomInt(0, i + 1);
    [cards[i], cards[j]] = [cards[j], cards[i]];
  }
  return cards;
}

function nextActiveAfter(state: InternalGameState, fromId: string): string | null {
  const idx = state.players.findIndex((p) => p.playerId === fromId);
  if (idx < 0) return null;
  const n = state.players.length;
  for (let offset = 1; offset <= n; offset++) {
    const candidate = state.players[(idx + offset) % n];
    if (!candidate.finished && candidate.playerId !== fromId) {
      return candidate.playerId;
    }
  }
  return null;
}

function computeMaxBoutCards(state: InternalGameState): number {
  const cap = state.boutNumber === 1 && state.config.limitFirstBoutToFive ? 5 : 6;
  return Math.min(cap, state.defenderInitialHandSize);
}

function getEligibleThrowers(state: InternalGameState): string[] {
  if (!state.currentAttackerId || !state.currentDefenderId) return [];
  const attackerPos = state.players.findIndex((p) => p.playerId === state.currentAttackerId);
  if (attackerPos < 0) return [];

  if (state.config.throwInRule === 'NEIGHBORS_ONLY') {
    const res: string[] = [];
    const att = state.players[attackerPos];
    if (!att.finished && att.hand.length > 0) res.push(att.playerId);
    const rightId = nextActiveAfter(state, state.currentDefenderId);
    if (rightId && rightId !== state.currentAttackerId && rightId !== state.currentDefenderId) {
      const right = state.players.find((p) => p.playerId === rightId);
      if (right && !right.finished && right.hand.length > 0) res.push(right.playerId);
    }
    return res;
  }

  const res: string[] = [];
  const n = state.players.length;
  for (let offset = 0; offset < n; offset++) {
    const p = state.players[(attackerPos + offset) % n];
    if (!p.finished && p.playerId !== state.currentDefenderId && p.hand.length > 0) {
      res.push(p.playerId);
    }
  }
  return res;
}

function canTransfer(state: InternalGameState, defenderId: string, card: Card): boolean {
  if (state.config.mode !== 'PEREVODNOY') return false;
  if (defenderId !== state.currentDefenderId) return false;
  if (state.defenderTaking || state.table.length === 0) return false;
  for (const pair of state.table) {
    if (pair.defenseCard !== null) return false;
    if (pair.attackCard.rank !== card.rank) return false;
  }
  const nextDefId = nextActiveAfter(state, defenderId);
  if (!nextDefId) return false;
  const nextDef = state.players.find((p) => p.playerId === nextDefId);
  if (!nextDef) return false;
  const nextCount = state.table.length + 1;
  const cap = state.boutNumber === 1 && state.config.limitFirstBoutToFive ? 5 : 6;
  return nextDef.hand.length >= nextCount && nextCount <= cap;
}

function computeLegalActions(state: InternalGameState, playerId: string): GameAction[] {
  if (state.phase === 'FINISHED') return [];
  const player = state.players.find((p) => p.playerId === playerId);
  if (!player || player.finished) return [];

  const actions: GameAction[] = [];
  const isDefender = playerId === state.currentDefenderId;
  const isAttacker = playerId === state.currentAttackerId;
  const maxBout = computeMaxBoutCards(state);

  if (state.table.length === 0) {
    if (isAttacker && maxBout > 0) {
      for (const card of player.hand) {
        actions.push({ type: 'ATTACK', card });
      }
    }
    return actions;
  }

  if (isDefender && !state.defenderTaking) {
    for (const pair of state.table) {
      if (!pair.defenseCard) {
        for (const card of player.hand) {
          if (canBeat(pair.attackCard, card, state.trumpSuit)) {
            actions.push({ type: 'DEFEND', targetAttackIndex: pair.index, card });
          }
        }
      }
    }
    if (state.config.mode === 'PEREVODNOY') {
      for (const card of player.hand) {
        if (canTransfer(state, playerId, card)) {
          actions.push({ type: 'TRANSFER', card });
        }
      }
    }
    if (state.table.some((p) => p.defenseCard === null)) {
      actions.push({ type: 'TAKE_CARDS' });
    }
    return actions;
  }

  if (!isDefender) {
    const eligible = getEligibleThrowers(state);
    if (!eligible.includes(playerId)) return [];

    if (state.table.length < maxBout) {
      const ranks = new Set<Rank>();
      for (const pair of state.table) {
        ranks.add(pair.attackCard.rank);
        if (pair.defenseCard) ranks.add(pair.defenseCard.rank);
      }
      for (const card of player.hand) {
        if (ranks.has(card.rank)) {
          actions.push({ type: 'THROW_IN', card });
        }
      }
    }

    const allDefended = state.table.length > 0 && state.table.every((p) => p.defenseCard !== null);
    if ((state.defenderTaking || allDefended) && !state.passedPlayers.has(playerId)) {
      actions.push({ type: 'PASS' });
    }
  }

  return actions;
}

function createInitialGameState(config: GameConfig, members: PlayerSession[]): InternalGameState {
  const deck = createDeck(config.deckSize);
  const players: PlayerHandState[] = members.map((m, idx) => ({
    playerId: m.playerId,
    displayName: m.displayName,
    seatIndex: idx,
    bot: m.bot,
    hand: [],
    finished: false,
    finishOrder: null,
  }));

  let lastDealt: Card = deck[0];
  for (let r = 0; r < 6; r++) {
    for (const p of players) {
      const c = deck.shift();
      if (c) {
        lastDealt = c;
        p.hand.push(c);
      }
    }
  }

  let trumpCard: Card;
  if (deck.length > 0) {
    trumpCard = deck.shift()!;
    deck.push(trumpCard);
  } else {
    trumpCard = lastDealt;
  }
  const trumpSuit = trumpCard.suit;

  for (const p of players) {
    p.hand.sort((a, b) => compareWithTrump(a, b, trumpSuit));
  }

  let attackerId = players[0].playerId;
  let lowest = 999;
  for (const p of players) {
    for (const c of p.hand) {
      if (c.suit === trumpSuit && RANK_STRENGTH[c.rank] < lowest) {
        lowest = RANK_STRENGTH[c.rank];
        attackerId = p.playerId;
      }
    }
  }

  const state: InternalGameState = {
    config,
    trumpSuit,
    trumpCard,
    deck,
    discardPile: [],
    players,
    table: [],
    currentAttackerId: attackerId,
    currentDefenderId: null,
    defenderInitialHandSize: 0,
    defenderTaking: false,
    passedPlayers: new Set(),
    boutNumber: 1,
    phase: 'ATTACKING',
    winnersOrder: [],
    loserId: null,
    draw: false,
    eventHistory: [],
    eventSequence: 0,
  };

  const defenderId = nextActiveAfter(state, attackerId)!;
  state.currentDefenderId = defenderId;
  state.defenderInitialHandSize = players.find((p) => p.playerId === defenderId)!.hand.length;

  const attName = players.find((p) => p.playerId === attackerId)!.displayName;
  const defName = players.find((p) => p.playerId === defenderId)!.displayName;
  state.eventSequence += 1;
  state.eventHistory.push({
    sequence: state.eventSequence,
    type: 'GAME_STARTED',
    actorId: attackerId,
    description: `Trump is ${SUIT_SYMBOLS[trumpSuit]}. ${attName} attacks ${defName}.`,
    card: trumpCard,
    targetCard: null,
  });

  return state;
}

function recordEvent(
  state: InternalGameState,
  type: string,
  actorId: string | null,
  description: string,
  card: Card | null = null,
  targetCard: Card | null = null
): void {
  state.eventSequence += 1;
  state.eventHistory.push({ sequence: state.eventSequence, type, actorId, description, card, targetCard });
}

function applyGameAction(state: InternalGameState, playerId: string, action: GameAction): void {
  const legal = computeLegalActions(state, playerId);
  const matched = legal.find(
    (a) =>
      a.type === action.type &&
      (a.card?.id ?? null) === (action.card?.id ?? null) &&
      (a.targetAttackIndex ?? null) === (action.targetAttackIndex ?? null)
  );
  if (!matched) {
    throw new Error('Illegal action for current game state.');
  }

  const actor = state.players.find((p) => p.playerId === playerId)!;

  if (matched.type === 'ATTACK' && matched.card) {
    actor.hand = actor.hand.filter((c) => c.id !== matched.card!.id);
    state.table.push({
      index: state.table.length,
      attackCard: matched.card,
      defenseCard: null,
      attackerId: playerId,
      defenderId: state.currentDefenderId!,
    });
    state.passedPlayers.clear();
    state.phase = 'DEFENDING';
    recordEvent(state, 'ATTACK', playerId, `${actor.displayName} attacks with ${cardLabel(matched.card)}.`, matched.card);
  } else if (matched.type === 'THROW_IN' && matched.card) {
    actor.hand = actor.hand.filter((c) => c.id !== matched.card!.id);
    state.table.push({
      index: state.table.length,
      attackCard: matched.card,
      defenseCard: null,
      attackerId: playerId,
      defenderId: state.currentDefenderId!,
    });
    state.passedPlayers.clear();
    if (!state.defenderTaking) state.phase = 'DEFENDING';
    recordEvent(state, 'THROW_IN', playerId, `${actor.displayName} throws in ${cardLabel(matched.card)}.`, matched.card);
  } else if (matched.type === 'DEFEND' && matched.card && typeof matched.targetAttackIndex === 'number') {
    actor.hand = actor.hand.filter((c) => c.id !== matched.card!.id);
    const pair = state.table[matched.targetAttackIndex];
    pair.defenseCard = matched.card;
    state.passedPlayers.clear();
    if (state.table.every((p) => p.defenseCard !== null)) {
      state.phase = 'ATTACKING';
    }
    recordEvent(
      state,
      'DEFEND',
      playerId,
      `${actor.displayName} beats ${cardLabel(pair.attackCard)} with ${cardLabel(matched.card)}.`,
      matched.card,
      pair.attackCard
    );
  } else if (matched.type === 'TRANSFER' && matched.card) {
    actor.hand = actor.hand.filter((c) => c.id !== matched.card!.id);
    const nextDefId = nextActiveAfter(state, playerId)!;
    const nextDef = state.players.find((p) => p.playerId === nextDefId)!;
    for (const pair of state.table) {
      pair.defenderId = nextDefId;
    }
    state.table.push({
      index: state.table.length,
      attackCard: matched.card,
      defenseCard: null,
      attackerId: playerId,
      defenderId: nextDefId,
    });
    state.currentAttackerId = playerId;
    state.currentDefenderId = nextDefId;
    state.defenderInitialHandSize = nextDef.hand.length;
    state.passedPlayers.clear();
    state.phase = 'DEFENDING';
    recordEvent(
      state,
      'TRANSFER',
      playerId,
      `${actor.displayName} transfers with ${cardLabel(matched.card)} to ${nextDef.displayName}.`,
      matched.card
    );
  } else if (matched.type === 'TAKE_CARDS') {
    state.defenderTaking = true;
    state.passedPlayers.clear();
    state.phase = 'DEFENDER_TAKING';
    recordEvent(state, 'TAKE_DECLARED', playerId, `${actor.displayName} decides to take the cards.`);
  } else if (matched.type === 'PASS') {
    state.passedPlayers.add(playerId);
    recordEvent(state, 'PASS', playerId, `${actor.displayName} passes.`);
  }

  // Check bout resolution
  if (state.table.length > 0 && state.phase !== 'FINISHED') {
    const maxBout = computeMaxBoutCards(state);
    const eligible = getEligibleThrowers(state);
    const allDefended = state.table.every((p) => p.defenseCard !== null);
    const allPassed = eligible.every((id) => state.passedPlayers.has(id));
    const capReached = state.table.length >= maxBout;
    const defOutEmptyDeck =
      state.deck.length === 0 &&
      (state.players.find((p) => p.playerId === state.currentDefenderId)?.hand.length ?? 0) === 0;

    const ready = state.defenderTaking
      ? capReached || eligible.length === 0 || allPassed
      : allDefended && (capReached || eligible.length === 0 || allPassed || defOutEmptyDeck);

    if (ready) {
      resolveBout(state);
    }
  }
}

function resolveBout(state: InternalGameState): void {
  const oldAttackerId = state.currentAttackerId!;
  const oldDefenderId = state.currentDefenderId!;
  const oldAttPos = state.players.findIndex((p) => p.playerId === oldAttackerId);
  const oldDefPos = state.players.findIndex((p) => p.playerId === oldDefenderId);
  const defender = state.players[oldDefPos];
  const took = state.defenderTaking;

  if (took) {
    let picked = 0;
    for (const pair of state.table) {
      defender.hand.push(pair.attackCard);
      picked += 1;
      if (pair.defenseCard) {
        defender.hand.push(pair.defenseCard);
        picked += 1;
      }
    }
    defender.hand.sort((a, b) => compareWithTrump(a, b, state.trumpSuit));
    recordEvent(state, 'BOUT_TAKEN', oldDefenderId, `${defender.displayName} picked up ${picked} cards.`);
  } else {
    for (const pair of state.table) {
      state.discardPile.push(pair.attackCard);
      if (pair.defenseCard) state.discardPile.push(pair.defenseCard);
    }
    recordEvent(state, 'BOUT_DEFENDED', oldDefenderId, `${defender.displayName} defended successfully (Bito).`);
  }

  state.table = [];
  state.passedPlayers.clear();
  state.defenderTaking = false;

  if (state.deck.length > 0) {
    const drawOrder: PlayerHandState[] = [];
    const n = state.players.length;
    for (let offset = 0; offset < n; offset++) {
      const p = state.players[(oldAttPos + offset) % n];
      if (!p.finished && p.playerId !== oldDefenderId) drawOrder.push(p);
    }
    if (!took && !defender.finished) drawOrder.push(defender);

    for (const p of drawOrder) {
      while (p.hand.length < 6 && state.deck.length > 0) {
        p.hand.push(state.deck.shift()!);
      }
      p.hand.sort((a, b) => compareWithTrump(a, b, state.trumpSuit));
    }
  }

  if (state.deck.length === 0) {
    const n = state.players.length;
    for (let offset = 0; offset < n; offset++) {
      const p = state.players[(oldAttPos + offset) % n];
      if (!p.finished && p.hand.length === 0) {
        p.finished = true;
        p.finishOrder = state.winnersOrder.length + 1;
        state.winnersOrder.push(p.playerId);
        recordEvent(state, 'PLAYER_OUT', p.playerId, `${p.displayName} finished in place #${p.finishOrder}.`);
      }
    }
  }

  const remaining = state.players.filter((p) => !p.finished);
  if (remaining.length <= 1) {
    state.phase = 'FINISHED';
    state.currentAttackerId = null;
    state.currentDefenderId = null;
    if (remaining.length === 0) {
      state.draw = true;
      state.loserId = null;
      recordEvent(state, 'GAME_OVER', null, 'Game ended in a draw.');
    } else {
      state.draw = false;
      state.loserId = remaining[0].playerId;
      recordEvent(state, 'GAME_OVER', remaining[0].playerId, `${remaining[0].displayName} is the Durak!`);
    }
    return;
  }

  let nextAttId: string;
  if (took || defender.finished) {
    nextAttId = nextActiveFromSeat(state, oldDefPos)!;
  } else {
    nextAttId = oldDefenderId;
  }
  const nextDefId = nextActiveAfter(state, nextAttId)!;
  state.currentAttackerId = nextAttId;
  state.currentDefenderId = nextDefId;
  state.defenderInitialHandSize = state.players.find((p) => p.playerId === nextDefId)!.hand.length;
  state.boutNumber += 1;
  state.phase = 'ATTACKING';
}

function nextActiveFromSeat(state: InternalGameState, seatPos: number): string | null {
  const n = state.players.length;
  for (let offset = 1; offset <= n; offset++) {
    const p = state.players[(seatPos + offset) % n];
    if (!p.finished) return p.playerId;
  }
  return null;
}

function buildObservation(state: InternalGameState, viewerId: string): PlayerObservation {
  const viewer = state.players.find((p) => p.playerId === viewerId)!;
  const players: PublicPlayerView[] = state.players.map((p) => ({
    playerId: p.playerId,
    displayName: p.displayName,
    seatIndex: p.seatIndex,
    bot: p.bot,
    cardCount: p.hand.length,
    finished: p.finished,
    finishOrder: p.finishOrder,
    passed: state.passedPlayers.has(p.playerId),
  }));

  const finished = state.phase === 'FINISHED';
  const loser = state.loserId ? state.players.find((p) => p.playerId === state.loserId) : null;
  const result: GameResult = {
    finished,
    draw: state.draw,
    winnersOrder: [...state.winnersOrder],
    loserId: state.loserId,
    summary: finished
      ? state.draw
        ? 'Game ended in a draw — all remaining players emptied their hands together.'
        : `${loser?.displayName ?? 'Player'} is the Durak.`
      : '',
  };

  return {
    viewerId,
    config: state.config,
    phase: state.phase,
    trumpSuit: state.trumpSuit,
    trumpCard: state.trumpCard,
    deckRemaining: state.deck.length,
    discardCount: state.discardPile.length,
    boutNumber: state.boutNumber,
    maxBoutCards: computeMaxBoutCards(state),
    hand: [...viewer.hand],
    players,
    table: state.table.map((t) => ({ ...t })),
    currentAttackerId: state.currentAttackerId,
    currentDefenderId: state.currentDefenderId,
    defenderTaking: state.defenderTaking,
    legalActions: computeLegalActions(state, viewerId),
    recentEvents: state.eventHistory.slice(-25),
    result,
  };
}

function chooseBotMove(state: InternalGameState): { botId: string; action: GameAction } | null {
  if (state.phase === 'FINISHED') return null;
  const prio = (id: string) =>
    id === state.currentDefenderId ? 0 : id === state.currentAttackerId ? 1 : 2;
  const bots = state.players
    .filter((p) => p.bot && !p.finished)
    .sort((a, b) => prio(a.playerId) - prio(b.playerId));

  for (const bot of bots) {
    const legal = computeLegalActions(state, bot.playerId);
    if (legal.length === 0) continue;

    const trump = state.trumpSuit;
    const endgame = state.deck.length === 0;
    const transfers = legal
      .filter((a) => a.type === 'TRANSFER' && (endgame || a.card?.suit !== trump))
      .sort((a, b) => compareWithTrump(a.card!, b.card!, trump));
    if (transfers.length > 0) return { botId: bot.playerId, action: transfers[0] };

    const primary = legal
      .filter((a) => a.type === 'ATTACK' || a.type === 'DEFEND')
      .sort((a, b) => compareWithTrump(a.card!, b.card!, trump));
    if (primary.length > 0) return { botId: bot.playerId, action: primary[0] };

    const throwIns = legal
      .filter((a) => a.type === 'THROW_IN' && (a.card?.suit !== trump || (endgame && RANK_STRENGTH[a.card!.rank] <= 10)))
      .sort((a, b) => compareWithTrump(a.card!, b.card!, trump));
    if (throwIns.length > 0) return { botId: bot.playerId, action: throwIns[0] };

    const pass = legal.find((a) => a.type === 'PASS');
    return { botId: bot.playerId, action: pass ?? legal[0] };
  }
  return null;
}

const rooms = new Map<string, RoomRecord>();
const socketsByRoom = new Map<string, Map<string, WebSocket>>();

function normalizeCode(code: string): string {
  return code.trim().toUpperCase();
}

function generateRoomCode(): string {
  const chars = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
  for (let attempt = 0; attempt < 25; attempt++) {
    let code = '';
    for (let i = 0; i < 6; i++) {
      code += chars[crypto.randomInt(0, chars.length)];
    }
    if (!rooms.has(code)) return code;
  }
  throw new Error('Could not generate room code');
}

function tokensMatch(expected: string, provided: string): boolean {
  if (!expected || !provided) return false;
  const a = Buffer.from(expected, 'utf8');
  const b = Buffer.from(provided, 'utf8');
  if (a.length !== b.length) return false;
  return crypto.timingSafeEqual(a, b);
}

function toRoomView(room: RoomRecord): RoomView {
  return {
    roomCode: room.roomCode,
    status: room.status,
    hostPlayerId: room.hostPlayerId,
    config: room.config,
    members: room.members.map((m, idx) => ({
      playerId: m.playerId,
      displayName: m.displayName,
      seatIndex: idx,
      host: m.playerId === room.hostPlayerId,
      bot: m.bot,
      connected: m.connected,
    })),
  };
}

function sendWs(ws: WebSocket | undefined, payload: unknown): void {
  if (ws && ws.readyState === WebSocket.OPEN) {
    ws.send(JSON.stringify(payload));
  }
}

function broadcastRoom(room: RoomRecord): void {
  const map = socketsByRoom.get(room.roomCode);
  if (!map) return;
  const msg = { type: 'ROOM_UPDATED', room: toRoomView(room) };
  for (const ws of map.values()) {
    sendWs(ws, msg);
  }
}

function broadcastObservations(room: RoomRecord): void {
  if (!room.gameState) return;
  const map = socketsByRoom.get(room.roomCode);
  if (!map) return;
  for (const member of room.members) {
    if (!member.bot) {
      const ws = map.get(member.playerId);
      sendWs(ws, { type: 'GAME_STATE', observation: buildObservation(room.gameState, member.playerId) });
    }
  }
}

function scheduleBotTurn(roomCode: string): void {
  setTimeout(() => {
    const room = rooms.get(roomCode);
    if (!room || !room.gameState || room.gameState.phase === 'FINISHED') return;
    const move = chooseBotMove(room.gameState);
    if (!move) return;
    applyGameAction(room.gameState, move.botId, move.action);
    const finishedAfter = (room.gameState as InternalGameState).phase === 'FINISHED';
    if (finishedAfter) {
      room.status = 'FINISHED';
      broadcastRoom(room);
    }
    broadcastObservations(room);
    if (!finishedAfter && chooseBotMove(room.gameState)) {
      scheduleBotTurn(roomCode);
    }
  }, 600);
}

function extractToken(req: Request): string {
  const headerToken = req.header('X-Player-Token');
  if (headerToken?.trim()) return headerToken.trim();
  const auth = req.header('Authorization');
  if (auth?.startsWith('Bearer ')) return auth.slice(7).trim();
  return '';
}

function findMember(room: RoomRecord, token: string): PlayerSession | undefined {
  return room.members.find((m) => !m.bot && tokensMatch(m.sessionToken, token));
}

function sanitizeName(raw: unknown): string {
  if (typeof raw !== 'string') throw new Error('Display name is required.');
  const trimmed = raw.trim().replace(/\s+/g, ' ');
  if (trimmed.length < 2 || trimmed.length > 24) {
    throw new Error('Display name must be between 2 and 24 characters.');
  }
  return trimmed;
}

async function startServer() {
  const app = express();
  app.use(express.json());

  app.post('/api/rooms', (req: Request, res: Response) => {
    try {
      const body = req.body as Partial<CreateRoomPayload>;
      const displayName = sanitizeName(body.displayName);
      const maxPlayers = Number(body.maxPlayers ?? 4);
      if (!Number.isInteger(maxPlayers) || maxPlayers < 2 || maxPlayers > 6) {
        res.status(400).json({ code: 'VALIDATION_ERROR', message: 'maxPlayers must be between 2 and 6.' });
        return;
      }
      const config: GameConfig = {
        mode: body.mode === 'THROW_IN' ? 'TRANSFER' : 'TRANSFER',
        deckSize: body.deckSize === 'FIFTY_TWO' ? 'FIFTY_TWO' : 'THIRTY_SIX',
        maxPlayers,
        limitFirstBoutToFive: Boolean(body.limitFirstBoutToFive ?? true),
        throwInRule: body.throwInRule === 'NEIGHBORS_ONLY' ? 'NEIGHBORS_ONLY' : 'ANY_ACTIVE_PLAYER',
      };
      const playerId = `p-${crypto.randomUUID().slice(0, 8)}`;
      const sessionToken = crypto.randomBytes(24).toString('base64url');
      const roomCode = generateRoomCode();
      const room: RoomRecord = {
        roomCode,
        hostPlayerId: playerId,
        config,
        status: 'LOBBY',
        members: [{ playerId, sessionToken, displayName, bot: false, connected: true }],
        gameState: null,
      };
      rooms.set(roomCode, room);
      res.status(201).json({ room: toRoomView(room), playerId, sessionToken });
    } catch (err) {
      res.status(400).json({ code: 'BAD_REQUEST', message: err instanceof Error ? err.message : 'Invalid request.' });
    }
  });

  app.post('/api/rooms/:roomCode/join', (req: Request, res: Response) => {
    const room = rooms.get(normalizeCode(req.params.roomCode));
    if (!room) {
      res.status(404).json({ code: 'ROOM_NOT_FOUND', message: 'Room not found.' });
      return;
    }
    const { displayName, sessionToken } = (req.body ?? {}) as { displayName?: string; sessionToken?: string };
    if (sessionToken) {
      const existing = findMember(room, sessionToken);
      if (existing) {
        existing.connected = true;
        broadcastRoom(room);
        res.json({ room: toRoomView(room), playerId: existing.playerId, sessionToken: existing.sessionToken });
        return;
      }
    }
    if (room.status !== 'LOBBY') {
      res.status(409).json({ code: 'GAME_ALREADY_STARTED', message: 'Game has already started.' });
      return;
    }
    if (room.members.length >= room.config.maxPlayers) {
      res.status(409).json({ code: 'ROOM_FULL', message: 'Room is full.' });
      return;
    }
    try {
      const cleaned = sanitizeName(displayName);
      if (room.members.some((m) => m.displayName.toLowerCase() === cleaned.toLowerCase())) {
        res.status(409).json({ code: 'NAME_TAKEN', message: 'Display name is already taken in this room.' });
        return;
      }
      const playerId = `p-${crypto.randomUUID().slice(0, 8)}`;
      const newToken = crypto.randomBytes(24).toString('base64url');
      room.members.push({ playerId, sessionToken: newToken, displayName: cleaned, bot: false, connected: true });
      broadcastRoom(room);
      res.json({ room: toRoomView(room), playerId, sessionToken: newToken });
    } catch (err) {
      res.status(400).json({ code: 'INVALID_NAME', message: err instanceof Error ? err.message : 'Invalid name.' });
    }
  });

  app.get('/api/rooms/:roomCode', (req: Request, res: Response) => {
    const room = rooms.get(normalizeCode(req.params.roomCode));
    if (!room) {
      res.status(404).json({ code: 'ROOM_NOT_FOUND', message: 'Room not found.' });
      return;
    }
    res.json(toRoomView(room));
  });

  app.post('/api/rooms/:roomCode/bots', (req: Request, res: Response) => {
    const room = rooms.get(normalizeCode(req.params.roomCode));
    if (!room) {
      res.status(404).json({ code: 'ROOM_NOT_FOUND', message: 'Room not found.' });
      return;
    }
    const caller = findMember(room, extractToken(req));
    if (!caller) {
      res.status(401).json({ code: 'INVALID_SESSION', message: 'Invalid player token.' });
      return;
    }
    if (caller.playerId !== room.hostPlayerId) {
      res.status(403).json({ code: 'HOST_REQUIRED', message: 'Only the host can add bots.' });
      return;
    }
    if (room.status !== 'LOBBY' || room.members.length >= room.config.maxPlayers) {
      res.status(409).json({ code: 'ROOM_FULL', message: 'Cannot add bot.' });
      return;
    }
    const botNum = room.members.filter((m) => m.bot).length + 1;
    room.members.push({
      playerId: `bot-${crypto.randomUUID().slice(0, 6)}`,
      sessionToken: '',
      displayName: `Bot ${botNum}`,
      bot: true,
      connected: true,
    });
    broadcastRoom(room);
    res.json(toRoomView(room));
  });

  app.post('/api/rooms/:roomCode/start', (req: Request, res: Response) => {
    const room = rooms.get(normalizeCode(req.params.roomCode));
    if (!room) {
      res.status(404).json({ code: 'ROOM_NOT_FOUND', message: 'Room not found.' });
      return;
    }
    const caller = findMember(room, extractToken(req));
    if (!caller) {
      res.status(401).json({ code: 'INVALID_SESSION', message: 'Invalid player token.' });
      return;
    }
    if (caller.playerId !== room.hostPlayerId) {
      res.status(403).json({ code: 'HOST_REQUIRED', message: 'Only the host can start the game.' });
      return;
    }
    if (room.members.length < 2) {
      res.status(409).json({ code: 'NOT_ENOUGH_PLAYERS', message: 'At least 2 players are required.' });
      return;
    }
    room.gameState = createInitialGameState(room.config, room.members);
    room.status = 'IN_GAME';
    broadcastRoom(room);
    broadcastObservations(room);
    scheduleBotTurn(room.roomCode);
    res.json(toRoomView(room));
  });

  app.post('/api/rooms/:roomCode/rematch', (req: Request, res: Response) => {
    const room = rooms.get(normalizeCode(req.params.roomCode));
    if (!room) {
      res.status(404).json({ code: 'ROOM_NOT_FOUND', message: 'Room not found.' });
      return;
    }
    const caller = findMember(room, extractToken(req));
    if (!caller || caller.playerId !== room.hostPlayerId) {
      res.status(403).json({ code: 'HOST_REQUIRED', message: 'Only the host can reset to lobby.' });
      return;
    }
    room.gameState = null;
    room.status = 'LOBBY';
    broadcastRoom(room);
    res.json(toRoomView(room));
  });

  app.post('/api/rooms/:roomCode/leave', (req: Request, res: Response) => {
    const room = rooms.get(normalizeCode(req.params.roomCode));
    if (!room) {
      res.status(404).json({ code: 'ROOM_NOT_FOUND', message: 'Room not found.' });
      return;
    }
    const caller = findMember(room, extractToken(req));
    if (!caller) {
      res.status(401).json({ code: 'INVALID_SESSION', message: 'Invalid player token.' });
      return;
    }
    if (room.status === 'LOBBY') {
      room.members = room.members.filter((m) => m.playerId !== caller.playerId);
      if (!room.members.some((m) => !m.bot)) {
        rooms.delete(room.roomCode);
        res.json({ roomCode: room.roomCode, status: 'FINISHED', hostPlayerId: null, config: room.config, members: [] });
        return;
      }
      if (caller.playerId === room.hostPlayerId) {
        const nextHost = room.members.find((m) => !m.bot);
        if (nextHost) room.hostPlayerId = nextHost.playerId;
      }
    } else {
      caller.connected = false;
    }
    broadcastRoom(room);
    res.json(toRoomView(room));
  });

  app.get('/api/rooms/:roomCode/state', (req: Request, res: Response) => {
    const room = rooms.get(normalizeCode(req.params.roomCode));
    if (!room) {
      res.status(404).json({ code: 'ROOM_NOT_FOUND', message: 'Room not found.' });
      return;
    }
    const caller = findMember(room, extractToken(req));
    if (!caller) {
      res.status(401).json({ code: 'INVALID_SESSION', message: 'Invalid player token.' });
      return;
    }
    if (!room.gameState) {
      res.status(409).json({ code: 'GAME_NOT_STARTED', message: 'Game has not started yet.' });
      return;
    }
    res.json(buildObservation(room.gameState, caller.playerId));
  });

  app.post('/api/rooms/:roomCode/action', (req: Request, res: Response) => {
    const room = rooms.get(normalizeCode(req.params.roomCode));
    if (!room) {
      res.status(404).json({ code: 'ROOM_NOT_FOUND', message: 'Room not found.' });
      return;
    }
    const caller = findMember(room, extractToken(req));
    if (!caller) {
      res.status(401).json({ code: 'INVALID_SESSION', message: 'Invalid player token.' });
      return;
    }
    if (!room.gameState) {
      res.status(409).json({ code: 'GAME_NOT_STARTED', message: 'Game has not started yet.' });
      return;
    }
    try {
      applyGameAction(room.gameState, caller.playerId, req.body.action as GameAction);
      const finishedAfter = (room.gameState as InternalGameState).phase === 'FINISHED';
      if (finishedAfter) {
        room.status = 'FINISHED';
        broadcastRoom(room);
      }
      broadcastObservations(room);
      if (!finishedAfter) {
        scheduleBotTurn(room.roomCode);
      }
      res.json(buildObservation(room.gameState, caller.playerId));
    } catch (err) {
      res.status(400).json({ code: 'ILLEGAL_ACTION', message: err instanceof Error ? err.message : 'Illegal action.' });
    }
  });

  const server = http.createServer(app);
  const wss = new WebSocketServer({ noServer: true });

  server.on('upgrade', (request, socket, head) => {
    const url = new URL(request.url || '/', 'http://localhost');
    if (url.pathname === '/ws/game') {
      wss.handleUpgrade(request, socket, head, (ws) => {
        wss.emit('connection', ws, request);
      });
    }
  });

  wss.on('connection', (ws, request) => {
    const url = new URL(request.url || '/', 'http://localhost');
    const roomCode = normalizeCode(url.searchParams.get('roomCode') || '');
    const token = url.searchParams.get('token') || '';
    const room = rooms.get(roomCode);
    const member = room ? findMember(room, token) : undefined;

    if (!room || !member) {
      sendWs(ws, { type: 'ERROR', errorCode: 'UNAUTHORIZED', errorMessage: 'Invalid room or player token.' });
      ws.close();
      return;
    }

    member.connected = true;
    let roomMap = socketsByRoom.get(room.roomCode);
    if (!roomMap) {
      roomMap = new Map();
      socketsByRoom.set(room.roomCode, roomMap);
    }
    roomMap.set(member.playerId, ws);

    broadcastRoom(room);
    if (room.gameState) {
      sendWs(ws, { type: 'GAME_STATE', observation: buildObservation(room.gameState, member.playerId) });
    }

    ws.on('message', (raw) => {
      try {
        const msg = JSON.parse(raw.toString()) as { type?: string; token?: string; action?: GameAction };
        if (msg.type === 'PING') {
          sendWs(ws, { type: 'PONG' });
          return;
        }
        if (msg.type === 'ACTION' && msg.action && msg.token && tokensMatch(member.sessionToken, msg.token)) {
          if (!room.gameState) {
            sendWs(ws, { type: 'ERROR', errorCode: 'GAME_NOT_STARTED', errorMessage: 'Game not started.' });
            return;
          }
          applyGameAction(room.gameState, member.playerId, msg.action);
          const finishedAfter = (room.gameState as InternalGameState).phase === 'FINISHED';
          if (finishedAfter) {
            room.status = 'FINISHED';
            broadcastRoom(room);
          }
          broadcastObservations(room);
          if (!finishedAfter) {
            scheduleBotTurn(room.roomCode);
          }
        }
      } catch (err) {
        sendWs(ws, {
          type: 'ERROR',
          errorCode: 'ILLEGAL_ACTION',
          errorMessage: err instanceof Error ? err.message : 'Action rejected.',
        });
      }
    });

    ws.on('close', () => {
      const map = socketsByRoom.get(room.roomCode);
      if (map?.get(member.playerId) === ws) {
        map.delete(member.playerId);
        member.connected = false;
        broadcastRoom(room);
      }
    });
  });

  if (process.env.NODE_ENV !== 'production') {
    const vite = await createViteServer({
      server: { middlewareMode: true },
      appType: 'spa',
    });
    app.use(vite.middlewares);
  } else {
    app.use(express.static(path.resolve(process.cwd(), 'dist')));
    app.get('*', (_req, res) => {
      res.sendFile(path.resolve(process.cwd(), 'dist', 'index.html'));
    });
  }

  const port = Number(process.env.PORT || 3000);
  server.listen(port, '0.0.0.0', () => {
    console.log(`Durak preview server listening on port ${port}`);
  });
}

startServer();
