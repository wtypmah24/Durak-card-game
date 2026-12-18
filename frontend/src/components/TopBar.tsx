import type { ConnectionState } from '../hooks/useDurakRoom';

interface TopBarProps {
  roomCode?: string;
  connectionState: ConnectionState;
  soundEnabled: boolean;
  onToggleSound: () => void;
  onOpenRules: () => void;
  onLeaveRoom?: () => void;
  onGoHome: () => void;
}

export function TopBar({
  roomCode,
  connectionState,
  soundEnabled,
  onToggleSound,
  onOpenRules,
  onLeaveRoom,
  onGoHome,
}: TopBarProps) {
  return (
    <header className="top-bar">
      <div className="top-bar-brand">
        <button type="button" className="brand-wordmark" onClick={onGoHome}>
          Durak Salon
        </button>
      </div>

      <nav className="top-bar-nav" aria-label="Game controls">
        <button type="button" className="nav-link" onClick={onOpenRules}>
          Rules
        </button>
        <button type="button" className="nav-link" onClick={onToggleSound}>
          {soundEnabled ? 'Sound On' : 'Sound Off'}
        </button>
        {roomCode && (
          <span className="nav-room-meta">
            Room {roomCode} · {connectionState === 'connected' ? 'Live' : connectionState === 'reconnecting' ? 'Reconnecting' : 'Connecting'}
          </span>
        )}
      </nav>

      <div className="top-bar-actions">
        {roomCode && onLeaveRoom ? (
          <button type="button" className="btn btn-ghost" onClick={onLeaveRoom}>
            Leave Room
          </button>
        ) : (
          <button type="button" className="btn btn-ghost" onClick={onOpenRules}>
            How to Play
          </button>
        )}
      </div>
    </header>
  );
}
