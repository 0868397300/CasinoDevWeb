/*
  Simple client for the "Slot Machine - Sweet Bonanza" demo.
  - POST /api/games/SLOTS_MJ_01/spin { bet, lines }
  - Update balance, jackpot pool, grid UI
*/

(function () {
  const wrap = document.querySelector('.slots-wrap');
  if (!wrap) return;

  const gameCode = wrap.getAttribute('data-game-code') || 'SLOTS_MJ_01';

  const elBalance = document.getElementById('balanceValue');
  const elPool = document.getElementById('jackpotPoolValue');
  const betInput = document.getElementById('betInput');
  const linesSelect = document.getElementById('linesSelect');
  const spinBtn = document.getElementById('spinBtn');
  const autoBtn = document.getElementById('autoBtn');

  const resultText = document.getElementById('resultText');
  const winValue = document.getElementById('winValue');
  const jackpotLine = document.getElementById('jackpotLine');
  const jackpotWinValue = document.getElementById('jackpotWinValue');

  const gridRoot = document.getElementById('slotsGrid');
  const cells = Array.from(gridRoot.querySelectorAll('.slot-cell'));
  const symbols = Array.from(gridRoot.querySelectorAll('.slot-symbol'));

  function fmt(n) {
    try { return Number(n).toLocaleString('en-US'); } catch (e) { return String(n); }
  }

  async function refreshMe() {
    try {
      const r = await fetch('/api/me', { credentials: 'same-origin' });
      const j = await r.json();
      if (typeof j.balance === 'number') elBalance.textContent = fmt(j.balance);
    } catch (e) {
      // ignore
    }
  }

  function setGrid(grid) {
    // grid: [rows][reels]
    if (!Array.isArray(grid)) return;
    const flat = [];
    for (let r = 0; r < grid.length; r++) {
      for (let c = 0; c < grid[r].length; c++) flat.push(grid[r][c]);
    }
    for (let i = 0; i < symbols.length; i++) {
      symbols[i].textContent = flat[i] ?? '?';
    }
  }

  function clearHighlights() {
    cells.forEach(c => {
      c.classList.remove('is-win');
      c.classList.remove('is-jackpot');
    });
  }

  function highlightJackpotMiddleRow() {
    // middle row cells are indexes 5..9 (3 rows x 5)
    for (let i = 5; i < 10 && i < cells.length; i++) cells[i].classList.add('is-jackpot');
  }

  async function spinOnce() {
    const bet = Number(betInput.value || 0);
    const lines = Number(linesSelect.value || 0) || null;

    if (!bet || bet <= 0) {
      resultText.textContent = 'Bet must be greater than 0';
      return;
    }

    spinBtn.disabled = true;
    autoBtn.disabled = true;
    resultText.textContent = 'Spinning...';
    winValue.textContent = '0';
    jackpotLine.style.display = 'none';
    clearHighlights();

    try {
      const r = await fetch(`/api/games/${encodeURIComponent(gameCode)}/spin`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ bet, lines }),
        credentials: 'same-origin'
      });

      const j = await r.json();
      if (!r.ok) {
        resultText.textContent = j && j.message ? j.message : 'Bet error';
        return;
      }

      if (typeof j.balance === 'number') elBalance.textContent = fmt(j.balance);
      if (typeof j.jackpotPool === 'number') elPool.textContent = fmt(j.jackpotPool);

      setGrid(j.grid);

      const payout = Number(j.payout || 0);
      winValue.textContent = fmt(payout);

      if (j.jackpotTriggered) {
        jackpotLine.style.display = '';
        jackpotWinValue.textContent = fmt(j.jackpotWin || 0);
        highlightJackpotMiddleRow();
        resultText.textContent = 'JACKPOT!';
      } else if (payout > 0) {
        resultText.textContent = 'You win!';
        cells.forEach(c => c.classList.add('is-win'));
      } else {
        resultText.textContent = 'No win';
      }
    } catch (e) {
      resultText.textContent = 'Unable to reach the API';
    } finally {
      spinBtn.disabled = false;
      autoBtn.disabled = false;
    }
  }

  async function autoSpin(times) {
    let n = times;
    autoBtn.disabled = true;
    spinBtn.disabled = true;
    while (n > 0) {
      await spinOnce();
      n--;
      // small delay
      await new Promise(res => setTimeout(res, 250));
    }
    autoBtn.disabled = false;
    spinBtn.disabled = false;
  }

  spinBtn.addEventListener('click', spinOnce);
  autoBtn.addEventListener('click', () => autoSpin(10));

  // initial
  refreshMe();
})();
