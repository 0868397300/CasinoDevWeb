(() => {
  const root = document.querySelector('.bac-page');
  if (!root) return;

  const $ = (s, p = document) => p.querySelector(s);
  const $$ = (s, p = document) => Array.from(p.querySelectorAll(s));
  const fmt = (n) => new Intl.NumberFormat('vi-VN').format(Number(n || 0));

  const state = {
    roomCode: root.dataset.initialRoom || 'T01',
    selectedChip: 10,
    pending: {},
    tables: [],
    balance: Number(root.dataset.balance || 0),
    pollId: null,
    tablePollId: null,
    voiceEnabled: true,
    lastVoiceToken: '',
    speechTimer: null,
    currentUtterance: null,
    speechVoice: null,
    countdownSync: null,
    countdownTicker: null
  };

  const els = {
    tableList: $('#bacTableList', root),
    balance: $('#bacBalance', root),
    roomTitle: $('#bacRoomTitle', root),
    dealerName: $('#bacDealerName', root),
    roundNo: $('#bacRoundNo', root),
    phase: $('#bacPhase', root),
    phaseRibbon: $('#bacPhaseRibbon', root),
    timer: $('#bacTimer', root),
    minBet: $('#bacMinBet', root),
    maxBet: $('#bacMaxBet', root),
    shoeRemaining: $('#bacShoeRemaining', root),
    cutCard: $('#bacCutCard', root),
    shuffleFlag: $('#bacShuffleFlag', root),
    playerCards: $('#playerCards', root),
    bankerCards: $('#bankerCards', root),
    playerScore: $('#playerScore', root),
    bankerScore: $('#bankerScore', root),
    stagePlayers: $('#bacStagePlayers', root),
    stageTotalBet: $('#bacStageTotalBet', root),
    topPlayers: $('#bacTopPlayers', root),
    topTotalBet: $('#bacTopTotalBet', root),
    winnerLabel: $('#bacWinnerLabel', root),
    announcement: $('#bacAnnouncement', root),
    announcementMirror: $('#bacAnnouncementMirror', root),
    resultQuick: $('#bacResultQuick', root),
    beadRoad: $('#bacBeadRoad', root),
    bigRoad: $('#bacBigRoad', root),
    bigEyeRoad: $('#bacBigEyeRoad', root),
    smallRoad: $('#bacSmallRoad', root),
    cockroachRoad: $('#bacCockroachRoad', root),
    eventFeed: $('#bacEventFeed', root),
    chipValue: $('#bacChipValue', root),
    pendingStake: $('#bacPendingStake', root),
    statusBar: $('#bacStatusBar', root),
    btnClear: $('#btnClearBets', root),
    btnSubmit: $('#btnSubmitBets', root),
    currentRoomCode: $('#bacCurrentRoomCode', root),
    currentRoomCodeMirror: $('#bacCurrentRoomCodeMirror', root),
    stage: $('#bacStage', root),
    dealerPortrait: $('#bacDealerPortrait', root),
    dealerMouth: $('#bacDealerMouth', root),
    voiceLabel: $('#bacVoiceLabel', root),
    voiceToggle: $('#bacVoiceToggle', root),
    flightLayer: $('#bacChipFlightLayer', root)
  };

  function phaseText(phase) {
    return ({ BETTING: 'BETTING', LOCKED: 'BETS LOCKED', DEALING: 'DEALING', SETTLED: 'SETTLED' }[phase]) || phase || '--';
  }

  function winnerShort(code) {
    return ({ PLAYER: 'P', BANKER: 'B', TIE: 'T', RED: 'R', BLUE: 'B' }[code]) || '--';
  }

  function setStatus(text, isError = false) {
    els.statusBar.textContent = text || '--';
    els.statusBar.classList.toggle('is-error', !!isError);
  }

  function refreshPendingBadges() {
    let totalStake = 0;
    $$('[data-pending-for]', root).forEach(el => {
      const key = el.dataset.pendingFor;
      const amount = Number(state.pending[key] || 0);
      el.textContent = amount > 0 ? fmt(amount) : '0';
      totalStake += amount;
    });
    els.pendingStake.textContent = fmt(totalStake);
    els.btnClear.disabled = totalStake <= 0;
  }

  function updateTimerStyles(seconds, phase) {
    els.timer.classList.remove('is-hot', 'is-locked', 'is-dealing');
    if (phase === 'BETTING' && Number(seconds) <= 5) {
      els.timer.classList.add('is-hot');
    }
    if (phase === 'LOCKED') {
      els.timer.classList.add('is-locked');
    }
    if (phase === 'DEALING') {
      els.timer.classList.add('is-dealing');
    }
  }

  function syncCountdownClock(data) {
    if (!data || !els.timer) return;
    state.countdownSync = {
      phase: data.phase,
      baseSeconds: Number(data.countdownSeconds || 0),
      startedAt: Date.now(),
      announcement: data.announcement || ''
    };
    renderLocalCountdown();
    if (!state.countdownTicker) {
      state.countdownTicker = setInterval(renderLocalCountdown, 200);
    }
  }

  function localCountdownSeconds() {
    if (!state.countdownSync) return 0;
    const elapsed = Math.max(0, (Date.now() - state.countdownSync.startedAt) / 1000);
    return Math.max(0, state.countdownSync.baseSeconds - elapsed);
  }

  function renderLocalCountdown() {
    if (!state.countdownSync || !els.timer) return;
    const seconds = Math.max(0, Math.ceil(localCountdownSeconds()));
    els.timer.textContent = String(seconds);
    updateTimerStyles(seconds, state.countdownSync.phase);
    if (state.countdownSync.phase === 'BETTING') {
      const msg = `Place your bets within ${seconds}s • ${els.topPlayers?.textContent || '0 players'} • ${els.topTotalBet?.textContent || '0 chips'}`;
      if (els.announcement) els.announcement.textContent = msg;
      if (els.announcementMirror) els.announcementMirror.textContent = msg;
    }
  }


  function renderTables(tables) {
    state.tables = tables || [];
    if (!state.tables.some(t => t.roomCode === state.roomCode) && state.tables.length) {
      state.roomCode = state.tables[0].roomCode;
      state.lastVoiceToken = '';
    }

    els.tableList.innerHTML = state.tables.map(t => `
      <button class="bac-table-card ${t.roomCode === state.roomCode ? 'is-active' : ''}" data-room="${t.roomCode}" type="button">
        <div class="bac-table-card__title">
          <span>${t.roomCode} • ${t.roomName}</span>
          <span class="bac-phase bac-phase--${t.phase}">${phaseText(t.phase)}</span>
        </div>
        <div class="bac-table-card__sub">
          <span>${t.dealerName}</span>
          <span>${fmt(t.minBet)} - ${fmt(t.maxBet)}</span>
        </div>
        <div class="bac-table-card__meta">
          <span>Round #${t.roundNo}</span>
          <span>${winnerShort(t.lastWinner || '--')}</span>
          <span>${t.countdownSeconds}s</span>
        </div>
        <div class="bac-table-card__foot">
          <span>${t.totalPlayers || 0} players</span>
          <span>${fmt(t.totalBetAmount || 0)} chips</span>
        </div>
      </button>
    `).join('');

    $$('.bac-table-card', root).forEach(btn => {
      btn.addEventListener('click', () => {
        state.roomCode = btn.dataset.room;
        state.pending = {};
        state.lastVoiceToken = '';
        refreshPendingBadges();
        fetchState();
      });
    });
  }

  function renderCards(target, cards, visibleCount, side) {
    const list = cards && cards.length ? cards : [{ empty: true }, { empty: true }];
    target.innerHTML = list.map((card, idx) => {
      if (card.empty) return `<div class="bac-card bac-card--empty"></div>`;
      const isVisible = idx < Number(visibleCount || 0);
      const red = card.suit === '♥' || card.suit === '♦';
      return `
        <div class="bac-card ${red ? 'bac-card--red' : ''} ${isVisible ? 'is-revealed' : 'is-hidden'} ${side === 'banker' ? 'is-banker' : 'is-player'}"
             data-side="${side}" data-index="${idx}">
          <div class="bac-card__face">
            <div class="bac-card__r">${card.rank}</div>
            <div class="bac-card__s">${card.suit}</div>
          </div>
          <div class="bac-card__back"></div>
        </div>`;
    }).join('');
  }

  function renderBeadRoad(items) {
    els.beadRoad.innerHTML = (items || []).slice(-36).map(it => `
      <div class="road-dot road-dot--${it.winner || 'TIE'}" title="Round ${it.roundNo} • ${it.label}">${winnerShort(it.winner)}</div>
    `).join('');
  }

  function renderBigRoad(items) {
    els.bigRoad.innerHTML = '';
    (items || []).forEach(it => {
      const div = document.createElement('div');
      div.className = `big-cell big-cell--${it.winner}`;
      div.style.gridColumn = String((it.col || 0) + 1);
      div.style.gridRow = String((it.row || 0) + 1);
      div.textContent = winnerShort(it.winner);
      div.title = it.label || it.winner || '';
      els.bigRoad.appendChild(div);
    });
  }

  function renderMiniRoad(target, items) {
    target.innerHTML = '';
    (items || []).forEach(it => {
      const div = document.createElement('div');
      div.className = `mini-road-cell mini-road-cell--${it.color || 'RED'}`;
      div.style.gridColumn = String((it.col || 0) + 1);
      div.style.gridRow = String((it.row || 0) + 1);
      div.textContent = winnerShort(it.color || 'RED');
      div.title = it.label || it.color || '';
      target.appendChild(div);
    });
  }

  function renderTotals(betTotals) {
    $$('[data-total-for]', root).forEach(el => {
      const key = el.dataset.totalFor;
      el.textContent = fmt((betTotals && betTotals[key]) || 0);
    });
  }

  function renderEvents(events) {
    const labelMap = {
      ROUND_OPEN: 'Round opened',
      BETS_LOCKED: 'Bets locked',
      DEAL_START: 'Dealing started',
      CARD_REVEAL: 'Card revealed',
      DEALER_CUE: 'Dealer cue',
      ROUND_SETTLED: 'Result',
      ROUND_RESULT: 'Announcement',
      SHUFFLE_SHOE: 'Shuffling',
      SHOE_SHUFFLED: 'Shuffling',
      PLAYER_BET: 'New bet',
      BET_ACCEPTED: 'Bet accepted',
      BET_REJECTED: 'Bet rejected'
    };
    els.eventFeed.innerHTML = (events || []).slice(0, 8).map(ev => {
      const type = ev?.eventType || '--';
      const dt = ev?.createdAt ? new Date(ev.createdAt).toLocaleTimeString('vi-VN', { hour: '2-digit', minute: '2-digit', second: '2-digit' }) : '--:--';
      const label = labelMap[type] || type;
      return `<div class="bac-event-item"><span class="t">${dt}</span><strong>${label}</strong></div>`;
    }).join('') || '<div class="bac-event-item"><strong>No events yet</strong></div>';
  }

  function updateWinningBoxes(winningSelections) {
    const wins = new Set((winningSelections || []).map(v => String(v || '').toUpperCase()));
    $$('.bet-box', root).forEach(box => {
      const code = String(box.dataset.selection || '').toUpperCase();
      box.classList.toggle('is-winning', wins.has(code));
      box.classList.toggle('is-losing', wins.size > 0 && !wins.has(code));
      if (wins.has(code)) {
        box.classList.add('is-confirmed');
        setTimeout(() => box.classList.remove('is-confirmed'), 600);
      }
    });
  }

  function applyDealerMood(mood) {
    const moods = ['invite', 'warning', 'locked', 'dealing', 'player-win', 'banker-win', 'tie', 'settled'];
    moods.forEach(m => els.stage.classList.remove(`mood-${m}`));
    els.stage.classList.add(`mood-${mood || 'invite'}`);
  }

  function applyDealerAnim(animState, mood) {
    const portrait = els.dealerPortrait;
    if (!portrait) return;
    portrait.classList.remove('is-idle', 'is-warning', 'is-dealing', 'is-result');
    const stateName = String(animState || '').toUpperCase();
    if (stateName === 'LAST_CALL') {
      portrait.classList.add('is-warning');
    } else if (stateName === 'DEALING' || stateName === 'CHECK_THIRD_CARD' || stateName === 'REVEALING') {
      portrait.classList.add('is-dealing');
    } else if (stateName === 'RESULT' || String(mood || '').includes('win') || mood === 'tie') {
      portrait.classList.add('is-result');
    } else {
      portrait.classList.add('is-idle');
    }
  }

  function pickSpeechVoice() {
    if (!('speechSynthesis' in window)) return null;
    const voices = window.speechSynthesis.getVoices() || [];
    return voices.find(v => /vi|vietnam/i.test(`${v.lang} ${v.name}`))
      || voices.find(v => /en/i.test(`${v.lang}`))
      || voices[0]
      || null;
  }

  function stopSpeakingVisual() {
    els.stage.dataset.speaking = 'false';
    els.dealerPortrait.classList.remove('is-speaking');
    if (state.speechTimer) {
      clearTimeout(state.speechTimer);
      state.speechTimer = null;
    }
  }

  function speakDealer(text, voiceKey, durationMs) {
    const rawKey = String(voiceKey || '').trim();
    const resultKey = rawKey.split(':').pop() || '';
    // Only announce the final round result; skip individual card-reveal cues and intermediate announcements.
    if (!(resultKey === 'settled' || resultKey.startsWith('result_'))) {
      return;
    }
    const token = rawKey;
    if (!token || state.lastVoiceToken === token) return;
    state.lastVoiceToken = token;
    els.voiceLabel.textContent = (text || 'Voice cue ready').slice(0, 42);
    els.stage.dataset.speaking = 'true';
    els.dealerPortrait.classList.add('is-speaking');
    if (state.speechTimer) clearTimeout(state.speechTimer);
    state.speechTimer = setTimeout(stopSpeakingVisual, Math.max(650, Math.min(2200, Number(durationMs || 1200))));

    if (!state.voiceEnabled || !('speechSynthesis' in window) || !text) return;
    try {
      window.speechSynthesis.cancel();
      if (!state.speechVoice) state.speechVoice = pickSpeechVoice();
      const utter = new SpeechSynthesisUtterance(text);
      utter.lang = state.speechVoice?.lang || 'vi-VN';
      utter.rate = 1.22;
      utter.pitch = 1.06;
      if (state.speechVoice) utter.voice = state.speechVoice;
      utter.onend = stopSpeakingVisual;
      utter.onerror = stopSpeakingVisual;
      state.currentUtterance = utter;
      window.speechSynthesis.speak(utter);
    } catch (err) {
      stopSpeakingVisual();
    }
  }

  function updateVoiceToggle() {
    els.voiceToggle.classList.toggle('is-muted', !state.voiceEnabled);
    els.voiceToggle.setAttribute('aria-pressed', String(state.voiceEnabled));
    els.voiceToggle.textContent = state.voiceEnabled ? '🔊 Voice' : '🔇 Voice';
  }

  function spawnFlyingChip(fromEl, toEl, amount, confirmed = false) {
    if (!fromEl || !toEl) return;
    const from = fromEl.getBoundingClientRect();
    const to = toEl.getBoundingClientRect();
    const chip = document.createElement('div');
    chip.className = `flying-chip ${confirmed ? 'is-confirm' : ''}`;
    chip.textContent = fmt(amount);
    chip.style.setProperty('--sx', `${from.left + from.width / 2 - 22}px`);
    chip.style.setProperty('--sy', `${from.top + from.height / 2 - 22}px`);
    chip.style.setProperty('--tx', `${to.left + to.width / 2 - 22}px`);
    chip.style.setProperty('--ty', `${to.top + to.height / 2 - 22}px`);
    document.body.appendChild(chip);
    requestAnimationFrame(() => chip.classList.add('is-animating'));
    setTimeout(() => chip.remove(), 800);
  }

  function activeChipButton() {
    return $('.chip-btn.is-active', root) || $('.chip-btn', root);
  }

  function lockBettingControls(locked) {
    $$('.bet-box', root).forEach(btn => btn.disabled = locked);
    els.btnSubmit.disabled = locked;
    els.btnClear.disabled = locked && Object.keys(state.pending).length === 0;
  }

  function applyRoomState(data) {
    if (!data) return;
    els.roomTitle.textContent = `${data.roomCode} • ${data.roomName}`;
    els.currentRoomCode.textContent = data.roomCode;
    els.currentRoomCodeMirror.textContent = data.roomCode;
    els.dealerName.textContent = `AI Dealer: ${data.dealerName}`;
    els.roundNo.textContent = `Round #${data.roundNo}`;
    els.phase.textContent = phaseText(data.phase);
    els.phaseRibbon.textContent = phaseText(data.phase);
    syncCountdownClock(data);
    els.minBet.textContent = fmt(data.minBet);
    els.maxBet.textContent = fmt(data.maxBet);
    els.shoeRemaining.textContent = fmt(data.shoeRemaining);
    els.cutCard.textContent = fmt(data.cutCardAt);
    els.shuffleFlag.textContent = data.shufflePending ? 'Preparing to shuffle' : 'Shoe in progress';
    els.playerScore.textContent = data.playerScore || 0;
    els.bankerScore.textContent = data.bankerScore || 0;
    els.winnerLabel.textContent = data.winnerLabel || 'Betting is open';
    els.announcement.textContent = data.announcement || 'Please place your bets';
    els.announcementMirror.textContent = data.announcement || 'Please place your bets';
    els.resultQuick.textContent = data.winner ? `${data.winnerLabel} • ${data.playerScore}-${data.bankerScore}` : '--';
    els.stagePlayers.textContent = fmt(data.totalPlayers || 0);
    els.topPlayers.textContent = `${fmt(data.totalPlayers || 0)} players`;
    els.stageTotalBet.textContent = fmt(data.totalBetAmount || 0);
    els.topTotalBet.textContent = `${fmt(data.totalBetAmount || 0)} chips`;
    els.voiceLabel.textContent = data.dealerVoiceKey || 'Voice cue ready';

    renderCards(els.playerCards, data.playerCards, data.playerVisibleCount, 'player');
    renderCards(els.bankerCards, data.bankerCards, data.bankerVisibleCount, 'banker');
    renderBeadRoad(data.beadRoad);
    renderBigRoad(data.bigRoad);
    renderMiniRoad(els.bigEyeRoad, data.bigEyeRoad);
    renderMiniRoad(els.smallRoad, data.smallRoad);
    renderMiniRoad(els.cockroachRoad, data.cockroachRoad);
    renderTotals(data.betTotals);
    renderEvents(data.recentEvents);
    updateWinningBoxes(data.winningSelections);
    applyDealerMood(data.dealerMood);
    applyDealerAnim(data.dealerAnimState, data.dealerMood);
    renderLocalCountdown();
    const voiceToken = `${data.roundId || 0}:${data.phase || ''}:${data.dealerVoiceKey || ''}`;
    speakDealer(data.dealerVoiceText || '', voiceToken, data.dealerVoiceDurationMs);

    const locked = data.phase !== 'BETTING' || Number(data.countdownSeconds) <= 0;
    lockBettingControls(locked);

    if (Array.isArray(data.tables) && data.tables.length) renderTables(data.tables);

    if (locked) {
      setStatus(data.announcement || (data.phase === 'SETTLED' ? 'The round has been settled. Waiting for the next round.' : 'Bets are locked or cards are being dealt.'));
    } else if (!Object.keys(state.pending).length) {
      setStatus(data.announcement || 'Please place your bets.');
    }
  }

  async function fetchTables() {
    const res = await fetch('/api/games/BACCARAT_01/tables');
    if (!res.ok) throw new Error('Unable to load the table list.');
    const data = await res.json();
    renderTables(data);
  }

  async function fetchState() {
    try {
      const res = await fetch(`/api/games/BACCARAT_01/tables/${encodeURIComponent(state.roomCode)}/state`);
      if (!res.ok) throw new Error('Unable to load the table status.');
      const data = await res.json();
      applyRoomState(data);
    } catch (err) {
      setStatus(err.message || 'Unable to load the table status.', true);
    }
  }

  async function submitBets() {
    const chips = Object.entries(state.pending)
      .filter(([, amount]) => Number(amount) > 0)
      .map(([selectionCode, amount]) => ({ selectionCode, amount }));
    if (!chips.length) {
      setStatus('You have not selected a betting option.', true);
      return;
    }

    const confirmTargets = chips
      .map(c => ({ box: $(`.bet-box[data-selection="${c.selectionCode}"]`, root), amount: c.amount }))
      .filter(v => v.box);

    els.btnSubmit.disabled = true;
    try {
      const res = await fetch(`/api/games/BACCARAT_01/tables/${encodeURIComponent(state.roomCode)}/bets`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          clientRequestId: `${Date.now()}-${Math.random().toString(36).slice(2)}`,
          chips
        })
      });
      const data = await res.json();
      if (!res.ok) throw new Error(data.message || 'Unable to place the bet.');
      state.balance = Number(data.balanceAfter || state.balance);
      els.balance.textContent = fmt(state.balance);
      confirmTargets.forEach(({ box, amount }) => {
        spawnFlyingChip(box, box, amount, true);
        box.classList.add('is-confirmed');
        setTimeout(() => box.classList.remove('is-confirmed'), 600);
      });
      state.pending = {};
      refreshPendingBadges();
      renderTotals(data.selectionTotals || {});
      setStatus(`Bet slip #${data.betId} submitted • Total ${fmt(data.totalStake)} chips.`);
      await fetchState();
    } catch (err) {
      setStatus(err.message || 'Unable to place the bet.', true);
    } finally {
      els.btnSubmit.disabled = false;
    }
  }

  function bindUi() {
    $$('.chip-btn', root).forEach(btn => {
      btn.addEventListener('click', () => {
        $$('.chip-btn', root).forEach(b => b.classList.remove('is-active'));
        btn.classList.add('is-active');
        state.selectedChip = Number(btn.dataset.chip || 10);
        els.chipValue.textContent = fmt(state.selectedChip);
      });
    });

    $$('.bet-box', root).forEach(btn => {
      btn.addEventListener('mouseenter', () => btn.classList.add('is-hover-target'));
      btn.addEventListener('mouseleave', () => btn.classList.remove('is-hover-target'));
      btn.addEventListener('click', () => {
        if (btn.disabled) return;
        const key = btn.dataset.selection;
        state.pending[key] = Number(state.pending[key] || 0) + state.selectedChip;
        refreshPendingBadges();
        spawnFlyingChip(activeChipButton(), btn, state.selectedChip, false);
        setStatus(`Added ${fmt(state.selectedChip)} to ${btn.querySelector('.title')?.textContent || key}.`);
      });
    });

    els.btnClear.addEventListener('click', () => {
      state.pending = {};
      refreshPendingBadges();
      setStatus('The selected bet slip has been cleared.');
    });

    els.btnSubmit.addEventListener('click', submitBets);

    els.voiceToggle.addEventListener('click', () => {
      state.voiceEnabled = !state.voiceEnabled;
      updateVoiceToggle();
      if (!state.voiceEnabled && 'speechSynthesis' in window) {
        window.speechSynthesis.cancel();
        stopSpeakingVisual();
      }
    });

    if ('speechSynthesis' in window) {
      window.speechSynthesis.onvoiceschanged = () => {
        state.speechVoice = pickSpeechVoice();
      };
      state.speechVoice = pickSpeechVoice();
    }
  }

  async function boot() {
    bindUi();
    updateVoiceToggle();
    refreshPendingBadges();
    els.chipValue.textContent = fmt(state.selectedChip);
    await fetchTables();
    await fetchState();
    state.pollId = setInterval(fetchState, 1000);
    state.tablePollId = setInterval(fetchTables, 4000);
  }

  boot();
})();