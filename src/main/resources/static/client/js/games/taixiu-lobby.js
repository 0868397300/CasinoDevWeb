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

  const fmt = n => new Intl.NumberFormat('vi-VN').format(Number(n || 0));
  const phaseText = p => ({ BETTING: 'Đang cược', LOCKED: 'Khóa cược', ROLLING: 'Mở bát', SETTLED: 'Chờ ván mới' }[p]) || p || '--';
  const playerText = room => room.maxPlayers > 0 ? `${room.totalPlayers || 0}/${room.maxPlayers} người` : `${room.totalPlayers || 0} người`;

  const countdownStore = new Map();

  function snapshotCountdown(roomCode, seconds) {
    const safeSeconds = Math.max(0, Number(seconds || 0));
    countdownStore.set(roomCode, { base: safeSeconds, receivedAt: Date.now() });
    return safeSeconds;
  }

  function currentCountdown(roomCode) {
    const item = countdownStore.get(roomCode);
    if (!item) return 0;
    const elapsed = Math.floor((Date.now() - item.receivedAt) / 1000);
    return Math.max(0, item.base - elapsed);
  }

  function refreshCountdownLabels() {
    document.querySelectorAll('[data-tx-lobby-countdown]').forEach(el => {
      const roomCode = el.getAttribute('data-tx-lobby-countdown');
      el.textContent = `${currentCountdown(roomCode)}s`;
    });
  }

  function renderRooms(rooms) {
    if (balanceEl) balanceEl.textContent = fmt(root.dataset.balance || 0);
    if (!rooms || !rooms.length) {
      grid.innerHTML = '<div class="tx-lobby-empty">Chưa có phòng nào đang mở.</div>';
      return;
    }
    grid.innerHTML = rooms.map(room => `
      <article class="tx-room-card">
        <div class="tx-room-card__header">
          <div>
            <div class="tx-room-card__code">${room.roomCode || ''}</div>
            <div class="tx-room-card__name">${room.roomName || ''}</div>
          </div>
          <div class="tx-room-card__phase">${phaseText(room.phase)} • <span data-tx-lobby-countdown="${room.roomCode || ''}">${snapshotCountdown(room.roomCode || '', room.countdownSeconds || 0)}s</span></div>
        </div>
        <div class="tx-room-card__body">
          <div class="tx-room-card__meta">
            <span>${fmt(room.minBet)} - ${fmt(room.maxBet)} chip</span>
            <span>${playerText(room)}</span>
          </div>
          <div class="tx-room-card__pots">
            <span>Tài <b>${fmt(room.totalTaiBet || 0)}</b></span>
            <span>Xỉu <b>${fmt(room.totalXiuBet || 0)}</b></span>
          </div>
          <button class="tx-room-card__enter" type="button" data-room="${room.roomCode}" ${room.canEnter === false ? 'disabled' : ''}>${room.canEnter === false ? 'Phòng đầy' : 'Vào phòng'}</button>
        </div>
      </article>
    `).join('');
    grid.querySelectorAll('.tx-room-card__enter').forEach(btn => {
      btn.addEventListener('click', () => {
        if (!btn.disabled) window.location.href = `/games/TAIXIU_01/play/${encodeURIComponent(btn.dataset.room)}`;
      });
    });
  }

  async function fetchRooms() {
    const res = await fetch('/api/games/TAIXIU_01/rooms', { headers: { Accept: 'application/json' }, cache: 'no-store' });
    if (!res.ok) {
      const msg = await res.text().catch(() => '');
      throw new Error(msg || 'Không tải được danh sách phòng.');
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
    if (!(window.SockJS && window.Stomp)) {
      schedulePolling(0);
      return;
    }
    try {
      if (stomp && stomp.connected) return;
      const socket = new SockJS('/game-ws');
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
      grid.innerHTML = `<div class="tx-lobby-empty">${err.message || 'Không tải được danh sách phòng.'}</div>`;
      console.error(err);
    });
  });

  setInterval(refreshCountdownLabels, 250);

  fetchRooms().catch(err => {
    grid.innerHTML = `<div class="tx-lobby-empty">${err.message || 'Không tải được danh sách phòng.'}</div>`;
    console.error(err);
  });
  connectSocket();
})();
