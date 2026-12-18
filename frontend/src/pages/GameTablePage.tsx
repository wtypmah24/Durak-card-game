import React, { useEffect, useMemo, useRef, useState } from 'react';
import { PlayingCard } from '../components/PlayingCard';
import type { Card, GameAction, PlayerObservation, PublicPlayerView } from '../types/durak';
import { formatCard, getInitials, isRedSuit, suitName, suitSymbol } from '../utils/cards';
import { playTone } from '../utils/sound';

interface GameTablePageProps {
  observation: PlayerObservation;
  soundEnabled: boolean;
  onAction: (action: GameAction) => void;
}

export function GameTablePage({ observation, soundEnabled, onAction }: GameTablePageProps) {
  const [selectedCardId, setSelectedCardId] = useState<string | null>(null);
  const [dragOverTarget, setDragOverTarget] = useState<number | 'table' | null>(null);
  const prevEventCountRef = useRef<number>(observation.recentEvents.length);

  // Clear selection whenever hand or legal actions update cleanly
  useEffect(() => {
    if (selectedCardId && !observation.hand.some((c) => c.id === selectedCardId)) {
      setSelectedCardId(null);
    }
  }, [observation.hand, selectedCardId]);

  useEffect(() => {
    const latest = observation.recentEvents[observation.recentEvents.length - 1];
    if (observation.recentEvents.length !== prevEventCountRef.current && latest) {
      prevEventCountRef.current = observation.recentEvents.length;
      if (latest.type === 'DEFEND') {
        playTone('defend', soundEnabled);
      } else if (latest.type === 'TAKE_DECLARED' || latest.type === 'BOUT_TAKEN') {
        playTone('take', soundEnabled);
      } else if (latest.type === 'GAME_OVER') {
        playTone('win', soundEnabled);
      } else {
        playTone('card', soundEnabled);
      }
    }
  }, [observation.recentEvents, soundEnabled]);

  const orderedOpponents = useMemo(() => {
    const list = observation.players;
    const selfIdx = list.findIndex((p) => p.playerId === observation.viewerId);
    if (selfIdx < 0) return list;
    const rotated: PublicPlayerView[] = [];
    for (let offset = 1; offset < list.length; offset++) {
      rotated.push(list[(selfIdx + offset) % list.length]);
    }
    return rotated;
  }, [observation.players, observation.viewerId]);

  const selfPlayer = useMemo(
    () => observation.players.find((p) => p.playerId === observation.viewerId),
    [observation.players, observation.viewerId]
  );

  const actionsByCardId = useMemo(() => {
    const map = new Map<string, GameAction[]>();
    for (const action of observation.legalActions) {
      if (action.card) {
        const list = map.get(action.card.id) || [];
        list.push(action);
        map.set(action.card.id, list);
      }
    }
    return map;
  }, [observation.legalActions]);

  const passAction = useMemo(
    () => observation.legalActions.find((a) => a.type === 'PASS') || null,
    [observation.legalActions]
  );
  const takeAction = useMemo(
    () => observation.legalActions.find((a) => a.type === 'TAKE_CARDS') || null,
    [observation.legalActions]
  );

  const selectedCard: Card | null = useMemo(
    () => observation.hand.find((c) => c.id === selectedCardId) || null,
    [observation.hand, selectedCardId]
  );

  const selectedCardActions = useMemo(
    () => (selectedCard ? actionsByCardId.get(selectedCard.id) || [] : []),
    [selectedCard, actionsByCardId]
  );

  const selectedTransferAction = useMemo(
    () => selectedCardActions.find((a) => a.type === 'TRANSFER') || null,
    [selectedCardActions]
  );

  const validDefenseTargetIndices = useMemo(() => {
    const set = new Set<number>();
    for (const a of selectedCardActions) {
      if (a.type === 'DEFEND' && typeof a.targetAttackIndex === 'number') {
        set.add(a.targetAttackIndex);
      }
    }
    return set;
  }, [selectedCardActions]);

  const isAttacker = observation.currentAttackerId === observation.viewerId;
  const isDefender = observation.currentDefenderId === observation.viewerId;

  const statusHeadline = useMemo(() => {
    const attacker = observation.players.find((p) => p.playerId === observation.currentAttackerId);
    const defender = observation.players.find((p) => p.playerId === observation.currentDefenderId);

    if (observation.defenderTaking) {
      if (isDefender) {
        return 'You declared Take — waiting for opponents to finish throwing in.';
      }
      return `${defender?.displayName || 'Defender'} is taking — throw in matching ranks or Pass.`;
    }
    if (isDefender) {
      const undefended = observation.table.filter((p) => !p.defenseCard).length;
      if (undefended > 0) {
        return `Your defense — beat ${undefended} attacking card${undefended > 1 ? 's' : ''} or Take.`;
      }
      return 'All cards defended — waiting for attackers to throw in or Pass.';
    }
    if (isAttacker && observation.table.length === 0) {
      return `Your turn to attack ${defender?.displayName || 'Defender'}.`;
    }
    if (observation.legalActions.length > 0) {
      return 'Your turn — throw in a matching rank or Pass to end the bout.';
    }
    return `${attacker?.displayName || 'Attacker'} vs ${defender?.displayName || 'Defender'}`;
  }, [observation, isAttacker, isDefender]);

  const handleCardClick = (card: Card) => {
    const cardActions = actionsByCardId.get(card.id) || [];
    if (cardActions.length === 0) {
      return;
    }

    // If already selected and has a single direct attack/throw-in or single-target defend (no ambiguity), execute it.
    if (selectedCardId === card.id) {
      if (cardActions.length === 1) {
        onAction(cardActions[0]);
        setSelectedCardId(null);
        return;
      }
      setSelectedCardId(null);
      return;
    }

    // Single tap directly selects, or if only 1 attack/throwIn exists and user wants fast play, selecting highlights targets clearly.
    setSelectedCardId(card.id);
  };

  const handlePairClick = (pairIndex: number) => {
    if (!selectedCard) return;
    const match = selectedCardActions.find(
      (a) => a.type === 'DEFEND' && a.targetAttackIndex === pairIndex
    );
    if (match) {
      onAction(match);
      setSelectedCardId(null);
    }
  };

  const handlePlaySelectedPrimary = () => {
    if (!selectedCard || selectedCardActions.length === 0) return;
    const direct = selectedCardActions.find(
      (a) => a.type === 'ATTACK' || a.type === 'THROW_IN'
    );
    if (direct) {
      onAction(direct);
      setSelectedCardId(null);
      return;
    }
    const defends = selectedCardActions.filter((a) => a.type === 'DEFEND');
    if (defends.length === 1 && !selectedTransferAction) {
      onAction(defends[0]);
      setSelectedCardId(null);
    }
  };

  const handleCardDragStart = (e: React.DragEvent<HTMLButtonElement>, card: Card) => {
    e.dataTransfer.setData('text/plain', card.id);
    e.dataTransfer.effectAllowed = 'move';
    setSelectedCardId(card.id);
  };

  const handleDropOnTable = (e: React.DragEvent<HTMLDivElement>) => {
    e.preventDefault();
    setDragOverTarget(null);
    const cardId = e.dataTransfer.getData('text/plain') || selectedCardId;
    if (!cardId) return;
    const actions = actionsByCardId.get(cardId) || [];
    const direct = actions.find((a) => a.type === 'ATTACK' || a.type === 'THROW_IN');
    if (direct) {
      onAction(direct);
      setSelectedCardId(null);
      return;
    }
    const transfer = actions.find((a) => a.type === 'TRANSFER');
    if (transfer && actions.length === 1) {
      onAction(transfer);
      setSelectedCardId(null);
      return;
    }
    const defends = actions.filter((a) => a.type === 'DEFEND');
    if (defends.length === 1) {
      onAction(defends[0]);
      setSelectedCardId(null);
    }
  };

  const handleDropOnPair = (e: React.DragEvent<HTMLDivElement>, pairIndex: number) => {
    e.preventDefault();
    e.stopPropagation();
    setDragOverTarget(null);
    const cardId = e.dataTransfer.getData('text/plain') || selectedCardId;
    if (!cardId) return;
    const actions = actionsByCardId.get(cardId) || [];
    const match = actions.find(
      (a) => a.type === 'DEFEND' && a.targetAttackIndex === pairIndex
    );
    if (match) {
      onAction(match);
      setSelectedCardId(null);
    }
  };

  const canQuickPlaySelected =
    selectedCardActions.some((a) => a.type === 'ATTACK' || a.type === 'THROW_IN') ||
    (selectedCardActions.filter((a) => a.type === 'DEFEND').length === 1 && !selectedTransferAction);

  return (
    <main className="table-viewport">
      <div className="felt-arena">
        {/* Opponents row around top of table */}
        <section className="opponents-arc" aria-label="Opponents">
          {orderedOpponents.map((opp) => {
            const isOppAttacker = opp.playerId === observation.currentAttackerId;
            const isOppDefender = opp.playerId === observation.currentDefenderId;
            const roleText = opp.finished
              ? `Out #${opp.finishOrder}`
              : isOppDefender
              ? observation.defenderTaking
                ? 'Taking'
                : 'Defender'
              : isOppAttacker
              ? 'Attacker'
              : opp.passed
              ? 'Passed'
              : 'Waiting';

            return (
              <div
                key={opp.playerId}
                className={`opponent-seat ${isOppAttacker || isOppDefender ? 'seat-active' : ''} ${
                  opp.finished ? 'seat-finished' : ''
                }`}
              >
                <div className="seat-head">
                  <span className="avatar-circle avatar-sm">{getInitials(opp.displayName)}</span>
                  <div className="seat-info">
                    <span className="seat-name">
                      {opp.displayName}
                      {opp.bot ? ' · Bot' : ''}
                    </span>
                    <span className="seat-role">
                      {roleText} · <span className="tabular-nums">{opp.cardCount}</span> cards
                    </span>
                  </div>
                </div>

                {!opp.finished && (
                  <div className="mini-card-fan" aria-hidden="true">
                    {Array.from({ length: Math.min(6, opp.cardCount) }).map((_, i) => (
                      <span key={i} className="mini-card-back" />
                    ))}
                  </div>
                )}
              </div>
            );
          })}
        </section>

        {/* Center playing felt: Talon + Battle Zone + Event Log */}
        <section className="table-center-grid">
          <aside className="talon-zone" aria-label="Deck and trump">
            <div className="talon-stack">
              {observation.deckRemaining > 0 && observation.trumpCard ? (
                <div className="talon-visual">
                  <div className="trump-card-under">
                    <PlayingCard card={observation.trumpCard} compact trump />
                  </div>
                  {observation.deckRemaining > 1 && (
                    <div className="deck-top-back">
                      <PlayingCard faceDown compact />
                    </div>
                  )}
                </div>
              ) : (
                <div className={`empty-talon-emblem ${isRedSuit(observation.trumpSuit) ? 'suit-red' : 'suit-black'}`}>
                  <span className="empty-talon-suit">{suitSymbol(observation.trumpSuit)}</span>
                  <span className="empty-talon-label">Deck Empty</span>
                </div>
              )}
            </div>

            <div className="talon-stats">
              <div className="talon-stat-row">
                <span>Trump</span>
                <strong className={isRedSuit(observation.trumpSuit) ? 'suit-red' : ''}>
                  {suitSymbol(observation.trumpSuit)} {suitName(observation.trumpSuit)}
                </strong>
              </div>
              <div className="talon-stat-row">
                <span>Deck</span>
                <strong className="tabular-nums">{observation.deckRemaining}</strong>
              </div>
              <div className="talon-stat-row">
                <span>Discard</span>
                <strong className="tabular-nums">{observation.discardCount}</strong>
              </div>
              <div className="talon-stat-row">
                <span>Bout</span>
                <strong className="tabular-nums">{observation.boutNumber}</strong>
              </div>
            </div>
          </aside>

          <div
            className={`battle-zone ${dragOverTarget === 'table' ? 'battle-zone-drop' : ''}`}
            onDragOver={(e) => {
              e.preventDefault();
              setDragOverTarget('table');
            }}
            onDragLeave={() => setDragOverTarget(null)}
            onDrop={handleDropOnTable}
          >
            {observation.table.length === 0 ? (
              <div className="battle-empty">
                <p className="battle-empty-title">
                  {isAttacker ? 'Select or drag a card here to open the attack' : 'Waiting for opening attack card'}
                </p>
                <p className="battle-empty-sub">
                  Bout {observation.boutNumber} · Up to {observation.maxBoutCards} cards
                </p>
              </div>
            ) : (
              <div className="battle-pairs">
                {observation.table.map((pair) => {
                  const isTarget = validDefenseTargetIndices.has(pair.index);
                  return (
                    <div
                      key={pair.index}
                      className={`battle-pair ${isTarget ? 'pair-targetable' : ''} ${
                        dragOverTarget === pair.index ? 'pair-drop-active' : ''
                      }`}
                      onClick={() => handlePairClick(pair.index)}
                      onDragOver={(e) => {
                        if (!pair.defenseCard) {
                          e.preventDefault();
                          setDragOverTarget(pair.index);
                        }
                      }}
                      onDragLeave={() => setDragOverTarget(null)}
                      onDrop={(e) => handleDropOnPair(e, pair.index)}
                    >
                      <div className="pair-attack">
                        <PlayingCard
                          card={pair.attackCard}
                          trump={pair.attackCard.suit === observation.trumpSuit}
                        />
                      </div>
                      {pair.defenseCard ? (
                        <div className="pair-defense">
                          <PlayingCard
                            card={pair.defenseCard}
                            trump={pair.defenseCard.suit === observation.trumpSuit}
                          />
                        </div>
                      ) : (
                        <div className="pair-undefended-hint">
                          {isTarget ? 'Beat' : 'Open'}
                        </div>
                      )}
                    </div>
                  );
                })}
              </div>
            )}
          </div>

          <aside className="events-panel" aria-label="Recent table activity">
            <h2 className="events-title">Table Log</h2>
            <ul className="events-list">
              {[...observation.recentEvents].reverse().slice(0, 8).map((ev) => (
                <li key={ev.sequence} className="event-item">
                  {ev.description}
                </li>
              ))}
            </ul>
          </aside>
        </section>

        {/* Viewer Action Bar & Hand */}
        <section className="player-dock" aria-label="Your hand and controls">
          <div className="turn-bar">
            <div className="turn-status-copy">
              <span className="turn-role-label">
                {selfPlayer?.finished
                  ? `Finished #${selfPlayer.finishOrder}`
                  : isDefender
                  ? 'You are Defending'
                  : isAttacker
                  ? 'You are Attacking'
                  : 'Throw-In Seat'}
              </span>
              <span className="turn-headline">{statusHeadline}</span>
            </div>

            <div className="turn-actions">
              {selectedCard && canQuickPlaySelected && (
                <button type="button" className="btn btn-gold" onClick={handlePlaySelectedPrimary}>
                  Play {formatCard(selectedCard)}
                </button>
              )}

              {selectedCard && selectedTransferAction && (
                <button
                  type="button"
                  className="btn btn-primary"
                  onClick={() => {
                    onAction(selectedTransferAction);
                    setSelectedCardId(null);
                  }}
                >
                  Transfer with {formatCard(selectedCard)}
                </button>
              )}

              {passAction && (
                <button type="button" className="btn btn-gold" onClick={() => onAction(passAction)}>
                  {observation.defenderTaking ? 'Done Throwing In' : 'End Attack (Bito)'}
                </button>
              )}

              {takeAction && (
                <button type="button" className="btn btn-danger" onClick={() => onAction(takeAction)}>
                  Take Cards
                </button>
              )}
            </div>
          </div>

          {selectedCard && validDefenseTargetIndices.size > 0 && (
            <p className="selection-hint">
              Click a glowing open card on the table to beat it with {formatCard(selectedCard)}.
            </p>
          )}

          <div className="player-hand" role="list" aria-label="Your cards">
            {observation.hand.length === 0 ? (
              <p className="empty-hand-note">
                {selfPlayer?.finished ? 'You have shed all your cards!' : 'No cards in hand.'}
              </p>
            ) : (
              observation.hand.map((card) => {
                const legalForCard = actionsByCardId.get(card.id) || [];
                const isPlayable = legalForCard.length > 0;
                const isSelected = selectedCardId === card.id;
                return (
                  <div key={card.id} className="hand-card-slot" role="listitem">
                    <PlayingCard
                      card={card}
                      selected={isSelected}
                      playable={isPlayable}
                      dimmed={observation.legalActions.length > 0 && !isPlayable}
                      trump={card.suit === observation.trumpSuit}
                      draggable={isPlayable}
                      onClick={() => handleCardClick(card)}
                      onDragStart={(e) => handleCardDragStart(e, card)}
                    />
                  </div>
                );
              })
            )}
          </div>
        </section>
      </div>
    </main>
  );
}
