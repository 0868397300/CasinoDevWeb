(() => {
  const root = document.querySelector('.bac-lobby');
  if (!root) return;

  const grid = document.getElementById('bacLobbyGrid');
  const refreshBtn = document.getElementById('bacLobbyRefresh');
  const statusEl = document.getElementById('bacLobbyStatus');
  if (!grid) return;

  let stomp = null;
  let pollTimer = null;
  let reconnectTimer = null;
  let polling = false;
  let retryMs = 3000;
  let hasLivePayload = false;

  const fmt = n => new Intl.NumberFormat('vi-VN').format(Number(n || 0));
  const phaseText = p => ({ BETTING: 'Betting', LOCKED: 'Bets locked', DEALING: 'Revealing cards', SETTLED: 'Waiting for next round' }[p]) || p || '--';
  const shortWinner = w => ({ PLAYER: 'P', BANKER: 'B', TIE: 'T' }[w]) || '--';
  const safeText = value => String(value ?? '')
    .replaceAll('&', '&amp;')
    .replaceAll('<', '&lt;')
    .replaceAll('>', '&gt;')
    .replaceAll('"', '&quot;')
    .replaceAll("'", '&#039;');

  const countdownStore = new Map();

  function setStatus(message = '', type = '') {
    if (!statusEl) return;
    statusEl.textContent = message;
    statusEl.className = `bac-lobby__status${type ? ` is-${type}` : ''}`;
  }

  function normalizeTablesPayload(payload) {
    if (Array.isArray(payload)) return payload;
    if (!payload || typeof payload !== 'object') return [];
    if (Array.isArray(payload.tables)) return payload.tables;
    if (Array.isArray(payload.data)) return payload.data;
    if (Array.isArray(payload.items)) return payload.items;
    return [];
  }

  function snapshotCountdown(roomCode, seconds) {
    const safeSeconds = Math.max(0, Number(seconds || 0));
    countdownStore.set(String(roomCode || ''), {
      base: safeSeconds,
      receivedAt: Date.now()
    });
    return safeSeconds;
  }

  function currentCountdown(roomCode) {
    const item = countdownStore.get(String(roomCode || ''));
    if (!item) return 0;
    const elapsed = Math.floor((Date.now() - item.receivedAt) / 1000);
    return Math.max(0, item.base - elapsed);
  }

  function refreshCountdownLabels() {
    document.querySelectorAll('[data-bac-lobby-countdown]').forEach(el => {
      const roomCode = el.getAttribute('data-bac-lobby-countdown');
      el.textContent = `${currentCountdown(roomCode)}s`;
    });
  }

  function buildBigRoadEntries(sequence) {
    const entries = [];
    let pendingLeadingTies = 0;
    (Array.isArray(sequence) ? sequence : []).forEach(value => {
      if (value === 'TIE') {
        if (entries.length) entries[entries.length - 1].tieCount += 1;
        else pendingLeadingTies += 1;
        return;
      }
      if (value !== 'PLAYER' && value !== 'BANKER') return;
      const entry = { winner: value, tieCount: 0 };
      if (!entries.length && pendingLeadingTies > 0) {
        entry.tieCount = pendingLeadingTies;
        pendingLeadingTies = 0;
      }
      entries.push(entry);
    });
    return entries;
  }

  function buildBigRoadCells(sequence) {
    const entries = buildBigRoadEntries(sequence);
    const columns = [];
    let prev = null;
    entries.forEach(entry => {
      if (entry.winner !== prev) columns.push([]);
      columns[columns.length - 1].push(entry);
      prev = entry.winner;
    });
    const occupied = new Set();
    const cells = [];
    columns.forEach((streak, col) => {
      streak.forEach((entry, row) => {
        let placeCol = col;
        const placeRow = Math.min(row, 5);
        while (occupied.has(`${placeCol}:${placeRow}`)) placeCol += 1;
        occupied.add(`${placeCol}:${placeRow}`);
        cells.push({ col: placeCol, row: placeRow, winner: entry.winner, tieCount: entry.tieCount || 0 });
      });
    });
    return cells;
  }

  function renderMainRoad(road, visibleCols = 15) {
    const cells = buildBigRoadCells(road);
    const maxCol = cells.reduce((m, it) => Math.max(m, Number(it.col || 0)), 0);
    const offset = Math.max(0, maxCol - (visibleCols - 1));
    return cells.map(it => {
      const col = Number(it.col || 0) - offset;
      if (col < 0 || col >= visibleCols) return '';
      const tieBadge = Number(it.tieCount || 0) > 0
        ? `<span class="bac-lobby-big-dot__tie">${it.tieCount > 1 ? `T${it.tieCount}` : 'T'}</span>`
        : '';
      return `<div class="bac-lobby-big-dot bac-lobby-big-dot--${safeText(it.winner)}" style="grid-column:${col + 1};grid-row:${Number(it.row || 0) + 1};">${shortWinner(it.winner)}${tieBadge}</div>`;
    }).join('');
  }

  function cardPhoto(index) {
    const i = (index % 8) + 1;
    return `/client/img/baccarat/dealer-card-${i}.jpg`;
  }

  function renderTables(payload, { preserveFallbackOnEmpty = true } = {}) {
    const tables = normalizeTablesPayload(payload);
    if (!tables.length) {
      const hasFallbackCards = grid.querySelector('.bac-table-lobby-card') !== null;
      if (preserveFallbackOnEmpty && hasFallbackCards) {
        setStatus('Using the room list from the database. Realtime data will reconnect automatically.', 'warning');
        return false;
      }
      grid.innerHTML = '<div class="bac-lobby-empty">No ACTIVE Baccarat tables are available.</div>';
      setStatus('No open tables were found.', 'warning');
      return false;
    }

    tables.forEach(t => snapshotCountdown(t.roomCode, t.countdownSeconds));

    grid.innerHTML = tables.map((t, idx) => {
      const roomCode = safeText(t.roomCode);
      const roomName = safeText(t.roomName || t.name || roomCode);
      const dealerName = safeText(t.dealerName || 'AI Dealer');
      const phase = String(t.phase || 'SETTLED').toUpperCase();
      const canEnter = t.canEnter !== false;
      const disabled = canEnter ? '' : ' disabled aria-disabled="true"';
      const enterText = canEnter ? 'Enter table' : 'Table full';
      return `
        <article class="bac-table-lobby-card">
          <div class="bac-table-lobby-card__photo" style="background-image:url('${cardPhoto(idx)}')"></div>
          <div class="bac-table-lobby-card__shade"></div>
          <div class="bac-table-lobby-card__body">
            <div class="bac-table-lobby-card__info">
              <div class="bac-table-lobby-card__code">${roomCode}</div>
              <div class="bac-table-lobby-card__dealer">${dealerName}</div>
            </div>
            <div class="bac-table-lobby-card__right">
              <div class="bac-table-lobby-card__head">
                <div>
                  <div class="bac-table-lobby-card__title">${roomName}</div>
                  <div class="bac-table-lobby-card__code">Round #${Number(t.roundNo || 0)}</div>
                </div>
                <div class="bac-table-lobby-card__phase ${phase === 'BETTING' ? 'is-hot' : phase !== 'SETTLED' ? 'is-locked' : ''}">
                  ${phaseText(phase)} • <span data-bac-lobby-countdown="${roomCode}">${snapshotCountdown(roomCode, t.countdownSeconds)}s</span>
                </div>
              </div>
              <div class="bac-table-lobby-road-wrap">
                <div class="bac-table-lobby-road-head">
                  <span class="bac-table-lobby-road-title">Main Road • Big Road</span>
                  <span class="bac-table-lobby-road-note">Newest on the right</span>
                </div>
                <div class="bac-table-lobby-bigroad">${renderMainRoad(t.previewRoad, 15)}</div>
              </div>
              <div class="bac-table-lobby-card__stats">
                <span>B <b>${Number(t.bankerWins || 0)}</b></span>
                <span>P <b>${Number(t.playerWins || 0)}</b></span>
                <span>T <b>${Number(t.tieWins || 0)}</b></span>
                <span>Latest result <b>${shortWinner(t.lastWinner)}</b></span>
              </div>
              <div class="bac-table-lobby-card__foot">
                <div class="bac-table-lobby-card__amounts">
                  <span>${fmt(t.minBet)} - ${fmt(t.maxBet)} chips</span>
                  <span>${Number(t.totalPlayers || 0)} players • ${fmt(t.totalBetAmount || 0)} chips</span>
                </div>
                <button class="bac-enter-btn" data-room="${roomCode}" type="button"${disabled}>${enterText}</button>
              </div>
            </div>
          </div>
        </article>`;
    }).join('');

    hasLivePayload = true;
    setStatus(`Synchronized ${tables.length} realtime tables.`, 'success');
    return true;
  }

  async function fetchTables() {
    const res = await fetch('/api/games/BACCARAT_01/tables', {
      headers: { Accept: 'application/json' },
      cache: 'no-store',
      credentials: 'same-origin'
    });
    if (!res.ok) {
      const msg = await res.text().catch(() => '');
      throw new Error(msg || `Unable to load the table list (${res.status})`);
    }
    const data = await res.json();
    renderTables(data, { preserveFallbackOnEmpty: true });
    return normalizeTablesPayload(data);
  }

  function stopPolling() {
    if (pollTimer) {
      clearTimeout(pollTimer);
      pollTimer = null;
    }
    polling = false;
  }

  function schedulePolling(delay = 3000) {
    stopPolling();
    polling = true;
    pollTimer = setTimeout(async () => {
      try {
        await fetchTables();
        retryMs = 3000;
      } catch (err) {
        console.error('[Baccarat lobby]', err);
        if (!hasLivePayload) setStatus('Realtime is not ready. You can still enter a table from the database list.', 'warning');
        retryMs = Math.min(retryMs * 2, 15000);
      } finally {
        if (polling && !(stomp && stomp.connected)) schedulePolling(retryMs);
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
        client.subscribe('/topic/baccarat/tables', msg => {
          try {
            renderTables(JSON.parse(msg.body), { preserveFallbackOnEmpty: true });
          } catch (err) {
            console.error('[Baccarat lobby websocket]', err);
          }
        });
        fetchTables().catch(err => {
          console.error('[Baccarat lobby initial fetch]', err);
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
      console.error('[Baccarat lobby connect]', err);
      stomp = null;
      schedulePolling(retryMs);
      if (reconnectTimer) clearTimeout(reconnectTimer);
      reconnectTimer = setTimeout(connectSocket, retryMs);
      retryMs = Math.min(retryMs * 2, 15000);
    }
  }

  // Event delegation also works for server-rendered fallback cards.
  grid.addEventListener('click', event => {
    const button = event.target.closest('.bac-enter-btn');
    if (!button || button.disabled) return;
    const roomCode = String(button.dataset.room || '').trim();
    if (!roomCode) return;
    window.location.href = `/games/BACCARAT_01/play/${encodeURIComponent(roomCode)}`;
  });

  refreshBtn?.addEventListener('click', async () => {
    refreshBtn.disabled = true;
    setStatus('Refreshing the table list...', 'loading');
    try {
      await fetchTables();
    } catch (err) {
      console.error('[Baccarat lobby refresh]', err);
      setStatus('Unable to retrieve realtime data. The database room list is still available.', 'warning');
    } finally {
      refreshBtn.disabled = false;
    }
  });

  setInterval(refreshCountdownLabels, 250);

  const serverCardCount = grid.querySelectorAll('.bac-table-lobby-card').length;
  if (serverCardCount > 0) {
    setStatus(`Loaded ${serverCardCount} tables from the database. Synchronizing realtime data...`, 'loading');
  }

  fetchTables().catch(err => {
    console.error('[Baccarat lobby first load]', err);
    setStatus('Realtime is not ready. You can still select a table below.', 'warning');
  });
  connectSocket();
})();