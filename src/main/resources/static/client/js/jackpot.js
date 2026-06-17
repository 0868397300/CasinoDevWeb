(function () {
  const POLL_MS = 3500;

  const fmt = (n) => {
    try { return Number(n || 0).toLocaleString('en-US'); }
    catch (e) { return String(n || 0); }
  };

  const numberFromText = (el) => {
    const text = (el?.textContent || '').replace(/[^0-9.-]/g, '').trim();
    const n = Number(text);
    return Number.isFinite(n) ? n : 0;
  };

  const safeText = (v, fallback) => String(v == null || v === '' ? fallback : v);

  const imgUrl = (url) => {
    if (!url || url === 'noimage.png') return '';
    if (url.startsWith('http') || url.startsWith('/')) return url;
    return url.includes('/') ? `/client/img/${url}` : `/uploads/thumbnails/${url}`;
  };

  function getTotalEl() {
    const box = document.getElementById('jackpotTotalValue');
    if (!box) return null;
    return box.querySelector('.jt-number') || box;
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
    const dur = Math.max(260, Number(durationMs || 850));

    function tick(now) {
      const t = Math.min(1, (now - start) / dur);
      const eased = 1 - Math.pow(1 - t, 3);
      setNumberText(el, from + diff * eased);
      if (t < 1) requestAnimationFrame(tick);
    }
    requestAnimationFrame(tick);
  }

  const state = new Map();

  function upsertTarget(el, nextServerValue) {
    const next = Number(nextServerValue || 0);
    state.set(el, {
      server: next,
      lastSyncAt: Date.now()
    });
  }

  function tickAlive() {
    const now = Date.now();
    for (const [el, s] of state.entries()) {
      if (!document.body.contains(el)) {
        state.delete(el);
        continue;
      }
      const cur = numberFromText(el);
      const maxDrift = Math.max(8, Math.floor((s.server || 0) * 0.00005));
      const driftTarget = s.server + Math.floor((Math.sin(now / 850) * 0.5 + 0.5) * maxDrift);
      const hardTarget = now - s.lastSyncAt < 1800 ? s.server : driftTarget;
      const diff = hardTarget - cur;
      if (Math.abs(diff) < 1) continue;
      const step = Math.max(1, Math.round(Math.abs(diff) * 0.11));
      setNumberText(el, diff > 0 ? cur + step : cur - step);
    }
  }

  function getItemEls() {
    return Array.from(document.querySelectorAll('.jackpot-item__value'));
  }

  function cardTemplate(j) {
    const gameId = safeText(j.gameId ?? j.game_id, '');
    const gameName = safeText(j.gameName ?? j.game_name, 'Game');
    const gameCode = safeText(j.gameCode ?? j.game_code, '');
    const value = Number(j.poolBalance ?? j.pool_balance ?? j.currentAmount ?? j.current_amount ?? 0);
    const href = safeText(j.launchUrl ?? j.launch_url, gameCode ? `/games/${gameCode}/play` : '#');
    const thumb = imgUrl(j.thumbnailUrl ?? j.thumbnail_url);
    const thumbHtml = thumb
      ? `<span class="qq-jackpot-game__thumb" style="background-image:url('${thumb.replace(/'/g, '%27')}')"></span>`
      : `<span class="qq-jackpot-game__thumb"><span class="home-thumb-fallback">${gameName.charAt(0)}</span></span>`;

    return `
      <a class="qq-jackpot-game" href="${href}" target="_blank" rel="noopener noreferrer" data-game-id="${gameId}" data-game-code="${gameCode}">
        <button type="button" class="favorite-heart favorite-heart--on-card favorite-heart--tiny" data-favorite-game-id="${gameId}" aria-label="Yêu thích ${gameName}" aria-pressed="false">♡</button>
        ${thumbHtml}
        <span class="qq-jackpot-game__name">${gameName}</span>
        <span class="qq-jackpot-game__value jackpot-item__value" data-game-id="${gameId}" data-value="${value}">${fmt(value)}</span>
        <span class="qq-jackpot-game__hint">Pool thật</span>
      </a>`;
  }

  function renderCards(list) {
    const track = document.getElementById('jackpotTrack');
    if (!track || !Array.isArray(list) || !list.length) return;

    const ids = list.map(j => String(j.gameId ?? j.game_id ?? '')).join('|');
    if (track.getAttribute('data-signature') !== ids) {
      track.innerHTML = list.map(cardTemplate).join('');
      track.setAttribute('data-signature', ids);
      if (window.FavoriteGames && typeof window.FavoriteGames.refresh === 'function') {
        window.FavoriteGames.refresh();
      }
    }
  }

  function renderRecentWins(wins) {
    const box = document.getElementById('jackpotRecentWins');
    if (!box) return;
    if (!Array.isArray(wins) || wins.length === 0) {
      box.innerHTML = '<div class="qq-jackpot-winners__empty">Chưa có lịch sử trúng jackpot.</div>';
      return;
    }

    box.innerHTML = wins.slice(0, 8).map(w => {
      const user = safeText(w.username, 'Người chơi');
      const game = safeText(w.gameName, 'Jackpot');
      const amount = safeText(w.amountText, fmt(w.amount || 0));
      return `
        <div class="qq-jackpot-win-row">
          <span class="qq-jackpot-win-row__coin">₵</span>
          <span class="qq-jackpot-win-row__main"><b>${user}</b><small>${game}</small></span>
          <span class="qq-jackpot-win-row__amount">${amount}</span>
        </div>`;
    }).join('');
  }

  function setSyncText(ok) {
    const el = document.getElementById('jackpotSyncText');
    if (!el) return;
    const t = new Date().toLocaleTimeString('vi-VN', { hour: '2-digit', minute: '2-digit', second: '2-digit' });
    el.textContent = ok ? `Đã cập nhật ${t}` : 'Mất kết nối API';
  }

  async function refreshJackpot() {
    try {
      const r = await fetch('/api/jackpots', { cache: 'no-store', headers: { 'Accept': 'application/json' } });
      if (!r.ok) {
        setSyncText(false);
        return;
      }
      const data = await r.json();
      const list = Array.isArray(data.jackpots) ? data.jackpots : [];

      renderCards(list);

      const totalEl = getTotalEl();
      if (totalEl) {
        const next = Number(data.total || 0);
        const cur = numberFromText(totalEl);
        upsertTarget(totalEl, next);
        animateNumber(totalEl, cur, next, 920);
      }

      const byGameId = new Map();
      for (const j of list) {
        const gid = j.gameId ?? j.game_id;
        if (gid != null) byGameId.set(String(gid), j);
      }

      for (const el of getItemEls()) {
        const gid = el.getAttribute('data-game-id');
        const matched = gid != null ? byGameId.get(String(gid)) : null;
        const next = matched
          ? Number(matched.poolBalance ?? matched.pool_balance ?? matched.currentAmount ?? matched.current_amount ?? 0)
          : Number(el.getAttribute('data-value') || numberFromText(el) || 0);
        const cur = numberFromText(el);
        upsertTarget(el, next);
        animateNumber(el, cur, next, 700);
        el.setAttribute('data-value', String(next));
      }

      renderRecentWins(data.recentWins || []);
      setSyncText(true);
    } catch (e) {
      setSyncText(false);
    }
  }

  document.addEventListener('DOMContentLoaded', () => {
    if (!document.querySelector('[data-jackpot-board]')) return;
    const totalEl = getTotalEl();
    if (totalEl) upsertTarget(totalEl, numberFromText(totalEl));
    for (const el of getItemEls()) upsertTarget(el, numberFromText(el));

    refreshJackpot();
    setInterval(refreshJackpot, POLL_MS);
    setInterval(tickAlive, 220);
  });
})();

(function () {
  const qs = (s, root = document) => root.querySelector(s);
  const fmt = (n) => {
    try { return Number(n || 0).toLocaleString('en-US'); }
    catch (e) { return String(n || 0); }
  };
  const safe = (v, fb = '') => String(v == null || v === '' ? fb : v);
  const imgUrl = (url) => {
    if (!url || url === 'noimage.png') return '';
    if (url.startsWith('http') || url.startsWith('/')) return url;
    return url.includes('/') ? `/client/img/${url}` : `/uploads/thumbnails/${url}`;
  };

  function renderSummary(summary) {
    qs('#jackpotHistoryTotalAmount') && (qs('#jackpotHistoryTotalAmount').textContent = safe(summary?.totalAmountText, '0'));
    qs('#jackpotHistoryTotalWins') && (qs('#jackpotHistoryTotalWins').textContent = fmt(summary?.totalWins || 0));
    qs('#jackpotHistoryBiggest') && (qs('#jackpotHistoryBiggest').textContent = safe(summary?.biggestAmountText, '0'));
    qs('#jackpotHistoryLatest') && (qs('#jackpotHistoryLatest').textContent = safe(summary?.latestAtText, 'Chưa có'));
  }

  function rowTemplate(w) {
    const thumb = imgUrl(w.thumbnailUrl || w.thumbnail_url);
    const avatar = thumb
      ? `<span class="jackpot-win-row__thumb" style="background-image:url('${thumb.replace(/'/g, '%27')}')"></span>`
      : `<span class="jackpot-win-row__thumb jackpot-win-row__thumb--fallback">🏆</span>`;
    const href = safe(w.launchUrl || w.launch_url, '#');
    const user = safe(w.maskedUsername || w.username, 'Người chơi');
    const game = safe(w.gameName || w.game_name, 'Jackpot');
    const code = safe(w.gameCode || w.game_code, '');
    const room = safe(w.roomName || w.room_name, 'Jackpot pool');
    const amount = safe(w.amountText || w.amount_text, fmt(w.amount || 0));
    const time = safe(w.createdAtText || w.created_at_text, '');

    return `
      <div class="jackpot-win-row">
        ${avatar}
        <div class="jackpot-win-row__main">
          <div class="jackpot-win-row__title">
            <b>${user}</b>
            <span>vừa nổ hũ</span>
          </div>
          <div class="jackpot-win-row__meta">
            <a href="${href}" target="_blank" rel="noopener noreferrer">${game}</a>
            ${code ? `<span>${code}</span>` : ''}
            <span>${room}</span>
            <span>${time}</span>
          </div>
        </div>
        <div class="jackpot-win-row__amount">
          <strong>${amount}</strong>
          <small>chip</small>
        </div>
      </div>`;
  }

  function initJackpotWinsPage() {
    const root = qs('[data-jackpot-wins-page]');
    if (!root) return;

    let page = 1;
    let totalPages = 1;
    let timer = null;
    const list = qs('#jackpotWinList');
    const status = qs('#jackpotWinStatus');
    const search = qs('#jackpotWinSearch');
    const size = qs('#jackpotWinSize');
    const prev = qs('#jackpotWinPrev');
    const next = qs('#jackpotWinNext');
    const pageText = qs('#jackpotWinPageText');
    const refresh = qs('#jackpotWinRefresh');

    function setStatus(text) { if (status) status.textContent = text; }
    function syncPager() {
      if (pageText) pageText.textContent = `Trang ${page} / ${totalPages}`;
      if (prev) prev.disabled = page <= 1;
      if (next) next.disabled = page >= totalPages;
    }

    async function load() {
      try {
        setStatus('Đang tải dữ liệu...');
        const params = new URLSearchParams();
        params.set('page', String(page));
        params.set('size', String(size?.value || 12));
        const q = (search?.value || '').trim();
        if (q) params.set('q', q);

        const res = await fetch(`/api/jackpots/wins?${params.toString()}`, {
          cache: 'no-store',
          headers: { 'Accept': 'application/json' }
        });
        if (!res.ok) throw new Error('API lỗi');
        const data = await res.json();
        const rows = Array.isArray(data.rows) ? data.rows : [];
        totalPages = Math.max(1, Number(data.totalPages || 1));
        page = Math.min(Math.max(1, Number(data.page || page)), totalPages);
        renderSummary(data.summary || {});

        if (!rows.length) {
          list.innerHTML = `
            <div class="jackpot-history-empty">
              <b>Chưa có lịch sử jackpot phù hợp.</b>
            </div>`;
          setStatus('Không có dữ liệu');
        } else {
          list.innerHTML = rows.map(rowTemplate).join('');
          setStatus(`${fmt(data.total || rows.length)} bản ghi`);
        }
        syncPager();
      } catch (e) {
        if (list) list.innerHTML = '<div class="jackpot-history-empty"><b>Không tải được lịch sử jackpot.</b><span>Kiểm tra lại API /api/jackpots/wins hoặc kết nối database.</span></div>';
        setStatus('Mất kết nối API');
        syncPager();
      }
    }

    search?.addEventListener('input', () => {
      clearTimeout(timer);
      timer = setTimeout(() => { page = 1; load(); }, 350);
    });
    size?.addEventListener('change', () => { page = 1; load(); });
    refresh?.addEventListener('click', () => load());
    prev?.addEventListener('click', () => { if (page > 1) { page--; load(); } });
    next?.addEventListener('click', () => { if (page < totalPages) { page++; load(); } });

    load();
    setInterval(load, 12000);
  }

  document.addEventListener('DOMContentLoaded', initJackpotWinsPage);
})();
