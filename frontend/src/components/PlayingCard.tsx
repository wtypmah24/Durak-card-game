import React from 'react';
import type { Card } from '../types/durak';
import { isRedSuit, rankLabel, suitSymbol } from '../utils/cards';

interface PlayingCardProps {
  card?: Card;
  faceDown?: boolean;
  selected?: boolean;
  playable?: boolean;
  dimmed?: boolean;
  trump?: boolean;
  compact?: boolean;
  draggable?: boolean;
  onClick?: () => void;
  onDragStart?: (e: React.DragEvent<HTMLButtonElement>) => void;
  ariaLabel?: string;
}

export function PlayingCard({
  card,
  faceDown = false,
  selected = false,
  playable = false,
  dimmed = false,
  trump = false,
  compact = false,
  draggable = false,
  onClick,
  onDragStart,
  ariaLabel,
}: PlayingCardProps) {
  if (faceDown || !card) {
    return (
      <div
        className={`card-shell card-back ${compact ? 'card-compact' : ''}`}
        aria-label={ariaLabel || 'Face-down card'}
      >
        <div className="card-back-art" />
      </div>
    );
  }

  const red = isRedSuit(card.suit);
  const symbol = suitSymbol(card.suit);
  const rank = rankLabel(card.rank);
  const classes = [
    'card-shell',
    'card-face',
    red ? 'suit-red' : 'suit-black',
    compact ? 'card-compact' : '',
    selected ? 'card-selected' : '',
    playable ? 'card-playable' : '',
    dimmed ? 'card-dimmed' : '',
    trump ? 'card-trump' : '',
  ]
    .filter(Boolean)
    .join(' ');

  return (
    <button
      type="button"
      className={classes}
      onClick={onClick}
      draggable={draggable}
      onDragStart={onDragStart}
      disabled={!onClick && !draggable}
      aria-label={ariaLabel || `${rank} of ${card.suit.toLowerCase()}`}
      aria-pressed={selected}
    >
      <span className="card-corner card-corner-top">
        <span className="card-rank">{rank}</span>
        <span className="card-suit-sm">{symbol}</span>
      </span>

      <span className="card-center-pip" aria-hidden="true">
        {symbol}
      </span>

      <span className="card-corner card-corner-bottom" aria-hidden="true">
        <span className="card-rank">{rank}</span>
        <span className="card-suit-sm">{symbol}</span>
      </span>
    </button>
  );
}
