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
    const id = a.getAttribute('href');
    if (!id || id.length < 2) return;
    const el = document.querySelector(id);
    if (!el) return;
    e.preventDefault();
    el.scrollIntoView({ behavior: 'smooth', block: 'start' });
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

  const state = {
    games: [],
    filtered: [],
    page: 1,
    pageSize: 10,
    sort: 'new',
    keyword: '',
    providerName: '',
    categoryName: ''
  };

  function safeText(v, fallback) {
    return (v === null || v === undefined || String(v).trim() === '') ? fallback : String(v).trim();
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
    if (!Number.isFinite(n) || n <= 0) return 'Linh hoạt';
    return n.toLocaleString('vi-VN') + ' chip';
  }

  function openModal(meta) {
    state.games = [];
    state.filtered = [];
    state.page = 1;
    state.keyword = '';
    state.sort = 'new';
    state.providerName = safeText(meta.providerName, 'Sảnh game');
    state.categoryName = safeText(meta.categoryName, 'Danh mục');
    if (searchEl) searchEl.value = '';
    sortButtons.forEach(btn => btn.classList.toggle('is-active', btn.dataset.lobbySort === 'new'));

    titleEl.textContent = state.providerName;
    categoryEl.textContent = state.categoryName;
    subEl.textContent = 'Đang tải danh sách game trong sảnh này...';
    logoEl.innerHTML = '<img src="' + resolveAsset(meta.providerLogo, 'logo') + '" alt="" />';
    statusEl.textContent = 'Đang tải danh sách game...';
    statusEl.hidden = false;
    gridEl.innerHTML = '<div class="lobby-skeleton"></div><div class="lobby-skeleton"></div><div class="lobby-skeleton"></div><div class="lobby-skeleton"></div><div class="lobby-skeleton"></div>';
    pagerEl.innerHTML = '';

    modal.classList.add('is-open');
    modal.setAttribute('aria-hidden', 'false');
    document.body.classList.add('lobby-modal-open');
    setTimeout(() => searchEl && searchEl.focus({ preventScroll: true }), 180);

    const params = new URLSearchParams();
    if (meta.categoryId) params.set('categoryId', meta.categoryId);
    fetch('/api/lobbies/' + encodeURIComponent(meta.providerId) + '/games?' + params.toString(), {
      headers: { 'Accept': 'application/json' }
    })
      .then(res => {
        if (!res.ok) throw new Error('Không tải được game. HTTP ' + res.status);
        return res.json();
      })
      .then(data => {
        state.games = Array.isArray(data) ? data : [];
        subEl.textContent = state.games.length + ' game đang mở trong sảnh này. Có thể tìm kiếm và phân trang nhanh.';
        applyFilters();
      })
      .catch(err => {
        gridEl.innerHTML = '';
        pagerEl.innerHTML = '';
        statusEl.hidden = false;
        statusEl.textContent = err.message || 'Không tải được danh sách game.';
      });
  }

  function closeModal() {
    modal.classList.remove('is-open');
    modal.setAttribute('aria-hidden', 'true');
    document.body.classList.remove('lobby-modal-open');
  }

  function applyFilters() {
    const kw = state.keyword.toLowerCase();
    let list = state.games.slice();
    if (kw) {
      list = list.filter(g => [g.name, g.code, g.categoryName, g.providerName]
        .some(v => String(v || '').toLowerCase().includes(kw)));
    }
    if (state.sort === 'az') {
      list.sort((a, b) => safeText(a.name, '').localeCompare(safeText(b.name, ''), 'vi'));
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
      statusEl.textContent = state.keyword ? 'Không tìm thấy game phù hợp với từ khóa này.' : 'Sảnh này chưa có game đang hoạt động.';
      return;
    }
    statusEl.hidden = false;
    const from = (state.page - 1) * state.pageSize + 1;
    const to = Math.min(total, state.page * state.pageSize);
    statusEl.textContent = 'Hiển thị ' + from + ' - ' + to + ' / ' + total + ' game';

    const pageItems = state.filtered.slice((state.page - 1) * state.pageSize, state.page * state.pageSize);
    gridEl.innerHTML = pageItems.map(g => {
      const img = resolveAsset(g.thumbnailUrl, 'thumb');
      const name = safeText(g.name, 'Game');
      const code = safeText(g.code, 'GAME');
	  const url = playUrl(g);

	  return '<article class="lobby-game-card">'
	    + '<a class="lobby-game-card__thumb" href="' + url + '" target="_blank" rel="noopener noreferrer" style="background-image:url(\'' + img.replace(/'/g, '%27') + '\')">'
	    + '<span class="lobby-game-card__shine"></span></a>'
	    + '<div class="lobby-game-card__body">'
	    + '<div class="lobby-game-card__name" title="' + name.replace(/"/g, '&quot;') + '">' + name + '</div>'
	    + '<div class="lobby-game-card__meta"><span>' + safeText(g.categoryName, state.categoryName) + '</span><span>•</span><span>' + safeText(g.providerName, state.providerName) + '</span></div>'
	    + '<div class="lobby-game-card__info"><span>' + code + '</span><span>Từ ' + formatChip(g.minBet) + '</span></div>'
	    + '<a class="lobby-game-card__play" href="' + url + '" target="_blank" rel="noopener noreferrer">Chơi ngay</a>'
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
        providerLogo: opener.dataset.providerLogo
      });
      return;
    }
    if (e.target.closest('[data-lobby-close]')) closeModal();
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

  document.addEventListener('keydown', (e) => {
    if (e.key === 'Escape' && modal.classList.contains('is-open')) closeModal();
  });
})();
