(function () {
  const grid = document.getElementById('lobbyPageGrid');
  if (!grid) return;
  const cards = Array.from(grid.querySelectorAll('.lobby-page-card'));
  const search = document.getElementById('lobbyPageSearch');
  const status = document.getElementById('lobbyPageStatus');
  const empty = document.getElementById('lobbyPageEmpty');
  let sort = 'new';

  function text(v) { return String(v || '').toLowerCase(); }
  function number(v) { const n = Number(v || 0); return Number.isFinite(n) ? n : 0; }

  function apply() {
    const kw = text(search && search.value);
    let visible = cards.filter(card => {
      const haystack = [card.dataset.name, card.dataset.code, card.dataset.category, card.dataset.provider].map(text).join(' ');
      const kwOk = !kw || haystack.includes(kw);
      return kwOk;
    });

    visible.sort((a, b) => {
      if (sort === 'az') return String(a.dataset.name || '').localeCompare(String(b.dataset.name || ''), 'vi');
      if (sort === 'bet') return number(a.dataset.minBet) - number(b.dataset.minBet);
      return number(b.dataset.id) - number(a.dataset.id);
    });

    cards.forEach(card => card.hidden = true);
    visible.forEach(card => { card.hidden = false; grid.appendChild(card); });
    if (status) status.textContent = 'Đang hiển thị ' + visible.length + ' / ' + cards.length + ' game';
    if (empty) empty.hidden = visible.length > 0;
  }

  if (search) search.addEventListener('input', apply);
  document.querySelectorAll('[data-sort]').forEach(btn => {
    btn.addEventListener('click', () => {
      sort = btn.dataset.sort || 'new';
      document.querySelectorAll('[data-sort]').forEach(b => b.classList.toggle('is-active', b === btn));
      apply();
    });
  });
  apply();
})();
