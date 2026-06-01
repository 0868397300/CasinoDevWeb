(() => {
  const grid = document.getElementById('fishLobbyGrid');
  if (!grid) return;
  const jackpotWrap = document.getElementById('fishLobbyJackpots');
  const heroJackpot = document.getElementById('fishLobbyJackpot');
  const refreshBtn = document.getElementById('fishLobbyRefresh');
  let stomp = null;
  let retryMs = 3000;

  function fmt(v){ return Number(v || 0).toLocaleString('en-US'); }
  const playerText = room => room.maxPlayers > 0 ? `${fmt(room.onlinePlayers)}/${fmt(room.maxPlayers)}` : fmt(room.onlinePlayers);

  function roomJackpots(room){
    return [
      { tierCode: 'SPEED', name: 'Speed Jackpot', currentPool: Number(room.jackpotSpeed || 0), unlockMinBet: room.minBet || 0 },
      { tierCode: 'MEGA', name: 'Mega Jackpot', currentPool: Number(room.jackpotMega || 0), unlockMinBet: Math.max(room.minBet || 0, (room.minBet || 0) * 5) },
      { tierCode: 'LUCKY', name: 'Lucky Jackpot', currentPool: Number(room.jackpotLucky || 0), unlockMinBet: Math.max(room.minBet || 0, (room.minBet || 0) * 10) }
    ];
  }

  function renderJackpots(rooms){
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

  function renderRooms(rooms){
    grid.innerHTML = (rooms || []).map(room => {
      const tags = [
        `Pháo ${room.minCannonLevel || 1}-${room.maxCannonLevel || 1}`,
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
        <div class="fish-room-card__meta">
          <div class="fish-room-card__meta-item"><span>Cược</span><strong>${fmt(room.minBet)} - ${fmt(room.maxBet)}</strong></div>
          <div class="fish-room-card__meta-item"><span>Online</span><strong>${playerText(room)}</strong></div>
          <div class="fish-room-card__meta-item"><span>Mục tiêu</span><strong>${fmt(room.targetCount)}</strong></div>
        </div>
        <div class="fish-room-card__tags">${tags.map(tag => `<span class="fish-pill">${tag}</span>`).join('')}</div>
        <div class="fish-room-card__summary">${room.hint || 'Săn cá thường, cá hiếm, boss và jackpot theo thời gian thực.'}</div>
        <div class="fish-room-card__action">
          <div class="fish-room-card__count">3 jackpot đang mở</div>
          <a class="fish-room-card__enter" href="/games/FISH_01/play/${encodeURIComponent(room.roomCode)}">Vào phòng</a>
        </div>
      </article>`;
    }).join('');
  }

  async function loadRooms(){
    try {
      const res = await fetch('/api/games/FISH_01/rooms', { headers: { 'Accept': 'application/json' } });
      const rooms = await res.json();
      renderJackpots(rooms);
      renderRooms(rooms);
    } catch (e) {
      grid.innerHTML = '<div class="fish-room-card"><div class="fish-room-card__name">Không tải được sảnh bắn cá.</div><div class="fish-room-card__summary">Kiểm tra lại SQL bắn cá và server backend rồi tải lại.</div></div>';
    }
  }

  function connectSocket(){
    if (!(window.SockJS && window.Stomp)) return;
    try {
      const socket = new SockJS('/game-ws');
      const client = Stomp.over(socket);
      client.debug = () => {};
      client.connect({}, () => {
        stomp = client;
        retryMs = 3000;
        client.subscribe('/topic/fish/rooms', msg => {
          try {
            const rooms = JSON.parse(msg.body);
            renderJackpots(rooms);
            renderRooms(rooms);
          } catch (err) { console.error(err); }
        });
        loadRooms();
      }, () => {
        stomp = null;
        setTimeout(connectSocket, retryMs);
        retryMs = Math.min(retryMs * 2, 15000);
      });
    } catch (err) {
      stomp = null;
      setTimeout(connectSocket, retryMs);
      retryMs = Math.min(retryMs * 2, 15000);
    }
  }

  refreshBtn?.addEventListener('click', loadRooms);
  loadRooms();
  connectSocket();
  setInterval(() => {
    if (!(stomp && stomp.connected)) loadRooms();
  }, 1500);
})();
