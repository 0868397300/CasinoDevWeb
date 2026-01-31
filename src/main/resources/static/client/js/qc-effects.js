// ===== qc-effects.js =====
(() => {
  const grid = document.querySelector("#qcGrid");
  if (!grid) return;

  const cells = () => [...grid.querySelectorAll(".qccell")];

  // HUD optional (nếu bạn có)
  const elWin = document.querySelector("#qcWinValue"); // <span id="qcWinValue">0</span>
  const elRound = (() => {
    let x = grid.querySelector(".qc-round");
    if (!x) {
      x = document.createElement("div");
      x.className = "qc-round";
      x.textContent = "ROUND 0";
      grid.appendChild(x);
    }
    return x;
  })();

  const SYMBOLS = [
    { k: "A", t: "A", r: "common", w: 1 },
    { k: "K", t: "K", r: "common", w: 1 },
    { k: "Q", t: "Q", r: "common", w: 1 },
    { k: "J", t: "J", r: "common", w: 1 },
    { k: "HAT", t: "🎩", r: "rare", w: 0.8 },
    { k: "GUN", t: "🔫", r: "epic", w: 0.6 },
    { k: "GOLD", t: "🪙", r: "legend", w: 0.35 },
    { k: "SC", t: "⭐", r: "legend", w: 0.25 }, // scatter
  ];

  const sleep = (ms) => new Promise(r => setTimeout(r, ms));

  function pickSymbol(mode = "normal") {
    // scatter mode tăng nhẹ tỉ lệ SC để dễ test (bạn chỉnh lại)
    const pool = SYMBOLS.map(s => ({
      ...s,
      w: mode === "scatter" && s.k === "SC" ? s.w * 1.6 : s.w
    }));

    const sum = pool.reduce((a, b) => a + b.w, 0);
    let x = Math.random() * sum;
    for (const s of pool) {
      x -= s.w;
      if (x <= 0) return s;
    }
    return pool[0];
  }

  function setCell(cell, sym) {
    cell.dataset.symbol = sym.k;
    cell.dataset.r = sym.r;
    cell.textContent = sym.t;
  }

  // random “chạy chữ” khi đang quay
  function tickShuffle(mode) {
    for (const c of cells()) setCell(c, pickSymbol(mode));
  }

  function setSpinning(on) {
    for (const c of cells()) c.classList.toggle("is-spinning", on);
  }

  function spawnMoneyBurst(amount, anchorEl) {
    const rect = anchorEl.getBoundingClientRect();
    const float = document.createElement("div");
    float.className = "qc-float";
    float.textContent = `+${amount.toLocaleString()}`;
    float.style.setProperty("--x", `${rect.left + rect.width / 2}px`);
    float.style.setProperty("--y", `${rect.top + rect.height / 2}px`);
    float.style.setProperty("--dx", `${(Math.random() * 80 - 40).toFixed(0)}px`);
    document.body.appendChild(float);
    requestAnimationFrame(() => float.classList.add("is-go"));
    float.addEventListener("animationend", () => float.remove(), { once: true });
  }

  function animateCounter(toValue, ms = 450) {
    if (!elWin) return;
    const from = Number(elWin.dataset.v || "0");
    elWin.dataset.v = String(toValue);

    const t0 = performance.now();
    const step = (t) => {
      const p = Math.min(1, (t - t0) / ms);
      const v = Math.floor(from + (toValue - from) * (1 - Math.pow(1 - p, 3)));
      elWin.textContent = v.toLocaleString();
      if (p < 1) requestAnimationFrame(step);
    };
    requestAnimationFrame(step);
  }

  // ====== WIN LOGIC (demo) ======
  // Bạn thay bằng logic thật: ways, line, cluster...
  // Demo: thắng nếu có >=4 ô giống nhau bất kỳ
  function findWinsDemo() {
    const cs = cells();
    const map = new Map();
    cs.forEach((c, i) => {
      const k = c.dataset.symbol;
      if (!map.has(k)) map.set(k, []);
      map.get(k).push(i);
    });

    const wins = [];
    for (const [k, idx] of map.entries()) {
      if (k === "SC") continue; // scatter xử lý riêng
      if (idx.length >= 4) wins.push({ symbol: k, idx });
    }
    return wins;
  }

  function countScatter() {
    return cells().filter(c => c.dataset.symbol === "SC").length;
  }

  async function explodeIndices(indices) {
    // highlight trước
    indices.forEach(i => cells()[i].classList.add("is-win"));
    await sleep(220);

    // “nổ bài bảng”
    indices.forEach((i, n) => {
      const c = cells()[i];
      setTimeout(() => c.classList.add("is-exploding"), n * 22);
    });
    await sleep(320);

    // thay item mới + drop in
    indices.forEach((i, n) => {
      const c = cells()[i];
      c.classList.remove("is-win", "is-exploding");
      setCell(c, pickSymbol("normal"));
      c.classList.add("is-dropping");
      setTimeout(() => c.classList.remove("is-dropping"), 260);
    });
    await sleep(260);
  }

  async function cascadeLoop(baseWin = 0) {
    let round = 0;
    let total = baseWin;

    while (true) {
      const wins = findWinsDemo();
      if (!wins.length) break;

      round++;
      elRound.textContent = `ROUND ${round}`;
      // mỗi lượt nổ tăng kịch tính: nháy + tiền theo “đợt”
      for (const w of wins) {
        const amount = 1000 * w.idx.length; // demo payout
        total += amount;

        // tiền bắn theo đợt: bắn 2-3 nhịp
        const anchor = cells()[w.idx[0]];
        spawnMoneyBurst(Math.floor(amount * 0.35), anchor);
        await sleep(90);
        spawnMoneyBurst(Math.floor(amount * 0.35), anchor);
        await sleep(90);
        spawnMoneyBurst(Math.floor(amount * 0.30), anchor);

        animateCounter(total, 380);
        await explodeIndices(w.idx);
      }

      await sleep(120);
    }

    if (round === 0) elRound.textContent = `ROUND 0`;
    return total;
  }

  async function spin(mode = "normal") {
    if (grid.dataset.lock === "1") return;
    grid.dataset.lock = "1";

    // scatter mode khác rõ
    grid.classList.toggle("is-scatter", mode === "scatter");

    // spin phase
    setSpinning(true);
    const spinMs = mode === "scatter" ? 1650 : 1050;
    const tickMs = mode === "scatter" ? 90 : 70;

    const t0 = performance.now();
    while (performance.now() - t0 < spinMs) {
      tickShuffle(mode);
      await sleep(tickMs);
    }
    setSpinning(false);

    // reveal result (demo: set final board)
    // Thực tế: bạn set theo kết quả server trả về.
    for (const c of cells()) setCell(c, pickSymbol(mode));

    // scatter trigger
    const sc = countScatter();
    if (sc >= 3) {
      // scatter win feel khác
      grid.classList.add("is-scatter");
      // “scatter quay riêng” = thêm 1 nhịp rung/chớp rồi mới cascade
      await sleep(180);
      // demo bonus
      const bonus = sc * 5000;
      spawnMoneyBurst(bonus, cells().find(c => c.dataset.symbol === "SC") || cells()[0]);
      animateCounter((Number(elWin?.dataset.v || 0) + bonus), 520);
      await sleep(250);
    }

    // cascade
    const current = Number(elWin?.dataset.v || 0);
    const total = await cascadeLoop(current);
    animateCounter(total, 420);

    // reset mode highlight
    await sleep(120);
    grid.classList.remove("is-scatter");

    grid.dataset.lock = "0";
  }

  // ====== Bind buttons ======
  // Bạn gắn id cho nút SPIN / BUY FS tùy trang bạn
  const btnSpin = document.querySelector("#qcSpinBtn");
  const btnFs = document.querySelector("#qcBuyFsBtn");

  if (btnSpin) btnSpin.addEventListener("click", () => spin("normal"));
  if (btnFs) btnFs.addEventListener("click", () => spin("scatter"));

  // nếu chưa có nút id thì vẫn cho test: click grid để quay
  grid.addEventListener("dblclick", () => spin("normal"));
})();