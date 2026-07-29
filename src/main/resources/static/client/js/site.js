// Client UI behaviors (desktop-first)
(function () {
  const slider = document.getElementById('promoSlider');
  if (slider) {
    const track = slider.querySelector('.promo-track');
    const slides = track ? Array.from(track.children) : [];
    const dotsRoot = document.getElementById('promoDots');
    let idx = 0;
    const slideCount = slides.filter(s => !s.classList.contains('promo-slide--empty')).length || slides.length;

    function renderDots() {
      if (!dotsRoot || slideCount <= 1) return;
      dotsRoot.innerHTML = '';
      for (let i = 0; i < slideCount; i++) {
        const d = document.createElement('div');
        d.className = 'promo-dot' + (i === 0 ? ' is-active' : '');
        d.addEventListener('click', () => goTo(i));
        dotsRoot.appendChild(d);
      }
    }

    function updateDots() {
      if (!dotsRoot) return;
      const ds = Array.from(dotsRoot.children);
      ds.forEach((d, i) => d.classList.toggle('is-active', i === idx));
    }

    function goTo(i) {
      idx = (i + slideCount) % slideCount;
      if (track) track.style.transform = `translateX(${-idx * 100}%)`;
      updateDots();
    }

    renderDots();
    goTo(0);

    if (slideCount > 1) {
      let timer = setInterval(() => goTo(idx + 1), 5800);
      slider.addEventListener('mouseenter', () => { clearInterval(timer); });
      slider.addEventListener('mouseleave', () => { timer = setInterval(() => goTo(idx + 1), 5800); });
    }
  }

  const revealEls = Array.from(document.querySelectorAll('.reveal-up'));
  if (revealEls.length) {
    const reveal = (entries, observer) => {
      entries.forEach((entry) => {
        if (entry.isIntersecting) {
          entry.target.classList.add('is-visible');
          observer.unobserve(entry.target);
        }
      });
    };

    if ('IntersectionObserver' in window) {
      const io = new IntersectionObserver(reveal, {
        threshold: 0.12,
        rootMargin: '0px 0px -40px 0px'
      });
      revealEls.forEach((el) => io.observe(el));
    } else {
      revealEls.forEach((el) => el.classList.add('is-visible'));
    }
  }

  // Smooth anchor scroll
  document.addEventListener('click', (e) => {
    const a = e.target.closest('a[href^="#"]');
    if (!a) return;
    if (a.matches('[data-menu-toggle]') || a.closest('.js-open-lobby')) return;
    const id = a.getAttribute('href');
    if (!id || id.length < 2) return;
    const el = document.querySelector(id);
    if (!el) return;
    e.preventDefault();
    el.scrollIntoView({ behavior: 'smooth', block: 'start' });
  });


  // Click-friendly mega menu: clicking category opens dropdown instead of scrolling down.
  document.addEventListener('click', (e) => {
    const trigger = e.target.closest('[data-menu-toggle]');
    document.querySelectorAll('.menu-item.has-mega.is-open').forEach(item => {
      if (!trigger || item !== trigger.closest('.menu-item.has-mega')) item.classList.remove('is-open');
    });
    if (!trigger) return;
    e.preventDefault();
    const item = trigger.closest('.menu-item.has-mega');
    if (item) item.classList.toggle('is-open');
  });
})();

// Lobby game browser: opens a polished modal when user clicks a lobby/provider in category menu.
(function () {
  const modal = document.getElementById('lobbyGameModal');
  if (!modal) return;

  const panel = modal.querySelector('.lobby-modal__panel');
  const titleEl = document.getElementById('lobbyModalTitle');
  const categoryEl = document.getElementById('lobbyModalCategory');
  const subEl = document.getElementById('lobbyModalSub');
  const logoEl = document.getElementById('lobbyModalLogo');
  const statusEl = document.getElementById('lobbyStatus');
  const gridEl = document.getElementById('lobbyGameGrid');
  const pagerEl = document.getElementById('lobbyPagination');
  const searchEl = document.getElementById('lobbySearchInput');
  const sortButtons = Array.from(modal.querySelectorAll('[data-lobby-sort]'));
  const tagFiltersEl = document.getElementById('lobbyTagFilters');

  let currentLobbyAbort = null;
  let lobbyFailSafeTimer = null;

  const state = {
    games: [],
    filtered: [],
    page: 1,
    pageSize: 10,
    sort: 'new',
    keyword: '',
    tag: 'ALL',
    providerName: '',
    categoryName: ''
  };

  function safeText(v, fallback) {
    return (v === null || v === undefined || String(v).trim() === '') ? fallback : String(v).trim();
  }

  function parseLocalGames(raw) {
    if (!raw || String(raw).trim() === '') return [];
    try {
      const data = JSON.parse(String(raw));
      if (Array.isArray(data)) return data;
      if (data && Array.isArray(data.games)) return data.games;
    } catch (e) {
      console.warn('Unable to read the lobby data-games-json:', e);
    }
    return [];
  }

  function normalizeGameList(data) {
    if (Array.isArray(data)) return data;
    if (data && Array.isArray(data.games)) return data.games;
    if (data && Array.isArray(data.content)) return data.content;
    if (data && data.data && Array.isArray(data.data)) return data.data;
    return [];
  }

  function resolveAsset(url, type) {
    if (!url || url === 'noimage.png') {
      return type === 'logo' ? '/client/img/placeholder-provider.svg' : '/client/img/games/default.jpg';
    }
    if (/^(https?:)?\/\//i.test(url) || url.startsWith('/')) return url;
    if (url.includes('/')) return '/client/img/' + url.replace(/^\/+/, '');
    if (type === 'logo') return '/uploads/logos/' + url;
    return '/uploads/thumbnails/' + url;
  }

  window.forceCloseLobbyModal = function () {
    try { closeModal(); } catch (e) {
      modal.classList.remove('is-open');
      modal.setAttribute('aria-hidden', 'true');
      document.body.classList.remove('lobby-modal-open');
    }
  };

  function playUrl(game) {
    const code = safeText(game.code, '');
    if (code.toUpperCase() === 'HILO_DT_01') return '/gamedt/hilo';
    if (code.toUpperCase() === 'PLINKO_DT_01') return '/gamedt/plinko';
    if (code.toUpperCase() === 'MINES_DT_01') return '/gamedt/mines';
    if (code.toUpperCase() === 'JEWEL_DT_01') return '/gamedt/jewel';
    return '/games/' + encodeURIComponent(code) + '/play';
  }

  function formatChip(v) {
    const n = Number(v || 0);
    if (!Number.isFinite(n) || n <= 0) return 'Flexible';
    return n.toLocaleString('en-US') + ' chip';
  }

  function splitCsv(value) {
    if (Array.isArray(value)) return value.map(v => String(v || '').trim()).filter(Boolean);
    return String(value || '').split(',').map(v => v.trim()).filter(Boolean);
  }

  function gameTagCodes(game) {
    return splitCsv(game && game.tagCodes).map(v => v.toUpperCase());
  }

  function gameTagPairs(game) {
    const codes = gameTagCodes(game);
    const names = splitCsv(game && game.tagNames);
    return codes.map((code, index) => ({ code, name: names[index] || code }));
  }

  function escapeHtml(value) {
    return String(value == null ? '' : value)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;')
      .replace(/'/g, '&#039;');
  }

  function renderTagFilters() {
    if (!tagFiltersEl) return;

    const tags = new Map();
    state.games.forEach(game => {
      gameTagPairs(game).forEach(tag => {
        const current = tags.get(tag.code) || { code: tag.code, name: tag.name, count: 0 };
        current.count += 1;
        tags.set(tag.code, current);
      });
    });

    if (!tags.size) {
      tagFiltersEl.hidden = true;
      tagFiltersEl.innerHTML = '';
      state.tag = 'ALL';
      return;
    }

    const buttons = [
      '<button type="button" class="game-tag-tab is-active" data-lobby-tag="ALL"><span>All</span><small>' + state.games.length + '</small></button>'
    ];

    tags.forEach(tag => {
      buttons.push('<button type="button" class="game-tag-tab" data-lobby-tag="' + escapeHtml(tag.code) + '"><span>' + escapeHtml(tag.name) + '</span><small>' + tag.count + '</small></button>');
    });

    tagFiltersEl.innerHTML = buttons.join('');
    tagFiltersEl.hidden = false;
    state.tag = 'ALL';
  }

  function openModal(meta) {
    state.games = [];
    state.filtered = [];
    state.page = 1;
    state.keyword = '';
    state.sort = 'new';
    state.tag = 'ALL';
    state.providerId = meta.providerId;
    state.categoryId = meta.categoryId;
    state.providerLogo = meta.providerLogo;
    state.localGames = Array.isArray(meta.localGames) ? meta.localGames : parseLocalGames(meta.gamesJson);
    state.providerName = safeText(meta.providerName, 'Game lobby');
    state.categoryName = safeText(meta.categoryName, 'Category');
    if (searchEl) searchEl.value = '';
    sortButtons.forEach(btn => btn.classList.toggle('is-active', btn.dataset.lobbySort === 'new'));

    titleEl.textContent = state.providerName;
    categoryEl.textContent = state.categoryName;
    subEl.textContent = 'Choose a game from the lobby to start playing.';
    logoEl.innerHTML = '<img src="' + resolveAsset(meta.providerLogo, 'logo') + '" alt="" />';
    statusEl.textContent = 'Preparing the game list...';
    statusEl.hidden = false;
    gridEl.innerHTML = '';
    pagerEl.innerHTML = '';
    if (tagFiltersEl) { tagFiltersEl.hidden = true; tagFiltersEl.innerHTML = ''; }

    modal.inert = false;
    modal.classList.add('is-open');
    modal.setAttribute('aria-hidden', 'false');
    document.body.classList.add('lobby-modal-open');
    setTimeout(() => searchEl && searchEl.focus({ preventScroll: true }), 180);

    // Fast path: games are pre-rendered into the lobby button by Thymeleaf.
    // This avoids the old stuck loading state completely for normal use.
    if (state.localGames && state.localGames.length) {
      state.games = state.localGames;
      subEl.textContent = state.games.length + ' games are available in this lobby.';
      renderTagFilters();
      applyFilters();
      return;
    }

    const params = new URLSearchParams();
    if (meta.categoryId) params.set('categoryId', meta.categoryId);

    if (currentLobbyAbort) {
      try { currentLobbyAbort.abort(); } catch (e) { }
    }
    if (lobbyFailSafeTimer) clearTimeout(lobbyFailSafeTimer);

    const controller = new AbortController();
    currentLobbyAbort = controller;

    const baseUrl = '/api/lobbies/' + encodeURIComponent(meta.providerId) + '/games/direct';
    const url = baseUrl + '?' + params.toString() + '&_=' + Date.now();
    const fallbackUrl = baseUrl + '?_=' + Date.now();

    function showLoadingFallback(message) {
      if (!modal.classList.contains('is-open')) return;
      statusEl.hidden = false;
      statusEl.textContent = message || 'Trying an alternative loading method...';
    }

    function fetchJsonWithTimeout(requestUrl, timeoutMs) {
      const timeout = new Promise((_, reject) => {
        setTimeout(() => reject(new Error('TIMEOUT')), timeoutMs);
      });
      const req = fetch(requestUrl, {
        method: 'GET',
        credentials: 'same-origin',
        cache: 'no-store',
        headers: { 'Accept': 'application/json' },
        signal: controller.signal
      }).then(res => {
        if (!res.ok) throw new Error('HTTP ' + res.status);
        return res.json();
      });
      return Promise.race([req, timeout]);
    }

    // UI fail-safe: never leave users stuck on skeleton, even if the browser request hangs.
    lobbyFailSafeTimer = setTimeout(() => {
      if (!modal.classList.contains('is-open')) return;
      showLoadingFallback('The API is responding slowly; switching to fallback loading...');
    }, 1800);

    fetchJsonWithTimeout(url, 3200)
      .then(data => {
        const list = normalizeGameList(data);
        if (list.length) return list;
        showLoadingFallback('No games found in this category; loading all games from the lobby...');
        return fetchJsonWithTimeout(fallbackUrl, 3200);
      })
      .then(data => {
        if (currentLobbyAbort !== controller) return;
        if (lobbyFailSafeTimer) clearTimeout(lobbyFailSafeTimer);
        state.games = normalizeGameList(data);
        if (!state.games.length) {
          gridEl.innerHTML = '<div class="lobby-error-card"><b>No games are available in this lobby</b><span>No ACTIVE games were found. Check the provider, category, and status in the admin panel.</span><button type="button" data-lobby-retry>Reload</button></div>';
          pagerEl.innerHTML = '';
          statusEl.hidden = false;
          statusEl.textContent = 'No matching games to display.';
          return;
        }
        subEl.textContent = state.games.length + ' games are available in this lobby. You can search, filter by tag, and browse pages.';
        renderTagFilters();
        applyFilters();
      })
      .catch(err => {
        if (currentLobbyAbort !== controller && err && err.name === 'AbortError') return;
        if (lobbyFailSafeTimer) clearTimeout(lobbyFailSafeTimer);
        const msg = err && err.message === 'TIMEOUT'
          ? 'The lobby API took too long to respond. Close this window or try again.'
          : (err && err.message ? err.message : 'The lobby API is not responding.');
        gridEl.innerHTML = '<div class="lobby-error-card"><b>Unable to load the game list</b><span>' + String(msg).replace(/</g, '&lt;') + '</span><button type="button" data-lobby-retry>Try again</button></div>';
        pagerEl.innerHTML = '';
        statusEl.hidden = false;
        statusEl.textContent = 'Close using the X button, the ESC key, or by clicking the backdrop.';
      });
  }

  function closeModal() {
    if (currentLobbyAbort) { try { currentLobbyAbort.abort(); } catch (e) { } currentLobbyAbort = null; }
    if (lobbyFailSafeTimer) { clearTimeout(lobbyFailSafeTimer); lobbyFailSafeTimer = null; }
    if (document.activeElement && modal.contains(document.activeElement)) {
      document.activeElement.blur();
    }
    modal.classList.remove('is-open');
    modal.setAttribute('aria-hidden', 'true');
    modal.inert = true;
    document.body.classList.remove('lobby-modal-open');
  }

  function applyFilters() {
    const kw = state.keyword.toLowerCase();
    let list = state.games.slice();
    if (kw) {
      list = list.filter(g => [g.name, g.code, g.categoryName, g.providerName]
        .some(v => String(v || '').toLowerCase().includes(kw)));
    }
    if (state.tag !== 'ALL') {
      list = list.filter(g => gameTagCodes(g).includes(state.tag));
    }
    if (state.sort === 'az') {
      list.sort((a, b) => safeText(a.name, '').localeCompare(safeText(b.name, ''), 'en'));
    } else if (state.sort === 'bet') {
      list.sort((a, b) => Number(a.minBet || 0) - Number(b.minBet || 0));
    } else {
      list.sort((a, b) => Number(b.id || 0) - Number(a.id || 0));
    }
    state.filtered = list;
    const maxPage = Math.max(1, Math.ceil(state.filtered.length / state.pageSize));
    if (state.page > maxPage) state.page = maxPage;
    renderGames();
    renderPager();
  }

  function renderGames() {
    const total = state.filtered.length;
    if (!total) {
      gridEl.innerHTML = '';
      statusEl.hidden = false;
      statusEl.textContent = state.keyword ? 'No games match this keyword.' : 'This lobby has no active games.';
      return;
    }
    statusEl.hidden = false;
    const from = (state.page - 1) * state.pageSize + 1;
    const to = Math.min(total, state.page * state.pageSize);
    statusEl.textContent = 'Showing ' + from + ' - ' + to + ' of ' + total + ' games';

    const pageItems = state.filtered.slice((state.page - 1) * state.pageSize, state.page * state.pageSize);
    gridEl.innerHTML = pageItems.map(g => {
      const img = resolveAsset(g.thumbnailUrl, 'thumb');
      const name = safeText(g.name, 'Game');
      const code = safeText(g.code, 'GAME');
      const betText = (Number(g.minBet || 0) > 0 && Number(g.maxBet || 0) > 0)
        ? formatChip(g.minBet) + ' - ' + formatChip(g.maxBet) + ' chip'
        : 'Flexible betting';
      const demoBadge = '';
      const tagBadges = gameTagPairs(g).slice(0, 2).map(tag => '<span class="game-card-tag">' + escapeHtml(tag.name) + '</span>').join('');
      return '<article class="lobby-game-card">'
        + '<button type="button" class="favorite-heart favorite-heart--on-card" data-favorite-game-id="' + Number(g.id || 0) + '" aria-label="Favorite ' + name.replace(/"/g, '&quot;') + '" aria-pressed="false">♡</button>'
        + '<a class="lobby-game-card__thumb" href="' + playUrl(g) + '" target="_blank" rel="noopener noreferrer" style="background-image:url(\'' + img.replace(/'/g, '%27') + '\')">'
        + (tagBadges ? '<span class="game-card-tag-row">' + tagBadges + '</span>' : '')
        + '<span class="lobby-game-card__shine"></span></a>'
        + '<div class="lobby-game-card__body">'
        + '<div class="lobby-game-card__name" title="' + name.replace(/"/g, '&quot;') + '">' + name + '</div>'
        + '<div class="lobby-game-card__meta"><span>' + safeText(g.categoryName, state.categoryName) + '</span><span>•</span><span>' + safeText(g.providerName, state.providerName) + '</span></div>'
        + '<div class="lobby-game-card__info"><span>' + code + '</span><span>' + betText + '</span>' + demoBadge + '</div>'
        + '<div style="display:flex; gap:8px; margin-top:12px;">'
        + '<a class="lobby-game-card__play" href="' + playUrl(g) + '" target="_blank" rel="noopener noreferrer" style="flex:1; margin:0; min-height:34px; border-radius:10px; font-size:12px;">Play now</a>'
        + '<a class="lobby-game-card__detail" href="/games/' + encodeURIComponent(code) + '/detail" style="flex:1; display:flex; align-items:center; justify-content:center; background:rgba(255,255,255,0.06); border:1px solid rgba(255,220,120,0.15); color:#ffd76a; border-radius:10px; font-size:12px; font-weight:1000; text-decoration:none; min-height:34px;">Details</a>'
        + '</div>'
        + '</div></article>';
    }).join('');
  }

  function renderPager() {
    const totalPages = Math.max(1, Math.ceil(state.filtered.length / state.pageSize));
    if (totalPages <= 1) {
      pagerEl.innerHTML = '';
      return;
    }
    const pages = [];
    const start = Math.max(1, state.page - 2);
    const end = Math.min(totalPages, state.page + 2);
    pages.push('<button type="button" data-page="' + Math.max(1, state.page - 1) + '" ' + (state.page === 1 ? 'disabled' : '') + '>&lt;</button>');
    if (start > 1) pages.push('<button type="button" data-page="1">1</button><span>...</span>');
    for (let i = start; i <= end; i++) {
      pages.push('<button type="button" data-page="' + i + '" class="' + (i === state.page ? 'is-active' : '') + '">' + i + '</button>');
    }
    if (end < totalPages) pages.push('<span>...</span><button type="button" data-page="' + totalPages + '">' + totalPages + '</button>');
    pages.push('<button type="button" data-page="' + Math.min(totalPages, state.page + 1) + '" ' + (state.page === totalPages ? 'disabled' : '') + '>&gt;</button>');
    pagerEl.innerHTML = pages.join('');
  }

  document.addEventListener('click', (e) => {
    const opener = e.target.closest('.js-open-lobby');
    if (opener) {
      e.preventDefault();
      const providerId = opener.dataset.providerId;
      if (!providerId) return;
      openModal({
        providerId,
        providerName: opener.dataset.providerName,
        categoryId: opener.dataset.categoryId,
        categoryName: opener.dataset.categoryName,
        providerLogo: opener.dataset.providerLogo,
        gamesJson: opener.dataset.gamesJson
      });
      return;
    }
    if (e.target.closest('[data-lobby-retry]')) {
      e.preventDefault();
      openModal({
        providerId: state.providerId,
        providerName: state.providerName,
        categoryId: state.categoryId,
        categoryName: state.categoryName,
        providerLogo: state.providerLogo,
        localGames: state.localGames
      });
      return;
    }
    if (e.target.closest('[data-lobby-close]')) {
      e.preventDefault();
      closeModal();
    }
  });

  pagerEl.addEventListener('click', (e) => {
    const btn = e.target.closest('[data-page]');
    if (!btn || btn.disabled) return;
    state.page = Number(btn.dataset.page || 1);
    renderGames();
    renderPager();
    panel.scrollTo({ top: 0, behavior: 'smooth' });
  });

  if (searchEl) {
    searchEl.addEventListener('input', () => {
      state.keyword = searchEl.value.trim();
      state.page = 1;
      applyFilters();
    });
  }

  sortButtons.forEach(btn => {
    btn.addEventListener('click', () => {
      state.sort = btn.dataset.lobbySort || 'new';
      state.page = 1;
      sortButtons.forEach(b => b.classList.toggle('is-active', b === btn));
      applyFilters();
    });
  });

  if (tagFiltersEl) {
    tagFiltersEl.addEventListener('click', (e) => {
      const btn = e.target.closest('[data-lobby-tag]');
      if (!btn) return;
      state.tag = String(btn.dataset.lobbyTag || 'ALL').toUpperCase();
      state.page = 1;
      tagFiltersEl.querySelectorAll('[data-lobby-tag]').forEach(item => {
        item.classList.toggle('is-active', item === btn);
      });
      applyFilters();
    });
  }

  document.addEventListener('keydown', (e) => {
    if (e.key === 'Escape' && modal.classList.contains('is-open')) closeModal();
  });
})();

// Favorite games: heart button + favorite area.
(function () {
  const favoriteIds = new Set();
  let loaded = false;

  function toId(value) {
    const n = Number(value || 0);
    return Number.isFinite(n) && n > 0 ? n : 0;
  }

  function escapeHtml(value) {
    return String(value == null ? '' : value)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;')
      .replace(/'/g, '&#039;');
  }

  function resolveAsset(url, type) {
    if (!url || url === 'noimage.png') {
      return type === 'logo' ? '/client/img/placeholder-provider.svg' : '/client/img/games/default.jpg';
    }
    if (/^(https?:)?\/\//i.test(url) || String(url).startsWith('/')) return url;
    if (String(url).includes('/')) return '/client/img/' + String(url).replace(/^\/+/, '');
    return '/uploads/thumbnails/' + url;
  }

  window.forceCloseLobbyModal = function () {
    try { closeModal(); } catch (e) {
      modal.classList.remove('is-open');
      modal.setAttribute('aria-hidden', 'true');
      document.body.classList.remove('lobby-modal-open');
    }
  };

  function playUrl(game) {
    const code = String(game && game.code ? game.code : '').toUpperCase();
    if (code === 'HILO_DT_01') return '/gamedt/hilo';
    if (code === 'PLINKO_DT_01') return '/gamedt/plinko';
    if (code === 'MINES_DT_01') return '/gamedt/mines';
    if (code === 'JEWEL_DT_01') return '/gamedt/jewel';
    return '/games/' + encodeURIComponent(game && game.code ? game.code : '') + '/play';
  }

  function formatChip(value) {
    const n = Number(value || 0);
    if (!Number.isFinite(n) || n <= 0) return 'Flexible betting';
    return 'From ' + n.toLocaleString('en-US') + ' CHIP';
  }

  function setButtonState(btn, active) {
    btn.classList.toggle('is-favorited', active);
    btn.setAttribute('aria-pressed', active ? 'true' : 'false');
    btn.textContent = active ? '♥' : '♡';
    const label = active ? 'Remove game from favorites' : 'Add game to favorites';
    btn.setAttribute('aria-label', label);
  }

  function applyFavoriteButtons() {
    document.querySelectorAll('[data-favorite-game-id]').forEach((btn) => {
      const id = toId(btn.getAttribute('data-favorite-game-id'));
      setButtonState(btn, favoriteIds.has(id));
    });
  }

  function updateSameGameButtons(gameId, active) {
    document.querySelectorAll('[data-favorite-game-id="' + gameId + '"]').forEach((btn) => {
      setButtonState(btn, active);
    });
  }

  function removeFavoriteCardIfNeeded(gameId) {
    document.querySelectorAll('.favorite-card').forEach((card) => {
      const btn = card.querySelector('[data-favorite-game-id="' + gameId + '"]');
      if (!btn) return;

      card.classList.add('is-removing');

      setTimeout(() => {
        card.remove();

        const grid = document.querySelector('.favorite-grid');
        const totalEl = document.querySelector('.favorite-center-hero__stat strong');

        if (totalEl) {
          totalEl.textContent = String(document.querySelectorAll('.favorite-card').length);
        }

        if (grid && !grid.querySelector('.favorite-card')) {
          window.location.reload();
        }
      }, 180);
    });
  }

  function renderFavoriteHome(games) {
    const section = document.getElementById('favoriteHomeSection');
    const grid = document.getElementById('favoriteHomeGrid');

    if (!section || !grid) return;

    if (!Array.isArray(games) || !games.length) {
      section.hidden = true;
      grid.innerHTML = '';
      return;
    }

    section.hidden = false;

    grid.innerHTML = games.slice(0, 8).map((g) => {
      const id = toId(g.id);
      const img = resolveAsset(g.thumbnailUrl, 'thumb');
      const name = escapeHtml(g.name || 'Game');
      const meta = escapeHtml([g.categoryName, g.providerName].filter(Boolean).join(' • '));
      const href = playUrl(g);
      const betText = (Number(g.minBet || 0) > 0 && Number(g.maxBet || 0) > 0)
        ? formatChip(g.minBet) + ' - ' + formatChip(g.maxBet) + ' chip'
        : 'Flexible betting';
      const demoBadge = '';

      return '<article class="favorite-home-card">'
        + '<button type="button" class="favorite-heart favorite-heart--on-card is-favorited" data-favorite-game-id="' + id + '" aria-pressed="true">♥</button>'
        + '<a class="favorite-home-card__thumb" href="' + href + '" target="_blank" rel="noopener noreferrer" style="background-image:url(\'' + img.replace(/'/g, '%27') + '\')"></a>'
        + '<div class="favorite-home-card__body">'
        + '<a class="favorite-home-card__name" href="' + href + '" target="_blank" rel="noopener noreferrer">' + name + '</a>'
        + '<div class="favorite-home-card__meta">' + meta + '</div>'
        + '<div class="favorite-home-card__foot"><span>' + betText + '</span>' + demoBadge + '<a href="' + href + '" target="_blank" rel="noopener noreferrer">Play</a></div>'
        + '</div>'
        + '</article>';
    }).join('');

    applyFavoriteButtons();
  }

  function loadFavoriteIds() {
    return fetch('/api/me/favorites/ids', {
      method: 'GET',
      credentials: 'same-origin',
      headers: { 'Accept': 'application/json' }
    })
      .then((res) => {
        if (res.status === 401) return null;
        if (!res.ok) throw new Error('Unable to load the favorites list.');
        return res.json();
      })
      .then((data) => {
        loaded = true;
        favoriteIds.clear();

        if (data && Array.isArray(data.ids)) {
          data.ids.forEach((id) => {
            const n = toId(id);
            if (n) favoriteIds.add(n);
          });
        }

        applyFavoriteButtons();
        return data;
      })
      .catch(() => {
        loaded = true;
        applyFavoriteButtons();
        return null;
      });
  }

  function loadFavoriteHome() {
    const section = document.getElementById('favoriteHomeSection');

    if (!section) return;

    fetch('/api/me/favorites', {
      method: 'GET',
      credentials: 'same-origin',
      headers: { 'Accept': 'application/json' }
    })
      .then((res) => {
        if (res.status === 401) return null;
        if (!res.ok) throw new Error('Unable to load favorite games.');
        return res.json();
      })
      .then((data) => {
        if (!data) return;
        renderFavoriteHome(data.games || []);
      })
      .catch(() => {
        section.hidden = true;
      });
  }

  document.addEventListener('click', function (event) {
    const btn = event.target.closest('[data-favorite-game-id]');

    if (!btn) return;

    event.preventDefault();
    event.stopPropagation();

    const gameId = toId(btn.getAttribute('data-favorite-game-id'));

    if (!gameId || btn.disabled) return;

    btn.disabled = true;

    fetch('/api/me/favorites/' + gameId + '/toggle', {
      method: 'POST',
      credentials: 'same-origin',
      headers: {
        'Accept': 'application/json'
      }
    })
      .then((res) => {
        if (res.status === 401) {
          window.location.href = '/auth/login';
          return null;
        }

        return res.json().then((body) => {
          if (!res.ok || !body || body.ok === false) {
            throw new Error(body && body.message ? body.message : 'Unable to update favorites.');
          }

          return body;
        });
      })
      .then((body) => {
        if (!body) return;

        const active = !!body.favorited;

        if (active) {
          favoriteIds.add(gameId);
        } else {
          favoriteIds.delete(gameId);
          removeFavoriteCardIfNeeded(gameId);
        }

        updateSameGameButtons(gameId, active);
        loadFavoriteHome();
      })
      .catch((err) => {
        alert(err.message || 'Unable to update favorites.');
      })
      .finally(() => {
        btn.disabled = false;

        if (!loaded) {
          loadFavoriteIds();
        }
      });
  }, true);

  document.addEventListener('DOMContentLoaded', function () {
    loadFavoriteIds().then(loadFavoriteHome);
  });

  const lobbyGrid = document.getElementById('lobbyGameGrid');

  if (lobbyGrid && 'MutationObserver' in window) {
    new MutationObserver(function () {
      applyFavoriteButtons();
    }).observe(lobbyGrid, { childList: true, subtree: true });
  }
})();

// Favorite center: search + filter + client-side pagination.
(function () {
  function norm(value) {
    return String(value == null ? '' : value).trim().toLowerCase();
  }

  function uniqueOptions(select) {
    if (!select) return;

    const seen = new Set(['ALL']);
    Array.from(select.options).forEach((option) => {
      const value = option.value || option.textContent || '';
      const key = norm(value);

      if (option.value === 'ALL') return;

      if (!key || seen.has(key)) {
        option.remove();
        return;
      }

      seen.add(key);
    });
  }

  function initFavoriteCenter() {
    const grid = document.getElementById('favoriteCenterGrid');
    const pager = document.getElementById('favoritePagination');

    if (!grid || !pager) return;

    const search = document.getElementById('favoriteSearchInput');
    const category = document.getElementById('favoriteCategoryFilter');
    const provider = document.getElementById('favoriteProviderFilter');
    const sort = document.getElementById('favoriteSortFilter');
    const resultText = document.getElementById('favoriteResultText');
    const clearBtn = document.getElementById('favoriteClearFilter');
    const noResult = document.getElementById('favoriteNoResult');

    uniqueOptions(category);
    uniqueOptions(provider);

    const allCards = Array.from(grid.querySelectorAll('.favorite-card'));
    const pageSize = 8;
    let page = 1;
    let filtered = allCards.slice();

    function cardText(card) {
      return [
        card.getAttribute('data-fav-name'),
        card.getAttribute('data-fav-category'),
        card.getAttribute('data-fav-provider')
      ].map(norm).join(' ');
    }

    function minBet(card) {
      const n = Number(card.getAttribute('data-fav-minbet') || 0);
      return Number.isFinite(n) ? n : 0;
    }

    function apply() {
      const q = norm(search ? search.value : '');
      const c = category && category.value !== 'ALL' ? norm(category.value) : '';
      const p = provider && provider.value !== 'ALL' ? norm(provider.value) : '';
      const s = sort ? sort.value : 'latest';

      filtered = allCards.filter((card) => {
        const matchesSearch = !q || cardText(card).includes(q);
        const matchesCategory = !c || norm(card.getAttribute('data-fav-category')) === c;
        const matchesProvider = !p || norm(card.getAttribute('data-fav-provider')) === p;
        return matchesSearch && matchesCategory && matchesProvider;
      });

      if (s === 'name') {
        filtered.sort((a, b) => norm(a.getAttribute('data-fav-name')).localeCompare(norm(b.getAttribute('data-fav-name')), 'en'));
      } else if (s === 'bet_asc') {
        filtered.sort((a, b) => minBet(a) - minBet(b));
      }

      const maxPage = Math.max(1, Math.ceil(filtered.length / pageSize));
      if (page > maxPage) page = maxPage;

      render();
    }

    function render() {
      const total = filtered.length;
      const maxPage = Math.max(1, Math.ceil(total / pageSize));
      const fromIndex = (page - 1) * pageSize;
      const toIndex = fromIndex + pageSize;
      const visible = new Set(filtered.slice(fromIndex, toIndex));

      allCards.forEach((card) => {
        card.hidden = !visible.has(card);
      });

      if (noResult) {
        noResult.hidden = total !== 0;
      }

      if (resultText) {
        if (!total) {
          resultText.textContent = 'No matching games';
        } else {
          const from = fromIndex + 1;
          const to = Math.min(toIndex, total);
          resultText.textContent = 'Showing ' + from + ' - ' + to + ' of ' + total + ' games';
        }
      }

      renderPager(maxPage);
    }

    function renderPager(maxPage) {
      if (maxPage <= 1) {
        pager.innerHTML = '';
        return;
      }

      let html = '';
      html += '<button type="button" data-page="prev" ' + (page <= 1 ? 'disabled' : '') + '>Previous</button>';

      for (let i = 1; i <= maxPage; i++) {
        if (i === 1 || i === maxPage || Math.abs(i - page) <= 2) {
          html += '<button type="button" data-page="' + i + '" class="' + (i === page ? 'is-active' : '') + '">' + i + '</button>';
        } else if (Math.abs(i - page) === 3) {
          html += '<span>...</span>';
        }
      }

      html += '<button type="button" data-page="next" ' + (page >= maxPage ? 'disabled' : '') + '>Next</button>';
      pager.innerHTML = html;
    }

    function resetPageAndApply() {
      page = 1;
      apply();
    }

    if (search) search.addEventListener('input', resetPageAndApply);
    if (category) category.addEventListener('change', resetPageAndApply);
    if (provider) provider.addEventListener('change', resetPageAndApply);
    if (sort) sort.addEventListener('change', resetPageAndApply);

    if (clearBtn) {
      clearBtn.addEventListener('click', function () {
        if (search) search.value = '';
        if (category) category.value = 'ALL';
        if (provider) provider.value = 'ALL';
        if (sort) sort.value = 'latest';
        resetPageAndApply();
      });
    }

    pager.addEventListener('click', function (event) {
      const btn = event.target.closest('button[data-page]');
      if (!btn || btn.disabled) return;

      const target = btn.getAttribute('data-page');
      const maxPage = Math.max(1, Math.ceil(filtered.length / pageSize));

      if (target === 'prev') page = Math.max(1, page - 1);
      else if (target === 'next') page = Math.min(maxPage, page + 1);
      else page = Number(target || 1);

      render();
    });

    apply();
  }

  document.addEventListener('DOMContentLoaded', initFavoriteCenter);
})();
