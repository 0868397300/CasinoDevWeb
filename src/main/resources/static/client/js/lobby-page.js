(function () {
  const grid = document.getElementById('lobbyPageGrid');
  if (!grid) return;

  const cards = Array.from(grid.querySelectorAll('.lobby-page-card'));
  const search = document.getElementById('lobbyPageSearch');
  const status = document.getElementById('lobbyPageStatus');
  const empty = document.getElementById('lobbyPageEmpty');
  const pager = document.getElementById('lobbyPagePagination');
  const tagButtons = Array.from(document.querySelectorAll('[data-game-tag]'));

  const pageSize = 10;
  let currentPage = 1;
  let sort = 'new';
  let activeTag = 'ALL';
  let filteredCards = cards.slice();

  function text(value) {
    return String(value || '').trim().toLowerCase();
  }

  function code(value) {
    return String(value || '').trim().toUpperCase();
  }

  function number(value) {
    const n = Number(value || 0);
    return Number.isFinite(n) ? n : 0;
  }

  function cardTags(card) {
    return String(card.dataset.tags || '')
      .split(',')
      .map(code)
      .filter(Boolean);
  }

  function selectedTagName() {
    const selected = tagButtons.find(button => code(button.dataset.gameTag) === activeTag);
    if (!selected || activeTag === 'ALL') return '';
    const label = selected.querySelector('span');
    return label ? label.textContent.trim() : activeTag;
  }

  function renderPager() {
    if (!pager) return;

    const totalPages = Math.ceil(filteredCards.length / pageSize);
    if (totalPages <= 1) {
      pager.innerHTML = '';
      pager.hidden = true;
      return;
    }

    pager.hidden = false;
    const parts = [];
    const start = Math.max(1, currentPage - 2);
    const end = Math.min(totalPages, currentPage + 2);

    parts.push('<button type="button" data-lobby-page="' + Math.max(1, currentPage - 1) + '" '
      + (currentPage === 1 ? 'disabled' : '') + ' aria-label="Previous page">&lt;</button>');

    if (start > 1) {
      parts.push('<button type="button" data-lobby-page="1">1</button>');
      if (start > 2) parts.push('<span>...</span>');
    }

    for (let page = start; page <= end; page += 1) {
      parts.push('<button type="button" data-lobby-page="' + page + '" class="'
        + (page === currentPage ? 'is-active' : '') + '">' + page + '</button>');
    }

    if (end < totalPages) {
      if (end < totalPages - 1) parts.push('<span>...</span>');
      parts.push('<button type="button" data-lobby-page="' + totalPages + '">' + totalPages + '</button>');
    }

    parts.push('<button type="button" data-lobby-page="' + Math.min(totalPages, currentPage + 1) + '" '
      + (currentPage === totalPages ? 'disabled' : '') + ' aria-label="Next page">&gt;</button>');

    pager.innerHTML = parts.join('');
  }

  function render() {
    const total = filteredCards.length;
    const totalPages = Math.max(1, Math.ceil(total / pageSize));
    if (currentPage > totalPages) currentPage = totalPages;

    cards.forEach(card => { card.hidden = true; });

    const fromIndex = (currentPage - 1) * pageSize;
    const pageCards = filteredCards.slice(fromIndex, fromIndex + pageSize);
    pageCards.forEach(card => {
      card.hidden = false;
      grid.appendChild(card);
    });

    if (status) {
      const tagName = selectedTagName();
      if (total === 0) {
        status.textContent = 'No matching games found' + (tagName ? ' with the tag "' + tagName + '"' : '') + '.';
      } else {
        const from = fromIndex + 1;
        const to = Math.min(total, fromIndex + pageSize);
        status.textContent = 'Showing ' + from + ' - ' + to + ' of ' + total + ' games'
          + (tagName ? ' with the tag "' + tagName + '"' : '');
      }
    }

    if (empty) {
      empty.hidden = total > 0;
      const title = empty.querySelector('b');
      const description = empty.querySelector('span');
      const keyword = text(search && search.value);
      if (total === 0 && (keyword || activeTag !== 'ALL')) {
        if (title) title.textContent = 'No matching games found.';
        if (description) description.textContent = 'Try a different keyword or select another tag.';
      }
    }

    renderPager();
  }

  function apply() {
    const keyword = text(search && search.value);

    filteredCards = cards.filter(card => {
      const haystack = [
        card.dataset.name,
        card.dataset.code,
        card.dataset.category,
        card.dataset.provider
      ].map(text).join(' ');

      const keywordOk = !keyword || haystack.includes(keyword);
      const tagOk = activeTag === 'ALL' || cardTags(card).includes(activeTag);
      return keywordOk && tagOk;
    });

    filteredCards.sort((a, b) => {
      if (sort === 'az') {
        return String(a.dataset.name || '').localeCompare(String(b.dataset.name || ''), 'en');
      }
      if (sort === 'bet') {
        return number(a.dataset.minBet) - number(b.dataset.minBet);
      }
      return number(b.dataset.id) - number(a.dataset.id);
    });

    const maxPage = Math.max(1, Math.ceil(filteredCards.length / pageSize));
    if (currentPage > maxPage) currentPage = maxPage;
    render();
  }

  if (search) {
    search.addEventListener('input', () => {
      currentPage = 1;
      apply();
    });
  }

  document.querySelectorAll('[data-sort]').forEach(button => {
    button.addEventListener('click', () => {
      sort = button.dataset.sort || 'new';
      currentPage = 1;
      document.querySelectorAll('[data-sort]').forEach(item => {
        item.classList.toggle('is-active', item === button);
      });
      apply();
    });
  });

  tagButtons.forEach(button => {
    button.addEventListener('click', () => {
      activeTag = code(button.dataset.gameTag) || 'ALL';
      currentPage = 1;
      tagButtons.forEach(item => item.classList.toggle('is-active', item === button));
      apply();
    });
  });

  if (pager) {
    pager.addEventListener('click', event => {
      const button = event.target.closest('[data-lobby-page]');
      if (!button || button.disabled) return;
      const page = Number(button.dataset.lobbyPage);
      if (!Number.isInteger(page) || page < 1 || page === currentPage) return;
      currentPage = page;
      render();
      grid.scrollIntoView({ behavior: 'smooth', block: 'start' });
    });
  }

  apply();
})();
