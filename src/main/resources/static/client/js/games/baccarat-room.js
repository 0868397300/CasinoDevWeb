(() => {
  const root = document.querySelector('.bac-room');
  if (!root) return;

  const TOTAL_SHOE_CARDS = 416;
  const CHIP_PRESET_POOL = [10, 20, 50, 100, 200, 500, 1000, 2000, 5000, 10000, 20000, 50000];
  const DEFAULT_CHIP_OPTIONS = [10, 20, 50, 100, 500];

  const state = {
    roomCode: root.dataset.room || 'T01',
    selectedChip: 10,
    pending: {},
    confirmedMainSelection: null,
    roomSource: null,
    tablesSource: null,
    stompClient: null,
    stompConnected: false,
    voiceEnabled: true,
    musicEnabled: true,
    musicStarted: false,
    lastRoundId: 0,
    lastPlayerVisible: 0,
    lastBankerVisible: 0,
    lastUserSettleKey: null,
    currentPhase: 'BETTING',
    currentWinner: null,
    cardHashes: { player: '', banker: '' },
    chipOptions: loadChipOptions(),
    chipOptionBuffer: [],
    personalRefreshTimer: null,
    walletRefreshTimer: null,
    speechQueue: [],
    speechSeen: new Set(),
    speechActive: false,
    speechCurrent: null,
    speechGeneration: 0,
    pendingRealtimeState: null,
    realtimeFrame: null,
    pendingTables: null,
    tablesFrame: null,
    reconnectTimer: null
  };

  const els = {
    roomBalance: document.getElementById('bacRoomBalance'),
    roomCodeLabel: document.getElementById('bacRoomCodeLabel'),
    currentRoom: document.getElementById('bacCurrentRoom'),
    roomTitle: document.getElementById('bacRoomTitle'),
    dealerName: document.getElementById('bacDealerName'),
    roundNo: document.getElementById('bacRoundNo'),
    timer: document.getElementById('bacTimer'),
    phase: document.getElementById('bacPhaseText'),
    announcement: document.getElementById('bacAnnouncement'),
    winnerLabel: document.getElementById('bacWinnerLabel'),
    stageMeta: document.getElementById('bacStageMeta'),
    shoeMeta: document.getElementById('bacShoeMeta'),
    cutMeta: document.getElementById('bacCutMeta'),
    shoeRemainLabel: document.getElementById('bacShoeRemainLabel'),
    shoeProgressFill: document.getElementById('bacShoeProgressFill'),
    cutMarker: document.getElementById('bacCutMarker'),
    shoeStack: document.getElementById('bacShoeStack'),
    playerCards: document.getElementById('bacPlayerCards'),
    bankerCards: document.getElementById('bacBankerCards'),
    playerScore: document.getElementById('bacPlayerScore'),
    bankerScore: document.getElementById('bacBankerScore'),
    beadRoad: document.getElementById('bacBeadRoad'),
    bigRoad: document.getElementById('bacBigRoad'),
    bigEye: document.getElementById('bacBigEye'),
    smallRoad: document.getElementById('bacSmallRoad'),
    cockroach: document.getElementById('bacCockroach'),
    eventFeed: document.getElementById('bacEventFeed'),
    bankerWins: document.getElementById('bacBankerWins'),
    playerWins: document.getElementById('bacPlayerWins'),
    tieWins: document.getElementById('bacTieWins'),
    chipRow: document.getElementById('bacChipRow'),
    chipSettingsBtn: document.getElementById('bacChipSettingsBtn'),
    chipModal: document.getElementById('bacChipModal'),
    chipModalBackdrop: document.getElementById('bacChipModalBackdrop'),
    chipModalClose: document.getElementById('bacChipModalClose'),
    chipOptionGrid: document.getElementById('bacChipOptionGrid'),
    chipModalHint: document.getElementById('bacChipModalHint'),
    chipSaveBtn: document.getElementById('bacChipSaveBtn'),
    chipResetBtn: document.getElementById('bacChipResetBtn'),
    selectedChip: document.getElementById('bacSelectedChip'),
    pendingStake: document.getElementById('bacPendingStake'),
    clearBtn: document.getElementById('bacClearBtn'),
    confirmBtn: document.getElementById('bacConfirmBtn'),
    statusBar: document.getElementById('bacStatusBar'),
    tableDrawer: document.getElementById('bacTableDrawer'),
    tableList: document.getElementById('bacTableList'),
    openTables: document.getElementById('bacOpenTables'),
    musicToggle: document.getElementById('bacMusicToggle'),
    voiceToggle: document.getElementById('bacVoiceToggle'),
    toggleRoads: document.getElementById('bacToggleRoads'),
    toggleRoads2: document.getElementById('bacToggleRoads2'),
    roadDrawer: document.getElementById('bacRoadDrawer'),
    roadDrawerClose: document.getElementById('bacRoadDrawerClose'),
    resultPopup: document.getElementById('bacResultPopup'),
    resultPopupLabel: document.getElementById('bacResultPopupLabel'),
    resultPopupAmount: document.getElementById('bacResultPopupAmount'),
    errorPopup: document.getElementById('bacErrorPopup'),
    errorPopupBackdrop: document.getElementById('bacErrorPopupBackdrop'),
    errorPopupTitle: document.getElementById('bacErrorPopupTitle'),
    errorPopupMessage: document.getElementById('bacErrorPopupMessage'),
    errorPopupClose: document.getElementById('bacErrorPopupClose'),
    bgAudio: document.getElementById('bacBgAudio'),
    chipAudio: document.getElementById('bacChipAudio'),
    dealAudio: document.getElementById('bacDealAudio'),
    winAudio: document.getElementById('bacWinAudio'),
    loseAudio: document.getElementById('bacLoseAudio'),
    tieAudio: document.getElementById('bacTieAudio')
  };

  const fmt = n => Number(n || 0).toLocaleString('en-US');
  const clamp = (v, min, max) => Math.min(max, Math.max(min, v));
  const DEALING_VOICE_KEYS = new Set([
    'dealing_start', 'first_card_player', 'first_card_banker',
    'second_card_player', 'second_card_banker', 'natural',
    'check_third_card', 'player_third_card', 'banker_third_card', 'reveal_result'
  ]);


  function oddsValue(ruleConfig, code, fallback) {
    const odds = ruleConfig?.odds || ruleConfig?.oddsProfile?.params || {};
    const nested = odds.odds || {};
    return Number(odds[code] ?? odds[String(code).toLowerCase()] ?? nested[code] ?? nested[String(code).toLowerCase()] ?? fallback);
  }

  function baccaratOddsLabel(totalMultiplier) {
    const v = Number(totalMultiplier || 0);
    if (!Number.isFinite(v) || v <= 0) return '';
    const profit = Math.max(0, v - 1);
    return `1:${profit.toFixed(2).replace(/0+$/, '').replace(/\.$/, '')}`;
  }

  function renderDynamicRules(ruleConfig) {
    const fallback = { PLAYER: 2, BANKER: 1.95, TIE: 9, PLAYER_PAIR: 12, BANKER_PAIR: 12, BIG: 1.54, SMALL: 2.5, P_DRAGON: 31, B_DRAGON: 31 };
    Object.keys(fallback).forEach(code => {
      const btn = document.querySelector(`.bet-area[data-selection="${code}"]`);
      const small = btn?.querySelector('small');
      if (!small) return;
      if (code === 'P_DRAGON') { small.textContent = 'P • max ' + baccaratOddsLabel(oddsValue(ruleConfig, code, fallback[code])); return; }
      if (code === 'B_DRAGON') { small.textContent = 'B • max ' + baccaratOddsLabel(oddsValue(ruleConfig, code, fallback[code])); return; }
      small.textContent = baccaratOddsLabel(oddsValue(ruleConfig, code, fallback[code]));
    });
    const ruleName = ruleConfig?.ruleset?.config?.name || ruleConfig?.oddsProfile?.name || '';
    if (ruleName && els.roomTitle) {
      els.roomTitle.title = `Active rules/odds: ${ruleName}`;
    }
  }
  function chipLabel(value) {
    const n = Number(value || 0);
    if (n >= 1000 && n % 1000 === 0) return `${n / 1000}K`;
    return String(n);
  }

  function loadChipOptions() {
    try {
      const raw = localStorage.getItem('bac_chip_options_v1');
      if (!raw) return [...DEFAULT_CHIP_OPTIONS];
      const parsed = JSON.parse(raw);
      if (!Array.isArray(parsed)) return [...DEFAULT_CHIP_OPTIONS];
      const cleaned = [...new Set(parsed.map(Number).filter(v => CHIP_PRESET_POOL.includes(v)))].sort((a, b) => a - b);
      return cleaned.length === 5 ? cleaned : [...DEFAULT_CHIP_OPTIONS];
    } catch (e) {
      return [...DEFAULT_CHIP_OPTIONS];
    }
  }

  function saveChipOptions(values) {
    localStorage.setItem('bac_chip_options_v1', JSON.stringify(values));
  }

  function setStatus(message, isError = false) {
    if (!els.statusBar) return;
    els.statusBar.textContent = message;
    els.statusBar.classList.toggle('is-error', !!isError);
  }

  function showResultPopup(text, net) {
    if (!els.resultPopup) return;
    els.resultPopup.classList.remove('is-positive', 'is-negative', 'is-neutral');
    els.resultPopup.classList.add(net > 0 ? 'is-positive' : net < 0 ? 'is-negative' : 'is-neutral');
    els.resultPopupLabel.textContent = net > 0 ? 'BET WON' : net < 0 ? 'BET LOST' : 'TIE / REFUND';
    els.resultPopupAmount.textContent = text;
    els.resultPopup.classList.add('is-show');
    clearTimeout(showResultPopup._timer);
    showResultPopup._timer = setTimeout(() => {
      els.resultPopup.classList.remove('is-show');
    }, 2800);
  }


  function hideErrorPopup() {
    els.errorPopup?.classList.remove('is-show');
    els.errorPopup?.setAttribute('aria-hidden', 'true');
  }

  function showErrorPopup(message, title = 'Unable to place bet') {
    if (!els.errorPopup) {
      setStatus(message || title, true);
      return;
    }
    els.errorPopupTitle.textContent = title;
    els.errorPopupMessage.textContent = message || 'An error occurred. Please try again.';
    els.errorPopup.classList.add('is-show');
    els.errorPopup.setAttribute('aria-hidden', 'false');
  }

  function normalizeErrorMessage(raw, fallback = 'An error occurred. Please try again.') {
    if (!raw) return fallback;
    const msg = String(raw).trim();
    if (!msg) return fallback;
    try {
      const parsed = JSON.parse(msg);
      if (parsed && typeof parsed === 'object') {
        return parsed.message || parsed.error || fallback;
      }
    } catch (e) {}
    const quoted = msg.match(/"([^"]+)"/);
    if (quoted && quoted[1]) return quoted[1];
    if (/BAD_REQUEST/i.test(msg) && msg.includes(':')) {
      return msg.split(':').slice(1).join(':').trim() || fallback;
    }
    return msg;
  }

  async function readApiPayload(res) {
    const text = await res.text().catch(() => '');
    if (!text) return { text: '', data: {} };
    try {
      return { text, data: JSON.parse(text) };
    } catch (e) {
      return { text, data: {} };
    }
  }

  function ensureMusicStarted() {
    if (!state.musicEnabled || state.musicStarted || !els.bgAudio) return;
    els.bgAudio.volume = 0.16;
    els.bgAudio.play().then(() => { state.musicStarted = true; }).catch(() => {});
  }

  function stopMusic() {
    if (!els.bgAudio) return;
    els.bgAudio.pause();
    try { els.bgAudio.currentTime = 0; } catch (e) {}
    state.musicStarted = false;
  }

  function playAudio(el, volume = 1) {
    if (!el) return;
    try {
      el.pause();
      el.currentTime = 0;
      el.volume = volume;
      el.play().catch(() => {});
    } catch (e) {}
  }

  function cancelCurrentSpeech(clearQueue = false) {
    state.speechGeneration += 1;
    if (clearQueue) state.speechQueue = [];
    state.speechActive = false;
    state.speechCurrent = null;
    if ('speechSynthesis' in window) {
      try { window.speechSynthesis.cancel(); } catch (e) {}
    }
  }

  function drainSpeechQueue() {
    if (!state.voiceEnabled || state.speechActive || !('speechSynthesis' in window)) return;
    const cue = state.speechQueue.shift();
    if (!cue) return;

    const generation = state.speechGeneration;
    state.speechActive = true;
    state.speechCurrent = cue;
    const utter = new SpeechSynthesisUtterance(cue.text);
    utter.lang = 'vi-VN';
    utter.rate = 1.22;
    utter.pitch = 1;
    utter.volume = 1;
    const finish = () => {
      if (generation !== state.speechGeneration) return;
      state.speechActive = false;
      state.speechCurrent = null;
      window.setTimeout(drainSpeechQueue, 20);
    };
    utter.onend = finish;
    utter.onerror = finish;
    window.speechSynthesis.speak(utter);
  }

  function speak(text, key, roundId = 0) {
    if (!state.voiceEnabled || !text || !('speechSynthesis' in window)) return;
    const normalizedKey = String(key || '').trim();
    const normalizedRoundId = Number(roundId || 0);
    const token = `${normalizedRoundId}:${normalizedKey || text}`;
    if (state.speechSeen.has(token)) return;
    state.speechSeen.add(token);
    if (state.speechSeen.size > 160) {
      const keep = Array.from(state.speechSeen).slice(-80);
      state.speechSeen = new Set(keep);
    }

    const isDealing = DEALING_VOICE_KEYS.has(normalizedKey);
    const isResult = normalizedKey === 'settled' || normalizedKey.startsWith('result_');
    const cue = { text, token, key: normalizedKey, roundId: normalizedRoundId, isDealing, isResult };

    // Do not retain multiple outdated card-reveal announcements. Keep only the latest pending announcement.
    if (isDealing) {
      state.speechQueue = state.speechQueue.filter(item => !(item.roundId === normalizedRoundId && item.isDealing));
    }

    // When the result is available, immediately stop any unfinished dealing announcement to prevent delayed speech.
    if (isResult) {
      state.speechQueue = state.speechQueue.filter(item => item.roundId !== normalizedRoundId);
      if (state.speechCurrent?.roundId === normalizedRoundId) {
        cancelCurrentSpeech(false);
      }
    }

    // When a new round begins, remove any remaining voice announcements from the previous round.
    if (normalizedKey === 'invite_bets' && (
      (state.speechCurrent && state.speechCurrent.roundId !== normalizedRoundId)
      || state.speechQueue.some(item => item.roundId !== normalizedRoundId)
    )) {
      cancelCurrentSpeech(true);
    }

    state.speechQueue.push(cue);
    drainSpeechQueue();
  }

  function enqueueDealerSpeech(data) {
    if (!data?.dealerVoiceText) return;
    const allowSpeech = data.phase !== 'DEALING' || DEALING_VOICE_KEYS.has(data.dealerVoiceKey);
    if (!allowSpeech) return;
    speak(data.dealerVoiceText, data.dealerVoiceKey, data.roundId);
  }

  function queueRealtimeState(data) {
    if (!data) return;
    // Record the cue before merging frames. The queue keeps only the latest
    // dealing announcement so the voice always follows the current animation.
    enqueueDealerSpeech(data);
    state.pendingRealtimeState = data;
    if (state.realtimeFrame !== null) return;
    state.realtimeFrame = window.requestAnimationFrame(() => {
      state.realtimeFrame = null;
      const latest = state.pendingRealtimeState;
      state.pendingRealtimeState = null;
      if (latest) applyState(latest);
    });
  }

  function queueTables(tables) {
    state.pendingTables = tables;
    if (state.tablesFrame !== null) return;
    state.tablesFrame = window.requestAnimationFrame(() => {
      state.tablesFrame = null;
      const latest = state.pendingTables;
      state.pendingTables = null;
      if (latest) renderTableDrawer(latest);
    });
  }

  function winnerShort(winner) {
    if (winner === 'PLAYER' || winner === 'BLUE') return 'P';
    if (winner === 'BANKER' || winner === 'RED') return 'B';
    if (winner === 'TIE') return 'T';
    return '•';
  }

  function normalizeRoadWinner(value) {
    const winner = String(value || '').trim().toUpperCase();
    if (winner === 'PLAYER' || winner === 'BLUE') return 'PLAYER';
    if (winner === 'BANKER' || winner === 'RED') return 'BANKER';
    if (winner === 'TIE' || winner === 'DRAW' || winner === 'HÒA' || winner === 'HOA') return 'TIE';
    return '';
  }

  // Ensures that the latest SETTLED result immediately appears on the road,
  // even if the History record has not yet been queried again in the current frame.
  function roadItemsWithCurrentResult(data) {
    const items = (data.beadRoad || []).map(it => ({ ...it, winner: normalizeRoadWinner(it.winner) || it.winner }));
    const currentWinner = normalizeRoadWinner(data.winner);
    if (data.phase !== 'SETTLED' || !currentWinner) return items;

    const currentRound = String(data.roundNo ?? '');
    const alreadyPresent = items.some(it => currentRound && String(it.roundNo ?? '') === currentRound);
    if (!alreadyPresent) {
      items.push({
        winner: currentWinner,
        roundNo: data.roundNo,
        label: currentWinner === 'PLAYER' ? 'Player' : currentWinner === 'BANKER' ? 'Banker' : 'Tie'
      });
    }
    return items;
  }

  // Builds the Big Road from the Bead Road so a Tie is always attached to the latest result.
  // When a new shoe contains only a Tie, it still creates a green T cell instead of leaving the road empty.
  function buildBigRoadFromBead(items) {
    const entries = [];
    let pendingLeadingTies = 0;

    (items || []).forEach(item => {
      const winner = normalizeRoadWinner(item.winner);
      if (winner === 'TIE') {
        if (entries.length) {
          entries[entries.length - 1].tieCount += 1;
        } else {
          pendingLeadingTies += 1;
        }
        return;
      }
      if (winner !== 'PLAYER' && winner !== 'BANKER') return;
      const tieCount = entries.length === 0 ? pendingLeadingTies : 0;
      pendingLeadingTies = 0;
      entries.push({ winner, tieCount });
    });

    if (!entries.length && pendingLeadingTies > 0) {
      entries.push({ winner: 'TIE', tieCount: pendingLeadingTies, standaloneTie: true });
    }

    const columns = [];
    let previousWinner = null;
    entries.forEach(entry => {
      if (entry.winner !== previousWinner) columns.push([]);
      columns[columns.length - 1].push(entry);
      previousWinner = entry.winner;
    });

    const cells = [];
    const occupied = new Set();
    columns.forEach((streak, baseCol) => {
      streak.forEach((entry, index) => {
        let col = baseCol;
        const row = Math.min(index, 5);
        while (occupied.has(`${col}:${row}`)) col += 1;
        occupied.add(`${col}:${row}`);
        cells.push({ col, row, ...entry });
      });
    });
    return cells;
  }

  function cardHtml(card) {
    if (!card) {
      return '<div class="bac-play-card is-hidden"><div class="bac-play-card__back"></div></div>';
    }
    const red = card.suit === '♥' || card.suit === '♦';
    return `<div class="bac-play-card ${red ? 'is-red' : ''} is-hidden" data-card-key="${card.rank}${card.suit}">
      <div class="bac-play-card__face">
        <div class="bac-play-card__rank">${card.rank}</div>
        <div class="bac-play-card__suit">${card.suit}</div>
        <div class="bac-play-card__mid">${card.suit}</div>
        <div class="bac-play-card__rank" style="align-self:flex-end;transform:rotate(180deg)">${card.rank}</div>
      </div>
    </div>`;
  }

  function buildCardSlots(target, cards) {
    const nextHash = JSON.stringify(cards || []);
    const side = target === els.playerCards ? 'player' : 'banker';
    if (state.cardHashes[side] === nextHash && target.children.length === (cards || []).length) return;
    state.cardHashes[side] = nextHash;
    target.innerHTML = (cards || []).map(cardHtml).join('');
  }

  function animateCardReveal(slot, delay = 0) {
    if (!slot) return;
    setTimeout(() => {
      const stackRect = els.shoeStack.getBoundingClientRect();
      const slotRect = slot.getBoundingClientRect();
      const fly = document.createElement('div');
      fly.className = 'bac-shoe-fly';
      fly.innerHTML = '<div class="bac-play-card__back"></div>';
      fly.style.left = `${stackRect.left + stackRect.width / 2}px`;
      fly.style.top = `${stackRect.top + stackRect.height / 2}px`;
      document.body.appendChild(fly);
      playAudio(els.dealAudio, 0.9);
      requestAnimationFrame(() => {
        fly.style.left = `${slotRect.left + slotRect.width / 2}px`;
        fly.style.top = `${slotRect.top + slotRect.height / 2}px`;
        fly.classList.add('is-flipping');
      });
      setTimeout(() => {
        slot.classList.remove('is-hidden');
        fly.style.opacity = '0';
        setTimeout(() => fly.remove(), 140);
      }, 400);
    }, delay);
  }

  function renderCards(target, cards, visibleCount, side) {
    const list = cards && cards.length ? cards : [];
    buildCardSlots(target, list);
    const slots = Array.from(target.querySelectorAll('.bac-play-card'));
    const visible = Number(visibleCount || 0);
    const prev = side === 'player' ? state.lastPlayerVisible : state.lastBankerVisible;

    slots.forEach((slot, idx) => {
      if (idx < prev) slot.classList.remove('is-hidden');
      if (idx >= visible) slot.classList.add('is-hidden');
    });

    if (visible < prev) {
      slots.forEach((slot, idx) => slot.classList.toggle('is-hidden', idx >= visible));
    } else if (visible > prev) {
      for (let i = prev; i < visible; i++) {
        animateCardReveal(slots[i], (i - prev) * 180);
      }
    }

    if (side === 'player') state.lastPlayerVisible = visible;
    else state.lastBankerVisible = visible;
  }

  function renderBead(items) {
    els.beadRoad.innerHTML = (items || []).slice(-18).map(it => `<div class="road-dot road-dot--${it.winner}">${winnerShort(it.winner)}</div>`).join('');
  }

  function calcVisibleCols(target, kind) {
    const width = Math.max(0, target?.clientWidth || 0);
    if (kind === 'big') {
      const cols = Math.floor((width - 8) / 18);
      return clamp(cols || 22, 12, 22);
    }
    const cols = Math.floor((width - 8) / 12);
    return clamp(cols || 22, 12, 22);
  }

  function renderDots(target, items, cls, visibleCols) {
    target.innerHTML = '';
    if (cls === 'big-dot') target.style.setProperty('--big-cols', String(visibleCols));
    else target.style.setProperty('--mini-cols', String(visibleCols));
    const list = items || [];
    const maxCol = list.reduce((m, it) => Math.max(m, Number(it.col ?? 0)), 0);
    const offset = Math.max(0, maxCol - (visibleCols - 1));
    list.forEach(it => {
      const col = Number(it.col ?? 0) - offset;
      if (col < 0 || col >= visibleCols) return;
      const row = Number(it.row ?? 0);
      const div = document.createElement('div');
      const markerWinner = normalizeRoadWinner(it.winner || it.color) || it.winner || it.color || 'PLAYER';
      div.className = `${cls} ${cls}--${markerWinner}`;
      div.style.gridColumn = String(col + 1);
      div.style.gridRow = String(row + 1);
      div.textContent = winnerShort(markerWinner);
      div.title = markerWinner === 'TIE' ? 'Tie result' : markerWinner === 'PLAYER' ? 'Player wins' : 'Banker wins';
      if (cls === 'big-dot' && Number(it.tieCount || 0) > 0) {
        div.classList.add('has-tie');
        const badge = document.createElement('span');
        badge.className = 'big-dot__tie';
        const tieCount = Number(it.tieCount || 0);
        badge.textContent = markerWinner === 'TIE'
          ? (tieCount > 1 ? `T${tieCount}` : 'T')
          : (tieCount > 1 ? `T${tieCount}` : 'T');
        badge.title = `${tieCount} Tie rounds`;
        div.appendChild(badge);
      }
      target.appendChild(div);
    });
  }

  function renderEvents(events) {
    const labels = { ROUND_OPEN:'Round opened', BETS_LOCKED:'Bets locked', DEAL_START:'Cards dealt', ROUND_RESULT:'Result', SHUFFLE_SHOE:'Shoe shuffled', BET_ACCEPTED:'Bet accepted', BET_REJECTED:'Bet rejected', DEALER_CUE:'Dealer cue', CARD_REVEAL:'Card revealed' };
    els.eventFeed.innerHTML = (events || []).slice(0, 8).map(ev => {
      const dt = ev.createdAt ? new Date(ev.createdAt).toLocaleTimeString('vi-VN', { hour:'2-digit', minute:'2-digit', second:'2-digit' }) : '--';
      return `<div class="bac-event-item"><span class="t">${dt}</span><strong>${labels[ev.eventType] || ev.eventType}</strong></div>`;
    }).join('') || '<div class="bac-event-item"><strong>No events yet</strong></div>';
  }

  function renderStacks(betTotals) {
    document.querySelectorAll('[data-total-for]').forEach(el => {
      el.textContent = fmt((betTotals && betTotals[el.dataset.totalFor]) || 0);
    });
    document.querySelectorAll('[data-stack-for]').forEach(el => {
      const code = el.dataset.stackFor;
      const amount = Number((betTotals && betTotals[code]) || 0) + (state.currentPhase === 'BETTING' ? Number(state.pending[code] || 0) : 0);
      const stackCount = Math.min(5, amount <= 0 ? 0 : Math.max(1, Math.round(amount / 100)));
      const html = [];
      for (let i = 0; i < stackCount; i++) {
        html.push(`<span class="stack-chip" style="right:${i * 10}px;width:${26 + i * 2}px;height:${26 + i * 2}px"></span>`);
      }
      el.innerHTML = html.join('');
    });
  }

  function renderShoe(remaining, cutCardAt, shufflePending, shoeShuffling) {
    const remain = Number(remaining || 0);
    const cut = Number(cutCardAt || 0);
    const used = clamp(TOTAL_SHOE_CARDS - remain, 0, TOTAL_SHOE_CARDS);
    const usedPct = (used / TOTAL_SHOE_CARDS) * 100;
    const cutPct = ((TOTAL_SHOE_CARDS - cut) / TOTAL_SHOE_CARDS) * 100;
    els.shoeProgressFill.style.width = `${usedPct}%`;
    els.cutMarker.style.left = `calc(${clamp(cutPct, 0, 100)}% - 1px)`;
    els.shoeRemainLabel.textContent = `${fmt(remain)} cards remaining`;
    els.shoeMeta.textContent = `Dealt ${fmt(used)} / ${TOTAL_SHOE_CARDS}`;
    els.cutMeta.textContent = shoeShuffling ? `Shuffling a new shoe` : shufflePending ? `Cut card reached • shuffling soon` : `Cut card at the final ${fmt(cut)} cards`;
    els.shoeStack.classList.toggle('is-low', remain <= Math.max(cut + 20, 80));
    els.shoeStack.classList.toggle('is-shuffling', !!shoeShuffling);
    document.getElementById('bacShoeZone')?.classList.toggle('is-shuffling', !!shoeShuffling);
  }

  function renderChipRow() {
    if (!els.chipRow) return;
    els.chipRow.innerHTML = state.chipOptions.map(v => `
      <button class="chip ${Number(v) === Number(state.selectedChip) ? 'is-active' : ''}" data-chip="${v}" type="button">${chipLabel(v)}</button>
    `).join('');
    if (!state.chipOptions.includes(Number(state.selectedChip))) {
      state.selectedChip = Number(state.chipOptions[0] || 10);
    }
  }

  function updateChipModalUi() {
    if (!els.chipOptionGrid) return;
    const chosen = new Set(state.chipOptionBuffer);
    els.chipOptionGrid.querySelectorAll('[data-chip-option]').forEach(btn => {
      const value = Number(btn.dataset.chipOption);
      btn.classList.toggle('is-selected', chosen.has(value));
      btn.disabled = !chosen.has(value) && state.chipOptionBuffer.length >= 5;
    });
    if (els.chipModalHint) {
      const count = state.chipOptionBuffer.length;
      els.chipModalHint.textContent = count === 5
        ? `Selected ${count}/5 denominations.`
        : `Please select exactly 5 denominations. Currently ${count}/5.`;
      els.chipModalHint.classList.toggle('is-error', count !== 5);
    }
  }

  function openChipModal() {
    state.chipOptionBuffer = [...state.chipOptions];
    els.chipModal?.classList.add('is-open');
    els.chipModal?.setAttribute('aria-hidden', 'false');
    updateChipModalUi();
  }

  function closeChipModal() {
    els.chipModal?.classList.remove('is-open');
    els.chipModal?.setAttribute('aria-hidden', 'true');
  }

  function toggleChipOption(value) {
    const v = Number(value);
    const idx = state.chipOptionBuffer.indexOf(v);
    if (idx >= 0) {
      state.chipOptionBuffer.splice(idx, 1);
    } else if (state.chipOptionBuffer.length < 5) {
      state.chipOptionBuffer.push(v);
      state.chipOptionBuffer.sort((a, b) => a - b);
    }
    updateChipModalUi();
  }

  function isMainSelection(code) {
    return ['PLAYER', 'BANKER', 'TIE'].includes(String(code || '').toUpperCase());
  }

  function pendingMainSelection() {
    return Object.entries(state.pending)
      .find(([code, amount]) => isMainSelection(code) && Number(amount || 0) > 0)?.[0] || null;
  }

  function lockedMainSelection() {
    return pendingMainSelection() || state.confirmedMainSelection || null;
  }

  function updateMainSelectionLocks() {
    const locked = lockedMainSelection();
    document.querySelectorAll('.bet-area').forEach(btn => {
      const code = String(btn.dataset.selection || '').toUpperCase();
      const sideLocked = isMainSelection(code) && !!locked && code !== locked;
      btn.classList.toggle('is-locked', sideLocked);
      btn.setAttribute('aria-disabled', sideLocked ? 'true' : 'false');
      btn.title = sideLocked
        ? `You selected ${locked}. Only one main betting option may be selected per round: Player, Banker, or Tie.`
        : '';
    });
  }

  function updatePendingInfo() {
    const total = Object.values(state.pending).reduce((a, b) => a + Number(b || 0), 0);
    els.selectedChip.textContent = fmt(state.selectedChip);
    els.pendingStake.textContent = fmt(total);
    els.clearBtn.disabled = total <= 0;
    els.confirmBtn.disabled = total <= 0 || state.currentPhase !== 'BETTING';
    updateMainSelectionLocks();
    renderStacks(window.__lastBetTotals || {});
  }

  function spawnChip(targetEl, amount) {
    const fromBtn = els.chipRow.querySelector('.is-active') || els.chipRow.querySelector('[data-chip]');
    if (!fromBtn || !targetEl) return;
    const a = fromBtn.getBoundingClientRect();
    const b = targetEl.getBoundingClientRect();
    const chip = document.createElement('div');
    chip.className = 'flying-chip';
    chip.textContent = amount;
    chip.style.left = `${a.left + a.width / 2}px`;
    chip.style.top = `${a.top + a.height / 2}px`;
    document.body.appendChild(chip);
    requestAnimationFrame(() => {
      chip.style.transition = 'transform .45s ease, left .45s ease, top .45s ease, opacity .45s ease';
      chip.style.left = `${b.left + b.width / 2}px`;
      chip.style.top = `${b.top + b.height / 2}px`;
      chip.style.transform = 'translate(-50%,-50%) scale(.82)';
      chip.style.opacity = '0.88';
    });
    setTimeout(() => chip.remove(), 520);
  }

  function bindBetAreas() {
    document.querySelectorAll('.bet-area').forEach(btn => {
      btn.addEventListener('click', () => {
        ensureMusicStarted();
        if (state.currentPhase !== 'BETTING') {
          setStatus('Betting is locked or cards are being revealed.', true);
          return;
        }
        const code = btn.dataset.selection;
        const locked = lockedMainSelection();
        if (isMainSelection(code) && locked && code !== locked) {
          const confirmed = !!state.confirmedMainSelection;
          setStatus(confirmed
            ? `You already placed a bet on ${locked} in this round and cannot switch to ${code}.`
            : 'Only one main betting option may be selected per round: Player, Banker, or Tie.', true);
          return;
        }
        state.pending[code] = Number(state.pending[code] || 0) + state.selectedChip;
        spawnChip(btn, state.selectedChip);
        playAudio(els.chipAudio, 0.9);
        btn.classList.add('is-selecting');
        setTimeout(() => btn.classList.remove('is-selecting'), 420);
        updatePendingInfo();
        setStatus(`Added ${fmt(state.selectedChip)} chips to ${btn.querySelector('span')?.textContent || code}.`);
      });
    });
  }

  async function submitBets() {
    const chips = Object.entries(state.pending).filter(([, v]) => Number(v) > 0).map(([selectionCode, amount]) => ({ selectionCode, amount }));
    if (!chips.length) {
      showErrorPopup('You have not selected a betting option to confirm.', 'No bet slip');
      return;
    }
    const mainSelections = chips.filter(chip => isMainSelection(chip.selectionCode));
    if (mainSelections.length > 1) {
      showErrorPopup('Only one main betting option may be selected per round: Player, Banker, or Tie.', 'Invalid bet');
      return;
    }
    if (mainSelections.length === 1 && state.confirmedMainSelection
        && mainSelections[0].selectionCode !== state.confirmedMainSelection) {
      showErrorPopup(`You already placed a bet on ${state.confirmedMainSelection} in this round and cannot change it.`, 'Invalid bet');
      return;
    }
    try {
      const res = await fetch(`/api/games/BACCARAT_01/tables/${encodeURIComponent(state.roomCode)}/bets`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', 'Accept': 'application/json' },
        body: JSON.stringify({ clientRequestId: `${Date.now()}`, chips })
      });
      const { text, data } = await readApiPayload(res);
      if (!res.ok) {
        const message = normalizeErrorMessage(data.message || text || 'Unable to place bet');
        showErrorPopup(message, res.status === 400 ? 'Invalid bet' : 'Bet placement failed');
        return;
      }
      if (mainSelections.length === 1) {
        state.confirmedMainSelection = mainSelections[0].selectionCode;
      }
      state.pending = {};
      updatePendingInfo();
      state.lastRoundId = Number(data.roundId || state.lastRoundId || 0);
      els.roomBalance.textContent = fmt(data.balanceAfter || 0);
      fetchWalletBalance();
      setStatus(`Bet placed successfully • Deducted ${fmt(data.totalStake || 0)} chips • Bet #${data.betId}`);
    } catch (e) {
      showErrorPopup(normalizeErrorMessage(e.message, 'Unable to connect to the server.'), 'Connection lost');
    }
  }

  function renderTableDrawer(tables) {
    els.tableList.innerHTML = (tables || []).map(t => `
      <button class="bac-mini-table ${t.roomCode === state.roomCode ? 'is-active' : ''}" type="button" data-room="${t.roomCode}">
        <div class="bac-mini-table__head"><span class="bac-mini-table__name">${t.roomCode} • ${t.roomName}</span><span>${t.countdownSeconds}s</span></div>
        <div class="bac-mini-table__meta">${t.dealerName} • ${t.totalPlayers || 0} players • ${fmt(t.totalBetAmount || 0)} chips</div>
        <div class="bac-mini-road">${(t.previewRoad || []).slice(-10).map(w => `<span class="road-dot road-dot--${w}" style="width:14px;height:14px;font-size:.55rem">${winnerShort(w)}</span>`).join('')}</div>
      </button>
    `).join('');
    els.tableList.querySelectorAll('[data-room]').forEach(btn => {
      btn.addEventListener('click', () => {
        const next = btn.dataset.room;
        if (next !== state.roomCode) window.location.href = `/games/BACCARAT_01/play/${encodeURIComponent(next)}`;
      });
    });
  }

  function updatePhaseUi(phase, seconds) {
    els.phase.textContent = phase;
    els.timer.textContent = String(seconds ?? 0);
    els.timer.classList.remove('is-betting', 'is-locked');
    if (phase === 'BETTING') els.timer.classList.add('is-betting');
    if (phase === 'LOCKED' || phase === 'DEALING') els.timer.classList.add('is-locked');
  }

  function parseResultText(data) {
    if (!data) return null;
    const status = String(data.userBetStatus || '').toUpperCase();
    const hasNet = data.userNet !== undefined && data.userNet !== null && Number.isFinite(Number(data.userNet));
    const hasResultText = !!data.userResultText;
    if (status && status !== 'SETTLED' && !hasNet) return null;
    if (!hasNet && !hasResultText) return null;
    const net = Number(data.userNet || 0);
    if (net > 0) return { text: `+${fmt(net)} chips`, label: 'BET WON', net };
    if (net < 0) return { text: `${fmt(net)} chips`, label: 'BET LOST', net };
    return { text: data.userResultText || 'Tie / refund', label: 'ROUND RESULT', net };
  }

  function applyState(data) {
    if (!data) return;
    enqueueDealerSpeech(data);
    const roundChanged = state.lastRoundId && Number(state.lastRoundId) !== Number(data.roundId || 0);
    const phaseChanged = state.currentPhase && state.currentPhase !== data.phase;
    if (roundChanged) {
      state.pending = {};
      state.confirmedMainSelection = null;
      state.lastPlayerVisible = 0;
      state.lastBankerVisible = 0;
      state.cardHashes.player = '';
      state.cardHashes.banker = '';
      updatePendingInfo();
    }
    if (data.phase !== 'BETTING' && Object.values(state.pending).some(v => Number(v || 0) > 0)) {
      state.pending = {};
      updatePendingInfo();
    }

    state.lastRoundId = Number(data.roundId || 0);
    if (data.userMainSelection) {
      state.confirmedMainSelection = String(data.userMainSelection).toUpperCase();
    }
    state.currentPhase = data.phase;
    state.currentWinner = data.winner;
    renderDynamicRules(data.ruleConfig || {});

    els.roomTitle.textContent = data.roomName || 'Baccarat';
    els.dealerName.textContent = data.dealerName || 'Dealer';
    els.roomCodeLabel.textContent = data.roomCode || state.roomCode;
    els.currentRoom.textContent = data.roomCode || state.roomCode;
    els.roundNo.textContent = data.roundNo || 0;
    els.announcement.textContent = data.announcement || 'Please place your bets';
    els.winnerLabel.textContent = data.winnerLabel || 'Betting is open';
    els.stageMeta.textContent = `${data.totalPlayers || 0} players • ${fmt(data.totalBetAmount || 0)} chips`;
    if (data.shoeShuffling) {
      setStatus('The dealer is shuffling a new shoe. The roads have been reset for the new shoe.');
    }
    els.playerScore.textContent = data.playerScore || 0;
    els.bankerScore.textContent = data.bankerScore || 0;
    const roadBead = roadItemsWithCurrentResult(data);
    const rebuiltBigRoad = buildBigRoadFromBead(roadBead);
    const roadBig = rebuiltBigRoad.length ? rebuiltBigRoad : (data.bigRoad || []);
    els.playerWins.textContent = roadBead.filter(x => normalizeRoadWinner(x.winner) === 'PLAYER').length;
    els.bankerWins.textContent = roadBead.filter(x => normalizeRoadWinner(x.winner) === 'BANKER').length;
    els.tieWins.textContent = roadBead.filter(x => normalizeRoadWinner(x.winner) === 'TIE').length;
    const balanceValue = data.currentBalance ?? data.balanceAfter;
    if (balanceValue !== undefined && balanceValue !== null) {
      els.roomBalance.textContent = fmt(balanceValue);
    }

    updatePhaseUi(data.phase, data.countdownSeconds);
    renderShoe(data.shoeRemaining, data.cutCardAt, data.shufflePending, data.shoeShuffling);
    renderCards(els.playerCards, data.playerCards, data.playerVisibleCount, 'player');
    renderCards(els.bankerCards, data.bankerCards, data.bankerVisibleCount, 'banker');
    renderBead(roadBead);
    renderDots(els.bigRoad, roadBig, 'big-dot', calcVisibleCols(els.bigRoad, 'big'));
    renderDots(els.bigEye, data.bigEyeRoad, 'mini-dot', calcVisibleCols(els.bigEye, 'mini'));
    renderDots(els.smallRoad, data.smallRoad, 'mini-dot', calcVisibleCols(els.smallRoad, 'mini'));
    renderDots(els.cockroach, data.cockroachRoad, 'mini-dot', calcVisibleCols(els.cockroach, 'mini'));
    renderEvents(data.recentEvents);
    window.__lastBetTotals = data.betTotals || {};
    renderStacks(data.betTotals || {});
    updateMainSelectionLocks();

    document.querySelectorAll('.bet-area').forEach(btn => {
      const code = btn.dataset.selection;
      btn.classList.toggle('is-winning', (data.winningSelections || []).includes(code));
    });

    if (phaseChanged && (data.phase === 'DEALING' || data.phase === 'REVEAL' || data.phase === 'SETTLED')) {
      schedulePersonalRefresh(data.phase === 'SETTLED' ? [180, 700, 1400] : [450, 1200]);
    }

    if (data.phase === 'SETTLED') {
      const parsed = parseResultText(data);
      if (parsed) {
        const settleKey = `${data.roundId}:${data.userNet ?? 'na'}:${data.userBetStatus ?? ''}:${data.userResultText ?? ''}`;
        if (state.lastUserSettleKey !== settleKey) {
          state.lastUserSettleKey = settleKey;
          if (parsed.net > 0) playAudio(els.winAudio, 1);
          else if (parsed.net < 0) playAudio(els.loseAudio, 1);
          else playAudio(els.tieAudio, 1);
          showResultPopup(parsed.text, parsed.net);
          setStatus(data.userResultText || parsed.label, parsed.net < 0);
        }
      } else if (phaseChanged) {
        schedulePersonalRefresh([250, 900, 1600]);
        if (data.winner === 'TIE') {
          playAudio(els.tieAudio, 1);
        }
      }
    }

  }

  function stopBaccaratFallbacks() {
    if (state.roomSource && state.roomSource.close) {
      try { state.roomSource.close(); } catch (e) {}
    }
    if (state.tablesSource && state.tablesSource.close) {
      try { state.tablesSource.close(); } catch (e) {}
    }
    state.roomSource = null;
    state.tablesSource = null;
    if (state.roomPollTimer) {
      clearTimeout(state.roomPollTimer);
      state.roomPollTimer = null;
    }
    if (state.tablesPollTimer) {
      clearTimeout(state.tablesPollTimer);
      state.tablesPollTimer = null;
    }
  }

  function scheduleRoomPolling(delay = 2500) {
    if (state.stompConnected) return;
    if (state.roomPollTimer) clearTimeout(state.roomPollTimer);
    state.roomPollTimer = setTimeout(async () => {
      try { await fetchRoomState(); } catch (err) {}
      finally { if (!state.stompConnected) scheduleRoomPolling(2500); }
    }, delay);
  }

  function scheduleTablesPolling(delay = 3500) {
    if (state.stompConnected) return;
    if (state.tablesPollTimer) clearTimeout(state.tablesPollTimer);
    state.tablesPollTimer = setTimeout(async () => {
      try { await fetchTablesOnce(); } catch (err) {}
      finally { if (!state.stompConnected) scheduleTablesPolling(3500); }
    }, delay);
  }

  function connectRoomStream() {
    if (window.Stomp && 'WebSocket' in window) return connectSocket();
    stopBaccaratFallbacks();
    fetchRoomState().catch(() => {});
    scheduleRoomPolling(2500);
  }

  function connectTablesStream() {
    if (state.stompConnected) return;
    fetchTablesOnce().catch(() => {});
    scheduleTablesPolling(3500);
  }

  function scheduleSocketReconnect() {
    if (state.reconnectTimer) window.clearTimeout(state.reconnectTimer);
    state.reconnectTimer = window.setTimeout(connectSocket, 1600);
  }

  function connectSocket() {
    try {
      if (state.stompClient && state.stompConnected) return;
      if (!(window.Stomp && 'WebSocket' in window)) {
        scheduleRoomPolling(2500);
        scheduleTablesPolling(3500);
        return;
      }
      const wsProtocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
      const socket = new WebSocket(`${wsProtocol}//${window.location.host}/game-ws-native`);
      const stomp = Stomp.over(socket);
      stomp.debug = () => {};
      stomp.connect({}, () => {
        state.stompClient = stomp;
        state.stompConnected = true;
        stopBaccaratFallbacks();
        stomp.subscribe(`/topic/baccarat/room/${state.roomCode}`, msg => {
          try { queueRealtimeState(JSON.parse(msg.body)); } catch (_) {}
        });
        stomp.subscribe('/topic/baccarat/tables', msg => {
          try { queueTables(JSON.parse(msg.body)); } catch (_) {}
        });
        fetchRoomState(true);
        fetchTablesOnce();
      }, () => {
        state.stompConnected = false;
        state.stompClient = null;
        try { socket.close(); } catch (_) {}
        scheduleRoomPolling(2500);
        scheduleTablesPolling(3500);
        scheduleSocketReconnect();
      });
    } catch (_) {
      state.stompConnected = false;
      state.stompClient = null;
      scheduleRoomPolling(2500);
      scheduleTablesPolling(3500);
      scheduleSocketReconnect();
    }
  }

  async function fetchWalletBalance() {
    try {
      const res = await fetch('/api/me', {
        headers: { Accept: 'application/json' },
        cache: 'no-store'
      });
      if (!res.ok) return;
      const data = await res.json();
      const value = data?.balance ?? data?.availableBalance ?? data?.wallet?.availableBalance;
      if (value !== undefined && value !== null && Number.isFinite(Number(value))) {
        els.roomBalance.textContent = fmt(value);
      }
    } catch (_) {
      // The table state continues running when the wallet endpoint temporarily loses connection.
    }
  }

  async function fetchRoomState(silent = false) {
    try {
      const res = await fetch(`/api/games/BACCARAT_01/tables/${encodeURIComponent(state.roomCode)}/state`, { headers: { Accept: 'application/json' } });
      if (!res.ok) {
        const msg = await res.text().catch(() => '');
        throw new Error(msg || 'Unable to load the table state');
      }
      applyState(await res.json());
    } catch (e) {
      if (!silent) setStatus(e.message || 'Unable to load the table state', true);
    }
  }

  function schedulePersonalRefresh(delays = [220, 900]) {
    const queue = Array.isArray(delays) ? delays : [delays];
    queue.forEach(delay => {
      setTimeout(() => {
        fetchRoomState(true);
        fetchWalletBalance();
      }, delay);
    });
  }

  async function fetchTablesOnce() {
    try {
      const res = await fetch('/api/games/BACCARAT_01/tables', { headers: { Accept: 'application/json' } });
      if (!res.ok) throw new Error('Unable to load tables');
      queueTables(await res.json());
    } catch (e) {}
  }

  function toggleRoadDrawer(force) {
    const open = typeof force === 'boolean' ? force : !els.roadDrawer.classList.contains('is-open');
    els.roadDrawer.classList.toggle('is-open', open);
  }

  els.openTables?.addEventListener('click', () => els.tableDrawer.classList.toggle('is-open'));
  els.toggleRoads?.addEventListener('click', () => toggleRoadDrawer());
  els.toggleRoads2?.addEventListener('click', () => toggleRoadDrawer());
  els.roadDrawerClose?.addEventListener('click', () => toggleRoadDrawer(false));
  els.errorPopupBackdrop?.addEventListener('click', hideErrorPopup);
  els.errorPopupClose?.addEventListener('click', hideErrorPopup);

  els.voiceToggle?.addEventListener('click', () => {
    state.voiceEnabled = !state.voiceEnabled;
    els.voiceToggle.classList.toggle('is-off', !state.voiceEnabled);
    if (!state.voiceEnabled && 'speechSynthesis' in window) {
      cancelCurrentSpeech(true);
    } else {
      drainSpeechQueue();
    }
  });
  els.musicToggle?.addEventListener('click', () => {
    state.musicEnabled = !state.musicEnabled;
    els.musicToggle.classList.toggle('is-off', !state.musicEnabled);
    if (state.musicEnabled) ensureMusicStarted();
    else stopMusic();
  });
  els.clearBtn?.addEventListener('click', () => {
    state.pending = {};
    updatePendingInfo();
    setStatus('The pending bet slip has been cleared.');
  });
  els.confirmBtn?.addEventListener('click', submitBets);
  els.chipRow?.addEventListener('click', e => {
    const btn = e.target.closest('[data-chip]');
    if (!btn) return;
    state.selectedChip = Number(btn.dataset.chip);
    renderChipRow();
    updatePendingInfo();
    ensureMusicStarted();
  });
  els.chipSettingsBtn?.addEventListener('click', openChipModal);
  els.chipModalBackdrop?.addEventListener('click', closeChipModal);
  els.chipModalClose?.addEventListener('click', closeChipModal);
  els.chipResetBtn?.addEventListener('click', () => {
    state.chipOptionBuffer = [...DEFAULT_CHIP_OPTIONS];
    updateChipModalUi();
  });
  els.chipOptionGrid?.addEventListener('click', e => {
    const btn = e.target.closest('[data-chip-option]');
    if (!btn) return;
    toggleChipOption(btn.dataset.chipOption);
  });
  els.chipSaveBtn?.addEventListener('click', () => {
    if (state.chipOptionBuffer.length !== 5) {
      updateChipModalUi();
      return;
    }
    state.chipOptions = [...state.chipOptionBuffer].sort((a, b) => a - b);
    saveChipOptions(state.chipOptions);
    if (!state.chipOptions.includes(Number(state.selectedChip))) {
      state.selectedChip = Number(state.chipOptions[0]);
    }
    renderChipRow();
    updatePendingInfo();
    setStatus('The five chip denominations for this table have been updated.');
    closeChipModal();
  });
  document.addEventListener('keydown', e => {
    if (e.key === 'Escape') {
      closeChipModal();
      hideErrorPopup();
    }
  });

  bindBetAreas();
  renderChipRow();
  updatePendingInfo();
  fetchRoomState();
  fetchWalletBalance();
  state.walletRefreshTimer = window.setInterval(fetchWalletBalance, 4000);
  fetchTablesOnce();
  connectRoomStream();
  connectTablesStream();

  document.addEventListener('click', () => {
    if (state.musicEnabled) ensureMusicStarted();
  }, { once: true });
})();