(() => {
  const root = document.querySelector('.tx-lobby');
  if (!root) return;

  const grid = document.getElementById('txLobbyGrid');
  const refreshBtn = document.getElementById('txLobbyRefresh');
  let es = null;

  const fmt = n => new Intl.NumberFormat('vi-VN').format(Number(n || 0));
  const phaseText = p => ({ BETTING: 'Đang cược', REVEAL: 'Mở bát', SETTLED: 'Chờ ván mới' }[p]) || p || '--';
  const shortCode = v => ({ TAI: 'T', XIU: 'X', BAO: 'B' }[v]) || '?';

  function renderRooms(rooms) {
    if (!rooms || !rooms.length) {
      grid.innerHTML = '<div class="tx-lobby-empty">Chưa có phòng Tài Xỉu nào được seed trong database.</div>';
      return;
    }
    grid.innerHTML = rooms.map((room, idx) => `
      <article class="tx-room-card tx-room-card--${idx % 6}">
        <div class="tx-room-card__head">
          <div>
            <div class="tx-room-card__tier">${room.tier || room.roomName}</div>
            <div class="tx-room-card__code">${room.roomCode} • ${room.roomName}</div>
          </div>
          <div class="tx-room-card__phase">${phaseText(room.phase)} • ${room.countdownSeconds}s</div>
        </div>

        <div class="tx-room-card__stats">
          <div class="tx-room-card__stat"><span>Tài</span><strong>${room.taiPercent || 0}%</strong></div>
          <div class="tx-room-card__stat"><span>Xỉu</span><strong>${room.xiuPercent || 0}%</strong></div>
          <div class="tx-room-card__stat"><span>Bão</span><strong>${room.baoPercent || 0}%</strong></div>
        </div>

        <div class="tx-room-card__limits">
          <span>${fmt(room.minBet)} - ${fmt(room.maxBet)} chip</span>
          <strong>Round #${room.roundNo || 0}</strong>
        </div>

        <div class="tx-room-card__chips">
          ${(room.chipOptions || []).map(v => `<span class="tx-room-card__chip">${fmt(v)}</span>`).join('')}
        </div>

        <div class="tx-room-card__recent">
          ${(room.recentResults || []).map(v => `<span class="tx-room-card__dot tx-room-card__dot--${v}">${shortCode(v)}</span>`).join('') || '<span class="tx-room-card__hint">Chưa có lịch sử.</span>'}
        </div>

        <div class="tx-room-card__hint">${room.hint || ''}</div>

        <div class="tx-room-card__foot">
          <div class="tx-room-card__bet">${room.totalPlayers || 0} người • ${fmt(room.totalBetAmount || 0)} chip</div>
          <button class="tx-room-card__enter" type="button" data-room="${room.roomCode}">Vào phòng</button>
        </div>
      </article>
    `).join('');

    grid.querySelectorAll('[data-room]').forEach(btn => {
      btn.addEventListener('click', () => {
        window.location.href = `/games/TAIXIU_01/play/${encodeURIComponent(btn.dataset.room)}`;
      });
    });
  }

  async function fetchRooms() {
    const res = await fetch('/api/games/TAIXIU_01/rooms', { headers: { Accept: 'application/json' } });
    if (!res.ok) {
      const msg = await res.text().catch(() => '');
      throw new Error(msg || 'Không tải được danh sách phòng');
    }
    const data = await res.json();
    renderRooms(data);
    return data;
  }

  function connectStream() {
    if (!window.EventSource) {
      fetchRooms();
      setInterval(fetchRooms, 2000);
      return;
    }
    if (es) es.close();
    es = new EventSource('/api/games/TAIXIU_01/rooms/stream');
    es.addEventListener('rooms', e => {
      try { renderRooms(JSON.parse(e.data)); } catch (_) {}
    });
    es.onerror = () => {
      if (es) es.close();
      setTimeout(connectStream, 2000);
    };
  }

  refreshBtn?.addEventListener('click', () => {
    fetchRooms().catch(err => {
      grid.innerHTML = `<div class="tx-lobby-empty">${err.message || 'Không tải được danh sách phòng.'}</div>`;
      console.error(err);
    });
  });

  fetchRooms().catch(err => {
    grid.innerHTML = `<div class="tx-lobby-empty">${err.message || 'Không tải được danh sách phòng.'}</div>`;
    console.error(err);
  });
  connectStream();
})();
