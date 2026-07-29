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
          <strong>No Fish Shooting rooms are currently open.</strong>
          <span>Check the room status in the game.game_rooms table and the game.fish_room_configs configuration.</span>
          <button type="button" data-fish-retry>Try again</button>
        </div>`;
      grid.querySelector('[data-fish-retry]')?.addEventListener('click', loadRooms);
      return;
    }

    grid.innerHTML = rooms.map((room, index) => {
      const minCannon = Number(room.minCannonLevel || 1);
      const maxCannon = Math.max(minCannon, Number(room.maxCannonLevel || minCannon));
      const betStep = Math.max(1, Number(room.betStep || 1));
      const roomCode = String(room.roomCode || 'FISH_R01');
      const roomName = room.roomName || 'Fish Shooting Room';
      const sceneName = room.sceneName || room.sceneCode || 'Ocean';
      const hint = room.hint || `Each cannon level increase raises the ammunition cost by ${fmt(betStep)} chips.`;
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
            <span class="fish-room-card__status">Open</span>
          </div>

          <div class="fish-room-card__body">
            <div class="fish-room-card__metrics">
              <div class="fish-room-card__metric"><span>Players</span><strong>${fmt(room.onlinePlayers)}</strong></div>
              <div class="fish-room-card__metric"><span>Fish in room</span><strong>${fmt(room.targetCount)}</strong></div>
              <div class="fish-room-card__metric"><span>Ammo step</span><strong>+${fmt(betStep)} chips</strong></div>
            </div>

            <div class="fish-room-card__config">
              <div class="fish-room-card__config-item">
                <small>Cannon level</small>
                <strong>Lv ${minCannon} → ${maxCannon}</strong>
              </div>
              <div class="fish-room-card__config-item">
                <small>Ammo cost</small>
                <strong>${fmt(minCannon * betStep)} → ${fmt(maxCannon * betStep)} chips</strong>
              </div>
            </div>

            <div class="fish-room-card__summary">${escapeHtml(hint)}</div>
            <div class="fish-room-card__footer">
              <div class="fish-room-card__hot">Hot target: <b>${escapeHtml(room.hotTargetName || 'Large fish')}</b></div>
              <a class="fish-room-card__enter" href="/games/FISH_01/play/${encodeURIComponent(roomCode)}">Enter room <span>→</span></a>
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
      grid.innerHTML = '<div class="fish-lobby__loading"><span class="fish-lobby__spinner"></span><strong>Loading Fish Shooting rooms...</strong></div>';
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
            <strong>Unable to load the Fish Shooting lobby.</strong>
            <span>Spring Boot has not returned the room list. Restart the backend and try again.</span>
            <button type="button" data-fish-retry>Try again</button>
          </div>`;
        grid.querySelector('[data-fish-retry]')?.addEventListener('click', loadRooms);
      }
      console.warn('[FishLobby] Unable to load rooms:', error);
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