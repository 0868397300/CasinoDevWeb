(() => {
  'use strict';

  const root = document.getElementById('crashGame');
  if (!root) return;

  const bootstrap = window.CRASH_BOOTSTRAP || {};
  const el = {
    stage: document.getElementById('crashStage'),
    balance: document.getElementById('crashBalance'),
    history: document.getElementById('crashHistory'),
    phase: document.getElementById('crashPhase'),
    countdown: document.getElementById('crashCountdown'),
    multiplier: document.getElementById('crashMultiplier'),
    message: document.getElementById('crashMessage'),
    roundId: document.getElementById('crashRoundId'),
    betState: document.getElementById('crashBetState'),
    betAmount: document.getElementById('crashBetAmount'),
    stake: document.getElementById('crashStake'),
    potential: document.getElementById('crashPotential'),
    action: document.getElementById('crashAction'),
    actionLabel: document.getElementById('crashActionLabel'),
    actionHint: document.getElementById('crashActionHint'),
    aircraft: document.getElementById('crashAircraft'),
    meteorField: document.getElementById('crashMeteorField'),
    impact: document.getElementById('crashImpact'),
    result: document.getElementById('crashRoundResult'),
    resultTitle: document.getElementById('crashResultTitle'),
    resultText: document.getElementById('crashResultText'),
    toast: document.getElementById('crashToast'),
    fullscreen: document.getElementById('crashFullscreen'),
    halfBet: document.getElementById('crashHalfBet'),
    doubleBet: document.getElementById('crashDoubleBet'),
    autoEnabled: document.getElementById('crashAutoEnabled'),
    autoMultiplier: document.getElementById('crashAutoMultiplier'),
    autoHint: document.getElementById('crashAutoHint'),
  };

  const state = {
    phase: 'WAITING',
    roundId: null,
    secondsLeft: 0,
    multiplier: 1,
    balance: Number(bootstrap.balance || 0),
    betId: null,
    stake: 0,
    hasActiveBet: false,
    hasCashedOut: false,
    cashoutAmount: 0,
    requestPending: false,
    stomp: null,
    meteorTick: 0,
    lastCrashRound: null,
    autoCashoutMultiplier: null,
  };

  const chip = (value) => Number(value || 0).toLocaleString('en-US');
  const readNumber = (value, fallback = 0) => {
    const number = Number(value);
    return Number.isFinite(number) ? number : fallback;
  };

  function setToast(message, type = '') {
    el.toast.textContent = message || '';
    el.toast.classList.toggle('is-error', type === 'error');
    el.toast.classList.toggle('is-success', type === 'success');
  }

  function renderBalance() {
    el.balance.textContent = chip(state.balance);
  }

  function renderFlight() {
    const p = Math.min(1, Math.max(0, Math.log(Math.max(1, state.multiplier)) / Math.log(12)));
    const x = 10 + p * 62;
    const y = 14 + Math.pow(p, .72) * 52;
    const bank = -4 - Math.sin(p * Math.PI) * 11;
    el.aircraft.style.setProperty('--flight-x', `${x}%`);
    el.aircraft.style.setProperty('--flight-y', `${y}%`);
    el.aircraft.style.setProperty('--bank', `${bank}deg`);
  }

  function render() {
    const isCountdown = state.phase === 'COUNTDOWN';
    const isFlying = state.phase === 'FLYING';
    const isCrashed = state.phase === 'CRASHED';

    el.stage.classList.toggle('is-countdown', isCountdown);
    el.stage.classList.toggle('is-flying', isFlying);
    el.stage.classList.toggle('is-crashed', isCrashed);
    el.phase.textContent = isCountdown ? 'BETTING OPEN' : isFlying ? 'FLYING' : isCrashed ? 'CRASHED' : 'WAITING';
    el.roundId.textContent = state.roundId ? `#${state.roundId}` : '--';
    el.countdown.textContent = String(Math.max(0, state.secondsLeft));
    el.multiplier.innerHTML = `${state.multiplier.toFixed(2)}<span>x</span>`;

    if (isCountdown) {
      el.message.textContent = `${state.secondsLeft}s left to place your bet`;
    } else if (isFlying) {
      el.message.textContent = state.hasActiveBet && !state.hasCashedOut
        ? 'The aircraft is climbing • You can cash out now'
        : 'The aircraft is climbing';
    } else if (isCrashed) {
      el.message.textContent = `The aircraft hit a meteor at ${state.multiplier.toFixed(2)}x`;
    } else {
      el.message.textContent = 'Preparing the next round';
    }

    el.betState.textContent = state.hasCashedOut
      ? `Cashed out ${chip(state.cashoutAmount)}`
      : state.betId ? `Bet #${state.betId}` : 'No bet placed';
    el.stake.textContent = `${chip(state.stake)} CHIP`;
    el.potential.textContent = `${chip(Math.floor(state.stake * state.multiplier))} CHIP`;
    const selectedAuto = currentAutoCashout();
    const lockedAuto = state.betId ? state.autoCashoutMultiplier : selectedAuto;
    el.autoMultiplier.disabled = Boolean(state.betId) || !el.autoEnabled.checked;
    el.autoEnabled.disabled = Boolean(state.betId);
    el.autoHint.textContent = lockedAuto
      ? `${state.betId ? 'Locked' : 'Will cash out automatically'} at ${lockedAuto.toFixed(2)}x`
      : 'Off • cash out manually';

    el.action.classList.remove('crash-action--bet', 'crash-action--cashout', 'crash-action--waiting');
    if (isCountdown && !state.betId) {
      el.action.disabled = state.requestPending;
      el.action.classList.add('crash-action--bet');
      el.actionLabel.textContent = state.requestPending ? 'PLACING BET...' : 'PLACE BET';
      el.actionHint.textContent = `${chip(currentBetAmount())} CHIP`;
    } else if (isFlying && state.betId && !state.hasCashedOut) {
      el.action.disabled = state.requestPending;
      el.action.classList.add('crash-action--cashout');
      el.actionLabel.textContent = state.requestPending ? 'CASHING OUT...' : `CASH OUT ${state.multiplier.toFixed(2)}x`;
      el.actionHint.textContent = `Estimated ${chip(Math.floor(state.stake * state.multiplier))} CHIP`;
    } else {
      el.action.disabled = true;
      el.action.classList.add('crash-action--waiting');
      el.actionLabel.textContent = state.hasCashedOut ? 'CASHED OUT' : isCountdown ? 'BET PLACED' : 'WAITING FOR NEXT ROUND';
      el.actionHint.textContent = isCrashed ? `${state.multiplier.toFixed(2)}x` : 'Server is processing the round';
    }

    renderFlight();
    renderBalance();
  }

  function currentBetAmount() {
    return Math.max(1, Math.floor(readNumber(el.betAmount.value, 1000)));
  }

  function currentAutoCashout() {
    if (!el.autoEnabled || !el.autoEnabled.checked) return null;
    const value = Math.floor(readNumber(el.autoMultiplier.value, 2) * 100) / 100;
    return value >= 1.01 && value <= 1000 ? value : null;
  }

  function validateAutoCashout() {
    if (!el.autoEnabled.checked) return null;
    const value = currentAutoCashout();
    if (value == null) throw new Error('Auto cashout must be between 1.01x and 1000x.');
    el.autoMultiplier.value = value.toFixed(2);
    return value;
  }

  function resetForRound(roundId) {
    if (state.roundId === roundId) return;
    state.roundId = roundId;
    state.betId = null;
    state.stake = 0;
    state.hasActiveBet = false;
    state.hasCashedOut = false;
    state.cashoutAmount = 0;
    state.autoCashoutMultiplier = null;
    state.multiplier = 1;
    state.lastCrashRound = null;
    el.result.classList.remove('is-visible');
    el.stage.classList.remove('is-crashed');
    clearMeteors();
  }

  function applySnapshot(data) {
    if (!data || typeof data !== 'object') return;
    const incomingRound = data.roundId == null ? null : Number(data.roundId);
    if (incomingRound != null && incomingRound !== state.roundId) resetForRound(incomingRound);
    state.phase = String(data.phase || 'WAITING').toUpperCase();
    state.roundId = incomingRound;
    state.secondsLeft = readNumber(data.secondsLeft, 0);
    state.multiplier = readNumber(data.multiplier, 1);
    state.balance = readNumber(data.balance, state.balance);
    state.betId = data.betId == null ? state.betId : Number(data.betId);
    state.stake = data.stake == null ? state.stake : readNumber(data.stake, 0);
    state.hasCashedOut = Boolean(data.hasCashedOut || data.cashoutAmount != null);
    state.cashoutAmount = readNumber(data.cashoutAmount, state.cashoutAmount);
    state.autoCashoutMultiplier = data.autoCashoutMultiplier == null ? state.autoCashoutMultiplier : readNumber(data.autoCashoutMultiplier, null);
    if (state.autoCashoutMultiplier != null) {
      el.autoEnabled.checked = true;
      el.autoMultiplier.value = state.autoCashoutMultiplier.toFixed(2);
    }
    state.hasActiveBet = Boolean(data.hasActiveBet || (state.betId && state.phase === 'FLYING' && !state.hasCashedOut));
    render();
  }

  async function jsonFetch(url, options = {}) {
    const response = await fetch(url, {
      credentials: 'same-origin',
      ...options,
      headers: { 'Content-Type': 'application/json', ...(options.headers || {}) },
    });
    let data = {};
    try { data = await response.json(); } catch (_) { /* empty */ }
    if (response.status === 401 || response.status === 403) {
      const next = encodeURIComponent(window.location.pathname + window.location.search);
      window.location.assign(`/auth/login?next=${next}&expired=1`);
      throw new Error(data.message || 'Your session has expired.');
    }
    if (!response.ok) throw new Error(data.message || data.detail || `HTTP ${response.status}`);
    return data;
  }

  async function loadState() {
    try {
      applySnapshot(await jsonFetch('/api/games/CRASH_01/state'));
    } catch (error) {
      setToast(error.message || 'Unable to load the game status.', 'error');
    }
  }

  async function loadHistory() {
    try {
      const rows = await jsonFetch('/api/games/CRASH_01/history');
      const list = Array.isArray(rows) ? rows : [];
      el.history.innerHTML = '';
      list.slice(0, 14).forEach((row) => addHistory(row.crash_point ?? row.crashPoint, false));
    } catch (_) { /* history is non-critical */ }
  }

  function addHistory(value, prepend = true) {
    const multiplier = readNumber(value, 1);
    const item = document.createElement('span');
    item.className = 'crash-history-chip';
    item.dataset.tier = multiplier >= 5 ? 'high' : multiplier >= 2 ? 'mid' : 'low';
    item.textContent = `${multiplier.toFixed(2)}x`;
    prepend ? el.history.prepend(item) : el.history.append(item);
    while (el.history.children.length > 16) el.history.lastElementChild.remove();
  }

  async function placeBet() {
    if (state.requestPending || state.phase !== 'COUNTDOWN' || !state.roundId || state.betId) return;
    const stake = currentBetAmount();
    let autoCashoutMultiplier;
    try {
      autoCashoutMultiplier = validateAutoCashout();
    } catch (error) {
      setToast(error.message, 'error');
      return;
    }
    state.requestPending = true;
    render();
    try {
      const data = await jsonFetch('/api/games/CRASH_01/bets', {
        method: 'POST',
        body: JSON.stringify({ roundId: state.roundId, stake, autoCashoutMultiplier }),
      });
      state.betId = Number(data.betId);
      state.stake = readNumber(data.stake, stake);
      state.hasActiveBet = false;
      state.autoCashoutMultiplier = data.autoCashoutMultiplier == null ? null : readNumber(data.autoCashoutMultiplier, null);
      state.balance = Math.max(0, state.balance - state.stake);
      setToast(`Placed ${chip(state.stake)} CHIP on round #${state.roundId}.`, 'success');
    } catch (error) {
      setToast(error.message || 'Unable to place the bet.', 'error');
      await loadState();
    } finally {
      state.requestPending = false;
      render();
    }
  }

  async function cashout() {
    if (state.requestPending || state.phase !== 'FLYING' || !state.roundId || !state.betId || state.hasCashedOut) return;
    state.requestPending = true;
    render();
    try {
      const data = await jsonFetch(`/api/games/CRASH_01/rounds/${state.roundId}/cashout`, {
        method: 'POST',
        body: JSON.stringify({ betId: state.betId }),
      });
      state.hasCashedOut = true;
      state.hasActiveBet = false;
      state.multiplier = readNumber(data.multiplier, state.multiplier);
      state.cashoutAmount = readNumber(data.cashoutAmount, 0);
      state.balance += state.cashoutAmount;
      setToast(`Cashed out successfully at ${state.multiplier.toFixed(2)}x • received ${chip(state.cashoutAmount)} CHIP.`, 'success');
    } catch (error) {
      setToast(error.message || 'Cashout failed.', 'error');
      await loadState();
    } finally {
      state.requestPending = false;
      render();
    }
  }

  function spawnMeteor(impact = false) {
    const meteor = document.createElement('i');
    meteor.className = `crash-meteor${impact ? ' is-impact' : ''}`;
    const size = impact ? 62 : 13 + Math.random() * 34;
    meteor.style.setProperty('--size', `${size}px`);
    meteor.style.setProperty('--duration', `${impact ? .72 : .8 + Math.random() * 1.2}s`);
    meteor.style.setProperty('--dx', `${impact ? -180 : -350 - Math.random() * 450}px`);
    meteor.style.setProperty('--dy', `${impact ? 260 : 450 + Math.random() * 400}px`);
    meteor.style.left = `${impact ? 86 : 58 + Math.random() * 48}%`;
    meteor.style.top = `${impact ? 1 : -15 - Math.random() * 26}%`;
    for (let i = 0; i < (impact ? 9 : 4); i += 1) {
      const fragment = document.createElement('span');
      fragment.style.setProperty('--fragment-delay', `${i * .035}s`);
      fragment.style.setProperty('--fragment-y', `${(i - 2) * 8 + Math.random() * 18}px`);
      fragment.style.setProperty('--fragment-scale', `${.45 + Math.random() * .8}`);
      meteor.appendChild(fragment);
    }
    el.meteorField.appendChild(meteor);
    meteor.addEventListener('animationend', () => meteor.remove(), { once: true });
  }

  function clearMeteors() { el.meteorField.replaceChildren(); }

  function showCrash(crashPoint) {
    if (state.lastCrashRound === state.roundId) return;
    state.lastCrashRound = state.roundId;
    state.phase = 'CRASHED';
    state.multiplier = readNumber(crashPoint, 1);
    state.hasActiveBet = false;
    addHistory(state.multiplier, true);
    spawnMeteor(true);
    setTimeout(() => {
      el.impact.classList.remove('is-visible');
      void el.impact.offsetWidth;
      el.impact.classList.add('is-visible');
    }, 390);
    el.resultTitle.textContent = state.betId && !state.hasCashedOut ? 'TOO LATE TO CASH OUT' : 'THE AIRCRAFT CRASHED';
    el.resultText.textContent = `${state.multiplier.toFixed(2)}x`;
    el.result.classList.remove('is-visible');
    void el.result.offsetWidth;
    el.result.classList.add('is-visible');
    render();
    setTimeout(loadState, 1700);
  }

  function onRealtime(msg) {
    const type = String(msg.type || '').toUpperCase();
    if (type === 'COUNTDOWN') {
      const roundId = Number(msg.roundId);
      if (roundId !== state.roundId) resetForRound(roundId);
      state.phase = 'COUNTDOWN';
      state.roundId = roundId;
      state.secondsLeft = readNumber(msg.secondsLeft, 0);
      state.multiplier = 1;
      render();
      return;
    }
    if (type === 'ROUND_START') {
      state.phase = 'FLYING';
      state.roundId = Number(msg.roundId || state.roundId);
      state.multiplier = 1;
      state.hasActiveBet = Boolean(state.betId && !state.hasCashedOut);
      render();
      return;
    }
    if (type === 'MULTIPLIER') {
      state.phase = 'FLYING';
      state.multiplier = readNumber(msg.multiplier, state.multiplier);
      state.hasActiveBet = Boolean(state.betId && !state.hasCashedOut);
      state.meteorTick += 1;
      if (state.multiplier >= 1.35 && state.meteorTick % 3 === 0) spawnMeteor(false);
      render();
      return;
    }
    if (type === 'AUTO_CASHOUT') {
      const betId = Number(msg.betId || 0);
      if (state.betId && betId === state.betId && !state.hasCashedOut) {
        state.hasCashedOut = true;
        state.hasActiveBet = false;
        state.multiplier = readNumber(msg.multiplier, state.multiplier);
        state.cashoutAmount = readNumber(msg.cashoutAmount, 0);
        state.balance += state.cashoutAmount;
        setToast(`Auto cashout at ${state.multiplier.toFixed(2)}x • received ${chip(state.cashoutAmount)} CHIP.`, 'success');
        render();
      }
      return;
    }
    if (type === 'CRASH') showCrash(msg.crashPoint);
  }

  function connectRealtime() {
    if (!window.SockJS || !window.Stomp) {
      setToast('The realtime library is unavailable; fallback synchronization is active.', 'error');
      return;
    }
    const socket = new SockJS('/crash-ws');
    state.stomp = Stomp.over(socket);
    state.stomp.debug = null;
    state.stomp.connect({}, () => {
      state.stomp.subscribe('/topic/crash/CRASH_R01', (frame) => {
        try { onRealtime(JSON.parse(frame.body)); } catch (_) { /* ignore malformed frame */ }
      });
      loadState();
    }, () => {
      setToast('Realtime connection interrupted; reconnecting automatically.', 'error');
      setTimeout(connectRealtime, 1800);
    });
  }

  el.action.addEventListener('click', () => state.phase === 'COUNTDOWN' ? placeBet() : cashout());
  el.halfBet.addEventListener('click', () => { el.betAmount.value = String(Math.max(1, Math.floor(currentBetAmount() / 2))); render(); });
  el.doubleBet.addEventListener('click', () => { el.betAmount.value = String(currentBetAmount() * 2); render(); });
  el.betAmount.addEventListener('input', render);
  el.autoEnabled.addEventListener('change', () => {
    if (el.autoEnabled.checked && currentAutoCashout() == null) el.autoMultiplier.value = '2.00';
    render();
  });
  el.autoMultiplier.addEventListener('change', () => {
    const value = currentAutoCashout();
    if (value != null) el.autoMultiplier.value = value.toFixed(2);
    render();
  });
  document.querySelectorAll('[data-auto]').forEach((button) => button.addEventListener('click', () => {
    if (state.betId) return;
    el.autoEnabled.checked = true;
    el.autoMultiplier.value = button.dataset.auto;
    render();
  }));
  document.querySelectorAll('[data-bet]').forEach((button) => button.addEventListener('click', () => { el.betAmount.value = button.dataset.bet; render(); }));
  el.fullscreen.addEventListener('click', async () => {
    try {
      if (!document.fullscreenElement) await root.requestFullscreen();
      else await document.exitFullscreen();
    } catch (_) { setToast('The browser does not allow fullscreen mode.', 'error'); }
  });

  render();
  loadHistory();
  loadState();
  connectRealtime();
  setInterval(() => { if (!document.hidden) loadState(); }, 5000);
})();
