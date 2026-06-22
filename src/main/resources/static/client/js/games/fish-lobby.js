(() => {
  const grid = document.getElementById('fishLobbyGrid');
  if (!grid) return;
  const refreshBtn = document.getElementById('fishLobbyRefresh');

  function fmt(v) {
    return Number(v || 0).toLocaleString('en-US');
  }

  function renderRooms(rooms) {
    grid.innerHTML = (rooms || []).map(room => {
      const minCannon = Number(room.minCannonLevel || 1);
      const maxCannon = Number(room.maxCannonLevel || minCannon);
      const betStep = Number(room.betStep || 1);
      const tags = [
        `Pháo ${minCannon}-${maxCannon}`,
        `Tăng mỗi cấp ${fmt(betStep)} chip`,
        `Hot: ${room.hotTargetName || 'Cá lớn'}`,
        ...(room.chipOptions || []).slice(0, 3).map(v => `Đạn ${fmt(v)}`)
      ];

      return `
      <article class="fish-room-card">
        <div class="fish-room-card__head">
          <div>
            <div class="fish-room-card__name">${room.roomName}</div>
            <div class="fish-room-card__scene">${room.sceneName || room.sceneCode || ''}</div>
          </div>
          <div class="fish-pill">${room.roomCode}</div>
        </div>
        <div class="fish-room-card__meta fish-room-card__meta--two">
          <div class="fish-room-card__meta-item"><span>Online</span><strong>${fmt(room.onlinePlayers)}</strong></div>
          <div class="fish-room-card__meta-item"><span>Mục tiêu</span><strong>${fmt(room.targetCount)}</strong></div>
        </div>
        <div class="fish-room-card__tags">${tags.map(tag => `<span class="fish-pill">${tag}</span>`).join('')}</div>
        <div class="fish-room-card__summary">${room.hint || `Mỗi lần tăng một cấp pháo sẽ tăng ${fmt(betStep)} chip.`}</div>
        <div class="fish-room-card__action">
          <a class="fish-room-card__enter" href="/games/FISH_01/play/${encodeURIComponent(room.roomCode)}">Vào phòng</a>
        </div>
      </article>`;
    }).join('');
  }

  async function loadRooms() {
    try {
      const res = await fetch(`/api/games/FISH_01/rooms?_=${Date.now()}`, {
        cache: 'no-store',
        headers: { 'Accept': 'application/json' }
      });
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      renderRooms(await res.json());
    } catch (e) {
      grid.innerHTML = '<div class="fish-room-card"><div class="fish-room-card__name">Không tải được sảnh bắn cá.</div><div class="fish-room-card__summary">Kiểm tra server backend rồi tải lại.</div></div>';
    }
  }

  refreshBtn?.addEventListener('click', loadRooms);
  loadRooms();
  setInterval(loadRooms, 6000);
})();
