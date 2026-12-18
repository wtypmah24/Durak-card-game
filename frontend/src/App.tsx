import { useMemo, useState } from 'react';
import { RulesModal } from './components/RulesModal';
import { TopBar } from './components/TopBar';
import { useDurakRoom } from './hooks/useDurakRoom';
import { CreateRoomPage } from './pages/CreateRoomPage';
import { GameTablePage } from './pages/GameTablePage';
import { HomePage } from './pages/HomePage';
import { LobbyPage } from './pages/LobbyPage';
import { ResultsPage } from './pages/ResultsPage';

export default function App() {
  const initialRoomCode = useMemo(() => {
    const params = new URLSearchParams(window.location.search);
    return (params.get('room') || '').toUpperCase();
  }, []);

  const [screen, setScreen] = useState<'home' | 'create'>('home');
  const [rulesOpen, setRulesOpen] = useState(false);
  const [soundEnabled, setSoundEnabled] = useState(true);

  const {
    session,
    room,
    observation,
    connectionState,
    error,
    busy,
    clearError,
    createRoom,
    joinRoom,
    addBot,
    startGame,
    rematch,
    leaveRoom,
    submitAction,
  } = useDurakRoom();

  const handleGoHome = async () => {
    if (session) {
      await leaveRoom();
    }
    setScreen('home');
  };

  const renderContent = () => {
    if (!session || !room) {
      if (screen === 'create') {
        return (
          <CreateRoomPage
            busy={busy}
            onBack={() => setScreen('home')}
            onCreateRoom={async (payload) => {
              await createRoom(payload);
            }}
          />
        );
      }
      return (
        <HomePage
          initialRoomCode={initialRoomCode}
          busy={busy}
          onGoCreate={() => setScreen('create')}
          onJoinRoom={async (code, name) => {
            await joinRoom(code, name);
          }}
        />
      );
    }

    if (room.status === 'LOBBY' || !observation) {
      return (
        <LobbyPage
          room={room}
          viewerId={session.playerId}
          busy={busy}
          onAddBot={addBot}
          onStartGame={startGame}
          onLeaveRoom={leaveRoom}
        />
      );
    }

    if (observation.phase === 'FINISHED' || observation.result.finished) {
      return (
        <ResultsPage
          room={room}
          observation={observation}
          viewerId={session.playerId}
          busy={busy}
          onRematch={rematch}
          onLeaveRoom={leaveRoom}
        />
      );
    }

    return (
      <GameTablePage
        observation={observation}
        soundEnabled={soundEnabled}
        onAction={submitAction}
      />
    );
  };

  return (
    <div className="app-root">
      <TopBar
        roomCode={room?.roomCode}
        connectionState={connectionState}
        soundEnabled={soundEnabled}
        onToggleSound={() => setSoundEnabled((prev) => !prev)}
        onOpenRules={() => setRulesOpen(true)}
        onLeaveRoom={room ? leaveRoom : undefined}
        onGoHome={handleGoHome}
      />

      {error && (
        <div className="toast-banner" role="alert">
          <span>{error}</span>
          <button type="button" className="toast-dismiss" onClick={clearError}>
            Dismiss
          </button>
        </div>
      )}

      {renderContent()}

      <RulesModal open={rulesOpen} onClose={() => setRulesOpen(false)} />
    </div>
  );
}
