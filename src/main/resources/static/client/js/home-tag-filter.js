(() => {
  'use strict';

  function normalize(value) {
    return String(value || '').trim().toUpperCase();
  }

  function splitTags(value) {
    return String(value || '')
      .split(',')
      .map(normalize)
      .filter(Boolean);
  }

  function initHomeTagFilter() {
    const tabs = document.getElementById('homeGameTagTabs');
    const grid = document.getElementById('homeTagGameGrid');
    const status = document.getElementById('homeGameTagStatus');
    const empty = document.getElementById('homeTagGameEmpty');
    const pager = document.getElementById('homeTagPagination');

    if (!tabs || !grid) return;

    const cards = Array.from(grid.querySelectorAll('.home-tag-game-card'));
    const buttons = Array.from(tabs.querySelectorAll('[data-home-game-tag]'));
    const pageSize = 10;
    let selectedTag = 'ALL';
    let currentPage = 1;
    let filteredCards = cards.slice();

    function activeTagLabel() {
      const activeButton = buttons.find(button => normalize(button.dataset.homeGameTag) === selectedTag);
      return activeButton?.querySelector('span')?.textContent?.trim() || selectedTag;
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

      parts.push('<button type="button" data-home-tag-page="' + Math.max(1, currentPage - 1) + '" '
        + (currentPage === 1 ? 'disabled' : '') + ' aria-label="Previous page">&lt;</button>');

      if (start > 1) {
        parts.push('<button type="button" data-home-tag-page="1">1</button>');
        if (start > 2) parts.push('<span>...</span>');
      }

      for (let page = start; page <= end; page += 1) {
        parts.push('<button type="button" data-home-tag-page="' + page + '" class="'
          + (page === currentPage ? 'is-active' : '') + '">' + page + '</button>');
      }

      if (end < totalPages) {
        if (end < totalPages - 1) parts.push('<span>...</span>');
        parts.push('<button type="button" data-home-tag-page="' + totalPages + '">' + totalPages + '</button>');
      }

      parts.push('<button type="button" data-home-tag-page="' + Math.min(totalPages, currentPage + 1) + '" '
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

      buttons.forEach(button => {
        const active = normalize(button.dataset.homeGameTag) === selectedTag;
        button.classList.toggle('is-active', active);
        button.setAttribute('aria-pressed', active ? 'true' : 'false');
      });

      if (status) {
        if (total === 0) {
          status.textContent = selectedTag === 'ALL'
            ? 'No games to display'
            : activeTagLabel() + ': no games available';
        } else {
          const from = fromIndex + 1;
          const to = Math.min(total, fromIndex + pageSize);
          const prefix = selectedTag === 'ALL' ? '' : activeTagLabel() + ' • ';
          status.textContent = prefix + 'Showing ' + from + ' - ' + to + ' of ' + total + ' games';
        }
      }

      if (empty) empty.hidden = total > 0;
      renderPager();
    }

    function apply(tagCode) {
      selectedTag = normalize(tagCode || 'ALL');
      currentPage = 1;
      filteredCards = cards.filter(card => {
        const tags = splitTags(card.dataset.homeTags);
        return selectedTag === 'ALL' || tags.includes(selectedTag);
      });
      render();
    }

    tabs.addEventListener('click', event => {
      const button = event.target.closest('[data-home-game-tag]');
      if (!button) return;
      apply(button.dataset.homeGameTag);
    });

    if (pager) {
      pager.addEventListener('click', event => {
        const button = event.target.closest('[data-home-tag-page]');
        if (!button || button.disabled) return;
        const page = Number(button.dataset.homeTagPage);
        if (!Number.isInteger(page) || page < 1 || page === currentPage) return;
        currentPage = page;
        render();
        document.getElementById('homeTagGameSection')?.scrollIntoView({ behavior: 'smooth', block: 'start' });
      });
    }

    apply('ALL');
  }

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initHomeTagFilter);
  } else {
    initHomeTagFilter();
  }
})();
