import React, { useState } from 'react';
import type { CreateRoomPayload, DeckSize, GameMode, ThrowInRule } from '../types/durak';

interface CreateRoomPageProps {
  busy: boolean;
  onBack: () => void;
  onCreateRoom: (payload: CreateRoomPayload) => Promise<void>;
}

export function CreateRoomPage({ busy, onBack, onCreateRoom }: CreateRoomPageProps) {
  const [displayName, setDisplayName] = useState('');
  const [mode, setMode] = useState<GameMode>('THROW_IN');
  const [deckSize, setDeckSize] = useState<DeckSize>('THIRTY_SIX');
  const [maxPlayers, setMaxPlayers] = useState<number>(4);
  const [limitFirstBoutToFive, setLimitFirstBoutToFive] = useState(true);
  const [throwInRule, setThrowInRule] = useState<ThrowInRule>('ANY_ACTIVE_PLAYER');
  const [localError, setLocalError] = useState<string | null>(null);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setLocalError(null);
    const trimmed = displayName.trim();
    if (trimmed.length < 2 || trimmed.length > 24) {
      setLocalError('Display name must be between 2 and 24 characters.');
      return;
    }
    await onCreateRoom({
      displayName: trimmed,
      mode,
      deckSize,
      maxPlayers,
      limitFirstBoutToFive,
      throwInRule,
    });
  };

  return (
    <main className="page-shell page-narrow">
      <div className="panel-card">
        <div className="panel-header-row">
          <div>
            <h1 className="panel-title">Create a Durak Table</h1>
            <p className="panel-subtitle">Choose rules, deck size, and table capacity.</p>
          </div>
          <button type="button" className="btn btn-ghost" onClick={onBack}>
            Back
          </button>
        </div>

        <form onSubmit={handleSubmit} className="form-stack">
          <label className="field">
            <span className="field-label">Host Display Name</span>
            <input
              type="text"
              className="input"
              placeholder="Your name at the table"
              maxLength={24}
              value={displayName}
              onChange={(e) => setDisplayName(e.target.value)}
              required
            />
          </label>

          <div className="field">
            <span className="field-label">Game Mode</span>
            <div className="segmented-control">
              <button
                type="button"
                className={`segment-btn ${mode === 'THROW_IN' ? 'segment-active' : ''}`}
                onClick={() => setMode('THROW_IN')}
              >
                Throw-in
              </button>
              <button
                type="button"
                className={`segment-btn ${mode === 'TRANSFER' ? 'segment-active' : ''}`}
                onClick={() => setMode('TRANSFER')}
              >
                Transfer
              </button>
            </div>
          </div>

          <div className="field-row">
            <div className="field">
              <span className="field-label">Deck Size</span>
              <div className="segmented-control">
                <button
                  type="button"
                  className={`segment-btn ${deckSize === 'THIRTY_SIX' ? 'segment-active' : ''}`}
                  onClick={() => setDeckSize('THIRTY_SIX')}
                >
                  36 Cards
                </button>
                <button
                  type="button"
                  className={`segment-btn ${deckSize === 'FIFTY_TWO' ? 'segment-active' : ''}`}
                  onClick={() => setDeckSize('FIFTY_TWO')}
                >
                  52 Cards
                </button>
              </div>
            </div>

            <div className="field">
              <span className="field-label">Max Players</span>
              <div className="segmented-control">
                {[2, 3, 4, 5, 6].map((count) => (
                  <button
                    key={count}
                    type="button"
                    className={`segment-btn ${maxPlayers === count ? 'segment-active' : ''}`}
                    onClick={() => setMaxPlayers(count)}
                  >
                    {count}
                  </button>
                ))}
              </div>
            </div>
          </div>

          <div className="field">
            <span className="field-label">Throw-In Eligibility</span>
            <div className="segmented-control">
              <button
                type="button"
                className={`segment-btn ${throwInRule === 'ANY_ACTIVE_PLAYER' ? 'segment-active' : ''}`}
                onClick={() => setThrowInRule('ANY_ACTIVE_PLAYER')}
              >
                Any Active Player
              </button>
              <button
                type="button"
                className={`segment-btn ${throwInRule === 'NEIGHBORS_ONLY' ? 'segment-active' : ''}`}
                onClick={() => setThrowInRule('NEIGHBORS_ONLY')}
              >
                Neighbors Only
              </button>
            </div>
          </div>

          <label className="checkbox-field">
            <input
              type="checkbox"
              checked={limitFirstBoutToFive}
              onChange={(e) => setLimitFirstBoutToFive(e.target.checked)}
            />
            <span>Limit the opening bout to 5 attack cards (standard East European parlor rule)</span>
          </label>

          {localError && <p className="form-error">{localError}</p>}

          <div className="form-actions">
            <button type="submit" className="btn btn-primary btn-full" disabled={busy}>
              {busy ? 'Creating Table...' : 'Create Table & Open Lobby'}
            </button>
          </div>
        </form>
      </div>
    </main>
  );
}
