(function(){
  const api = (window.SLOTS_MJ && window.SLOTS_MJ.apiSpin) ? window.SLOTS_MJ.apiSpin : '/api/games/SLOTS_MJ_01/spin';

  const reelsEl = document.getElementById('sjReels');
  const btnSpin = document.getElementById('sjSpin');
  const betInput = document.getElementById('sjBet');
  const balEl = document.getElementById('sjBalance');
  const jpEl = document.getElementById('sjJackpot');
  const fsBox = document.getElementById('sjFsBox');
  const fsEl = document.getElementById('sjFs');

  const btnRules = document.getElementById('sjBtnRules');
  const btnPay = document.getElementById('sjBtnPaytable');
  const modalRules = document.getElementById('sjRules');
  const modalPay = document.getElementById('sjPaytable');

  const betMinus = document.getElementById('sjBetMinus');
  const betPlus = document.getElementById('sjBetPlus');

  let isBusy = false;

  const SYM_LABEL = {
    'FA': '發',
    'ZH': '中',
    'WAN': '萬',
    'BAM3': '|||',
    'DOT2': '••',
    'FRAME': '▢',
    'DOT5': '⦿',
    'DOT3': '●●●',
    'BAM1': '|',
    'WILD': 'WILD',
    'SCATTER': 'S'
  };

  function fmt(n){
    try{ return new Intl.NumberFormat('en-US').format(n); }catch(e){ return String(n); }
  }

  function openModal(el){
    el.classList.add('is-open');
    el.setAttribute('aria-hidden','false');
  }
  function closeModal(el){
    el.classList.remove('is-open');
    el.setAttribute('aria-hidden','true');
  }
  document.addEventListener('click',(e)=>{
    const btn = e.target.closest('[data-close]');
    if(!btn) return;
    const id = btn.getAttribute('data-close');
    const el = document.getElementById(id);
    if(el) closeModal(el);
  });
  if(btnRules) btnRules.addEventListener('click', ()=>openModal(modalRules));
  if(btnPay) btnPay.addEventListener('click', ()=>openModal(modalPay));
  [modalRules, modalPay].forEach(m=>{
    if(!m) return;
    m.addEventListener('click',(e)=>{
      if(e.target === m) closeModal(m);
    });
  });

  function clampBet(v){
    v = Number(v||0);
    if(isNaN(v) || v < 10) v = 10;
    v = Math.round(v/10)*10;
    return v;
  }
  function bumpBet(delta){
    betInput.value = clampBet(Number(betInput.value)+delta);
  }
  if(betMinus) betMinus.addEventListener('click', ()=>bumpBet(-10));
  if(betPlus) betPlus.addEventListener('click', ()=>bumpBet(10));
  if(betInput) betInput.addEventListener('change', ()=>{ betInput.value = clampBet(betInput.value); });

  // --- Grid rendering ---
  function ensureGrid(){
    if(!reelsEl) return;
    reelsEl.innerHTML = '';
    for(let r=0;r<5;r++){
      const col = document.createElement('div');
      col.className='reel';
      col.dataset.reel = String(r);
      for(let y=0;y<4;y++){
        const cell = document.createElement('div');
        cell.className='cell';
        cell.dataset.pos = `${r},${y}`;
        const tile = document.createElement('div');
        tile.className='tile';
        const t1 = document.createElement('div');
        t1.className='tile__top';
        const mid = document.createElement('div');
        mid.className='tile__mid';
        const bot = document.createElement('div');
        bot.className='tile__bot';
        tile.appendChild(t1); tile.appendChild(mid); tile.appendChild(bot);
        cell.appendChild(tile);
        col.appendChild(cell);
      }
      reelsEl.appendChild(col);
    }
  }

  function paintCell(cell, sym, gold){
    const tile = cell.querySelector('.tile');
    tile.classList.remove('is-wild','is-scatter','is-gold');
    tile.dataset.sym = sym;
    if(gold) tile.classList.add('is-gold');
    if(sym === 'WILD') tile.classList.add('is-wild');
    if(sym === 'SCATTER') tile.classList.add('is-scatter');
    tile.querySelector('.tile__mid').textContent = SYM_LABEL[sym] || sym;
  }

  function renderGrid(grid, goldMask){
    for(let r=0;r<5;r++){
      for(let y=0;y<4;y++){
        const cell = reelsEl.querySelector(`.cell[data-pos="${r},${y}"]`);
        if(!cell) continue;
        const sym = grid[r][y];
        const gold = goldMask && goldMask[r] ? !!goldMask[r][y] : false;
        paintCell(cell, sym, gold);
      }
    }
  }

  function highlight(posList){
    posList.forEach(([r,y])=>{
      const cell = reelsEl.querySelector(`.cell[data-pos="${r},${y}"] .tile`);
      if(cell) cell.classList.add('is-win');
    });
  }
  function clearHighlight(){
    reelsEl.querySelectorAll('.tile.is-win').forEach(el=>el.classList.remove('is-win'));
  }

  function pop(posList){
    posList.forEach(([r,y])=>{
      const tile = reelsEl.querySelector(`.cell[data-pos="${r},${y}"] .tile`);
      if(tile) tile.classList.add('is-pop');
    });
  }

  function resetPop(){
    reelsEl.querySelectorAll('.tile.is-pop').forEach(el=>el.classList.remove('is-pop'));
  }

  function setMultiplier(mult){
    reelsEl.querySelectorAll('.reel').forEach(el=>el.classList.toggle('mult', false));
    // show current multiplier on each reel header via CSS var
    reelsEl.style.setProperty('--sj-mult', String(mult||1));
  }

  // Initial placeholder
  ensureGrid();
  const emptyGrid = Array.from({length:5},()=>Array.from({length:4},()=>['FA','ZH','WAN','DOT2'][Math.floor(Math.random()*4)]));
  renderGrid(emptyGrid, null);

  async function doSpin(){
    if(isBusy) return;
    isBusy = true;
    btnSpin && btnSpin.classList.add('is-busy');
    clearHighlight(); resetPop();

    const bet = clampBet(betInput.value);
    betInput.value = bet;

    // quick local spin animation
    reelsEl.classList.add('is-spinning');
    await new Promise(r=>setTimeout(r, 420));

    try{
      const res = await fetch(api, {
        method:'POST',
        headers:{'Content-Type':'application/json'},
        body: JSON.stringify({bet})
      });
      const data = await res.json();
      reelsEl.classList.remove('is-spinning');

      if(data && typeof data.jackpotPool !== 'undefined') jpEl.textContent = fmt(data.jackpotPool);
      if(data && typeof data.balance !== 'undefined') balEl.textContent = fmt(data.balance);
      if(data && typeof data.freeSpinsRemaining !== 'undefined'){
        const fs = Number(data.freeSpinsRemaining||0);
        if(fs > 0){ fsBox.style.display='flex'; fsEl.textContent = String(fs); }
        else { fsBox.style.display='none'; fsEl.textContent='0'; }
      }

      const steps = (data && data.steps) ? data.steps : [];
      await playSteps(steps);

      if(data && data.jackpotHit){
        toast(`JACKPOT +${fmt(data.jackpotWin)} chip`);
      } else if(data && data.win > 0){
        toast(`Thắng +${fmt(data.win)} chip`);
      }
    }catch(err){
      reelsEl.classList.remove('is-spinning');
      toast('Lỗi khi quay: ' + (err && err.message ? err.message : err));
    }finally{
      isBusy = false;
      btnSpin && btnSpin.classList.remove('is-busy');
    }
  }

  function toast(msg){
    const t = document.createElement('div');
    t.className='sjtoast';
    t.textContent=msg;
    document.body.appendChild(t);
    setTimeout(()=>t.classList.add('show'), 30);
    setTimeout(()=>{ t.classList.remove('show'); setTimeout(()=>t.remove(), 240); }, 2100);
  }

  async function playSteps(steps){
    if(!steps || !steps.length) return;
    for(let i=0;i<steps.length;i++){
      const st = steps[i];
      const grid = st.grid;
      const gold = st.goldMask;
      const mult = st.multiplier;
      const wins = st.wins || [];
      setMultiplier(mult||1);
      renderGrid(grid, gold);

      await new Promise(r=>setTimeout(r, 120));
      if(wins.length){
        // highlight all win positions
        const allPos = [];
        wins.forEach(w=>{
          (w.positions||[]).forEach(p=>allPos.push(p));
        });
        highlight(allPos);
        await new Promise(r=>setTimeout(r, 520));
        pop(allPos);
        await new Promise(r=>setTimeout(r, 320));
        clearHighlight();
        resetPop();
      } else {
        await new Promise(r=>setTimeout(r, 220));
      }
    }
  }

  if(btnSpin) btnSpin.addEventListener('click', doSpin);
  document.addEventListener('keydown', (e)=>{
    if(e.code === 'Space'){
      const active = document.activeElement;
      if(active && (active.tagName==='INPUT' || active.tagName==='TEXTAREA')) return;
      e.preventDefault();
      doSpin();
    }
    if(e.code === 'Escape'){
      closeModal(modalRules);
      closeModal(modalPay);
    }
  });

})();
