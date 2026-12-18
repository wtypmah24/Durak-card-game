import type { PlayerObservation, RoomView } from '../types/durak';

interface ResultsPageProps {
  room: RoomView;
  observation: PlayerObservation;
  viewerId: string;
  busy: boolean;
  onRematch: () => void;
  onLeaveRoom: () => void;
}

export function ResultsPage({
  room,
  observation,
  viewerId,
  busy,
  onRematch,
  onLeaveRoom,
}: ResultsPageProps) {
  const { result, players } = observation;
  const isHost = room.hostPlayerId === viewerId;
  const isLoser = !result.draw && result.loserId === viewerId;
  const loserPlayer = players.find((p) => p.playerId === result.loserId);

  const orderedStandings = [
    ...result.winnersOrder
      .map((id) => players.find((p) => p.playerId === id))
      .filter((p): p is NonNullable<typeof p> => Boolean(p)),
    ...(loserPlayer ? [loserPlayer] : []),
  ];

  return (
    <main className="page-shell page-narrow">
      <div className="panel-card results-card">
        <p className="kicker-text">
          Match Complete · {room.config.mode === 'THROW_IN' ? 'Transfer' : 'Transfer'} ·{' '}
          {observation.boutNumber} Bouts
        </p>

        <h1 className="results-title">
          {result.draw
            ? 'Match Drawn'
            : isLoser
            ? 'You are the Durak'
            : `${loserPlayer?.displayName || 'Opponent'} is the Durak`}
        </h1>

        <p className="results-subtitle">{result.summary}</p>

        <div className="standings-list">
          {orderedStandings.map((player, idx) => {
            const isDurak = !result.draw && player.playerId === result.loserId;
            return (
              <div key={player.playerId} className={`standing-row ${isDurak ? 'standing-durak' : ''}`}>
                <span className="standing-place tabular-nums">
                  {isDurak ? 'Durak' : `#${idx + 1}`}
                </span>
                <span className="standing-name">
                  {player.displayName}
                  {player.playerId === viewerId ? ' (You)' : ''}
                </span>
                <span className="standing-outcome">
                  {isDurak ? `${player.cardCount} cards remaining` : 'Finished'}
                </span>
              </div>
            );
          })}
        </div>

        <div className="results-actions">
          <button type="button" className="btn btn-ghost" onClick={onLeaveRoom}>
            Leave to Home
          </button>

          {isHost ? (
            <button type="button" className="btn btn-gold" onClick={onRematch} disabled={busy}>
              {busy ? 'Returning...' : 'Return to Lobby (Rematch)'}
            </button>
          ) : (
            <span className="waiting-note">Host can reopen the lobby for a rematch.</span>
          )}
        </div>
      </div>
    </main>
  );
}
