import React, { useState } from 'react';

interface HomePageProps {
  initialRoomCode?: string;
  busy: boolean;
  onGoCreate: () => void;
  onJoinRoom: (roomCode: string, displayName: string) => Promise<void>;
}

export function HomePage({ initialRoomCode = '', busy, onGoCreate, onJoinRoom }: HomePageProps) {
  const [roomCode, setRoomCode] = useState(initialRoomCode);
  const [displayName, setDisplayName] = useState('');
  const [localError, setLocalError] = useState<string | null>(null);

  const handleJoin = async (e: React.FormEvent) => {
    e.preventDefault();
    setLocalError(null);
    const cleanedCode = roomCode.trim().toUpperCase();
    const cleanedName = displayName.trim();
    if (cleanedCode.length < 4) {
      setLocalError('Enter a valid room code.');
      return;
    }
    if (cleanedName.length < 2 || cleanedName.length > 24) {
      setLocalError('Enter a display name between 2 and 24 characters.');
      return;
    }
    await onJoinRoom(cleanedCode, cleanedName);
  };

  return (
    <main className="page-shell">
      <section className="hero-grid">
        <div className="hero-copy">
          <p className="kicker-text">Multiplayer Card Table · 2 to 6 Players</p>
          <h1 className="hero-title">Classic Durak, played live across any table.</h1>
          <p className="hero-lead">
            Host a private Throw-in or Transfer table in seconds, share your room code, and
            play with server-verified rules, crisp card interactions, and optional automated seats.
          </p>

          <div className="hero-cta-row">
            <button type="button" className="btn btn-primary btn-lg" onClick={onGoCreate}>
              Create a Table
            </button>
          </div>

          <div className="feature-strip">
            <div className="feature-item">
              <span className="feature-value">Throw-in &amp; Transfer</span>
              <span className="feature-label">Both classic rule variants</span>
            </div>
            <div className="feature-item">
              <span className="feature-value">36 or 52 Cards</span>
              <span className="feature-label">Configurable talon size</span>
            </div>
            <div className="feature-item">
              <span className="feature-value">Server-Authoritative</span>
              <span className="feature-label">Live WebSocket state &amp; reconnect</span>
            </div>
          </div>
        </div>

        <div className="panel-card join-panel">
          <h2 className="panel-title">Join an Existing Table</h2>
          <p className="panel-subtitle">
            Enter a 6-character room code from your host or follow an invite link.
          </p>

          <form onSubmit={handleJoin} className="form-stack">
            <label className="field">
              <span className="field-label">Room Code</span>
              <input
                type="text"
                className="input input-mono"
                placeholder="e.g. K7M4PQ"
                maxLength={8}
                value={roomCode}
                onChange={(e) => setRoomCode(e.target.value.toUpperCase())}
                required
              />
            </label>

            <label className="field">
              <span className="field-label">Your Display Name</span>
              <input
                type="text"
                className="input"
                placeholder="Enter your name"
                maxLength={24}
                value={displayName}
                onChange={(e) => setDisplayName(e.target.value)}
                required
              />
            </label>

            {localError && <p className="form-error">{localError}</p>}

            <button type="submit" className="btn btn-gold btn-full" disabled={busy}>
              {busy ? 'Joining...' : 'Join Room'}
            </button>
          </form>
        </div>
      </section>
    </main>
  );
}
