/* Battle Clash 3600 Ways
   - A win requires matching symbols across at least 3 consecutive columns from left to right.
   - Gold-frame, crack, and break effects use cascade data from the server.
   - WIN is the payout from each cascade.
   - TOTAL WIN is the accumulated payout from all cascades in one spin.
*/

document.addEventListener("DOMContentLoaded", () => {
  document.body.classList.add("page-qc");
  const mainEl = document.querySelector("body.app-body > main");
  if (mainEl) mainEl.classList.add("main-qc");

  const $ = (sel) => document.querySelector(sel);
  const fmt = (n) => (Number(n) || 0).toLocaleString("en-US");
  const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
  const clamp = (n, a, b) => Math.max(a, Math.min(b, n));

  const app = $("#qcApp");
  const gridEl = $("#grid");
  const fxOverlay = $("#fxOverlay");
  const toast = $("#toast");
  const winPop = $("#winPop");

  const uiBalance = $("#uiBalance");
  const uiFs = $("#uiFs");
  const uiWays = $("#uiWays");
  const uiMul = $("#uiMul");
  const uiMode = $("#uiMode");

  const uiWin = $("#uiWin");
  const uiWinTotal = $("#uiWinTotal");

  const betInput = $("#betInput");

  const btnSpin = $("#btnSpin");
  const btnBuyFs = $("#btnBuyFs");
  const btnMinus = $("#btnMinus");
  const btnPlus = $("#btnPlus");
  const btnBetOk = $("#btnBetOk");
  const btnTurbo = $("#btnTurbo");
  const btnMenu = $("#btnMenu");

  const autoCountInput = $("#qcAutoCount");
  const btnAutoStart = $("#qcAutoStart");
  const btnAutoStop = $("#qcAutoStop");

  const mulTrack = $("#mulTrack");
  const mulCenter = $("#mulCenter");

  const fsSummary = $("#fsSummary");
  const fsSummaryValue = $("#fsSummaryValue");
  const btnFsSummaryClose = $("#btnFsSummaryClose");

  const fsIntro = $("#qcFsIntro");
  const fsIntroSub = $("#qcFsIntroSub");
  const fsIntroCount = $("#qcFsIntroCount");
  const fsIntroBtn = $("#qcFsIntroBtn");

  const qcModal = $("#qcModal");
  const btnQcModalClose = $("#btnQcModalClose");
  const qcTabBtnPay = $("#qcTabBtnPay");
  const qcTabBtnRules = $("#qcTabBtnRules");
  const qcTabPay = $("#qcTabPay");
  const qcConfirm = $("#qcConfirm");
  const qcConfirmBadge = $("#qcConfirmBadge");
  const qcConfirmTitle = $("#qcConfirmTitle");
  const qcConfirmMessage = $("#qcConfirmMessage");
  const qcConfirmPrice = $("#qcConfirmPrice");
  const qcConfirmCancel = $("#qcConfirmCancel");
  const qcConfirmOk = $("#qcConfirmOk");
  const qcLiveConfig = $("#qcLiveConfig");


  function cfgName(cfg){ return cfg?.oddsProfile?.name || cfg?.oddsProfile?.code || cfg?.ruleset?.config?.name || ('Ruleset v' + (cfg?.ruleset?.version || '?')); }
  function cfgRule(cfg){ return cfg?.ruleset?.config || {}; }
  function cfgOdds(cfg){ return cfg?.oddsProfile?.params || cfg?.odds || {}; }
  function renderRuleConfig(cfg){
    if(!qcLiveConfig) return;
    cfg = cfg || {};
    const rule = cfgRule(cfg), odds = cfgOdds(cfg);
    const pay = odds.payTable || odds.paytable || {};
    const payPreview = Object.keys(pay).slice(0,6).join(', ') || 'Theo paytable DB';
    qcLiveConfig.querySelector('small').textContent = cfgName(cfg);
    qcLiveConfig.querySelector('.qcLiveConfig__grid').innerHTML = `
      <div class="qcLiveConfig__item"><span>Engine</span><b>${rule.engine || 'QC_3600'}</b></div>
      <div class="qcLiveConfig__item"><span>Ways</span><b>${rule.ways || 3600}</b></div>
      <div class="qcLiveConfig__item"><span>Buy feature</span><b>x${rule.buyFeatureCostX || 50}</b></div>
      <div class="qcLiveConfig__item"><span>Max win</span><b>x${rule.maxWinX || odds.maxWinX || '?'}</b></div>
      <div class="qcLiveConfig__item qcLiveConfig__wide"><span>Active Paytable</span><b>${payPreview}</b></div>`;
  }
  async function loadRuleConfig(){
    try{
      const r = await fetch('/api/games/QC_01/state', {headers:{Accept:'application/json'}});
      const j = await r.json();
      if(r.ok) renderRuleConfig(j.ruleConfig || {});
    }catch(e){ if(qcLiveConfig) qcLiveConfig.querySelector('small').textContent = 'Unable to load configuration'; }
  }

  function showQcConfirm({ badge = "BUY FEATURE", title = "Confirm Purchase", message = "", priceText = "0 CHIP", okText = "BUY NOW" } = {}) {
    if (!qcConfirm) return Promise.resolve(window.confirm(`${title}
${message}
${priceText}`));
    qcConfirmBadge.textContent = badge;
    qcConfirmTitle.textContent = title;
    qcConfirmMessage.textContent = message;
    qcConfirmPrice.textContent = priceText;
    qcConfirmOk.textContent = okText;
    qcConfirm.classList.add('is-show');
    qcConfirm.setAttribute('aria-hidden', 'false');
    return new Promise((resolve) => {
      const close = (ans) => {
        qcConfirm.classList.remove('is-show');
        qcConfirm.setAttribute('aria-hidden', 'true');
        qcConfirmOk.removeEventListener('click', onOk);
        qcConfirmCancel.removeEventListener('click', onCancel);
        qcConfirm.removeEventListener('click', onBackdrop);
        resolve(ans);
      };
      const onOk = () => close(true);
      const onCancel = () => close(false);
      const onBackdrop = (e) => { if (e.target === qcConfirm || e.target.classList.contains('qcConfirm__backdrop')) close(false); };
      qcConfirmOk.addEventListener('click', onOk, { once: true });
      qcConfirmCancel.addEventListener('click', onCancel, { once: true });
      qcConfirm.addEventListener('click', onBackdrop);
    });
  }

  const qcTabRules = $("#qcTabRules");

  if (!app || !gridEl) return;

  const AudioFx = (() => {
    let ctx;
    const ensure = () => {
      if (!ctx) ctx = new (window.AudioContext || window.webkitAudioContext)();
      if (ctx.state === "suspended") ctx.resume().catch(() => {});
      return ctx;
    };
    const beep = (freq = 440, dur = 0.08, type = "sine", gain = 0.05) => {
      const ac = ensure();
      const o = ac.createOscillator();
      const g = ac.createGain();
      o.type = type;
      o.frequency.value = freq;
      g.gain.value = gain;
      o.connect(g);
      g.connect(ac.destination);
      o.start();
      o.stop(ac.currentTime + dur);
    };
    const tick = () => beep(520, 0.03, "square", 0.02);
    const spin = () => beep(220, 0.10, "sawtooth", 0.03);
    const win = () => {
      beep(660, 0.06, "triangle", 0.06);
      setTimeout(() => beep(880, 0.07, "triangle", 0.05), 60);
    };
    const explode = () => beep(140, 0.05, "sawtooth", 0.05);
    const mulUp = () => {
      beep(980, 0.05, "triangle", 0.05);
      setTimeout(() => beep(1240, 0.06, "triangle", 0.05), 60);
    };
    const scatter = () => {
      beep(330, 0.08, "square", 0.05);
      setTimeout(() => beep(520, 0.10, "square", 0.05), 90);
    };
    const fsStart = () => {
      beep(520, 0.08, "triangle", 0.06);
      setTimeout(() => beep(780, 0.10, "triangle", 0.06), 90);
      setTimeout(() => beep(1040, 0.12, "triangle", 0.06), 210);
    };
    return { ensure, tick, spin, win, explode, mulUp, scatter, fsStart };
  })();

  const REELS = 5;
  const REEL_ROWS = [6, 6, 6, 6, 6];
  const MAX_ROWS = Math.max(...REEL_ROWS);
  const MULTS = [1, 2, 4, 8, 16, 32, 64, 128, 256, 512, 1024];

  const SYMBOLS = [
    { id: "A", label: "A", weight: 16, cls: "sym--A" },
    { id: "K", label: "K", weight: 16, cls: "sym--K" },
    { id: "Q", label: "Q", weight: 16, cls: "sym--Q" },
    { id: "J", label: "J", weight: 16, cls: "sym--J" },

    { id: "HAT", label: "🎩", weight: 10, cls: "sym--HAT" },
    { id: "GUN", label: "🔫", weight: 10, cls: "sym--GUN" },
    { id: "PISTOL", label: "🔫", weight: 10, cls: "sym--GUN" },
    { id: "BANDIT", label: "🤠", weight: 10, cls: "sym--BANDIT" },
    { id: "GOLD", label: "🪙", weight: 10, cls: "sym--GOLD" },

    { id: "CACTUS", label: "🌵", weight: 10, cls: "sym--CACTUS" },
    { id: "WHISKEY", label: "🥃", weight: 10, cls: "sym--WHISKEY" },
    { id: "HORSE", label: "🐎", weight: 10, cls: "sym--HORSE" },
    { id: "GEM", label: "💎", weight: 10, cls: "sym--GEM" },

    { id: "WILD", label: "★", weight: 2, cls: "sym--WILD" },
    { id: "SCATTER", label: "✦", weight: 1, cls: "sym--SCATTER" },
  ];

  const PAY_DIV = 10;
  const PAY = {
    A: { 3: 2, 4: 4, 5: 6 },
    K: { 3: 3, 4: 5, 5: 8 },
    Q: { 3: 2, 4: 4, 5: 6 },
    J: { 3: 1, 4: 2, 5: 4 },

    HAT: { 3: 4, 4: 7, 5: 11 },
    GUN: { 3: 6, 4: 9, 5: 14 },
    BANDIT: { 3: 8, 4: 12, 5: 18 },
    GOLD: { 3: 7, 4: 11, 5: 16 },
    CACTUS: { 3: 4, 4: 6, 5: 10 },
    WHISKEY: { 3: 4, 4: 7, 5: 11 },
    HORSE: { 3: 6, 4: 9, 5: 14 },
    GEM: { 3: 9, 4: 14, 5: 21 },

    WILD: { 3: 10, 4: 16, 5: 24 },
  };

  const WIN_MAX = 9_999_999_999_999;
  const FS_AWARD = 12;

  const state = {
    balance: 0,
    bet: 1,
    turbo: false,
    spinning: false,

    lastSpinWin: 0,
    spinTotal: 0,
    fsTotal: 0,

    fsLeft: 0,
    pendingFs: false,

    baseMul: 1,
    cascadeMul: 1,

    grid: [],

    autoRunning: false,
    autoLeft: 0,
    autoStopRequested: false,
  };

  const parseDigits = (s) => {
    const v = String(s ?? "").replace(/[^0-9]/g, "");
    return v ? Number(v) : NaN;
  };

  const headerChipSpan = document.querySelector(".app-header .badge.text-bg-success span");

  async function bootBalance() {
    const ds = Number(app?.dataset?.balance);
    if (Number.isFinite(ds) && ds >= 0) state.balance = ds;

    if ((!Number.isFinite(state.balance) || state.balance === 0) && headerChipSpan) {
      const hv = parseDigits(headerChipSpan.textContent);
      if (Number.isFinite(hv) && hv > 0) state.balance = hv;
    }

    if (!Number.isFinite(state.balance) || state.balance < 0) {
      state.balance = 0;
    }

    syncUI();

    try {
      const r = await fetch("/api/me", { headers: { Accept: "application/json" } });
      if (r.ok) {
        const j = await r.json();
        const b = Number(j?.balance);
        if (Number.isFinite(b) && b >= 0) {
          state.balance = b;
          syncUI();
        }
      }
    } catch (_) {}
  }

  const bag = [];
  function rebuildBag() {
    bag.length = 0;
    for (const s of SYMBOLS) {
      for (let i = 0; i < s.weight; i++) bag.push(s.id);
    }
  }
  rebuildBag();

  const randSymbol = () => bag[(Math.random() * bag.length) | 0];
  const metaOf = (id) => SYMBOLS.find((x) => x.id === id);

  function serverGridToClientGrid(serverGrid, rows = 6, cols = 5) {
    return Array.from({ length: cols }, (_, c) => {
      const col = [];
      for (let r0 = 0; r0 < rows; r0++) {
        const v = serverGrid?.[r0]?.[c];
        if (v != null && String(v) !== "") col.push(String(v));
      }
      return col;
    });
  }

  function buildMulTrack() {
    if (!mulTrack) return;
    mulTrack.innerHTML = "";
    MULTS.forEach((m) => {
      const el = document.createElement("div");
      el.className = "qcMulTick";
      el.textContent = `x${m}`;
      el.dataset.mul = String(m);
      mulTrack.appendChild(el);
    });
  }

  function moveMulPill(mul) {
    if (!mulCenter || !mulTrack) return;
    const tick = mulTrack.querySelector(`.qcMulTick[data-mul="${mul}"]`) || mulTrack.querySelector(`.qcMulTick[data-mul="1"]`);
    if (!tick) return;

    mulTrack.querySelectorAll(".qcMulTick").forEach((t) => {
      const v = Number(t.dataset.mul);
      t.classList.toggle("is-past", v <= mul);
      t.classList.toggle("is-active", v === mul);
    });

    const trackBox = mulTrack.getBoundingClientRect();
    const tickBox = tick.getBoundingClientRect();
    const pillBox = mulCenter.getBoundingClientRect();

    const targetCenterX = tickBox.left - trackBox.left + tickBox.width / 2;
    const x = targetCenterX - pillBox.width / 2;

    mulCenter.style.transform = `translateX(${x}px) translateY(-50%)`;
  }

  function setMultiplier(mul) {
    state.cascadeMul = mul;
    if (uiMul) uiMul.textContent = String(mul);
    moveMulPill(mul);
  }

  function setBaseMultiplier(isFs) {
    state.baseMul = isFs ? 8 : 1;
    setMultiplier(state.baseMul);
  }

  function applyCascadeMultiplier(mult) {
    const next = Math.max(1, Number(mult) || 1);
    if (next > state.cascadeMul) {
      AudioFx.mulUp();
    }
    setMultiplier(next);
  }

  function initGrid() {
    state.grid = Array.from({ length: REELS }, (_, c) =>
      Array.from({ length: REEL_ROWS[c] }, () => randSymbol())
    );
  }

  function renderGrid(shadowGrid = null) {
    const g = shadowGrid || state.grid;
    gridEl.innerHTML = "";

    const padSymbols = SYMBOLS.filter((s) => s.id !== "SCATTER" && s.id !== "WILD");
    const randPad = () => {
      const s = padSymbols[Math.floor(Math.random() * padSymbols.length)];
      return s?.id || "A";
    };

    for (let r = 0; r < MAX_ROWS; r++) {
      for (let c = 0; c < REELS; c++) {
        const isVoid = r >= REEL_ROWS[c];

        const cell = document.createElement("div");
        cell.className = `qcCell ${isVoid ? "qcCell--void" : ""}`;
        cell.dataset.reel = String(c);
        cell.dataset.row = String(r);

        if (!isVoid) {
          const sym = g[c][r];
          cell.dataset.sym = sym ?? "";
          const meta = metaOf(sym);
          cell.className = `qcCell ${meta?.cls || ""}`;

          const sub = sym === "SCATTER" ? "SCATTER" : sym === "WILD" ? "WILD" : "";
          cell.innerHTML = `
            <div class="qcCell__inner">
              <span>${meta?.label ?? sym ?? ""}</span>
              <span class="qcCell__sub">${sub}</span>
            </div>`;
        } else {
          const sym = randPad();
          cell.dataset.sym = sym;
          const meta = metaOf(sym);
          cell.className = `qcCell qcCell--pad ${meta?.cls || ""}`;
          cell.innerHTML = `
            <div class="qcCell__inner">
              <span>${meta?.label ?? sym}</span>
              <span class="qcCell__sub"></span>
            </div>`;
        }

        gridEl.appendChild(cell);
      }
    }
  }

  function getCellEl(reel, row) {
    return gridEl.querySelector(`.qcCell[data-reel="${reel}"][data-row="${row}"]`);
  }

  function showToast(text) {
    if (!toast) return;
    toast.textContent = text;
    toast.classList.add("is-show");
    clearTimeout(showToast._t);
    showToast._t = setTimeout(() => toast.classList.remove("is-show"), 1200);
  }

  function flashOverlay() {
    if (!fxOverlay) return;
    fxOverlay.classList.remove("is-on");
    void fxOverlay.offsetWidth;
    fxOverlay.classList.add("is-on");
  }

  function showWinPop(amount) {
    if (!winPop) return;
    winPop.textContent = `+${fmt(amount)}`;
    winPop.classList.remove("is-on");
    void winPop.offsetWidth;
    winPop.classList.add("is-on");
  }

  function setModeUI() {
    const isFs = state.fsLeft > 0;
    app.classList.toggle("is-fs", isFs);
    if (uiMode) uiMode.textContent = isFs ? "FREE SPINS" : "NORMAL";
    if (uiFs) uiFs.textContent = isFs ? `${state.fsLeft} • x8` : `0 • x8`;
  }

  function syncUI() {
    if (uiBalance) uiBalance.textContent = fmt(state.balance);
    if (headerChipSpan) headerChipSpan.textContent = fmt(state.balance);
    if (uiWin) uiWin.textContent = fmt(state.lastSpinWin);
    if (uiWinTotal) uiWinTotal.textContent = fmt(state.spinTotal);
    if (betInput) betInput.value = String(state.bet);
    setModeUI();
  }

  function lockControls(lock) {
    state.spinning = lock;
    const hardLock = lock || state.autoRunning;
    if (btnSpin) btnSpin.disabled = hardLock;
    if (btnBuyFs) btnBuyFs.disabled = hardLock;

    const lockBet = lock || state.fsLeft > 0;
    if (btnMinus) btnMinus.disabled = lockBet;
    if (btnPlus) btnPlus.disabled = lockBet;
    if (betInput) betInput.disabled = lockBet;
    if (btnBetOk) btnBetOk.disabled = lockBet;

    refreshAutoUI();
  }

  function refreshAutoUI() {
    if (autoCountInput) autoCountInput.disabled = state.spinning || state.autoRunning;
    if (btnAutoStart) btnAutoStart.disabled = state.spinning || state.autoRunning;
    if (btnAutoStop) btnAutoStop.disabled = !state.autoRunning;
    if (btnAutoStop) btnAutoStop.textContent = state.autoRunning ? `■ STOP (${state.autoLeft})` : "■ STOP";
  }

  function normalizeBet(raw) {
    let b = Number(raw);
    if (!Number.isFinite(b)) b = 1;
    b = Math.max(1, Math.min(40_000, Math.floor(b)));
    return b;
  }

  function clampBet({ silent = false } = {}) {
    const b = normalizeBet(betInput?.value);
    state.bet = b;
    if (betInput) betInput.value = String(b);
    if (!silent) showToast(`Bet = ${fmt(b)}`);
    syncUI();
    updatePaytable();
  }

  function updatePaytable() {
    const bet = state.bet;
    document.querySelectorAll(".qcPtItem").forEach((row) => {
      const sym = row.dataset.sym;
      const pay = PAY[sym];
      if (!pay) return;
      row.querySelectorAll(".qcPtV").forEach((v) => {
        const len = Number(v.dataset.len);
        const coef = pay[len] || 0;
        const perWay = coef > 0 ? Math.max(1, Math.floor((bet * coef) / PAY_DIV)) : 0;
        v.textContent = fmt(perWay);
      });
    });
  }

  function openQcModal(tab = "pay") {
    if (!qcModal) return;
    qcModal.inert = false;
    qcModal.classList.add("is-open");
    qcModal.setAttribute("aria-hidden", "false");
    setQcModalTab(tab);
    updatePaytable();
  }

  function closeQcModal() {
    if (!qcModal) return;
    if (document.activeElement && qcModal.contains(document.activeElement)) {
      document.activeElement.blur();
    }
    qcModal.classList.remove("is-open");
    qcModal.setAttribute("aria-hidden", "true");
    qcModal.inert = true;
  }

  function setQcModalTab(tab) {
    const isPay = tab === "pay";
    qcTabPay?.classList.toggle("is-active", isPay);
    qcTabRules?.classList.toggle("is-active", !isPay);
    qcTabPay?.setAttribute("aria-hidden", String(!isPay));
    qcTabRules?.setAttribute("aria-hidden", String(isPay));
    qcTabBtnPay?.classList.toggle("is-active", isPay);
    qcTabBtnRules?.classList.toggle("is-active", !isPay);
    qcTabBtnPay?.setAttribute("aria-selected", String(isPay));
    qcTabBtnRules?.setAttribute("aria-selected", String(!isPay));
  }

  function clearAllMarks() {
    gridEl.querySelectorAll(".qcCell").forEach((el) => {
      el.classList.remove("is-win", "is-crack", "is-explode", "is-drop", "is-scatterFx");
      window.QCEffects?.clearCell(el);
    });
  }

  function markWinners(winners, scatterCells) {
    clearAllMarks();

    for (const key of winners) {
      const [c, r] = key.split("-").map(Number);
      const el = getCellEl(c, r);
      if (!el || el.classList.contains("qcCell--void")) continue;
      el.classList.add("is-win");
    }

    for (const [c, r] of scatterCells) {
      const el = getCellEl(c, r);
      if (!el) continue;
      el.classList.add("is-scatterFx");
    }
  }

  async function explodeWinners(winners) {
    const cells = [];
    winners.forEach((key) => {
      const [c, r] = key.split("-").map(Number);
      if (r >= REEL_ROWS[c]) return;
      const el = getCellEl(c, r);
      if (!el) return;
      const sym = state.grid[c]?.[r];
      if (sym === "SCATTER") return;
      cells.push([c, r, el]);
    });

    if (!cells.length) return;

    flashOverlay();
    await sleep(state.turbo ? 160 : 220);

    for (const [, , el] of cells) el.classList.add("is-crack");
    AudioFx.explode();
    await sleep(state.turbo ? 150 : 220);

    for (const [, , el] of cells) {
      window.QCEffects?.shatterCell(el, { count: state.turbo ? 5 : 8 });
      el.classList.add("is-explode");
    }
    await sleep(state.turbo ? 290 : 460);

    for (const [c, r] of cells) state.grid[c][r] = null;
  }

  function reelSymbolMarkup(sym) {
    const meta = metaOf(sym) || metaOf("A");
    const sub = sym === "SCATTER" ? "SCATTER" : sym === "WILD" ? "WILD" : "";
    return `
      <div class="qcReelItem qcCell ${meta?.cls || ""}" data-sym="${sym}">
        <div class="qcCell__inner">
          <span>${meta?.label ?? sym}</span>
          <span class="qcCell__sub">${sub}</span>
        </div>
      </div>`;
  }

  function paintGridInPlace(gridLike) {
    for (let c = 0; c < REELS; c++) {
      for (let r = 0; r < REEL_ROWS[c]; r++) {
        const cell = getCellEl(c, r);
        if (!cell) continue;
        const sym = gridLike?.[c]?.[r] || "A";
        const meta = metaOf(sym) || metaOf("A");
        const sub = sym === "SCATTER" ? "SCATTER" : sym === "WILD" ? "WILD" : "";
        cell.dataset.sym = sym;
        cell.className = `qcCell ${meta?.cls || ""}`;
        cell.innerHTML = `
          <div class="qcCell__inner">
            <span>${meta?.label ?? sym}</span>
            <span class="qcCell__sub">${sub}</span>
          </div>`;
      }
    }
  }

  function buildSmoothReelLayer(finalGrid, isFs) {
    const layer = document.createElement("div");
    layer.className = "qcReelLayer";
    layer.setAttribute("aria-hidden", "true");

    const firstCell = gridEl.querySelector('.qcCell[data-reel="0"][data-row="0"]');
    const cellHeight = Math.max(24, firstCell?.getBoundingClientRect().height || 48);
    const style = getComputedStyle(gridEl);
    const rowGap = Number.parseFloat(style.rowGap || style.gap) || 10;
    const colGap = Number.parseFloat(style.columnGap || style.gap) || 10;
    layer.style.setProperty("--qc-reel-cell-h", `${cellHeight}px`);
    layer.style.setProperty("--qc-reel-row-gap", `${rowGap}px`);
    layer.style.setProperty("--qc-reel-col-gap", `${colGap}px`);

    const animations = [];
    for (let c = 0; c < REELS; c++) {
      const reelWindow = document.createElement("div");
      reelWindow.className = "qcReelWindow";
      reelWindow.dataset.reel = String(c);

      const track = document.createElement("div");
      track.className = "qcReelTrack";

      const startRows = Array.from({ length: MAX_ROWS }, (_, r) => state.grid?.[c]?.[r] || randSymbol());
      const fillerCount = (state.turbo ? 14 : 24) + c * (state.turbo ? 2 : 3);
      const filler = Array.from({ length: fillerCount }, () => randSymbol());
      const endRows = Array.from({ length: MAX_ROWS }, (_, r) => finalGrid?.[c]?.[r] || "A");
      const sequence = [...startRows, ...filler, ...endRows];
      track.innerHTML = sequence.map(reelSymbolMarkup).join("");
      reelWindow.appendChild(track);
      layer.appendChild(reelWindow);

      const pitch = cellHeight + rowGap;
      const target = Math.max(0, (sequence.length - MAX_ROWS) * pitch);
      const nearEnd = Math.max(0, target - pitch * 1.65);
      const overshoot = Math.min(9, Math.max(4, cellHeight * 0.14));
      const duration = (state.turbo ? 760 : 1380) + c * (state.turbo ? 85 : 145) + (isFs ? 90 : 0);

      const animation = track.animate(
        [
          { transform: "translate3d(0, 0, 0)", offset: 0, easing: "cubic-bezier(.42,0,.86,.58)" },
          { transform: `translate3d(0, ${-(target * 0.14)}px, 0)`, offset: 0.16, easing: "linear" },
          { transform: `translate3d(0, ${-nearEnd}px, 0)`, offset: 0.72, easing: "cubic-bezier(.08,.70,.14,1)" },
          { transform: `translate3d(0, ${-(target + overshoot)}px, 0)`, offset: 0.94, easing: "cubic-bezier(.12,.82,.18,1)" },
          { transform: `translate3d(0, ${-target}px, 0)`, offset: 1 },
        ],
        { duration, fill: "forwards" }
      );
      animation.finished
        .then(() => {
          reelWindow.classList.add("is-stopped");
          AudioFx.tick();
        })
        .catch(() => {});
      animations.push(animation);
    }

    gridEl.appendChild(layer);
    return { layer, animations };
  }

  async function reelSpinVisual(finalGrid, isFs) {
    gridEl.classList.add("is-spinning", "has-reel-layer");
    gridEl.classList.toggle("is-fs-spin", !!isFs);
    AudioFx.spin();

    const { layer, animations } = buildSmoothReelLayer(finalGrid, isFs);

    try {
      await Promise.allSettled(animations.map((animation) => animation.finished));
    } catch (_) {
      await sleep(state.turbo ? 1100 : 2200);
    }

    state.grid = finalGrid.map((col) => col.slice());
    paintGridInPlace(state.grid);

    layer.classList.add("is-settled");
    await sleep(state.turbo ? 95 : 150);
    layer.remove();

    gridEl.classList.remove("is-spinning", "has-reel-layer", "is-fs-spin");
    renderGrid();
  }

  function showFsSummary(total) {
    if (!fsSummary || !fsSummaryValue) return;
    fsSummaryValue.textContent = fmt(total);
    fsSummary.classList.add("is-show");
    fsSummary.setAttribute("aria-hidden", "false");
  }

  function hideFsSummary() {
    if (!fsSummary) return;
    fsSummary.classList.remove("is-show");
    fsSummary.setAttribute("aria-hidden", "true");
  }

  function getScatterCells(gridLike) {
    const out = [];
    const src = gridLike || state.grid;
    for (let c = 0; c < REELS; c++) {
      const col = src[c] || [];
      for (let r = 0; r < col.length; r++) {
        if (col[r] === "SCATTER") out.push([c, r]);
      }
    }
    return out;
  }

  async function showFreeSpinsIntro({ awarded, source = "scatter" }) {
    if (!fsIntro || !fsIntroBtn || !fsIntroCount || !fsIntroSub) return;

    const spins = Math.max(1, Number(awarded) || 10);
    fsIntroCount.innerHTML = `${fmt(spins)} <span>FREE SPINS</span>`;
    fsIntroSub.textContent =
      source === "buy"
        ? "FREE SPINS PURCHASED SUCCESSFULLY"
        : `3+ SCATTER TRIGGERED ${fmt(spins)} FREE SPINS`;

    fsIntro.classList.remove("is-enter");
    fsIntro.classList.add("is-show");
    fsIntro.setAttribute("aria-hidden", "false");

    AudioFx.scatter();

    await new Promise((resolve) => {
      const onStart = async () => {
        fsIntroBtn.removeEventListener("click", onStart);
        fsIntro.classList.add("is-enter");
        app.classList.add("is-fs-entering");
        AudioFx.fsStart();
        await sleep(state.turbo ? 520 : 980);
        fsIntro.classList.remove("is-show", "is-enter");
        fsIntro.setAttribute("aria-hidden", "true");
        app.classList.remove("is-fs-entering");
        resolve();
      };
      fsIntroBtn.addEventListener("click", onStart, { once: true });
    });
  }

  function pickScatterShowGrid(firstVisualGrid, cascades, finalGrid) {
    const candidates = [];
    if (Array.isArray(firstVisualGrid)) candidates.push(firstVisualGrid);
    (Array.isArray(cascades) ? cascades : []).forEach((step) => {
      const before = serverGridToClientGrid(step?.gridBefore, MAX_ROWS, REELS);
      const after = serverGridToClientGrid(step?.gridAfter, MAX_ROWS, REELS);
      candidates.push(before, after);
    });
    if (Array.isArray(finalGrid)) candidates.push(finalGrid);

    let best = Array.isArray(finalGrid) ? finalGrid : state.grid;
    let bestCount = -1;
    for (const g of candidates) {
      if (!Array.isArray(g)) continue;
      const ct = getScatterCells(g).length;
      if (ct > bestCount) {
        bestCount = ct;
        best = g;
      }
    }
    return best;
  }

  async function animateServerCascades(cascades, isFs) {
    const list = Array.isArray(cascades) ? cascades : [];
    let runningTotal = 0;

    if (!list.length) {
      state.lastSpinWin = 0;
      state.spinTotal = 0;
      syncUI();
      return runningTotal;
    }

    for (const step of list) {
      const before = serverGridToClientGrid(step?.gridBefore, MAX_ROWS, REELS);
      const after = serverGridToClientGrid(step?.gridAfter, MAX_ROWS, REELS);
      const stepWin = Math.max(0, Math.floor(Number(step?.win) || 0));
      const stepMultiplier = Math.max(1, Number(step?.multiplier) || state.cascadeMul || 1);

      state.grid = before.map((col) => col.slice());
      renderGrid();

      const removed = Array.isArray(step?.removed) ? step.removed : [];
      const keys = new Set(
        removed
          .filter((p) => Array.isArray(p) && p.length >= 2)
          .map((p) => `${Number(p[1])}-${Number(p[0])}`)
      );

      markWinners(keys, []);
      applyCascadeMultiplier(stepMultiplier);

      state.lastSpinWin = stepWin;
      runningTotal += stepWin;
      state.spinTotal = runningTotal;
      syncUI();

      if (stepWin > 0) {
        showWinPop(stepWin);
        AudioFx.win();
      }

      await sleep(state.turbo ? 210 : 300);
      await explodeWinners(keys);

      state.grid = after.map((col) => col.slice());
      renderGrid();
      gridEl
        .querySelectorAll(".qcCell:not(.qcCell--void)")
        .forEach((el) => {
          const r = Number(el.dataset.row || 0);
          el.style.setProperty("--dropDelay", `${Math.max(0, r) * (state.turbo ? 18 : 26)}ms`);
          el.classList.add("is-drop");
        });

      await sleep(state.turbo ? 260 : 420);
      clearAllMarks();
    }

    return runningTotal;
  }

  async function doSpin({ buyFs = false } = {}) {
    if (state.spinning) return;
    AudioFx.ensure();

    if (state.fsLeft <= 0) clampBet({ silent: true });

    if (!buyFs && state.fsLeft <= 0 && state.balance < state.bet) {
      showToast("Not enough chips");
      return;
    }

    lockControls(true);

    const wasFs = state.fsLeft > 0;

    state.lastSpinWin = 0;
    state.spinTotal = 0;
    setBaseMultiplier(wasFs);
    if (uiWays) uiWays.textContent = "—";
    syncUI();

    try {
      const payload = { bet: state.bet, buyFeature: !!buyFs };
      const r = await fetch("/api/games/QC_01/spin", {
        method: "POST",
        headers: { "Content-Type": "application/json", Accept: "application/json" },
        body: JSON.stringify(payload),
      });

      if (!r.ok) {
        let msg = "";
        try {
          const j = await r.json();
          msg = j?.message || j?.error || "";
        } catch (_) {
          try { msg = await r.text(); } catch (_) {}
        }
        throw new Error(msg || `Spin failed (${r.status})`);
      }

      const j = await r.json();

      const rows = Number(j?.rows) || 6;
      const cols = Number(j?.cols) || 5;
      const finalGrid = serverGridToClientGrid(j?.grid, rows, cols);
      const serverCascades = Array.isArray(j?.cascades) ? j.cascades : [];
      const firstVisualGrid = serverCascades.length
        ? serverGridToClientGrid(serverCascades[0]?.gridBefore, rows, cols)
        : finalGrid;

      await reelSpinVisual(firstVisualGrid, !!j?.inFreeSpins);

      const runningCascadeTotal = await animateServerCascades(serverCascades, !!j?.inFreeSpins);

      state.grid = finalGrid.map((col) => col.slice());
      renderGrid();

      const totalSpinWin = Math.max(0, Math.floor(Number(j?.totalWinThisSpin) || 0));
      const jackpotWin = Math.max(0, Math.floor(Number(j?.jackpotWin) || 0));

      if (!serverCascades.length) {
        state.lastSpinWin = totalSpinWin;
        state.spinTotal = totalSpinWin;
      } else {
        state.spinTotal = runningCascadeTotal;
        if (jackpotWin > 0) {
          state.spinTotal = totalSpinWin;
          showToast(`Jackpot +${fmt(jackpotWin)}`);
        } else if (runningCascadeTotal !== totalSpinWin) {
          state.spinTotal = totalSpinWin;
        }
      }

      if (wasFs) {
        state.fsTotal = clamp(state.fsTotal + totalSpinWin, 0, WIN_MAX);
      }

      state.fsLeft = Math.max(0, Number(j?.freeSpinsRemaining) || 0);
      state.pendingFs = false;

      if (!serverCascades.length) {
        const idleMul = wasFs || state.fsLeft > 0 ? 8 : 1;
        setMultiplier(idleMul);
      }

      const b = Number(j?.balanceAfter);
      if (Number.isFinite(b) && b >= 0) {
        state.balance = b;
        if (headerChipSpan) headerChipSpan.textContent = fmt(b);
        if (app) app.dataset.balance = String(b);
      }

      syncUI();

      const justEnteredFs = !wasFs && state.fsLeft > 0;
      if (justEnteredFs) {
        const scatterShowGrid = pickScatterShowGrid(firstVisualGrid, serverCascades, finalGrid);
        const scatterCells = getScatterCells(scatterShowGrid);
        state.grid = scatterShowGrid.map((col) => col.slice());
        renderGrid();
        markWinners(new Set(), scatterCells);
        setMultiplier(8);
        await sleep(state.turbo ? 180 : 380);
        await showFreeSpinsIntro({
          awarded: state.fsLeft,
          source: buyFs ? "buy" : "scatter",
        });
        clearAllMarks();
        state.grid = finalGrid.map((col) => col.slice());
        renderGrid();
        syncUI();
      }

      if (wasFs && state.fsLeft <= 0) {
        showToast("Free Spins ended");
        showFsSummary(state.fsTotal);
        state.fsTotal = 0;
      }
    } catch (e) {
      showToast(e?.message || "Spin failed");
    } finally {
      lockControls(false);
    }
  }

  function getAutoCount() {
    const n = Number.parseInt(String(autoCountInput?.value ?? "10"), 10);
    return clamp(Number.isFinite(n) ? n : 10, 1, 5000);
  }

  async function startAuto() {
    if (state.autoRunning) return;
    if (state.spinning) return;

    const count = getAutoCount();
    state.autoRunning = true;
    state.autoStopRequested = false;
    state.autoLeft = count;
    refreshAutoUI();

    showToast(`Auto: ${count} spins`);

    while (state.autoRunning && state.autoLeft > 0) {
      if (state.autoStopRequested) break;

      if (state.fsLeft <= 0 && state.balance < state.bet) {
        showToast("Not enough chips");
        break;
      }

      await doSpin();
      state.autoLeft = Math.max(0, state.autoLeft - 1);
      refreshAutoUI();
      await sleep(state.turbo ? 220 : 360);
    }

    state.autoRunning = false;
    state.autoStopRequested = false;
    state.autoLeft = 0;
    refreshAutoUI();
    lockControls(false);
  }

  function stopAuto() {
    if (!state.autoRunning) return;
    state.autoStopRequested = true;
    showToast("Auto stop requested");
    refreshAutoUI();
  }

  btnBetOk?.addEventListener("click", clampBet);
  betInput?.addEventListener("keydown", (e) => {
    if (e.key === "Enter") clampBet();
  });

  btnMinus?.addEventListener("click", () => {
    state.bet = normalizeBet(state.bet - 1);
    if (betInput) betInput.value = String(state.bet);
    syncUI();
    updatePaytable();
  });

  autoCountInput?.addEventListener("change", () => {
    const v = getAutoCount();
    autoCountInput.value = String(v);
  });

  btnAutoStart?.addEventListener("click", () => startAuto());
  btnAutoStop?.addEventListener("click", () => stopAuto());

  btnPlus?.addEventListener("click", () => {
    state.bet = normalizeBet(state.bet + 1);
    if (betInput) betInput.value = String(state.bet);
    syncUI();
    updatePaytable();
  });

  btnTurbo?.addEventListener("click", () => {
    state.turbo = !state.turbo;
    btnTurbo.style.borderColor = state.turbo ? "rgba(255,216,120,.55)" : "";
    showToast(state.turbo ? "Turbo ON" : "Turbo OFF");
  });

  btnSpin?.addEventListener("click", () => doSpin());

  btnBuyFs?.addEventListener("click", async () => {
    if (state.spinning || state.autoRunning) return;
    const price = Math.max(0, Number(state.bet) || 0) * 50;
    const ok = await showQcConfirm({
      badge: "BUY FEATURE",
      title: "Mua Free Spins",
      message: "Use chips to buy Free Spins now?",
      priceText: `${fmt(price)} CHIP`,
      okText: "BUY NOW"
    });
    if (!ok) return;
    await doSpin({ buyFs: true });
  });

  btnMenu?.addEventListener("click", () => openQcModal("pay"));
  btnQcModalClose?.addEventListener("click", closeQcModal);
  qcTabBtnPay?.addEventListener("click", () => setQcModalTab("pay"));
  qcTabBtnRules?.addEventListener("click", () => setQcModalTab("rules"));

  qcModal?.addEventListener("click", (e) => {
    if (e.target === qcModal) closeQcModal();
  });

  window.addEventListener("keydown", (e) => {
    if (e.key === "Escape" && qcModal?.classList.contains("is-open")) closeQcModal();
  });

  btnFsSummaryClose?.addEventListener("click", hideFsSummary);
  fsSummary?.addEventListener("click", (e) => {
    if (e.target === fsSummary) hideFsSummary();
  });

  state.bet = normalizeBet(betInput?.value ?? state.bet);
  if (betInput) betInput.value = String(state.bet);
  updatePaytable();

  refreshAutoUI();
  buildMulTrack();
  initGrid();
  renderGrid();
  setBaseMultiplier(false);
  bootBalance();
  loadRuleConfig();

  setTimeout(() => moveMulPill(state.cascadeMul), 50);
});