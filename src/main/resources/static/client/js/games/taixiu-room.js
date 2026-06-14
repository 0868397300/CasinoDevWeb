(() => {
  const root = document.querySelector('.tx-room');
  if (!root) return;

  const roomCode = root.dataset.room || 'TX01';
  let currentRoom = roomCode;
  let currentState = null;
  let selectedChip = 0;
  let chipOptions = [];
  let pending = { TAI: 0, XIU: 0 };
  let roomDrawerOpen = false;
  let es = null;
  let musicEnabled = true;
  let soundEnabled = true;
  let lastCountdownValue = null;
  let lastPhaseValue = null;
  let lastPopupRoundKey = null;
  let popupAutoTimer = null;
  let audioCtx = null;
  let bgFadeTimer = null;
  let countdownSync = null;
  let countdownTicker = null;

  const $ = s => document.querySelector(s);
  const $$ = s => Array.from(document.querySelectorAll(s));
  const fmt = n => new Intl.NumberFormat('vi-VN').format(Number(n || 0));
  const phaseText = p => ({ BETTING: 'Đang đặt cược', REVEAL: 'Đang mở bát', SETTLED: 'Chuẩn bị ván mới' }[p]) || p || '--';
  const phaseSubText = p => ({ BETTING: 'Nhanh tay đặt cược trước khi đóng bát', REVEAL: 'Đang lắc bát và mở xúc xắc', SETTLED: 'Hệ thống đang trả thưởng và chuyển ván' }[p]) || '';
  const labelText = v => ({ TAI: 'Tài', XIU: 'Xỉu', BAO: 'Bão' }[v]) || '--';
  const dieUnicode = v => ({ 1: '⚀', 2: '⚁', 3: '⚂', 4: '⚃', 5: '⚄', 6: '⚅' }[v]) || '?';

  const PIP_LAYOUTS = {
    1: [4],
    2: [0, 8],
    3: [0, 4, 8],
    4: [0, 2, 6, 8],
    5: [0, 2, 4, 6, 8],
    6: [0, 2, 3, 5, 6, 8]
  };

  const els = {
    balance: $('#txBalance'),
    timer: $('#txTimer'),
    phase: $('#txPhaseText'),
    phaseSub: $('#txPhaseSub'),
    announcement: $('#txAnnouncement'),
    roomSub: $('#txRoomSub'),
    roomName: $('#txRoomName'),
    roundNo: $('#txRoundNo'),
    limits: $('#txLimits'),
    stageMeta: $('#txStageMeta'),
    rateTai: $('#txRateTai'),
    rateXiu: $('#txRateXiu'),
    rateBao: $('#txRateBao'),
    recentStrip: $('#txRecentStrip'),
    bowl: $('#txBowl'),
    winnerLabel: $('#txWinnerLabel'),
    sumLabel: $('#txSumLabel'),
    diceText: $('#txDiceText'),
    historyGrid: $('#txHistoryGrid'),
    chipRow: $('#txChipRow'),
    selectedChip: $('#txSelectedChip'),
    pendingStake: $('#txPendingStake'),
    statusBar: $('#txStatusBar'),
    roomDrawer: $('#txRoomDrawer'),
    roomList: $('#txRoomList'),
    popup: $('#txPopup'),
    popupCard: $('#txPopup .tx-popup__card'),
    popupTitle: $('#txPopupTitle'),
    popupDelta: $('#txPopupDelta'),
    popupMessage: $('#txPopupMessage'),
    popupClose: $('#txPopupClose'),
    musicToggle: $('#txMusicToggle'),
    soundToggle: $('#txSoundToggle'),
    openRooms: $('#txOpenRooms'),
    bgAudio: $('#txBgAudio'),
    chipAudio: $('#txChipAudio'),
    rollAudio: $('#txRollAudio'),
    revealAudio: $('#txRevealAudio'),
    winAudio: $('#txWinAudio'),
    loseAudio: $('#txLoseAudio')
  };

  function safePlay(audio, reset = false) {
    if (!audio) return;
    if (audio === els.bgAudio && !musicEnabled) return;
    if (audio !== els.bgAudio && !soundEnabled) return;
    try {
      if (reset) audio.currentTime = 0;
      const p = audio.play();
      if (p && typeof p.catch === 'function') p.catch(() => {});
    } catch (_) {}
  }

  function pauseAudio(audio) {
    try { audio?.pause(); } catch (_) {}
  }

  function initAudioMix() {
    try {
      if (els.bgAudio) { els.bgAudio.volume = 0.11; els.bgAudio.loop = true; }
      if (els.chipAudio) els.chipAudio.volume = 0.42;
      if (els.rollAudio) els.rollAudio.volume = 0.34;
      if (els.revealAudio) els.revealAudio.volume = 0.38;
      if (els.winAudio) els.winAudio.volume = 0.48;
      if (els.loseAudio) els.loseAudio.volume = 0.42;
    } catch (_) {}
  }

  function fadeBgTo(target, durationMs = 450) {
    if (!els.bgAudio) return;
    if (bgFadeTimer) { clearInterval(bgFadeTimer); bgFadeTimer = null; }
    const start = Number.isFinite(els.bgAudio.volume) ? els.bgAudio.volume : 0;
    const steps = Math.max(1, Math.round(durationMs / 30));
    let step = 0;
    bgFadeTimer = setInterval(() => {
      step += 1;
      const next = start + (target - start) * (step / steps);
      try { els.bgAudio.volume = Math.max(0, Math.min(0.18, next)); } catch (_) {}
      if (step >= steps) {
        clearInterval(bgFadeTimer);
        bgFadeTimer = null;
      }
    }, 30);
  }

  function ensureAudioContext() {
    try {
      if (!audioCtx) {
        const Ctx = window.AudioContext || window.webkitAudioContext;
        if (Ctx) audioCtx = new Ctx();
      }
      if (audioCtx && audioCtx.state === 'suspended') audioCtx.resume().catch(() => {});
    } catch (_) {}
  }

  function playCountdownBeep(second) {
    if (!soundEnabled) return;
    ensureAudioContext();
    if (!audioCtx) return;
    const now = audioCtx.currentTime;
    const urgent = second <= 3;
    const fundamental = audioCtx.createOscillator();
    const overtone = audioCtx.createOscillator();
    const gain = audioCtx.createGain();
    const filter = audioCtx.createBiquadFilter();

    fundamental.type = 'sine';
    overtone.type = 'triangle';
    fundamental.frequency.setValueAtTime(urgent ? 880 : 660, now);
    overtone.frequency.setValueAtTime(urgent ? 1320 : 990, now);
    filter.type = 'lowpass';
    filter.frequency.setValueAtTime(urgent ? 2200 : 1800, now);

    gain.gain.setValueAtTime(0.0001, now);
    gain.gain.exponentialRampToValueAtTime(urgent ? 0.028 : 0.018, now + 0.012);
    gain.gain.exponentialRampToValueAtTime(0.0001, now + (urgent ? 0.19 : 0.14));

    fundamental.connect(gain);
    overtone.connect(gain);
    gain.connect(filter);
    filter.connect(audioCtx.destination);

    fundamental.start(now);
    overtone.start(now);
    fundamental.stop(now + (urgent ? 0.20 : 0.15));
    overtone.stop(now + (urgent ? 0.18 : 0.13));
  }

  function popupClass(type) {
    return type === 'win' ? 'is-win' : type === 'lose' ? 'is-lose' : 'is-info';
  }

  function showPopup(title, message, deltaText = '', type = 'info', autoCloseMs = 0) {
    if (popupAutoTimer) {
      clearTimeout(popupAutoTimer);
      popupAutoTimer = null;
    }
    els.popupCard.classList.remove('is-win', 'is-lose', 'is-info');
    els.popupCard.classList.add(popupClass(type));
    els.popupTitle.textContent = title || 'Thông báo';
    els.popupMessage.textContent = message || '';
    els.popupDelta.textContent = deltaText || '±0 chip';
    els.popupDelta.classList.remove('is-positive', 'is-negative', 'is-neutral');
    if (deltaText && /^\+/.test(deltaText)) els.popupDelta.classList.add('is-positive');
    else if (deltaText && /^-/.test(deltaText)) els.popupDelta.classList.add('is-negative');
    else els.popupDelta.classList.add('is-neutral');
    els.popup.classList.add('is-open');
    if (autoCloseMs > 0) {
      popupAutoTimer = setTimeout(hidePopup, autoCloseMs);
    }
  }

  function hidePopup() {
    if (popupAutoTimer) {
      clearTimeout(popupAutoTimer);
      popupAutoTimer = null;
    }
    els.popup.classList.remove('is-open');
  }

  function pendingTotal() {
    return (pending.TAI || 0) + (pending.XIU || 0);
  }

  function activePendingSelection() {
    if ((pending.TAI || 0) > 0) return 'TAI';
    if ((pending.XIU || 0) > 0) return 'XIU';
    return null;
  }

  function updateBetZoneLocks() {
    const lockedSelection = activePendingSelection();
    $$('[data-selection]').forEach(btn => {
      const sameSide = lockedSelection && btn.dataset.selection === lockedSelection;
      const shouldLock = Boolean(lockedSelection) && !sameSide;
      btn.classList.toggle('is-locked', shouldLock);
      btn.setAttribute('aria-disabled', shouldLock ? 'true' : 'false');
      btn.title = shouldLock ? 'Mỗi ván chỉ được đặt một cửa: Tài hoặc Xỉu.' : '';
    });
  }

  function resetPending() {
    pending = { TAI: 0, XIU: 0 };
    renderPending();
    $$('.tx-bet-zone').forEach(btn => btn.classList.remove('is-targeted'));
  }


  function oddsValue(ruleConfig, code) {
    const odds = ruleConfig?.odds || ruleConfig?.oddsProfile?.params || {};
    const nested = odds.odds || {};
    return Number(odds[code] ?? odds[String(code).toLowerCase()] ?? nested[code] ?? nested[String(code).toLowerCase()] ?? 0);
  }

  function renderDynamicRules(ruleConfig) {
    const tai = oddsValue(ruleConfig, 'TAI');
    const xiu = oddsValue(ruleConfig, 'XIU');
    const labels = { TAI: `11 - 17 • x${tai ? tai.toFixed(3).replace(/0+$/, '').replace(/\.$/, '') : '1.985'}`, XIU: `4 - 10 • x${xiu ? xiu.toFixed(3).replace(/0+$/, '').replace(/\.$/, '') : '1.985'}` };
    Object.entries(labels).forEach(([code, text]) => {
      const small = document.querySelector(`.tx-bet-zone[data-selection="${code}"] small`);
      if (small) small.textContent = text;
    });
    const ruleName = ruleConfig?.ruleset?.config?.name || ruleConfig?.oddsProfile?.name || '';
    if (ruleName && els.roomSub) {
      els.roomSub.title = `Luật/odds đang áp dụng: ${ruleName}`;
    }
  }
  function renderPending() {
    els.pendingStake.textContent = fmt(pendingTotal());
    els.selectedChip.textContent = fmt(selectedChip || 0);
    $$('[data-stack-for]').forEach(node => {
      const key = node.dataset.stackFor;
      node.innerHTML = pending[key] ? `<span class="tx-stack-tag">+${fmt(pending[key])}</span>` : '';
    });
    updateBetZoneLocks();
  }

  function chipClassFor(value, index) {
    const pool = ['amber', 'red', 'green', 'blue', 'violet', 'silver'];
    if (value >= 50000) return 'silver';
    if (value >= 10000) return 'violet';
    if (value >= 5000) return 'blue';
    if (value >= 1000) return 'green';
    if (value >= 100) return 'red';
    return pool[index % pool.length];
  }

  function renderChipRow() {
    if (!chipOptions.length) return;
    if (!selectedChip || !chipOptions.includes(selectedChip)) selectedChip = chipOptions[0];
    els.chipRow.innerHTML = chipOptions.map((value, index) => `
      <button class="tx-chip tx-chip--${chipClassFor(value, index)} ${value === selectedChip ? 'is-active' : ''}" data-chip="${value}" type="button">${fmt(value)}</button>
    `).join('');
    els.chipRow.querySelectorAll('[data-chip]').forEach(btn => {
      btn.addEventListener('click', () => {
        selectedChip = Number(btn.dataset.chip || 0);
        renderChipRow();
        renderPending();
      });
    });
    renderPending();
  }

  function renderRooms(rooms) {
    if (!Array.isArray(rooms) || !rooms.length) return;
    els.roomList.innerHTML = rooms.map(room => `
      <div class="tx-room__drawer-item ${room.roomCode === currentRoom ? 'is-active' : ''}" data-room-go="${room.roomCode}">
        <strong>${room.roomName}</strong>
        <span>${room.tier || ''} • ${fmt(room.minBet || 0)} - ${fmt(room.maxBet || 0)} chip</span>
        <span>${phaseText(room.phase)} • ${room.totalPlayers || 0} người • ${fmt(room.totalBetAmount || 0)} chip</span>
      </div>
    `).join('');
    els.roomList.querySelectorAll('[data-room-go]').forEach(item => {
      item.addEventListener('click', () => {
        const target = item.dataset.roomGo;
        window.location.href = `/games/TAIXIU_01/play/${encodeURIComponent(target)}`;
      });
    });
  }

  function renderRecentStrip(results) {
    els.recentStrip.innerHTML = (results || []).map(v => `<span class="tx-streak__dot tx-streak__dot--${v}">${v === 'TAI' ? 'T' : v === 'XIU' ? 'X' : 'B'}</span>`).join('');
  }

  function renderHistory(history) {
    if (!history || !history.length) {
      els.historyGrid.innerHTML = '<div class="tx-history-item">Chưa có lịch sử.</div>';
      return;
    }
    els.historyGrid.innerHTML = history.map(item => {
      const winner = item.winner || '--';
      const winnerLabel = item.winnerLabel || labelText(winner);
      const dice = Array.isArray(item.dice) ? item.dice : [];
      return `
        <div class="tx-history-item tx-history-item--${winner}">
          <div class="tx-history-item__top">
            <span>Ván #${item.roundNo || 0}</span>
            <span class="tx-history-item__badge">${winnerLabel}</span>
          </div>
          <strong>${winnerLabel}</strong>
          <div class="tx-history-item__meta">Tổng ${item.sum || 0}${item.bao ? ' • Bộ ba' : ''}</div>
          <div class="tx-history-item__dice">
            ${(dice.length ? dice : ['?','?','?']).map(v => `<span class="tx-history-die">${typeof v === 'number' ? dieUnicode(v) : v}</span>`).join('')}
          </div>
        </div>
      `;
    }).join('');
  }

  function dieMarkup(value) {
    const on = new Set(PIP_LAYOUTS[value] || []);
    return `
      <div class="tx-die-face">
        ${Array.from({ length: 9 }, (_, index) => `<span class="tx-pip ${on.has(index) ? 'is-on' : ''}"></span>`).join('')}
      </div>
    `;
  }

  function renderDice(dice) {
    const nodes = $$('[data-die-index]');
    nodes.forEach((node, idx) => {
      const value = Array.isArray(dice) ? Number(dice[idx] || 0) : 0;
      node.classList.toggle('is-rolling', !value);
      node.innerHTML = value ? dieMarkup(value) : dieMarkup(5);
      if (!value) node.classList.add('is-rolling');
    });
    els.diceText.textContent = Array.isArray(dice) && dice.length ? dice.map(dieUnicode).join(' • ') : '? • ? • ?';
  }

  function animateCoin(selection) {
    const area = document.querySelector(`[data-selection="${selection}"]`);
    if (!area) return;
    area.classList.add('is-targeted');
    const coin = document.createElement('span');
    coin.className = 'tx-coin-fly';
    coin.textContent = '¤';
    const dx = (Math.random() * 180 - 90).toFixed(0) + 'px';
    const dy = (Math.random() * -90 - 30).toFixed(0) + 'px';
    coin.style.setProperty('--tx', dx);
    coin.style.setProperty('--ty', dy);
    area.querySelector(`[data-stack-for="${selection}"]`)?.appendChild(coin);
    setTimeout(() => coin.remove(), 780);
  }


  function syncCountdownClock(state) {
    if (!state || !els.timer) return;
    countdownSync = {
      phase: state.phase,
      baseSeconds: Number(state.countdownSeconds || 0),
      startedAt: Date.now(),
      announcement: state.announcement || ''
    };
    renderLocalCountdown();
    if (!countdownTicker) {
      countdownTicker = setInterval(renderLocalCountdown, 200);
    }
  }

  function localCountdownSeconds() {
    if (!countdownSync) return Number(currentState?.countdownSeconds || 0);
    const elapsed = Math.max(0, (Date.now() - countdownSync.startedAt) / 1000);
    return Math.max(0, countdownSync.baseSeconds - elapsed);
  }

  function renderLocalCountdown() {
    if (!countdownSync || !els.timer) return;
    const displaySeconds = Math.max(0, Math.ceil(localCountdownSeconds()));
    els.timer.textContent = String(displaySeconds);
    els.timer.classList.toggle('is-warning', countdownSync.phase === 'BETTING' && displaySeconds <= 3);
    if (els.announcement && countdownSync.phase === 'BETTING') {
      els.announcement.textContent = `Đặt cược trong ${displaySeconds} giây • ${currentState?.totalPlayers || 0} người • ${fmt(currentState?.totalBetAmount || 0)} chip`;
    } else if (els.announcement) {
      els.announcement.textContent = countdownSync.announcement || currentState?.announcement || '';
    }
  }

  function maybeCountdownBeep(state) {
    if (!state) return;
    els.timer.classList.toggle('is-warning', state.phase === 'BETTING' && Number(state.countdownSeconds || 0) <= 3);
    if (state.phase !== 'BETTING') {
      lastCountdownValue = null;
      return;
    }
    const seconds = Number(state.countdownSeconds || 0);
    if (Number.isFinite(seconds) && seconds > 0 && seconds !== lastCountdownValue) {
      playCountdownBeep(seconds);
    }
    lastCountdownValue = seconds;
  }

  function maybeResultPopup(state, prevPhase, prevWinner) {
    if (!state) return;
    const hasOpenDice = Array.isArray(state.dice) && state.dice.length === 3;
    if (!hasOpenDice || (state.phase !== 'REVEAL' && state.phase !== 'SETTLED')) return;

    const status = String(state.userBetStatus || '').toUpperCase();
    const hasNet = state.userNet !== undefined && state.userNet !== null && Number.isFinite(Number(state.userNet));
    const hasPersonalResult = hasNet || !!state.userResultText || status === 'SETTLED';
    const popupKey = `${state.roundId || 0}:${state.userBetStatus || ''}:${state.userNet ?? 'null'}:${state.userResultText || ''}`;
    if (state.userStake > 0 && status && status !== 'SETTLED' && !hasNet) return;
    if (!hasPersonalResult && prevWinner === state.winner && prevPhase === state.phase) return;
    if (popupKey === lastPopupRoundKey) return;

    let title = 'Kết quả ván cược';
    let delta = state.userNet > 0 ? `+${fmt(state.userNet)}` : state.userNet < 0 ? `${fmt(state.userNet)}` : '±0';
    delta += ' chip';
    let type = 'info';
    let message = `Mở bát ra ${state.winnerLabel || '--'} • Tổng ${state.sum || 0}.`;

    if (typeof state.userNet === 'number') {
      if (state.userNet > 0) {
        title = 'Bạn thắng';
        type = 'win';
        message = `${state.userResultText || 'Bạn đã thắng cược.'} • Kết quả ${state.winnerLabel || '--'} • Tổng ${state.sum || 0}.`;
      } else if (state.userNet < 0) {
        title = 'Bạn thua';
        type = 'lose';
        message = `${state.userResultText || 'Bạn đã thua cược.'} • Kết quả ${state.winnerLabel || '--'} • Tổng ${state.sum || 0}.`;
      } else if (state.userStake > 0) {
        title = 'Hòa vốn';
        type = 'info';
        message = `${state.userResultText || 'Ván này hoàn tiền.'} • Kết quả ${state.winnerLabel || '--'} • Tổng ${state.sum || 0}.`;
      }
    }

    showPopup(title, message, delta, type, 4200);
    lastPopupRoundKey = popupKey;
  }

  function updateStatusText(state, shouldOpen) {
    if (state.phase === 'BETTING') {
      els.statusBar.textContent = state.userBetStatus === 'PLACED'
        ? `Bạn đã đặt ${fmt(state.userStake || 0)} chip ở ván này. Có thể tiếp tục thêm cược trước khi hết giờ.`
        : 'Đang mở cược. Chọn chip rồi bấm vào cửa Tài hoặc Xỉu.';
      return;
    }
    if (state.phase === 'REVEAL') {
      els.statusBar.textContent = shouldOpen
        ? `Kết quả ${state.winnerLabel || '--'} • ${state.userResultText || 'Hệ thống đã xử lý trả thưởng.'}`
        : 'Đang lắc bát, hệ thống đã khóa nhận cược cho ván này.';
      return;
    }
    els.statusBar.textContent = state.userResultText || 'Chuẩn bị sang ván mới.';
  }


  function schedulePersonalRefresh(delays = [220, 900]) {
    const queue = Array.isArray(delays) ? delays : [delays];
    queue.forEach(delay => {
      setTimeout(async () => {
        try {
          const [rooms, state] = await Promise.all([fetchRooms().catch(() => []), fetchState()]);
          state.rooms = rooms;
          renderState(state);
        } catch (err) {
          console.error(err);
        }
      }, delay);
    });
  }

  function renderState(state) {
    if (!state) return;
    const prevPhase = currentState?.phase;
    const prevWinner = currentState?.winner;
    currentState = state;
    currentRoom = state.roomCode || currentRoom;

    chipOptions = (state.chipOptions || []).map(Number).filter(Boolean);
    renderDynamicRules(state.ruleConfig || {});
    renderChipRow();
    renderRooms(state.rooms || []);

    const balanceValue = state.currentBalance ?? state.balanceAfter;
    if (typeof balanceValue === 'number') {
      els.balance.textContent = fmt(balanceValue);
    }
    syncCountdownClock(state);
    els.phase.textContent = phaseText(state.phase);
    if (els.phaseSub) els.phaseSub.textContent = phaseSubText(state.phase);
    els.roomSub.textContent = `${state.roomCode || ''} • ${state.tier || state.roomName || ''}`;
    els.roomName.textContent = `${state.tier || state.roomName || '--'} (${state.roomCode || ''})`;
    els.roundNo.textContent = `#${state.roundNo || 0}`;
    els.limits.textContent = `${fmt(state.minBet || 0)} - ${fmt(state.maxBet || 0)} chip`;
    els.stageMeta.textContent = `${state.totalPlayers || 0} người • ${fmt(state.totalBetAmount || 0)} chip`;
    els.rateTai.textContent = `${state.taiPercent || 0}%`;
    els.rateXiu.textContent = `${state.xiuPercent || 0}%`;
    els.rateBao.textContent = `${state.baoPercent || 0}%`;
    renderRecentStrip(state.recentResults || []);
    renderHistory(state.history || []);

    $$('[data-total-for]').forEach(node => {
      node.textContent = fmt(state.betTotals?.[node.dataset.totalFor] || 0);
    });

    const shouldOpen = Array.isArray(state.dice) && state.dice.length === 3;
    els.winnerLabel.textContent = state.winnerLabel || 'Đang chờ';
    els.winnerLabel.classList.toggle('is-tai', state.winner === 'TAI');
    els.winnerLabel.classList.toggle('is-xiu', state.winner === 'XIU');
    els.winnerLabel.classList.toggle('is-bao', state.winner === 'BAO');
    els.sumLabel.textContent = String(state.sum || 0);
    renderDice(state.dice || []);

    els.bowl.classList.toggle('is-shaking', state.phase === 'REVEAL' && !shouldOpen);
    els.bowl.classList.toggle('is-open', shouldOpen);

    updateStatusText(state, shouldOpen);
    maybeCountdownBeep(state);

    if (prevPhase !== state.phase) {
      if (state.phase === 'REVEAL' || state.phase === 'SETTLED') {
        schedulePersonalRefresh(state.phase === 'SETTLED' ? [180, 700, 1400] : [450, 1200]);
      }
      if (state.phase === 'REVEAL') {
        if (!shouldOpen) safePlay(els.rollAudio, true);
      }
      if (state.phase === 'BETTING') {
        resetPending();
      }
      if (state.phase !== 'REVEAL') {
        pauseAudio(els.rollAudio);
      }
    }

    if (state.phase === 'REVEAL' && shouldOpen && (!prevWinner || prevWinner !== state.winner || prevPhase !== state.phase)) {
      pauseAudio(els.rollAudio);
      safePlay(els.revealAudio, true);
      if (state.userNet > 0) safePlay(els.winAudio, true);
      else if (typeof state.userNet === 'number' && state.userNet < 0) safePlay(els.loseAudio, true);
    }

    maybeResultPopup(state, prevPhase, prevWinner);
    lastPhaseValue = state.phase;
  }

  async function fetchRooms() {
    const res = await fetch('/api/games/TAIXIU_01/rooms', { headers: { Accept: 'application/json' } });
    if (!res.ok) throw new Error('Không tải được danh sách phòng.');
    return res.json();
  }

  async function fetchState() {
    const res = await fetch(`/api/games/TAIXIU_01/rooms/${encodeURIComponent(currentRoom)}/state`, { headers: { Accept: 'application/json' } });
    if (!res.ok) {
      const msg = await res.text().catch(() => '');
      throw new Error(msg || 'Không tải được trạng thái phòng');
    }
    return res.json();
  }

  function connectStream() {
    if (window.SockJS && window.Stomp) {
      try {
        if (es && es.disconnect) {
          es.disconnect(() => {});
        }
        const socket = new SockJS('/game-ws');
        const stomp = Stomp.over(socket);
        stomp.debug = () => {};
        stomp.connect({}, () => {
          es = stomp;
          stomp.subscribe(`/topic/taixiu/room/${encodeURIComponent(currentRoom)}`, msg => {
            try {
              const state = JSON.parse(msg.body);
              renderState(state);
            } catch (err) {
              console.error(err);
            }
          });
          fetchState().then(renderState).catch(console.error);
        }, () => setTimeout(connectStream, 2000));
        return;
      } catch (err) {
        console.error(err);
      }
    }

    const poll = async () => {
      try {
        const [rooms, state] = await Promise.all([fetchRooms(), fetchState()]);
        state.rooms = rooms;
        renderState(state);
      } catch (err) {
        console.error(err);
      } finally {
        setTimeout(poll, 2500);
      }
    };
    poll();
  }

  async function confirmBet() {
    if (!currentState || currentState.phase !== 'BETTING') {
      showPopup('Không thể đặt cược', 'Phòng này đã khóa cược cho ván hiện tại.', '±0 chip', 'info');
      return;
    }
    const chips = Object.entries(pending)
      .filter(([, amount]) => amount > 0)
      .map(([selectionCode, amount]) => ({ selectionCode, amount }));
    if (!chips.length) {
      showPopup('Chưa có vé cược', 'Bạn chưa chọn cược nào để xác nhận.', '±0 chip', 'info');
      return;
    }
    if (chips.length > 1) {
      showPopup('Không hợp lệ', 'Mỗi ván chỉ được đặt một cửa: Tài hoặc Xỉu.', '±0 chip', 'info');
      return;
    }
    try {
      const res = await fetch(`/api/games/TAIXIU_01/rooms/${encodeURIComponent(currentRoom)}/bets`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
        body: JSON.stringify({ clientRequestId: crypto.randomUUID ? crypto.randomUUID() : String(Date.now()), chips })
      });
      if (!res.ok) {
        const text = await res.text().catch(() => '');
        let message = 'Không thể đặt cược';
        try {
          const parsed = JSON.parse(text);
          message = parsed.message || message;
        } catch (_) {
          message = text || message;
        }
        throw new Error(message);
      }
      const data = await res.json();
      resetPending();
      safePlay(els.chipAudio, true);
      els.statusBar.textContent = `Đặt cược thành công ${fmt(data.totalStake)} chip. Còn lại ${fmt(data.balanceAfter)} chip.`;
      const state = await fetchState();
      state.rooms = await fetchRooms().catch(() => []);
      renderState(state);
    } catch (err) {
      showPopup('Không thể đặt cược', err.message || 'Đặt cược thất bại.', '±0 chip', 'lose');
      console.error(err);
    }
  }

  $$('[data-selection]').forEach(btn => {
    btn.addEventListener('click', () => {
      const selection = btn.dataset.selection;
      if (btn.classList.contains('is-locked')) {
        const lockedSide = activePendingSelection();
        showPopup('Không thể đặt cả hai cửa', `Bạn đã chọn ${labelText(lockedSide)} cho ván này. Hãy xóa vé chờ nếu muốn đổi sang ${labelText(selection)}.`, '±0 chip', 'info');
        return;
      }
      if (!selectedChip) {
        showPopup('Chưa chọn chip', 'Bạn cần chọn mệnh giá chip trước.', '±0 chip', 'info');
        return;
      }
      if (!currentState || currentState.phase !== 'BETTING') {
        showPopup('Không thể đặt cược', 'Ván hiện tại không còn thời gian nhận cược.', '±0 chip', 'info');
        return;
      }
      pending[selection] = (pending[selection] || 0) + selectedChip;
      renderPending();
      animateCoin(selection);
      safePlay(els.chipAudio, true);
    });
  });

  $('#txClearBtn')?.addEventListener('click', () => {
    resetPending();
    els.statusBar.textContent = 'Đã xóa vé cược chờ xác nhận.';
  });
  $('#txConfirmBtn')?.addEventListener('click', confirmBet);
  els.popupClose?.addEventListener('click', hidePopup);
  els.popup?.addEventListener('click', e => {
    if (e.target === els.popup) hidePopup();
  });

  els.openRooms?.addEventListener('click', () => {
    roomDrawerOpen = !roomDrawerOpen;
    els.roomDrawer.classList.toggle('is-open', roomDrawerOpen);
  });

  els.musicToggle?.addEventListener('click', () => {
    musicEnabled = !musicEnabled;
    els.musicToggle.textContent = musicEnabled ? '♪ Music' : '♪ Off';
    els.musicToggle.classList.toggle('is-off', !musicEnabled);
    if (musicEnabled) { safePlay(els.bgAudio); fadeBgTo(0.11, 420); } else { fadeBgTo(0, 220); setTimeout(() => pauseAudio(els.bgAudio), 240); }
  });

  els.soundToggle?.addEventListener('click', () => {
    soundEnabled = !soundEnabled;
    els.soundToggle.textContent = soundEnabled ? '🔊 SFX' : '🔇 SFX';
    els.soundToggle.classList.toggle('is-off', !soundEnabled);
  });

  document.addEventListener('click', e => {
    if (roomDrawerOpen && !els.roomDrawer.contains(e.target) && e.target !== els.openRooms) {
      roomDrawerOpen = false;
      els.roomDrawer.classList.remove('is-open');
    }
  });

  root.addEventListener('pointerdown', () => {
    ensureAudioContext();
    initAudioMix();
    if (els.bgAudio) {
      try { els.bgAudio.volume = 0.01; } catch (_) {}
    }
    safePlay(els.bgAudio);
    fadeBgTo(0.11, 900);
  }, { once: true });

  initAudioMix();

  Promise.all([fetchRooms(), fetchState()])
    .then(([rooms, state]) => {
      state.rooms = rooms;
      renderState(state);
      connectStream();
    })
    .catch(err => {
      showPopup('Lỗi tải phòng', err.message || 'Không thể tải dữ liệu Tài Xỉu.', '±0 chip', 'info');
      console.error(err);
    });
})();
