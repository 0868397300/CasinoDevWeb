(() => {
  const root = document.querySelector('.bac-lobby');
  if (!root) return;

  const grid = document.getElementById('bacLobbyGrid');
  const refreshBtn = document.getElementById('bacLobbyRefresh');
  let stomp = null;
  let pollTimer = null;
  let reconnectTimer = null;
  let polling = false;
  let retryMs = 3000;

  const fmt = n => new Intl.NumberFormat('vi-VN').format(Number(n || 0));
  const phaseText = p => ({ BETTING: 'Đang cược', LOCKED: 'Khóa cược', DEALING: 'Mở bài', SETTLED: 'Chờ ván mới' }[p]) || p || '--';
  const shortWinner = w => ({ PLAYER: 'P', BANKER: 'B', TIE: 'T' }[w]) || '';
  const playerText = t => t.maxPlayers > 0 ? `${t.totalPlayers || 0}/${t.maxPlayers} người` : `${t.totalPlayers || 0} người`;

  const countdownStore = new Map();

  function snapshotCountdown(roomCode, seconds) {
    const safeSeconds = Math.max(0, Number(seconds || 0));
    countdownStore.set(roomCode, {
      base: safeSeconds,
      receivedAt: Date.now()
    });
    return safeSeconds;
  }

  function currentCountdown(roomCode) {
    const item = countdownStore.get(roomCode);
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
    (sequence || []).forEach(value => {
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
      return `<div class="bac-lobby-big-dot bac-lobby-big-dot--${it.winner}" style="grid-column:${col + 1};grid-row:${Number(it.row || 0) + 1};">${shortWinner(it.winner)}${tieBadge}</div>`;
    }).join('');
  }

  function cardPhoto(index) {
    const i = (index % 8) + 1;
    return `/client/img/baccarat/dealer-card-${i}.jpg`;
  }

  function renderTables(tables) {
    if (!tables || !tables.length) {
      grid.innerHTML = '<div class="bac-lobby-empty">Chưa có bàn nào đang mở.</div>';
      return;
    }
    grid.innerHTML = tables.map((t, idx) => `
      <article class="bac-table-lobby-card">
        <div class="bac-table-lobby-card__photo" style="background-image:url('${cardPhoto(idx)}')"></div>
        <div class="bac-table-lobby-card__shade"></div>
        <div class="bac-table-lobby-card__body">
          <div class="bac-table-lobby-card__info">
            <div class="bac-table-lobby-card__code">${t.roomCode}</div>
            <div class="bac-table-lobby-card__dealer">${t.dealerName}</div>
          </div>
          <div class="bac-table-lobby-card__right">
            <div class="bac-table-lobby-card__head">
              <div>
                <div class="bac-table-lobby-card__title">${t.roomName}</div>
                <div class="bac-table-lobby-card__code">Round #${t.roundNo}</div>
              </div>
              <div class="bac-table-lobby-card__phase ${t.phase === 'BETTING' ? 'is-hot' : t.phase !== 'SETTLED' ? 'is-locked' : ''}">${phaseText(t.phase)} • ${t.countdownSeconds}s</div>
            </div>
            <div class="bac-table-lobby-road-wrap">
              <div class="bac-table-lobby-road-head">
                <span class="bac-table-lobby-road-title">Cầu chính • Big Road</span>
                <span class="bac-table-lobby-road-note">Mới nhất bên phải</span>
              </div>
              <div class="bac-table-lobby-bigroad">${renderMainRoad(t.previewRoad, 15)}</div>
            </div>
            <div class="bac-table-lobby-card__stats">
              <span>B <b>${t.bankerWins || 0}</b></span>
              <span>P <b>${t.playerWins || 0}</b></span>
              <span>T <b>${t.tieWins || 0}</b></span>
              <span>KQ gần nhất <b>${shortWinner(t.lastWinner)}</b></span>
            </div>
            <div class="bac-table-lobby-card__foot">
              <div class="bac-table-lobby-card__amounts">
                <span>${fmt(t.minBet)} - ${fmt(t.maxBet)} chip</span>
                <span>${playerText(t)} • ${fmt(t.totalBetAmount || 0)} chip</span>
              </div>
              <button class="bac-enter-btn" data-room="${t.roomCode}" type="button" ${t.canEnter === false ? 'disabled' : ''}>${t.canEnter === false ? 'Bàn đầy' : 'Vào bàn'}</button>
            </div>
          </div>
        </div>
      </article>
    `).join('');

    grid.querySelectorAll('.bac-enter-btn').forEach(btn => {
      btn.addEventListener('click', () => {
        if (!btn.disabled) window.location.href = `/games/BACCARAT_01/play/${encodeURIComponent(btn.dataset.room)}`;
      });
    });
  }

  async function fetchTables() {
    const res = await fetch('/api/games/BACCARAT_01/tables', { headers: { 'Accept': 'application/json' }, cache: 'no-store' });
    if (!res.ok) {
      const msg = await res.text().catch(() => '');
      throw new Error(msg || 'Không tải được danh sách bàn');
    }
    const data = await res.json();
    renderTables(data);
    return data;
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
        console.error(err);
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
          try { renderTables(JSON.parse(msg.body)); } catch (err) { console.error(err); }
        });
        fetchTables().catch(err => {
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
    fetchTables().catch(err => {
      grid.innerHTML = `<div class="bac-lobby-empty">${err.message || 'Không tải được danh sách bàn.'}</div>`;
      console.error(err);
    });
  });

  setInterval(refreshCountdownLabels, 250);

  fetchTables().catch(err => {
    grid.innerHTML = `<div class="bac-lobby-empty">${err.message || 'Không tải được danh sách bàn.'}</div>`;
    console.error(err);
  });
  connectSocket();
})();
