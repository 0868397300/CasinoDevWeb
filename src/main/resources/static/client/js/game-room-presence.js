(() => {
  const cfg = window.GAME_ROOM_PRESENCE;
  if (!cfg || !cfg.gameCode || !cfg.roomCode) return;

  const gameCode = String(cfg.gameCode).trim();
  const roomCode = String(cfg.roomCode).trim();
  if (!gameCode || !roomCode) return;

  const qs = () => new URLSearchParams({ gameCode, roomCode }).toString();
  const endpoint = (action) => `/api/games/room-presence/${action}?${qs()}`;

  let leaving = false;
  let heartbeatTimer = null;

  async function post(action) {
    try {
      await fetch(endpoint(action), {
        method: 'POST',
        credentials: 'same-origin',
        keepalive: action === 'leave',
        headers: { 'X-Requested-With': 'XMLHttpRequest' }
      });
    } catch (_) {
      // Do not display this error in the game UI. If the final request is lost, the server will clean it up through the heartbeat timeout.
    }
  }

  function heartbeat() {
    if (leaving) return;
    post('heartbeat');
  }

  function leave() {
    if (leaving) return;
    leaving = true;
    if (heartbeatTimer) clearInterval(heartbeatTimer);

    try {
      navigator.sendBeacon(endpoint('leave'), new Blob([], { type: 'text/plain' }));
    } catch (_) {
      post('leave');
    }
  }

  post('join');
  heartbeatTimer = setInterval(heartbeat, 30_000);

  window.addEventListener('pagehide', leave);
  window.addEventListener('beforeunload', leave);
  document.addEventListener('visibilitychange', () => {
    if (document.visibilityState === 'visible') {
      leaving = false;
      post('join');
      heartbeat();
    }
  });
})();
