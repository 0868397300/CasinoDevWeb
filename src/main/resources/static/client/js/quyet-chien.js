/* Quyet Chien 3600 ways (Option A - front-end RNG)
   Reel rows: 6-6-5-5-4 => 3600 ways
   Normal spin starts x1. FreeSpins start x8.
*/

document.addEventListener("DOMContentLoaded", () => {
  // Trang QC chạy trong layout chung -> gắn class để site.css tối ưu không scroll
  document.body.classList.add("page-qc");
  const mainEl = document.querySelector("body.app-body > main");
  if (mainEl) mainEl.classList.add("main-qc");

  // ===== helpers =====
  const $ = (sel) => document.querySelector(sel);
  const fmt = (n) => (Number(n) || 0).toLocaleString("vi-VN");
  const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
  const clamp = (n, a, b) => Math.max(a, Math.min(b, n));

  // ===== UI refs =====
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

  // Auto
  const autoCountInput = $("#qcAutoCount");
  const btnAutoStart = $("#qcAutoStart");
  const btnAutoStop = $("#qcAutoStop");

  const mulTrack = $("#mulTrack");
  const mulCenter = $("#mulCenter");

  const fsSummary = $("#fsSummary");
  const fsSummaryValue = $("#fsSummaryValue");
  const btnFsSummaryClose = $("#btnFsSummaryClose");

  // Modal: Paytable + Rules
  const qcModal = $("#qcModal");
  const btnQcModalClose = $("#btnQcModalClose");
  const qcTabBtnPay = $("#qcTabBtnPay");
  const qcTabBtnRules = $("#qcTabBtnRules");
  const qcTabPay = $("#qcTabPay");
  const qcTabRules = $("#qcTabRules");

  if (!app || !gridEl) return;

  // ===== audio (tiny webaudio synth) =====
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

  // ===== game config =====
  const REELS = 5;
  const REEL_ROWS = [6, 6, 5, 5, 4]; // 3600 ways
  const MAX_ROWS = Math.max(...REEL_ROWS); // 6
  const MULTS = [1, 2, 4, 8, 16, 32, 64, 128, 256, 512, 1024];

  // nhiều item hơn để giảm trùng -> giảm nổ
  const SYMBOLS = [
    { id: "A", label: "A", weight: 16, cls: "sym--A" },
    { id: "K", label: "K", weight: 16, cls: "sym--K" },
    { id: "Q", label: "Q", weight: 16, cls: "sym--Q" },
    { id: "J", label: "J", weight: 16, cls: "sym--J" },

    { id: "HAT", label: "🎩", weight: 10, cls: "sym--HAT" },
    { id: "GUN", label: "🔫", weight: 10, cls: "sym--GUN" },
    { id: "BANDIT", label: "🤠", weight: 10, cls: "sym--BANDIT" },
    { id: "GOLD", label: "🪙", weight: 10, cls: "sym--GOLD" },

    { id: "CACTUS", label: "🌵", weight: 10, cls: "sym--CACTUS" },
    { id: "WHISKEY", label: "🥃", weight: 10, cls: "sym--WHISKEY" },
    { id: "HORSE", label: "🐎", weight: 10, cls: "sym--HORSE" },
    { id: "GEM", label: "💎", weight: 10, cls: "sym--GEM" },

    { id: "WILD", label: "★", weight: 2, cls: "sym--WILD" },
    { id: "SCATTER", label: "✦", weight: 1, cls: "sym--SCATTER" },
  ];

  // Paytable (bắt chước logic của Đường Mạt Chượt):
  // - Mốc trả thưởng là số nguyên (3/4/5).
  // - Tiền trả cho 1 ways = bet * mốc / 200.
  // - Tổng thắng = (ways × bet × mốc) / 200 × multiplier.
  // - Nếu tổng số biểu tượng tham gia thắng > 5: mỗi biểu tượng dư nhân thêm x2.
  const PAY_DIV = 200;
  const PAY = {
    // Low
    A: { 3: 10, 4: 20, 5: 40 },
    K: { 3: 20, 4: 40, 5: 80 },
    Q: { 3: 10, 4: 20, 5: 40 },
    J: { 3: 8, 4: 16, 5: 32 },

    // Mid
    HAT: { 3: 12, 4: 24, 5: 48 },
    GUN: { 3: 12, 4: 28, 5: 56 },
    BANDIT: { 3: 15, 4: 30, 5: 60 },
    GOLD: { 3: 18, 4: 36, 5: 72 },
    CACTUS: { 3: 12, 4: 24, 5: 48 },
    WHISKEY: { 3: 12, 4: 28, 5: 56 },
    HORSE: { 3: 15, 4: 30, 5: 60 },
    GEM: { 3: 25, 4: 50, 5: 100 },

    // High
    WILD: { 3: 30, 4: 80, 5: 160 },
  };

  const WIN_MAX = 40_000_000;

  const SCATTER_TRIGGER = 3;
  const FS_AWARD = 12;

  const state = {
    // will be bootstrapped from server (Thymeleaf data-balance) and/or /api/me
    balance: 0,
    bet: 1000,
    turbo: false,
    spinning: false,

    // display
    lastSpinWin: 0, // "THẮNG" (1 lượt)
    spinTotal: 0, // "TỔNG THẮNG" normal: = lastSpinWin ; FS: = fsTotal
    fsTotal: 0, // tổng thắng trong chuỗi FS

    // mode
    fsLeft: 0,
    pendingFs: false,

    // multipliers
    baseMul: 1,
    cascadeMul: 1,

    // grid: per reel array length REEL_ROWS[c]
    grid: [],

    // auto
    autoRunning: false,
    autoLeft: 0,
    autoStopRequested: false,
  };

  // ===== bootstrap balance =====
  // Priority: Thymeleaf data-balance -> /api/me -> fallback demo balance
  const parseDigits = (s) => {
    const v = String(s ?? "").replace(/[^0-9]/g, "");
    return v ? Number(v) : NaN;
  };

  const headerChipSpan = document.querySelector(".app-header .badge.text-bg-success span");

  async function bootBalance() {
    // 1) from rendered page
    const ds = Number(app?.dataset?.balance);
    if (Number.isFinite(ds) && ds >= 0) state.balance = ds;

    // 2) if header shows chip, use it as immediate fallback (in case template didn't set data)
    if ((!Number.isFinite(state.balance) || state.balance === 0) && headerChipSpan) {
      const hv = parseDigits(headerChipSpan.textContent);
      if (Number.isFinite(hv) && hv > 0) state.balance = hv;
    }

    // 3) final fallback
    if (!Number.isFinite(state.balance) || state.balance < 0) {
      state.balance = 0;
    }

    // paint ASAP
    syncUI();

    // 4) refresh from API (source of truth)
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
    } catch (_) {
      // ignore
    }
  }

  // ===== server settlement (wallet + SQL audit) =====
  async function settleSpin({ bet, totalWin, inFreeSpins, buyFeature, clientSpinId }) {
    const payload = {
      bet: Number(bet) || 0,
      totalWin: Math.max(0, Math.floor(Number(totalWin) || 0)),
      inFreeSpins: !!inFreeSpins,
      buyFeature: !!buyFeature,
      clientSpinId: String(clientSpinId || ""),
    };

    const r = await fetch("/api/games/QC_01/settle", {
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
        try {
          msg = await r.text();
        } catch (_) {
          msg = "";
        }
      }
      throw new Error(msg || `Settle failed (${r.status})`);
    }
    const j = await r.json();
    const b = Number(j?.balanceAfter);
    if (Number.isFinite(b) && b >= 0) {
      state.balance = b;
      // keep header badge in-sync (green chip in top-right)
      if (headerChipSpan) headerChipSpan.textContent = fmt(b);
      if (app) app.dataset.balance = String(b);
    }
    return j;
  }

  // ===== random bag =====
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

  // ===== multiplier bar =====
  const tickEls = new Map();

  function buildMulTrack() {
    if (!mulTrack) return;
    mulTrack.innerHTML = "";
    tickEls.clear();
    MULTS.forEach((m) => {
      const el = document.createElement("div");
      el.className = "qcMulTick";
      el.textContent = `x${m}`;
      el.dataset.mul = String(m);
      mulTrack.appendChild(el);
      tickEls.set(m, el);
    });
  }

  function moveMulPill(mul) {
    if (!mulCenter || !mulTrack) return;
    const tick = tickEls.get(mul) || tickEls.get(1);
    if (!tick) return;

    // active dim/bright
    mulTrack.querySelectorAll(".qcMulTick").forEach((t) => {
      const v = Number(t.dataset.mul);
      t.classList.toggle("is-past", v <= mul);
      t.classList.toggle("is-active", v === mul);
    });

    // position pill by tick center
    const trackBox = mulTrack.getBoundingClientRect();
    const tickBox = tick.getBoundingClientRect();
    const pillBox = mulCenter.getBoundingClientRect();

    const targetCenterX = tickBox.left - trackBox.left + tickBox.width / 2;
    const x = targetCenterX - pillBox.width / 2;

    mulCenter.style.transform = `translateX(${x}px) translateY(-50%)`;
  }

  function setMultiplier(mul) {
    state.cascadeMul = mul;
    uiMul.textContent = String(mul);
    moveMulPill(mul);
  }

  function setBaseMultiplier(isFs) {
    state.baseMul = isFs ? 8 : 1;
    setMultiplier(state.baseMul);
  }

  function advanceMultiplier() {
    const next = clamp(state.cascadeMul * 2, 1, 1024);
    if (next !== state.cascadeMul) {
      setMultiplier(next);
      AudioFx.mulUp();
    }
  }

  // ===== grid =====
  function initGrid() {
    state.grid = Array.from({ length: REELS }, (_, c) =>
      Array.from({ length: REEL_ROWS[c] }, () => randSymbol())
    );
  }

  function cellKey(c, r) {
    return `${c}-${r}`;
  }

  function renderGrid(shadowGrid = null) {
    const g = shadowGrid || state.grid;
    gridEl.innerHTML = "";

    // ô "đệm" cho các cột có ít hàng hơn (chỉ để UI không bị trống)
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
          // fill pad cell with a dim symbol (not counted in ways)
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

  // ===== ui helpers =====
  function showToast(text) {
    if (!toast) return;
    toast.textContent = text;
    toast.classList.add("is-show");
    clearTimeout(showToast._t);
    showToast._t = setTimeout(() => toast.classList.remove("is-show"), 1200);
  }

  // ===== Paytable (UI giống slots-mj: tự cập nhật theo bet) =====
  function updatePaytable() {
    const bet = state.bet;
    const betEl = document.getElementById("qcPtBet");
    if (betEl) betEl.textContent = fmt(bet);

    document.querySelectorAll(".qcPtItem").forEach((row) => {
      const sym = row.dataset.sym;
      const pay = PAY[sym];
      if (!pay) return;
      row.querySelectorAll(".qcPtV").forEach((v) => {
        const len = Number(v.dataset.len);
        const coef = pay[len] || 0;
        const perWay = Math.floor((bet * coef) / PAY_DIV);
        v.textContent = fmt(perWay);
      });
    });
  }

  function openQcModal(tab = "pay") {
    if (!qcModal) return;
    qcModal.classList.add("is-open");
    qcModal.setAttribute("aria-hidden", "false");
    setQcModalTab(tab);
    updatePaytable();
  }

  function closeQcModal() {
    if (!qcModal) return;
    qcModal.classList.remove("is-open");
    qcModal.setAttribute("aria-hidden", "true");
  }

  function setQcModalTab(tab) {
    const isPay = tab === "pay";
    qcTabPay?.classList.toggle("qcTab--active", isPay);
    qcTabRules?.classList.toggle("qcTab--active", !isPay);
    qcTabBtnPay?.classList.toggle("is-active", isPay);
    qcTabBtnRules?.classList.toggle("is-active", !isPay);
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
    uiMode.textContent = isFs ? "FREE SPINS" : "NORMAL";
    // FS label shows remaining; multiplier starts x8 in FS
    uiFs.textContent = isFs ? `${state.fsLeft} • x8` : `0 • x8`;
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

    const lockBet = hardLock || state.fsLeft > 0;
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
    if (btnAutoStop) btnAutoStop.textContent = state.autoRunning ? `■ DỪNG (${state.autoLeft})` : "■ DỪNG";
  }

  function normalizeBet(raw) {
    let b = Number(raw);
    if (!Number.isFinite(b)) b = 2000;
    // match Đường Mạt Chượt: bet hợp lệ 400 → 40,000,000 và bước 400
    b = Math.max(400, Math.min(40_000_000, Math.floor(b / 400) * 400));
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

  // ===== wins (ways) =====
  function computeWaysAndWinners() {
    const winners = new Set();
    let spinWin = 0;
    let waysText = "—";

    const scatterCells = [];
    for (let c = 0; c < REELS; c++) {
      for (let r = 0; r < REEL_ROWS[c]; r++) {
        if (state.grid[c][r] === "SCATTER") scatterCells.push([c, r]);
      }
    }

    // mark scatters for FX
    scatterCells.forEach(([c, r]) => winners.add(cellKey(c, r)));

    for (const sym of Object.keys(PAY)) {
      const counts = [];
      for (let c = 0; c < REELS; c++) {
        let ct = 0;
        for (let r = 0; r < REEL_ROWS[c]; r++) {
          const v = state.grid[c][r];
          if (v === sym || v === "WILD") ct++;
        }
        counts.push(ct);
      }

      // longest prefix from reel 0
      let len = 0;
      for (let c = 0; c < REELS; c++) {
        if (counts[c] > 0) len++;
        else break;
      }

      if (len >= 3) {
        let useLen = Math.min(len, 5);
        while (useLen >= 3 && !PAY[sym][useLen]) useLen--;
        if (useLen >= 3) {
          const ways = counts.slice(0, useLen).reduce((a, b) => a * b, 1);
          waysText = `${sym}: ${fmt(ways)} ways @${useLen}R`;

          const coef = PAY[sym][useLen];

          // Extra rule: nếu tổng số biểu tượng ăn > 5 thì mỗi biểu tượng vượt quá 5 nhân thêm x2
          // (cap để không nổ quá vô lý)
          const totalHits = counts.slice(0, useLen).reduce((a, b) => a + b, 0);
          const extra = Math.max(0, totalHits - 5);
          // Không cap theo yêu cầu, nhưng để tránh số quá lớn do ways đã nhân rất mạnh,
          // ta cap mềm ở x4096. (win cuối vẫn bị clamp ở WIN_MAX)
          const extraFactor = Math.pow(2, Math.min(extra, 12)); // max x4096

          // win = (ways * bet * coef)/200 * multiplier
          const gain = ((ways * coef * state.bet) / PAY_DIV) * state.cascadeMul * extraFactor;
          spinWin += gain;

          // mark winners cells
          for (let c = 0; c < useLen; c++) {
            for (let r = 0; r < REEL_ROWS[c]; r++) {
              const v = state.grid[c][r];
              if (v === sym || v === "WILD") winners.add(cellKey(c, r));
            }
          }
        }
      }
    }

    // chuẩn hóa kết quả: số nguyên + clamp max
    spinWin = Math.floor(spinWin);
    spinWin = clamp(spinWin, 0, WIN_MAX);

    return {
      spinWin,
      winners,
      scatterCount: scatterCells.length,
      scatterCells,
      waysText,
    };
  }

  // ===== visual marks =====
  function clearAllMarks() {
    gridEl.querySelectorAll(".qcCell").forEach((el) => {
      el.classList.remove("is-win", "is-explode", "is-drop", "is-scatterFx");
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
      if (state.grid[c][r] === "SCATTER") return; // scatter explode only at trigger
      cells.push([c, r, el]);
    });

    for (const [, , el] of cells) el.classList.add("is-explode");
    AudioFx.explode();
    await sleep(state.turbo ? 120 : 220);

    for (const [c, r] of cells) state.grid[c][r] = null;
  }

  async function cascadeDrop() {
    for (let c = 0; c < REELS; c++) {
      const rows = REEL_ROWS[c];
      const col = state.grid[c].slice(0, rows);
      const kept = col.filter((v) => v !== null);
      const missing = rows - kept.length;
      const filled = Array.from({ length: missing }, () => randSymbol()).concat(kept);
      state.grid[c] = filled;
    }

    renderGrid();
    gridEl
      .querySelectorAll(".qcCell:not(.qcCell--void)")
      .forEach((el) => el.classList.add("is-drop"));
    await sleep(state.turbo ? 90 : 150);
  }

  // ===== reel spin visual (scroll-like) =====
  async function reelSpinVisual(finalGrid, isFs) {
    gridEl.classList.add("is-spinning");
    gridEl.classList.toggle("is-fs-spin", !!isFs);
    AudioFx.spin();

    // start from current grid
    const shadow = state.grid.map((col) => col.slice());

    const duration = state.turbo ? (isFs ? 520 : 420) : (isFs ? 980 : 760);
    const start = performance.now();

    const reelStopDelay = state.turbo ? 70 : 120;

    // each reel stops later
    const stopAt = Array.from({ length: REELS }, (_, c) => start + duration + c * reelStopDelay);

    while (true) {
      const now = performance.now();
      let allStopped = true;

      for (let c = 0; c < REELS; c++) {
        const rows = REEL_ROWS[c];
        if (now < stopAt[c]) {
          allStopped = false;
          // scroll: shift down by 1, new random at top
          shadow[c] = [randSymbol(), ...shadow[c].slice(0, rows - 1)];
          if (Math.random() < 0.25) AudioFx.tick();
        } else {
          // after stop: gently settle to final by copying
          shadow[c] = finalGrid[c].slice();
        }
      }

      renderGrid(shadow);

      if (allStopped) break;
      await sleep(state.turbo ? 28 : 42);
    }

    gridEl.classList.remove("is-spinning");
    gridEl.classList.remove("is-fs-spin");
    // commit final
    state.grid = finalGrid.map((col) => col.slice());
    renderGrid();
  }

  // ===== FS summary =====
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

  // ===== FS trigger =====
  function triggerFreeSpins() {
    state.fsLeft += FS_AWARD;
    state.fsTotal = 0;
    showToast(`Kích hoạt FreeSpins +${FS_AWARD}`);
    AudioFx.fsStart();
    setModeUI();
    // FS starts x8 for the first FS spin (next spin)
  }

  // ===== main flow =====
  async function doSpin({ buyFs = false } = {}) {
    if (state.spinning) return;
    AudioFx.ensure();

    // Nếu user gõ bet nhưng chưa bấm ✓, vẫn phải lấy bet mới.
    // (Trong Free Spins thì bet bị khóa nên không tự clamp theo input.)
    if (state.fsLeft <= 0) clampBet({ silent: true });

    const clientSpinId = (globalThis.crypto?.randomUUID?.() || `${Date.now()}-${Math.random()}`);

    if (buyFs) {
      const cost = state.bet * 75;
      if (state.balance < cost) {
        showToast("Không đủ chip để mua FS");
        return;
      }
      // debit on server (update wallet.wallet) then start FS locally for the UI
      try {
        await settleSpin({
          bet: state.bet,
          totalWin: 0,
          inFreeSpins: false,
          buyFeature: true,
          clientSpinId,
        });
      } catch (e) {
        showToast(e?.message || "Lỗi cập nhật ví");
        return;
      }
      triggerFreeSpins();
      syncUI();
      return;
    }

    // pre-check client side (server will re-check)
    if (state.fsLeft <= 0 && state.balance < state.bet) {
      showToast("Không đủ chip");
      return;
    }

    lockControls(true);

    // reset per spin
    state.lastSpinWin = 0;

    const isFs = state.fsLeft > 0;

    // total display:
    // - normal: total = current spin total
    // - FS: total = fsTotal (cộng dồn)
    if (!isFs) state.spinTotal = 0;
    else state.spinTotal = state.fsTotal;

    // reset multiplier for this spin
    setBaseMultiplier(isFs);

    uiWays.textContent = "—";
    syncUI();

    // final outcome for this spin
    const finalGrid = Array.from({ length: REELS }, (_, c) =>
      Array.from({ length: REEL_ROWS[c] }, () => randSymbol())
    );

    // visual spin
    await reelSpinVisual(finalGrid, isFs);

    // cascade loop
    const maxSteps = isFs ? 9 : 6;
    let totalGainThisSpin = 0;

    for (let step = 1; step <= maxSteps; step++) {
      const { spinWin, winners, scatterCount, scatterCells, waysText } = computeWaysAndWinners();
      uiWays.textContent = waysText;

      // scatter trigger (harder because weight low)
      if (scatterCount >= SCATTER_TRIGGER && state.fsLeft <= 0 && !state.pendingFs) {
        state.pendingFs = true;
        markWinners(winners, scatterCells);
        flashOverlay();
        showToast(`SCATTER x${scatterCount} → FreeSpins`);
        AudioFx.scatter();
        await sleep(state.turbo ? 180 : 320);

        // explode scatters (visual)
        for (const [c, r] of scatterCells) {
          const el = getCellEl(c, r);
          if (el) el.classList.add("is-explode");
          state.grid[c][r] = null;
        }
        await sleep(state.turbo ? 120 : 220);
        await cascadeDrop();
      }

      if (spinWin <= 0) {
        break;
      }

      const gain = Math.max(0, spinWin);

      // cộng dồn nhưng vẫn giữ max theo yêu cầu
      totalGainThisSpin = clamp(totalGainThisSpin + gain, 0, WIN_MAX);
      state.lastSpinWin = clamp(state.lastSpinWin + gain, 0, WIN_MAX);

      if (isFs) {
        state.fsTotal = clamp(state.fsTotal + gain, 0, WIN_MAX);
        state.spinTotal = state.fsTotal;
      } else {
        state.spinTotal = totalGainThisSpin;
      }

      markWinners(winners, scatterCells);
      flashOverlay();
      AudioFx.win();
      showWinPop(gain);

      // update numbers
      if (uiWin) uiWin.textContent = fmt(state.lastSpinWin);
      if (uiWinTotal) uiWinTotal.textContent = fmt(state.spinTotal);

      await sleep(state.turbo ? 120 : 220);

      // explode + drop
      await explodeWinners(winners);
      await cascadeDrop();

      // if next step still continues, advance multiplier (x1->x2->x4...)
      // FS starts x8 then x16...
      advanceMultiplier();

      await sleep(state.turbo ? 60 : 110);
    }

    // settle wallet on server (debit bet if not FS, credit totalWin)
    try {
      await settleSpin({
        bet: state.bet,
        totalWin: Math.floor(totalGainThisSpin),
        inFreeSpins: isFs,
        buyFeature: false,
        clientSpinId,
      });
    } catch (e) {
      showToast(e?.message || "Lỗi cập nhật ví");
    }

    // consume FS
    if (isFs) {
      state.fsLeft--;
      if (state.fsLeft <= 0) {
        // FS finished => show summary and reset
        showToast("Kết thúc FreeSpins");
        showFsSummary(state.fsTotal);
        // reset fs total AFTER showing (still visible on panel)
        // next normal spin starts x1
        state.fsTotal = 0;
        state.spinTotal = totalGainThisSpin; // show last spin total on HUD (optional)
        setBaseMultiplier(false);
      }
    }

    // pending FS from scatter
    if (state.pendingFs && state.fsLeft <= 0) {
      state.pendingFs = false;
      triggerFreeSpins();
    }

    // reset multiplier for next spin base
    setBaseMultiplier(state.fsLeft > 0);

    syncUI();
    lockControls(false);
  }

  // ===== auto spin (giống Slots MJ) =====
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

    showToast(`Auto: ${count} lượt`);

    while (state.autoRunning && state.autoLeft > 0) {
      if (state.autoStopRequested) break;

      // không đủ tiền ở base game -> dừng
      if (state.fsLeft <= 0 && state.balance < state.bet) {
        showToast("Không đủ chip");
        break;
      }

      await doSpin();
      state.autoLeft = Math.max(0, state.autoLeft - 1);
      refreshAutoUI();

      // nghỉ nhẹ giữa các lượt để UI kịp render
      await sleep(state.turbo ? 60 : 140);
    }

    state.autoRunning = false;
    state.autoStopRequested = false;
    state.autoLeft = 0;
    refreshAutoUI();
  }

  function stopAuto() {
    if (!state.autoRunning) return;
    state.autoStopRequested = true;
    showToast("Đã yêu cầu dừng Auto");
    refreshAutoUI();
  }

  // ===== events =====
  btnBetOk?.addEventListener("click", clampBet);
  betInput?.addEventListener("keydown", (e) => {
    if (e.key === "Enter") clampBet();
  });

  btnMinus?.addEventListener("click", () => {
    state.bet = normalizeBet(state.bet - 400);
    if (betInput) betInput.value = String(state.bet);
    syncUI();
    updatePaytable();
  });

  // Auto
  autoCountInput?.addEventListener("change", () => {
    const v = getAutoCount();
    autoCountInput.value = String(v);
  });
  btnAutoStart?.addEventListener("click", () => startAuto());
  btnAutoStop?.addEventListener("click", () => stopAuto());

  btnPlus?.addEventListener("click", () => {
    state.bet = normalizeBet(state.bet + 400);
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
  btnBuyFs?.addEventListener("click", () => doSpin({ buyFs: true }));

  // modal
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

  // ===== boot =====
  // Đồng bộ state.bet với input (tránh trường hợp UI hiển thị 2000 nhưng state vẫn 1000)
  state.bet = normalizeBet(betInput?.value ?? state.bet);
  if (betInput) betInput.value = String(state.bet);
  updatePaytable();

  refreshAutoUI();

  buildMulTrack();
  initGrid();
  renderGrid();
  setBaseMultiplier(false);
  // syncUI will be called by bootBalance()
  bootBalance();

  // move pill again after layout fonts load
  setTimeout(() => moveMulPill(state.cascadeMul), 50);
});
