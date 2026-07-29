(() => {
  const root = document.querySelector('.tx-lobby');
  if (!root) return;

  const grid = document.getElementById('txLobbyGrid');
  const refreshBtn = document.getElementById('txLobbyRefresh');
  const balanceEl = document.getElementById('txLobbyBalance');
  let stomp = null;
  let pollTimer = null;
  let reconnectTimer = null;
  let retryMs = 3000;
  let useNativeWebSocket = true;

  const fmt = n => new Intl.NumberFormat('en-US').format(Number(n || 0));
  const phaseText = p => ({ BETTING: 'Betting', LOCKED: 'Betting closed', ROLLING: 'Revealing dice', SETTLED: 'Waiting for next round' }[p]) || p || '--';

  function refreshCountdownLabels() {
    grid?.querySelectorAll('.tx-room-card__phase').forEach(el => {
      const roomCard = el.closest('.tx-room-card');
      const raw = Number(roomCard?.dataset.deadline || 0);
      if (!raw) return;
      const seconds = Math.max(0, Math.ceil((raw - Date.now()) / 1000));
      const phase = roomCard?.dataset.phase || '';
      el.textContent = `${phaseText(phase)} • ${seconds}s`;
    });
  }

  function renderRooms(rooms) {
    if (balanceEl) balanceEl.textContent = fmt(root.dataset.balance || 0);
    if (!rooms || !rooms.length) {
      grid.innerHTML = '<div class="tx-lobby-empty">There are no open rooms.</div>';
      return;
    }
    grid.innerHTML = rooms.map(room => `
      <article class="tx-room-card" data-phase="${room.phase || ''}" data-deadline="${Date.now() + Number(room.countdownSeconds || 0) * 1000}">
        <div class="tx-room-card__header">
          <div>
            <div class="tx-room-card__code">${room.roomCode || ''}</div>
            <div class="tx-room-card__name">${room.roomName || ''}</div>
          </div>
          <div class="tx-room-card__phase">${phaseText(room.phase)} • ${room.countdownSeconds || 0}s</div>
        </div>
        <div class="tx-room-card__body">
          <div class="tx-room-card__meta">
            <span>${fmt(room.minBet)} - ${fmt(room.maxBet)} chip</span>
            <span>${room.totalPlayers || 0} players</span>
          </div>
          <div class="tx-room-card__pots">
            <span>Big <b>${fmt(room.totalTaiBet || 0)}</b></span>
            <span>Small <b>${fmt(room.totalXiuBet || 0)}</b></span>
          </div>
          <button class="tx-room-card__enter" type="button" data-room="${room.roomCode}">Enter room</button>
        </div>
      </article>
    `).join('');
    grid.querySelectorAll('.tx-room-card__enter').forEach(btn => {
      btn.addEventListener('click', () => {
        window.location.href = `/games/TAIXIU_01/play/${encodeURIComponent(btn.dataset.room)}`;
      });
    });
  }

  async function fetchRooms() {
    const res = await fetch('/api/games/TAIXIU_01/rooms', { headers: { Accept: 'application/json' }, cache: 'no-store' });
    if (!res.ok) {
      const msg = await res.text().catch(() => '');
      throw new Error(msg || 'Unable to load the room list.');
    }
    const data = await res.json();
    renderRooms(data);
    return data;
  }

  function stopPolling() {
    if (pollTimer) clearTimeout(pollTimer);
    pollTimer = null;
  }

  function schedulePolling(delay = 3000) {
    stopPolling();
    pollTimer = setTimeout(async () => {
      try {
        await fetchRooms();
        retryMs = 3000;
      } catch (err) {
        console.error(err);
        retryMs = Math.min(retryMs * 2, 15000);
      } finally {
        if (!(stomp && stomp.connected)) schedulePolling(retryMs);
      }
    }, delay);
  }

  function connectSocket() {
    if (!(window.Stomp && 'WebSocket' in window)) {
      schedulePolling(0);
      return;
    }
    try {
      if (stomp && stomp.connected) return;
      const wsProtocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
      const socket = new WebSocket(`${wsProtocol}//${window.location.host}/game-ws-native`);
      const client = Stomp.over(socket);
      client.debug = () => {};
      client.connect({}, () => {
        stomp = client;
        retryMs = 3000;
        stopPolling();
        client.subscribe('/topic/taixiu/rooms', msg => {
          try { renderRooms(JSON.parse(msg.body)); } catch (err) { console.error(err); }
        });
        fetchRooms().catch(err => {
          console.error(err);
          schedulePolling(3000);
        });
      }, () => {
        stomp = null;
        try { socket.close(); } catch (_) {}
        schedulePolling(retryMs);
        if (reconnectTimer) clearTimeout(reconnectTimer);
        reconnectTimer = setTimeout(connectSocket, retryMs);
        retryMs = Math.min(retryMs * 2, 15000);
      });
    } catch (err) {
      console.error(err);
      stomp = null;
      schedulePolling(retryMs);
      if (reconnectTimer) clearTimeout(reconnectTimer);
      reconnectTimer = setTimeout(connectSocket, retryMs);
      retryMs = Math.min(retryMs * 2, 15000);
    }
  }

  refreshBtn?.addEventListener('click', () => {
    fetchRooms().catch(err => {
      grid.innerHTML = `<div class="tx-lobby-empty">${err.message || 'Unable to load the room list.'}</div>`;
      console.error(err);
    });
  });

  setInterval(refreshCountdownLabels, 250);

  fetchRooms().catch(err => {
    grid.innerHTML = `<div class="tx-lobby-empty">${err.message || 'Unable to load the room list.'}</div>`;
    console.error(err);
  });
  connectSocket();
})();
