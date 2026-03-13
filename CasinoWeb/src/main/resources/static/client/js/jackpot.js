(function () {
  // QQ-like feel:
  // - Pull real values from /api/jackpots periodically
  // - Between pulls, keep numbers "alive" by gently ticking toward a target
  //   (never drifting far from the last server value)

  const fmt = (n) => {
    try {
      return Number(n || 0).toLocaleString('en-US');
    } catch (e) {
      return String(n || 0);
    }
  };

  function readNumberFromText(el) {
    const text = (el?.textContent || '').replace(/,/g, '').trim();
    const n = Number(text);
    return Number.isFinite(n) ? n : 0;
  }

  function setNumberText(el, value) {
    if (!el) return;
    el.textContent = fmt(Math.max(0, Math.round(Number(value || 0))));
  }

  function animateNumber(el, from, to, durationMs) {
    if (!el) return;
    from = Number(from || 0);
    to = Number(to || 0);
    const start = performance.now();
    const diff = to - from;
    const dur = Math.max(240, Number(durationMs || 850));

    function tick(now) {
      const t = Math.min(1, (now - start) / dur);
      // easeOutCubic
      const eased = 1 - Math.pow(1 - t, 3);
      const val = Math.round(from + diff * eased);
      setNumberText(el, val);
      if (t < 1) requestAnimationFrame(tick);
    }
    requestAnimationFrame(tick);
  }

  // ---- State (per element) ----
  const state = new Map();
  const getState = (key, init) => {
    if (!state.has(key)) state.set(key, init);
    return state.get(key);
  };

  function getTotalEl() {
    // current template uses #jackpotTotalValue and inner span.jt-number
    const box = document.getElementById('jackpotTotalValue');
    if (!box) return null;
    return box.querySelector('.jt-number') || box;
  }

  function getItemEls() {
    // current template marks numbers with .jackpot-item__value
    return Array.from(document.querySelectorAll('.jackpot-item__value'));
  }

  function upsertTarget(el, nextServerValue) {
    const key = el;
    const s = getState(key, {
      server: 0,
      target: 0,
      current: 0,
      lastSyncAt: 0,
    });

    const cur = readNumberFromText(el);
    const next = Number(nextServerValue || 0);
    s.server = next;
    s.target = next;
    s.current = cur;
    s.lastSyncAt = Date.now();
    state.set(key, s);
  }

  function tickAlive() {
    // Keep values moving slightly (QQ-style) but stay close to the last server value.
    const now = Date.now();
    for (const [el, s] of state.entries()) {
      if (!document.body.contains(el)) {
        state.delete(el);
        continue;
      }

      const ageMs = now - (s.lastSyncAt || now);
      const cur = readNumberFromText(el);

      // If we reached the server value and data is "static", add a tiny oscillation window.
      // Window is very small to avoid misleading numbers; it re-snaps on the next API sync.
      const maxDrift = Math.max(10, Math.floor((s.server || 0) * 0.00008)); // 0.008%
      const driftTarget = s.server + Math.floor((Math.sin(now / 900) * 0.5 + 0.5) * maxDrift);

      // For the first ~2s after sync, animate to exact server value.
      const hardTarget = ageMs < 2000 ? s.server : driftTarget;

      // Move a small step toward target.
      const diff = hardTarget - cur;
      if (Math.abs(diff) <= 0) continue;
      const step = Math.max(1, Math.round(Math.abs(diff) * 0.12));
      const next = diff > 0 ? cur + step : cur - step;
      setNumberText(el, next);
    }
  }

  async function refreshJackpot() {
    try {
      const r = await fetch('/api/jackpots', { cache: 'no-store' });
      if (!r.ok) return;
      const data = await r.json();

      // TOTAL
      const totalEl = getTotalEl();
      if (totalEl) {
        const next = Number(data.total || 0);
        const cur = readNumberFromText(totalEl);
        upsertTarget(totalEl, next);
        animateNumber(totalEl, cur, next, 900);
      }

      // ITEMS (match by data-game-id when possible)
      const list = Array.isArray(data.jackpots) ? data.jackpots : [];
      const byGameId = new Map();
      for (const j of list) {
        const gid = j.gameId ?? j.game_id;
        if (gid != null) byGameId.set(String(gid), j);
      }

      const els = getItemEls();
      for (const el of els) {
        const gid = el.getAttribute('data-game-id');
        const matched = gid != null ? byGameId.get(String(gid)) : null;
        const next = matched
          ? Number(matched.poolBalance ?? matched.pool_balance ?? matched.currentAmount ?? matched.current_amount ?? 0)
          : Number(el.getAttribute('data-value') || readNumberFromText(el) || 0);
        const cur = readNumberFromText(el);
        upsertTarget(el, next);
        animateNumber(el, cur, next, 700);
        el.setAttribute('data-value', String(next));
      }
    } catch (e) {
      // ignore
    }
  }

  document.addEventListener('DOMContentLoaded', () => {
    // init state from DOM (so tickAlive works even before first API response)
    const totalEl = getTotalEl();
    if (totalEl) upsertTarget(totalEl, readNumberFromText(totalEl));
    for (const el of getItemEls()) upsertTarget(el, readNumberFromText(el));

    refreshJackpot();
    setInterval(refreshJackpot, 5000);
    setInterval(tickAlive, 250);
  });
})();
