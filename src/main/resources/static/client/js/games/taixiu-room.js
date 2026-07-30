(() => {
  const root = document.querySelector('.tx-room');
  if (!root) return;

  const roomCode = root.dataset.room || 'TX01';
  let currentRoom = roomCode;
  let currentState = null;
  let selectedChip = 0;
  let chipOptions = [];
  let pending = { TAI: 0, XIU: 0 };
  let confirmedSelection = null;
  let confirmedRoundId = 0;
  let roomDrawerOpen = false;
  let es = null;
  let musicEnabled = true;
  let soundEnabled = true;
  let lastCountdownValue = null;
  let lastPhaseValue = null;
  let lastPopupRoundKey = null;
  let pendingResultRoundId = null;
  let popupAutoTimer = null;
  let audioCtx = null;
  let bgFadeTimer = null;
  let countdownSync = null;
  let countdownTicker = null;
  let betSubmitting = false;
  let serverClockOffsetMs = 0;
  let phaseDeadlineClientMs = 0;
  let pendingRealtimeState = null;
  let realtimeFrame = 0;
  let lastRealtimeServerTime = 0;
  let useNativeWebSocket = true;
  const BET_SUBMIT_GUARD_MS = 900;

  const $ = s => document.querySelector(s);
  const $$ = s => Array.from(document.querySelectorAll(s));
  const fmt = n => new Intl.NumberFormat('en-US').format(Number(n || 0));
  const phaseText = p => ({ BETTING: 'Betting', REVEAL: 'Revealing dice', SETTLED: 'Preparing next round' }[p]) || p || '--';
  const phaseSubText = p => ({ BETTING: 'Place your bet before betting closes', REVEAL: 'Shaking the bowl and revealing the dice', SETTLED: 'Processing payouts and moving to the next round' }[p]) || '';
  const labelText = v => ({ TAI: 'Big', XIU: 'Small', BAO: 'Triple' }[v]) || '--';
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
    confirmBet: $('#txConfirmBtn'),
    clearBet: $('#txClearBtn'),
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

  function showPopup(title, message, deltaText, type, autoCloseMs = 0) {
    if (popupAutoTimer) {
      clearTimeout(popupAutoTimer);
      popupAutoTimer = null;
    }
    els.popupCard.classList.remove('is-win', 'is-lose', 'is-info');
    els.popupCard.classList.add(popupClass(type));
    els.popupTitle.textContent = title || 'Betting result';
    els.popupMessage.textContent = message || '';
    els.popupDelta.textContent = deltaText || '';
    els.popupDelta.hidden = !deltaText;
    els.popupDelta.classList.remove('is-positive', 'is-negative', 'is-neutral');
    if (deltaText && /^\+/.test(deltaText)) els.popupDelta.classList.add('is-positive');
    else if (deltaText && /^-/.test(deltaText)) els.popupDelta.classList.add('is-negative');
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

  function showInlineMessage(message) {
    if (!els.statusBar) return;
    els.statusBar.textContent = message || '';
  }

  function pendingTotal() {
    return (pending.TAI || 0) + (pending.XIU || 0);
  }

  function placedStakeThisRound() {
    const status = String(currentState?.userBetStatus || '').toUpperCase();
    if (status !== 'PLACED') return 0;
    return Math.max(0, Number(currentState?.userStake || 0));
  }

  function roomMaxStake() {
    return Math.max(0, Number(currentState?.maxBet || 0));
  }

  function totalStakeAfterConfirm(nextPendingTotal = pendingTotal()) {
    return placedStakeThisRound() + Math.max(0, Number(nextPendingTotal || 0));
  }

  function wouldExceedRoomLimit(nextPendingTotal = pendingTotal()) {
    const maxStake = roomMaxStake();
    return maxStake > 0 && totalStakeAfterConfirm(nextPendingTotal) > maxStake;
  }

  function roomLimitMessage() {
    const maxStake = roomMaxStake();
    const placedStake = placedStakeThisRound();
    const remaining = Math.max(0, maxStake - placedStake);
    if (maxStake <= 0) {
      return 'The room limit is currently unavailable. Please try again.';
    }
    if (remaining <= 0) {
      return `You have already reached the room limit of ${fmt(maxStake)} chips for this round.`;
    }
    if (placedStake > 0) {
      return `Room limit: ${fmt(maxStake)} chips. You already bet ${fmt(placedStake)} chips, so you can add up to ${fmt(remaining)} more chips this round.`;
    }
    return `Room limit: ${fmt(maxStake)} chips per round. Reduce the pending bet before confirming.`;
  }

  function activePendingSelection() {
    if ((pending.TAI || 0) > 0) return 'TAI';
    if ((pending.XIU || 0) > 0) return 'XIU';
    return null;
  }

  function activeLockedSelection() {
    const pendingSelection = activePendingSelection();
    if (pendingSelection) return pendingSelection;
    if (confirmedRoundId && Number(currentState?.roundId || 0) === Number(confirmedRoundId)) {
      return confirmedSelection;
    }
    return null;
  }

  function updateBetZoneLocks() {
    const lockedSelection = activeLockedSelection();
    const phaseLocked = !canSubmitBetNow();
    $$('[data-selection]').forEach(btn => {
      const sameSide = lockedSelection && btn.dataset.selection === lockedSelection;
      const sideLocked = Boolean(lockedSelection) && !sameSide;
      const shouldLock = phaseLocked || sideLocked;
      btn.classList.toggle('is-locked', sideLocked);
      btn.classList.toggle('is-phase-locked', phaseLocked);
      btn.disabled = shouldLock;
      btn.setAttribute('aria-disabled', shouldLock ? 'true' : 'false');
      btn.title = sideLocked
        ? (confirmedRoundId === Number(currentState?.roundId || 0)
          ? `You have already bet on ${labelText(lockedSelection)} in this round.`
          : 'Only one side may be selected per round: Big or Small.')
        : phaseLocked ? 'Betting is closed or about to end.' : '';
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
      els.roomSub.title = `Active rules/odds: ${ruleName}`;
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
        <span>${phaseText(room.phase)} • ${room.totalPlayers || 0} players • ${fmt(room.totalBetAmount || 0)} chip</span>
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
      els.historyGrid.innerHTML = '<div class="tx-history-item">No history yet.</div>';
      return;
    }
    els.historyGrid.innerHTML = history.map(item => {
      const dice = Array.isArray(item.dice) ? item.dice.map(Number).filter(Number.isFinite) : [];
      const sum = dice.length >= 3 ? dice.slice(0, 3).reduce((total, value) => total + value, 0) : Number(item.sum || 0);
      const isBao = dice.length >= 3
        ? dice[0] === dice[1] && dice[1] === dice[2]
        : Boolean(item.bao);
      const winner = isBao ? 'BAO' : (sum > 0 ? (sum >= 11 ? 'TAI' : 'XIU') : (item.winner || '--'));
      const winnerLabel = labelText(winner);
      return `
        <div class="tx-history-item tx-history-item--${winner}">
          <div class="tx-history-item__top">
            <span>Round #${item.roundNo || 0}</span>
            <span class="tx-history-item__badge">${winnerLabel}</span>
          </div>
          <strong>${winnerLabel}</strong>
          <div class="tx-history-item__meta">Total ${sum}${isBao ? ' • Triple' : ''}</div>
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


  function queueRealtimeState(state) {
    if (!state) return;
    const serverStamp = Number(state.serverTimeEpochMs || 0);
    if (serverStamp && serverStamp < lastRealtimeServerTime) return;
    if (serverStamp) lastRealtimeServerTime = serverStamp;
    pendingRealtimeState = state;
    if (realtimeFrame) return;
    realtimeFrame = requestAnimationFrame(() => {
      realtimeFrame = 0;
      const next = pendingRealtimeState;
      pendingRealtimeState = null;
      if (next) renderState(next);
    });
  }

  function localCountdownMillis() {
    if (phaseDeadlineClientMs > 0) {
      return Math.max(0, phaseDeadlineClientMs - Date.now());
    }
    if (!countdownSync) return Math.max(0, Number(currentState?.countdownSeconds || 0) * 1000);
    const elapsed = Math.max(0, Date.now() - countdownSync.startedAt);
    return Math.max(0, countdownSync.baseSeconds * 1000 - elapsed);
  }

  function canSubmitBetNow() {
    return !betSubmitting
      && currentState?.phase === 'BETTING'
      && currentState?.bettingOpen !== false
      && localCountdownMillis() > BET_SUBMIT_GUARD_MS;
  }

  function updateBetActionAvailability() {
    const canBet = canSubmitBetNow();
    const withinRoomLimit = !wouldExceedRoomLimit();
    if (els.confirmBet) {
      els.confirmBet.disabled = betSubmitting || !canBet || pendingTotal() <= 0 || !withinRoomLimit;
      els.confirmBet.classList.toggle('is-loading', betSubmitting);
    }
    if (els.clearBet) els.clearBet.disabled = betSubmitting || pendingTotal() <= 0;
    updateBetZoneLocks();
  }

  function syncCountdownClock(state) {
    if (!state || !els.timer) return;
    const serverNow = Number(state.serverTimeEpochMs || 0);
    const phaseEnd = Number(state.phaseEndsAtEpochMs || 0);
    if (serverNow > 0) serverClockOffsetMs = serverNow - Date.now();
    phaseDeadlineClientMs = phaseEnd > 0 ? phaseEnd - serverClockOffsetMs : 0;
    countdownSync = {
      phase: state.phase,
      baseSeconds: Number(state.countdownSeconds || 0),
      startedAt: Date.now(),
      announcement: state.announcement || ''
    };
    renderLocalCountdown();
    if (!countdownTicker) {
      countdownTicker = setInterval(renderLocalCountdown, 100);
    }
  }

  function localCountdownSeconds() {
    return localCountdownMillis() / 1000;
  }

  function renderLocalCountdown() {
    if (!countdownSync || !els.timer) return;
    const displaySeconds = Math.max(0, Math.ceil(localCountdownSeconds()));
    els.timer.textContent = String(displaySeconds);
    els.timer.classList.toggle('is-warning', countdownSync.phase === 'BETTING' && displaySeconds <= 3);
    if (els.announcement && countdownSync.phase === 'BETTING') {
      els.announcement.textContent = `Bet within ${displaySeconds} seconds • ${currentState?.totalPlayers || 0} players • ${fmt(currentState?.totalBetAmount || 0)} chip`;
    } else if (els.announcement) {
      els.announcement.textContent = countdownSync.announcement || currentState?.announcement || '';
    }
    updateBetActionAvailability();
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

  function maybeResultPopup(state) {
    if (!state) return;
    const hasOpenDice = Array.isArray(state.dice) && state.dice.length === 3;
    const status = String(state.userBetStatus || '').toUpperCase();
    const stake = Number(state.userStake || 0);
    const net = Number(state.userNet);

    // Only show the player's final result after the backend has settled the round.
    // REVEAL/PLACED snapshots often do not contain the final payout and previously
    // caused an incorrect "±0 chip" popup.
    if (!hasOpenDice || status !== 'SETTLED' || stake <= 0 || !Number.isFinite(net)) return;

    const popupKey = `${state.roundId || 0}:${status}:${net}`;
    if (popupKey === lastPopupRoundKey) return;
    lastPopupRoundKey = popupKey;
    pendingResultRoundId = null;

    // Only show a win or loss popup. Do not show a misleading ±0 popup when the
    // balance is unchanged.
    if (net === 0) return;

    const isWin = net > 0;
    const title = isWin ? 'You win' : 'You lose';
    const type = isWin ? 'win' : 'lose';
    const delta = `${isWin ? '+' : ''}${fmt(net)} chip`;
    const fallbackText = isWin ? 'You won the bet.' : 'You lost the bet.';
    const message = `${state.userResultText || fallbackText} • Result: ${state.winnerLabel || '--'} • Total: ${state.sum || 0}.`;
    showPopup(title, message, delta, type, 5000);
  }

  function updateStatusText(state, shouldOpen) {
    if (state.phase === 'BETTING') {
      els.statusBar.textContent = state.userBetStatus === 'PLACED'
        ? `You have bet ${fmt(state.userStake || 0)} chips in this round. You may add more before betting closes.`
        : 'Betting is open. Select a chip, then choose Big or Small.';
      return;
    }
    if (state.phase === 'REVEAL') {
      els.statusBar.textContent = shouldOpen
        ? `Result: ${state.winnerLabel || '--'} • ${state.userResultText || 'The payout has been processed.'}`
        : 'The bowl is being shaken and betting is closed for this round.';
      return;
    }
    els.statusBar.textContent = state.userResultText || 'Preparing the next round.';
  }


  function schedulePersonalRefresh(delays = [220, 700, 1400, 2400, 3600]) {
    if (!pendingResultRoundId) return;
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
    const prevRoundId = Number(currentState?.roundId || 0);
    const nextRoundId = Number(state.roundId || 0);
    if (prevRoundId && prevRoundId !== nextRoundId) {
      confirmedSelection = null;
      confirmedRoundId = 0;
    }
    if (state.userMainSelection) {
      confirmedSelection = String(state.userMainSelection).toUpperCase();
      confirmedRoundId = nextRoundId;
    }
    currentState = state;
    currentRoom = state.roomCode || currentRoom;
    const personalStatus = String(state.userBetStatus || '').toUpperCase();
    if ((personalStatus === 'PLACED' || personalStatus === 'SETTLED') && Number(state.userStake || 0) > 0
        && lastPopupRoundKey == null) {
      pendingResultRoundId = Number(state.roundId || 0);
    }

    chipOptions = (state.chipOptions || []).map(Number).filter(Boolean);
    renderDynamicRules(state.ruleConfig || {});
    renderChipRow();
    renderRooms(state.rooms || []);

    const balanceValue = state.currentBalance ?? state.balanceAfter;
    if (typeof balanceValue === 'number') {
      els.balance.textContent = fmt(balanceValue);
    }
    syncCountdownClock(state);
    updateBetActionAvailability();
    els.phase.textContent = phaseText(state.phase);
    if (els.phaseSub) els.phaseSub.textContent = phaseSubText(state.phase);
    els.roomSub.textContent = `${state.roomCode || ''} • ${state.tier || state.roomName || ''}`;
    els.roomName.textContent = `${state.tier || state.roomName || '--'} (${state.roomCode || ''})`;
    els.roundNo.textContent = `#${state.roundNo || 0}`;
    els.limits.textContent = `${fmt(state.minBet || 0)} - ${fmt(state.maxBet || 0)} chip`;
    els.stageMeta.textContent = `${state.totalPlayers || 0} players • ${fmt(state.totalBetAmount || 0)} chip`;
    els.rateTai.textContent = `${state.taiPercent || 0}%`;
    els.rateXiu.textContent = `${state.xiuPercent || 0}%`;
    els.rateBao.textContent = `${state.baoPercent || 0}%`;
    renderRecentStrip(state.recentResults || []);
    renderHistory(state.history || []);

    $$('[data-total-for]').forEach(node => {
      node.textContent = fmt(state.betTotals?.[node.dataset.totalFor] || 0);
    });

    const shouldOpen = Array.isArray(state.dice) && state.dice.length === 3;
    els.winnerLabel.textContent = state.winnerLabel || 'Waiting';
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
      if ((state.phase === 'REVEAL' || state.phase === 'SETTLED') && pendingResultRoundId === Number(state.roundId || 0)) {
        schedulePersonalRefresh(state.phase === 'SETTLED'
          ? [100, 350, 800, 1500, 2400]
          : [250, 650, 1100, 1800, 2800, 4000]);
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

    maybeResultPopup(state);
    lastPhaseValue = state.phase;
  }

  async function fetchRooms() {
    const res = await fetch('/api/games/TAIXIU_01/rooms', { headers: { Accept: 'application/json' } });
    if (!res.ok) throw new Error('Unable to load the room list.');
    return res.json();
  }

  async function fetchState() {
    const res = await fetch(`/api/games/TAIXIU_01/rooms/${encodeURIComponent(currentRoom)}/state`, { headers: { Accept: 'application/json' } });
    if (!res.ok) {
      const msg = await res.text().catch(() => '');
      throw new Error(msg || 'Unable to load the room status');
    }
    return res.json();
  }

  function connectStream() {
    if (window.Stomp && 'WebSocket' in window) {
      try {
        if (es && es.disconnect) {
          es.disconnect(() => {});
        }
        const wsProtocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
        const socket = new WebSocket(`${wsProtocol}//${window.location.host}/game-ws-native`);
        const stomp = Stomp.over(socket);
        stomp.debug = () => {};
        stomp.connect({}, () => {
          es = stomp;
          stomp.subscribe(`/topic/taixiu/room/${encodeURIComponent(currentRoom)}`, msg => {
            try {
              queueRealtimeState(JSON.parse(msg.body));
            } catch (err) {
              console.error(err);
            }
          });
          fetchState().then(queueRealtimeState).catch(console.error);
        }, () => {
          es = null;
          try { socket.close(); } catch (_) {}
          setTimeout(connectStream, 1200);
        });
        return;
      } catch (err) {
        console.error(err);
      }
    }

    const poll = async () => {
      try {
        const [rooms, state] = await Promise.all([fetchRooms(), fetchState()]);
        state.rooms = rooms;
        queueRealtimeState(state);
      } catch (err) {
        console.error(err);
      } finally {
        setTimeout(poll, 2500);
      }
    };
    poll();
  }

  async function confirmBet() {
    if (betSubmitting) return;
    if (!currentState || currentState.phase !== 'BETTING' || currentState.bettingOpen === false) {
      showInlineMessage('Betting is closed for the current round.');
      return;
    }
    if (localCountdownMillis() <= BET_SUBMIT_GUARD_MS) {
      showInlineMessage('Betting is about to close. Your bet was not submitted to prevent a late wager.');
      fetchState().then(queueRealtimeState).catch(() => {});
      return;
    }
    const chips = Object.entries(pending)
      .filter(([, amount]) => amount > 0)
      .map(([selectionCode, amount]) => ({ selectionCode, amount }));
    if (!chips.length) {
      showInlineMessage('You have not selected a bet to confirm.');
      return;
    }
    if (chips.length > 1) {
      showInlineMessage('Only one side may be selected per round: Big or Small.');
      return;
    }
    if (wouldExceedRoomLimit()) {
      showInlineMessage(roomLimitMessage());
      return;
    }

    betSubmitting = true;
    updateBetActionAvailability();
    try {
      const res = await fetch(`/api/games/TAIXIU_01/rooms/${encodeURIComponent(currentRoom)}/bets`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
        body: JSON.stringify({
          clientRequestId: crypto.randomUUID ? crypto.randomUUID() : String(Date.now()),
          expectedRoundId: Number(currentState.roundId || 0),
          chips
        })
      });
      if (!res.ok) {
        const text = await res.text().catch(() => '');
        let message = 'Unable to place the bet';
        try {
          const parsed = JSON.parse(text);
          message = parsed.message || message;
        } catch (_) {
          message = text || message;
        }
        const err = new Error(message);
        err.httpStatus = res.status;
        throw err;
      }
      const data = await res.json();
      pendingResultRoundId = Number(data.roundId || currentState?.roundId || 0);
      confirmedSelection = chips[0]?.selectionCode || confirmedSelection;
      confirmedRoundId = pendingResultRoundId;
      resetPending();
      safePlay(els.chipAudio, true);
      els.statusBar.textContent = `Bet placed successfully: ${fmt(data.totalStake)} chips. Remaining balance: ${fmt(data.balanceAfter)} chips.`;
      const state = await fetchState();
      queueRealtimeState(state);
      schedulePersonalRefresh([500, 1200, 2200, 3400, 4800, 6500]);
    } catch (err) {
      const isClosedRound = Number(err?.httpStatus) === 409;
      if (isClosedRound) {
        resetPending();
        showInlineMessage('Betting has just closed. Your bet was not recorded, and the next round is being synchronized.');
        try { queueRealtimeState(await fetchState()); } catch (_) {}
      } else {
        els.statusBar.textContent = err.message || 'Failed to place the bet.';
        console.error(err);
      }
    } finally {
      betSubmitting = false;
      updateBetActionAvailability();
    }
  }

  $$('[data-selection]').forEach(btn => {
    btn.addEventListener('click', () => {
      const selection = btn.dataset.selection;
      if (btn.classList.contains('is-locked')) {
        const lockedSide = activeLockedSelection();
        const confirmed = confirmedRoundId === Number(currentState?.roundId || 0);
        showInlineMessage(confirmed
          ? `You have already bet on ${labelText(lockedSide)} in this round and cannot switch sides.`
          : `You selected ${labelText(lockedSide)}. Clear the pending bet before switching sides.`);
        return;
      }
      if (!selectedChip) {
        showInlineMessage('Select a chip value first.');
        return;
      }
      if (!canSubmitBetNow()) {
        showInlineMessage('Betting is closed or about to end for the current round.');
        return;
      }
      const nextPendingTotal = pendingTotal() + selectedChip;
      if (wouldExceedRoomLimit(nextPendingTotal)) {
        showInlineMessage(roomLimitMessage());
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
    els.statusBar.textContent = 'The pending bet has been cleared.';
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
      showInlineMessage(err.message || 'Unable to load Big Small game data.');
      console.error(err);
    });
})();
