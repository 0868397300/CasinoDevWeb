(() => {
  const grid = document.getElementById('fishLobbyGrid');
  if (!grid) return;

  const refreshBtn = document.getElementById('fishLobbyRefresh');
  let requestInFlight = false;
  let firstLoad = true;

  const fmt = value => Number(value || 0).toLocaleString('en-US');

  function escapeHtml(value) {
    return String(value ?? '')
      .replaceAll('&', '&amp;')
      .replaceAll('<', '&lt;')
      .replaceAll('>', '&gt;')
      .replaceAll('"', '&quot;')
      .replaceAll("'", '&#039;');
  }

  function normaliseRooms(payload) {
    if (Array.isArray(payload)) return payload;
    if (Array.isArray(payload?.rooms)) return payload.rooms;
    if (Array.isArray(payload?.data)) return payload.data;
    if (Array.isArray(payload?.items)) return payload.items;
    return [];
  }

  function roomArtwork(room, index) {
    const code = String(room.sceneCode || room.roomCode || '').toUpperCase();
    if (code.includes('DRAGON') || code.includes('LEGEND')) return '/client/img/fish/legend_dragon.png';
    if (code.includes('GOLD') || index % 4 === 1) return '/client/img/fish/gold_dragon.png';
    if (code.includes('BOSS') || index % 4 === 2) return '/client/img/fish/boss_ruby_turtle.png';
    if (index % 4 === 3) return '/client/img/fish/special_armor.png';
    return '/client/img/fish/legend_fish.png';
  }

  function renderRooms(payload) {
    const rooms = normaliseRooms(payload).filter(room => String(room?.status || 'ACTIVE').toUpperCase() === 'ACTIVE');
    if (!rooms.length) {
      grid.innerHTML = `
        <div class="fish-lobby__empty">
          <strong>Chưa có phòng Bắn Cá đang mở.</strong>
          <span>Kiểm tra trạng thái phòng trong bảng game.game_rooms và cấu hình game.fish_room_configs.</span>
          <button type="button" data-fish-retry>Thử tải lại</button>
        </div>`;
      grid.querySelector('[data-fish-retry]')?.addEventListener('click', loadRooms);
      return;
    }

    grid.innerHTML = rooms.map((room, index) => {
      const minCannon = Number(room.minCannonLevel || 1);
      const maxCannon = Math.max(minCannon, Number(room.maxCannonLevel || minCannon));
      const betStep = Math.max(1, Number(room.betStep || 1));
      const roomCode = String(room.roomCode || 'FISH_R01');
      const roomName = room.roomName || 'Phòng bắn cá';
      const sceneName = room.sceneName || room.sceneCode || 'Đại dương';
      const hint = room.hint || `Mỗi lần tăng một cấp pháo, chi phí đạn tăng ${fmt(betStep)} chip.`;
      const artwork = roomArtwork(room, index);

      return `
        <article class="fish-room-card">
          <div class="fish-room-card__cover">
            <div class="fish-room-card__cover-copy">
              <span class="fish-room-card__code">${escapeHtml(roomCode)}</span>
              <div class="fish-room-card__name">${escapeHtml(roomName)}</div>
              <div class="fish-room-card__scene">${escapeHtml(sceneName)}</div>
            </div>
            <img src="${artwork}" alt="" loading="lazy">
            <span class="fish-room-card__status">Đang mở</span>
          </div>

          <div class="fish-room-card__body">
            <div class="fish-room-card__metrics">
              <div class="fish-room-card__metric"><span>Người chơi</span><strong>${fmt(room.onlinePlayers)}</strong></div>
              <div class="fish-room-card__metric"><span>Cá trong phòng</span><strong>${fmt(room.targetCount)}</strong></div>
              <div class="fish-room-card__metric"><span>Bước đạn</span><strong>+${fmt(betStep)} chip</strong></div>
            </div>

            <div class="fish-room-card__config">
              <div class="fish-room-card__config-item">
                <small>Cấp pháo</small>
                <strong>Lv ${minCannon} → ${maxCannon}</strong>
              </div>
              <div class="fish-room-card__config-item">
                <small>Chi phí đạn</small>
                <strong>${fmt(minCannon * betStep)} → ${fmt(maxCannon * betStep)} chip</strong>
              </div>
            </div>

            <div class="fish-room-card__summary">${escapeHtml(hint)}</div>
            <div class="fish-room-card__footer">
              <div class="fish-room-card__hot">Mục tiêu hot: <b>${escapeHtml(room.hotTargetName || 'Cá lớn')}</b></div>
              <a class="fish-room-card__enter" href="/games/FISH_01/play/${encodeURIComponent(roomCode)}">Vào phòng <span>→</span></a>
            </div>
          </div>
        </article>`;
    }).join('');
  }

  function setLoading(value) {
    requestInFlight = value;
    if (refreshBtn) {
      refreshBtn.disabled = value;
      refreshBtn.classList.toggle('is-loading', value);
    }
    if (value && firstLoad) {
      grid.innerHTML = '<div class="fish-lobby__loading"><span class="fish-lobby__spinner"></span><strong>Đang tải các phòng bắn cá...</strong></div>';
    }
  }

  async function loadRooms() {
    if (requestInFlight) return;
    setLoading(true);
    try {
      const response = await fetch(`/api/games/FISH_01/rooms?_=${Date.now()}`, {
        cache: 'no-store',
        credentials: 'same-origin',
        headers: { Accept: 'application/json' }
      });
      if (!response.ok) throw new Error(`HTTP ${response.status}`);
      renderRooms(await response.json());
    } catch (error) {
      if (firstLoad || !grid.querySelector('.fish-room-card')) {
        grid.innerHTML = `
          <div class="fish-lobby__empty">
            <strong>Không tải được sảnh Bắn Cá.</strong>
            <span>Spring Boot chưa phản hồi danh sách phòng. Khởi động lại backend rồi thử lại.</span>
            <button type="button" data-fish-retry>Thử tải lại</button>
          </div>`;
        grid.querySelector('[data-fish-retry]')?.addEventListener('click', loadRooms);
      }
      console.warn('[FishLobby] Không tải được phòng:', error);
    } finally {
      firstLoad = false;
      setLoading(false);
    }
  }

  refreshBtn?.addEventListener('click', loadRooms);
  loadRooms();
  window.setInterval(() => {
    if (!document.hidden) loadRooms();
  }, 7000);
})();
