(function () {
  const root = document.querySelector('[data-leaderboard-page]');
  if (!root) return;

  const $ = (s) => document.querySelector(s);
  const fmt = (n) => {
    try { return Number(n || 0).toLocaleString('en-US'); }
    catch (e) { return String(n || 0); }
  };
  const safe = (v, fb = '') => String(v == null || v === '' ? fb : v);

  const state = {
    scope: 'DAILY',
    gameCode: '',
    gamesLoaded: false
  };

  function scopeTitle(scope) {
    if (scope === 'WEEKLY') return 'Top players this week';
    if (scope === 'MONTHLY') return 'Top players this month';
    return 'Top players today';
  }

  function avatarText(name) {
    const s = safe(name, 'U').trim();
    return s ? s.charAt(0).toUpperCase() : 'U';
  }

  function rankClass(rank) {
    if (Number(rank) === 1) return ' rank-1';
    if (Number(rank) === 2) return ' rank-2';
    if (Number(rank) === 3) return ' rank-3';
    return '';
  }

  function renderGames(games) {
    const select = $('#leaderboardGameFilter');
    if (!select || state.gamesLoaded) return;
    const current = select.value;
    const options = ['<option value="">All games</option>'];
    (Array.isArray(games) ? games : []).forEach(g => {
      const code = safe(g.gameCode || g.game_code, '');
      const name = safe(g.gameName || g.game_name, code || 'Game');
      if (code) options.push(`<option value="${code}">${name}</option>`);
    });
    select.innerHTML = options.join('');
    select.value = current;
    state.gamesLoaded = true;
  }

  function podiumCard(row, slot) {
    if (!row) return `<div class="leaderboard-podium-card leaderboard-podium-card--empty"><span>Rank ${slot} is vacant</span></div>`;
    const name = safe(row.maskedUsername || row.username, 'Player');
    const rank = Number(row.rank || slot);
    return `
      <div class="leaderboard-podium-card leaderboard-podium-card--${rank}${row.currentUser ? ' is-current-user' : ''}">
        <div class="leaderboard-podium-card__rank">#${rank}</div>
        <div class="leaderboard-avatar">${avatarText(name)}</div>
        <b>${name}</b>
        <strong>${safe(row.scoreText, fmt(row.score))}</strong>
        <small>${safe(row.gameName, 'Overall')}</small>
      </div>`;
  }

  function renderPodium(rows) {
    const box = $('#leaderboardPodium');
    if (!box) return;
    const list = Array.isArray(rows) ? rows.slice(0, 3) : [];
    const first = list.find(r => Number(r.rank) === 1) || list[0];
    const second = list.find(r => Number(r.rank) === 2) || list[1];
    const third = list.find(r => Number(r.rank) === 3) || list[2];
    box.innerHTML = podiumCard(second, 2) + podiumCard(first, 1) + podiumCard(third, 3);
  }

  function rowTemplate(row) {
    const rank = Number(row.rank || 0);
    const name = safe(row.maskedUsername || row.username, 'Player');
    const score = safe(row.scoreText, fmt(row.score));
    const game = safe(row.gameName, row.gamesCount > 1 ? `${row.gamesCount} games` : 'Overall');
    const gamesCount = Number(row.gamesCount || 0);
    const gameMeta = state.gameCode ? game : (gamesCount > 1 ? `${gamesCount} scoring games` : game);
    return `
      <div class="leaderboard-row${rankClass(rank)}${row.currentUser ? ' is-current-user' : ''}">
        <div class="leaderboard-row__rank">#${rank || '-'}</div>
        <div class="leaderboard-avatar">${avatarText(name)}</div>
        <div class="leaderboard-row__main">
          <div class="leaderboard-row__name">
            <b>${name}</b>
            ${row.currentUser ? '<span>You</span>' : ''}
          </div>
          <div class="leaderboard-row__meta">${gameMeta}</div>
        </div>
        <div class="leaderboard-row__score">
          <strong>${score}</strong>
          <small>points</small>
        </div>
      </div>`;
  }

  function renderMyRank(myRank) {
    const rankEl = $('#leaderboardMyRank');
    const scoreEl = $('#leaderboardMyScore');
    if (!rankEl || !scoreEl) return;
    if (!myRank) {
      rankEl.textContent = '--';
      scoreEl.textContent = 'No points yet';
      return;
    }
    rankEl.textContent = `#${safe(myRank.rank, '--')}`;
    scoreEl.textContent = safe(myRank.scoreText, fmt(myRank.score));
  }

  function setStatus(text) {
    const el = $('#leaderboardStatus');
    if (el) el.textContent = text;
  }

  async function loadLeaderboard() {
    try {
      setStatus('Loading data...');
      const params = new URLSearchParams();
      params.set('scope', state.scope);
      params.set('limit', '30');
      if (state.gameCode) params.set('gameCode', state.gameCode);

      const res = await fetch(`/api/leaderboards?${params.toString()}`, {
        cache: 'no-store',
        headers: { 'Accept': 'application/json' }
      });
      if (!res.ok) throw new Error('API error');
      const data = await res.json();
      const rows = Array.isArray(data.rows) ? data.rows : [];

      renderGames(data.games || []);
      renderPodium(rows);
      renderMyRank(data.myRank || null);

      $('#leaderboardTitle') && ($('#leaderboardTitle').textContent = scopeTitle(state.scope));
      $('#leaderboardPeriod') && ($('#leaderboardPeriod').textContent = safe(data.period?.text, 'No ranking period available'));
      $('#leaderboardPlayerCount') && ($('#leaderboardPlayerCount').textContent = safe(data.summary?.playerCountText, '0'));
      $('#leaderboardTopScore') && ($('#leaderboardTopScore').textContent = safe(data.summary?.topScoreText, '0'));
      $('#leaderboardTotalScore') && ($('#leaderboardTotalScore').textContent = safe(data.summary?.totalScoreText, '0'));

      const list = $('#leaderboardList');
      if (!list) return;
      if (!rows.length) {
        list.innerHTML = '<div class="leaderboard-empty"><b>No leaderboard data yet.</b></div>';
        setStatus('No data');
      } else {
        list.innerHTML = rows.map(rowTemplate).join('');
        setStatus(`${fmt(rows.length)} players`);
      }
    } catch (e) {
      const list = $('#leaderboardList');
      if (list) list.innerHTML = '<div class="leaderboard-empty"><b>Unable to load the leaderboard.</b></div>';
      setStatus('API connection lost');
    }
  }

  document.querySelectorAll('[data-lb-scope]').forEach(btn => {
    btn.addEventListener('click', () => {
      document.querySelectorAll('[data-lb-scope]').forEach(b => b.classList.remove('is-active'));
      btn.classList.add('is-active');
      state.scope = btn.getAttribute('data-lb-scope') || 'DAILY';
      loadLeaderboard();
    });
  });

  $('#leaderboardGameFilter')?.addEventListener('change', (e) => {
    state.gameCode = e.target.value || '';
    loadLeaderboard();
  });

  $('#leaderboardRefresh')?.addEventListener('click', () => loadLeaderboard());

  loadLeaderboard();
  setInterval(loadLeaderboard, 15000);
})();
