import { useState } from 'react';
import type { RoomView } from '../types/durak';
import { getInitials } from '../utils/cards';

interface LobbyPageProps {
  room: RoomView;
  viewerId: string;
  busy: boolean;
  onAddBot: () => void;
  onStartGame: () => void;
  onLeaveRoom: () => void;
}

export function LobbyPage({
  room,
  viewerId,
  busy,
  onAddBot,
  onStartGame,
  onLeaveRoom,
}: LobbyPageProps) {
  const [copied, setCopied] = useState(false);
  const isHost = room.hostPlayerId === viewerId;
  const canAddBot = isHost && room.members.length < room.config.maxPlayers;
  const canStart = isHost && room.members.length >= 2;
  const shareUrl = `${window.location.origin}/?room=${room.roomCode}`;

  const copyShareLink = async () => {
    try {
      await navigator.clipboard.writeText(shareUrl);
      setCopied(true);
      window.setTimeout(() => setCopied(false), 2000);
    } catch {
      setCopied(false);
    }
  };

  return (
    <main className="page-shell page-narrow">
      <div className="panel-card">
        <div className="lobby-header">
          <div>
            <p className="kicker-text">
              {room.config.mode === 'THROW_IN' ? 'TRANSFER Durak' : 'Throw-in Durak'} ·{' '}
              {room.config.deckSize === 'THIRTY_SIX' ? '36 Cards' : '52 Cards'} ·{' '}
              {room.members.length}/{room.config.maxPlayers} Seated
            </p>
            <h1 className="panel-title lobby-code-title">
              Table <span className="mono-code">{room.roomCode}</span>
            </h1>
          </div>

          <div className="lobby-share-actions">
            <button type="button" className="btn btn-ghost" onClick={copyShareLink}>
              {copied ? 'Link Copied' : 'Copy Invite Link'}
            </button>
          </div>
        </div>

        <div className="invite-bar">
          <span className="invite-label">Shareable Link</span>
          <code className="invite-url">{shareUrl}</code>
        </div>

        <div className="lobby-section">
          <div className="section-row">
            <h2 className="section-heading">Players at Table</h2>
            {canAddBot && (
              <button type="button" className="btn btn-ghost btn-sm" onClick={onAddBot} disabled={busy}>
                + Add Bot Seat
              </button>
            )}
          </div>

          <ul className="member-list">
            {room.members.map((member) => {
              const isSelf = member.playerId === viewerId;
              return (
                <li key={member.playerId} className="member-row">
                  <div className="member-identity">
                    <span className="avatar-circle">{getInitials(member.displayName)}</span>
                    <div>
                      <div className="member-name">
                        {member.displayName}
                        {isSelf ? ' (You)' : ''}
                      </div>
                      <div className="member-meta">
                        Seat {member.seatIndex + 1} · {member.host ? 'Host' : member.bot ? 'Automated Bot' : 'Player'} ·{' '}
                        {member.bot ? 'Ready' : member.connected ? 'Connected' : 'Reconnecting'}
                      </div>
                    </div>
                  </div>
                </li>
              );
            })}
          </ul>
        </div>

        <div className="lobby-rules-summary">
          <span>
            Throw-in: {room.config.throwInRule === 'NEIGHBORS_ONLY' ? 'Neighbors Only' : 'Any Active Player'}
          </span>
          <span aria-hidden="true">·</span>
          <span>
            Opening bout cap: {room.config.limitFirstBoutToFive ? '5 cards' : '6 cards'}
          </span>
        </div>

        <div className="lobby-footer">
          <button type="button" className="btn btn-ghost" onClick={onLeaveRoom}>
            Leave Room
          </button>

          {isHost ? (
            <button
              type="button"
              className="btn btn-gold"
              disabled={!canStart || busy}
              onClick={onStartGame}
            >
              {busy ? 'Starting...' : room.members.length < 2 ? 'Waiting for 2+ Players' : 'Deal Cards & Start'}
            </button>
          ) : (
            <span className="waiting-note">Waiting for host to start the deal...</span>
          )}
        </div>
      </div>
    </main>
  );
}
