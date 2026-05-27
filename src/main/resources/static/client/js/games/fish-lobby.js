(() => {
  const grid = document.getElementById('fishLobbyGrid');
  if (!grid) return;

  const jackpotWrap = document.getElementById('fishLobbyJackpots');
  const heroJackpot = document.getElementById('fishLobbyJackpot');
  const refreshBtn = document.getElementById('fishLobbyRefresh');

  function fmt(v) {
    return Number(v || 0).toLocaleString('en-US');
  }

  function statusText(s) {
    return ({ ACTIVE: 'Đang mở', INACTIVE: 'Tạm khóa', MAINTENANCE: 'Bảo trì' }[(s || '').toUpperCase()]) || s || 'Đang mở';
  }

  function isActive(room) {
    return String(room.status || 'ACTIVE').toUpperCase() === 'ACTIVE';
  }

  function roomJackpots(room) {
    return [
      { tierCode: 'SPEED', name: 'Speed Jackpot', currentPool: Number(room.jackpotSpeed || 0), unlockMinBet: room.minBet || 0 },
      { tierCode: 'MEGA', name: 'Mega Jackpot', currentPool: Number(room.jackpotMega || 0), unlockMinBet: Math.max(room.minBet || 0, (room.minBet || 0) * 5) },
      { tierCode: 'LUCKY', name: 'Lucky Jackpot', currentPool: Number(room.jackpotLucky || 0), unlockMinBet: Math.max(room.minBet || 0, (room.minBet || 0) * 10) }
    ];
  }

  function renderJackpots(rooms) {
    const map = new Map();
    let total = 0;

    (rooms || []).forEach(room => {
      roomJackpots(room).forEach(jp => {
        const prev = map.get(jp.tierCode) || { ...jp, currentPool: 0 };
        prev.currentPool += Number(jp.currentPool || 0);
        map.set(jp.tierCode, prev);
        total += Number(jp.currentPool || 0);
      });
    });

    heroJackpot.textContent = fmt(total);

    jackpotWrap.innerHTML = Array.from(map.values()).map(jp => `
      <article class="fish-jackpot-card">
        <div class="fish-jackpot-card__tier">${jp.name || jp.tierCode}</div>
        <div class="fish-jackpot-card__amount">${fmt(jp.currentPool)}</div>
        <div class="fish-jackpot-card__hint">Mở khi mức cược phòng đạt ${fmt(jp.unlockMinBet || 0)} chip</div>
      </article>
    `).join('');
  }

  function renderRooms(rooms) {
    if (!rooms || !rooms.length) {
      grid.innerHTML = '<div class="fish-room-card"><div class="fish-room-card__name">Chưa có phòng bắn cá đang mở.</div></div>';
      return;
    }

    grid.innerHTML = rooms.map(room => {
      const tags = [
        `Pháo ${room.minCannonLevel || 1}-${room.maxCannonLevel || 1}`,
        `Hot: ${room.hotTargetName || 'Cá lớn'}`,
        ...(room.chipOptions || []).slice(0, 3).map(v => `Đạn ${fmt(v)}`)
      ];

      return `
      <article class="fish-room-card">
        <div class="fish-room-card__head">
          <div>
            <div class="fish-room-card__name">${room.roomName || room.roomCode}</div>
            <div class="fish-room-card__scene">${room.sceneName || room.sceneCode || ''}</div>
          </div>
          <div class="fish-pill">${room.roomCode} • ${statusText(room.status)}</div>
        </div>

        <div class="fish-room-card__meta">
          <div class="fish-room-card__meta-item">
            <span>Cược</span>
            <strong>${fmt(room.minBet)} - ${fmt(room.maxBet)}</strong>
          </div>

          <div class="fish-room-card__meta-item">
            <span>Online</span>
            <strong>${fmt(room.onlinePlayers)}/${fmt(room.maxPlayers || 0)}</strong>
          </div>

          <div class="fish-room-card__meta-item">
            <span>Mục tiêu</span>
            <strong>${fmt(room.targetCount)}</strong>
          </div>
        </div>

        <div class="fish-room-card__tags">
          ${tags.map(tag => `<span class="fish-pill">${tag}</span>`).join('')}
        </div>

        <div class="fish-room-card__summary">
          ${room.hint || 'Săn cá thường, cá hiếm, boss và jackpot theo thời gian thực.'}
        </div>

        <div class="fish-room-card__action">
          <div class="fish-room-card__count">3 jackpot đang mở</div>
          ${
            isActive(room)
              ? `<a class="fish-room-card__enter" href="/games/FISH_01/play/${encodeURIComponent(room.roomCode)}">Vào phòng</a>`
              : `<button class="fish-room-card__enter" type="button" disabled>Phòng đang khóa</button>`
          }
        </div>
      </article>`;
    }).join('');
  }

  async function loadRooms() {
    try {
      const res = await fetch('/api/games/FISH_01/rooms', {
        headers: { Accept: 'application/json' },
        cache: 'no-store'
      });

      if (!res.ok) {
        throw new Error('Không tải được sảnh bắn cá.');
      }

      const rooms = await res.json();
      renderJackpots(rooms);
      renderRooms(rooms);
    } catch (e) {
      grid.innerHTML = '<div class="fish-room-card"><div class="fish-room-card__name">Không tải được sảnh bắn cá.</div><div class="fish-room-card__summary">Kiểm tra lại SQL bắn cá và server backend rồi tải lại.</div></div>';
    }
  }

  refreshBtn?.addEventListener('click', loadRooms);
  loadRooms();
  setInterval(loadRooms, 6000);
})();
