(function(){
  const api = (window.SLOTS_MJ && window.SLOTS_MJ.apiSpin) ? window.SLOTS_MJ.apiSpin : '/api/games/SLOTS_MJ_01/spin';
  // Used to restore Scatter/FreeSpins state after a page refresh.
  const apiState = (window.SLOTS_MJ && window.SLOTS_MJ.apiState)
    ? window.SLOTS_MJ.apiState
    : (api.endsWith('/spin') ? api.slice(0, -('/spin'.length)) + '/state' : (api + '/state'));
  const reelsEl = document.getElementById('sjReels');
  const btnSpin = document.getElementById('sjSpin');
  const betInput = document.getElementById('sjBet');
  const balEl = document.getElementById('sjBalance');
  const jpEl = document.getElementById('sjJackpot');
  const fsBox = document.getElementById('sjFsBox');
  const fsEl = document.getElementById('sjFs');

  const multBar = document.getElementById('sjMultBar');
  const roundWinEl = document.getElementById('sjRoundWin');
  const cascadeWinEl = document.getElementById('sjCascadeWin');
  const cascadeListEl = document.getElementById('sjCascadeList');
  const jpRow = document.getElementById('sjJpRow');
  const jpWinEl = document.getElementById('sjJpWin');
  const msgEl = document.getElementById('sjMsg');

  const autoCountEl = document.getElementById('sjAutoCount');
  const autoStartBtn = document.getElementById('sjAutoStart');
  const autoStopBtn = document.getElementById('sjAutoStop');

  const buyScatterBtn = document.getElementById('sjBuyScatter');
  const buyScatterCostEl = document.getElementById('sjBuyScatterCost');

  const btnRules = document.getElementById('sjBtnRules');
  const btnPay = document.getElementById('sjBtnPaytable');
  const modalRules = document.getElementById('sjRules');
  const modalPay = document.getElementById('sjPaytable');
  const modalFsSummary = document.getElementById('sjFsSummary');
  const fsTotalEl = document.getElementById('sjFsTotalWin');
  const rootEl = document.querySelector('.slotsmj');
  const slotLiveConfig = document.getElementById('slotLiveConfig');

  const betMinus = document.getElementById('sjBetMinus');
  const betPlus = document.getElementById('sjBetPlus');
  const sjConfirm = document.getElementById('sjConfirm');
  const sjConfirmBadge = document.getElementById('sjConfirmBadge');
  const sjConfirmTitle = document.getElementById('sjConfirmTitle');
  const sjConfirmMessage = document.getElementById('sjConfirmMessage');
  const sjConfirmPrice = document.getElementById('sjConfirmPrice');
  const sjConfirmCancel = document.getElementById('sjConfirmCancel');
  const sjConfirmOk = document.getElementById('sjConfirmOk');

  const REELS = 5;
  const ROWS = 5;

  let isBusy = false;
  let scatterSessionActive = false;
  let scatterSessionTotal = 0;
  let currentAbort = null;
  let rollingCtl = null;
  let lastGrid = null;
  let autoRunning = false;
  let autoStopRequested = false;
  let autoRemain = 0;
  let autoInitial = 0;

  // Bet is locked during Scatter / Free Spins.
  let betLocked = false;
  let betLockedValue = null;

  const SPRITE_BASE = '/client/img/slots-mj/sprites/';
  const SPRITE = {
    FA: 'FA.png',
    ZH: 'ZH.png',
    WAN: 'WAN.png',
    BAM3: 'BAM3.png',
    DOT2: 'DOT2.png',
    FRAME: 'FRAME.png',
    DOT5: 'DOT5.png',
    DOT3: 'DOT3.png',
    BAM1: 'BAM1.png',
    WILD: 'WILD.png',
    SCATTER: 'SCATTER.png'
  };
  // Paytable coefficients in tenths-of-bet.
  // Example: 4 = 0.4x bet. If matched symbols > 5, each extra symbol adds +1.0x bet.
  const PAYTABLE = {
    FA:    {3:9,  4:14, 5:20},
    ZH:    {3:8,  4:12, 5:17},
    WAN:   {3:5,  4:8,  5:12},
    BAM3:  {3:4,  4:7,  5:11},
    DOT2:  {3:1,  4:2,  5:4},
    FRAME: {3:7,  4:11, 5:16},
    DOT5:  {3:4,  4:6,  5:10},
    DOT3:  {3:3,  4:5,  5:8},
    BAM1:  {3:2,  4:3,  5:5},
    WILD:  {3:10, 4:16, 5:24}
  };
  const SCATTER_PAY = {3:4, 4:10, 5:20};
  const PAY_DIV = 10;

  // --- External audio assets (loop BGM + lively SFX, no synthetic buzzing) ---
// Files live here:
//   src/main/resources/static/client/audio/slots-mj/
// Filenames used:
//   bgm.wav
//   explode1.wav, explode2.wav, explode3.wav
//   scatter.wav
//   click.wav
const soundBtn = document.getElementById('sjSoundToggle');
let audioEnabled = false;

const SND_BASE = '/client/audio/slots-mj/';
const SND = {
  bgm: null,
  pools: { explode: [], scatter: [], click: [] }
};

function makeAudio(src, { loop=false, volume=1 } = {}) {
  const a = new Audio(src);
  a.preload = 'auto';
  a.loop = loop;
  a.volume = volume;
  a.playsInline = true;
  return a;
}

function safePlay(a) {
  if (!a) return;
  const p = a.play();
  if (p && typeof p.catch === 'function') p.catch(() => {});
}

function safeStop(a) {
  if (!a) return;
  try { a.pause(); } catch(e) {}
  try { a.currentTime = 0; } catch(e) {}
}

function fadeTo(a, target, ms) {
  if (!a) return;
  const start = a.volume;
  const t0 = performance.now();
  const tick = () => {
    const t = Math.min(1, (performance.now() - t0) / ms);
    a.volume = start + (target - start) * t;
    if (t < 1) requestAnimationFrame(tick);
  };
  requestAnimationFrame(tick);
}

function initSoundAssets() {
  if (!SND.bgm) SND.bgm = makeAudio(SND_BASE + 'bgm.wav', { loop: true, volume: 0.0 });

  if (SND.pools.explode.length === 0) {
    const files = ['explode1.wav', 'explode2.wav', 'explode3.wav'];
    // Pool to allow overlaps (cascades feel "dense")
    for (let i = 0; i < 8; i++) {
      const f = files[i % files.length];
      SND.pools.explode.push(makeAudio(SND_BASE + f, { loop: false, volume: 0.7 }));
    }
  }

  if (SND.pools.scatter.length === 0) {
    for (let i = 0; i < 3; i++) SND.pools.scatter.push(makeAudio(SND_BASE + 'scatter.wav', { loop: false, volume: 0.75 }));
  }

  if (SND.pools.click.length === 0) {
    for (let i = 0; i < 4; i++) SND.pools.click.push(makeAudio(SND_BASE + 'click.wav', { loop: false, volume: 0.35 }));
  }
}

function playFromPool(key, { volume=1, rateMin=0.95, rateMax=1.05 } = {}) {
  const pool = (SND.pools[key] || []);
  if (pool.length === 0) return;

  // find a free element; otherwise reuse the first
  const a = pool.find(x => x.paused || x.ended) || pool[0];

  try { a.pause(); } catch(e) {}
  try { a.currentTime = 0; } catch(e) {}

  // Random playbackRate for variation (works in most modern browsers)
  try {
    a.playbackRate = rateMin + Math.random() * (rateMax - rateMin);
  } catch(e) {}

  a.volume = Math.max(0, Math.min(1, volume));
  safePlay(a);
}

function startBgm() {
  initSoundAssets();
  safePlay(SND.bgm);               // must be user-gesture unlocked (toggle click)
  fadeTo(SND.bgm, 0.18, 650);      // fade-in
}

function stopBgm() {
  if (!SND.bgm) return;
  fadeTo(SND.bgm, 0.0, 300);
  setTimeout(() => safeStop(SND.bgm), 330);
}

// Called per cascade/explosion
function boom(intensity) {
  if (!audioEnabled) return;
  const k = Math.max(1, Math.min(25, Number(intensity || 1)));
  const v = Math.min(1, 0.45 + k * 0.02);
  playFromPool('explode', { volume: v, rateMin: 0.92, rateMax: 1.06 });
}

// Enter scatter / free spins
function blip() {
  if (!audioEnabled) return;
  playFromPool('scatter', { volume: 0.85, rateMin: 0.98, rateMax: 1.03 });
}

function clickSfx() {
  if (!audioEnabled) return;
  playFromPool('click', { volume: 0.35, rateMin: 0.96, rateMax: 1.04 });
}

function setSound(on) {
  audioEnabled = !!on;
  if (soundBtn) soundBtn.classList.toggle('is-on', audioEnabled);
  if (audioEnabled) startBgm();
  else stopBgm();
}

document.addEventListener('visibilitychange', () => {
  if (!SND.bgm) return;
  if (document.hidden) {
    try { SND.bgm.pause(); } catch(e) {}
  } else {
    if (audioEnabled) safePlay(SND.bgm);
  }
});


  function cfgName(cfg){ return cfg?.oddsProfile?.name || cfg?.oddsProfile?.code || cfg?.ruleset?.config?.name || ('Ruleset v' + (cfg?.ruleset?.version || '?')); }
  function cfgRule(cfg){ return cfg?.ruleset?.config || {}; }
  function cfgOdds(cfg){ return cfg?.oddsProfile?.params || cfg?.odds || {}; }
  function renderRuleConfig(cfg){
    if(!slotLiveConfig) return;
    cfg = cfg || {};
    const rule = cfgRule(cfg), odds = cfgOdds(cfg);
    const paytable = odds.paytable || odds.payTable || {};
    const symbols = Object.keys(paytable).slice(0,6).join(', ') || 'Using database paytable';
    slotLiveConfig.querySelector('small').textContent = cfgName(cfg);
    slotLiveConfig.querySelector('.slot-live-config__grid').innerHTML = `
      <div class="slot-live-config__item"><span>Engine</span><b>${rule.engine || 'SLOTS_MJ'}</b></div>
      <div class="slot-live-config__item"><span>Rows/Reels</span><b>${rule.rows || 5}x${rule.reels || 5}</b></div>
      <div class="slot-live-config__item"><span>Buy feature</span><b>x${rule.buyFeatureCostX || 75}</b></div>
      <div class="slot-live-config__item"><span>Max win</span><b>x${rule.maxWinX || odds.maxWinX || '?'}</b></div>
      <div class="slot-live-config__item slot-live-config__wide"><span>Active paytable</span><b>${symbols}</b></div>`;
  }
  async function loadRuleConfig(){
    try{
      const r = await fetch(apiState, {credentials:'same-origin'});
      const j = await r.json();
      if(r.ok) renderRuleConfig(j.ruleConfig || j?.state?.ruleConfig || {});
    }catch(e){ if(slotLiveConfig) slotLiveConfig.querySelector('small').textContent = 'Unable to load configuration'; }
  }

function fmt(n){
    try{ return new Intl.NumberFormat('en-US').format(n); }catch(e){ return String(n); }
  }

  function parseNum(text){
    if(text == null) return 0;
    const s = String(text).replace(/,/g,'').trim();
    const v = Number(s);
    return Number.isFinite(v) ? v : 0;
  }

  function setMsg(s){
    if(msgEl) msgEl.textContent = s || '';
  }

  function updateBuyScatterState(){
    if(!buyScatterBtn) return;
    const fsRemain = parseNum(fsEl ? fsEl.textContent : 0);
    // Disable Buy Scatter only when:
    // - currently inside Free Spins (Scatter mode)
    // - or an active spin is running
    // - or auto is running
    buyScatterBtn.disabled = (fsRemain > 0) || isBusy || autoRunning;
  }

  function setBetLocked(locked, keepValue){
    betLocked = !!locked;
    if(betLocked && keepValue != null){
      betLockedValue = keepValue;
    }
    if(!betLocked){
      betLockedValue = null;
    }

    const disabled = betLocked || isBusy || autoRunning;
    if(betInput) betInput.disabled = disabled;
    if(betMinus) betMinus.disabled = disabled;
    if(betPlus) betPlus.disabled = disabled;

    if(rootEl) rootEl.classList.toggle('is-bet-locked', betLocked);

    if(betLocked && betLockedValue != null && betInput){
      betInput.value = betLockedValue;
      updatePaytable();
    }
  }

  function toast(msg){
    const t = document.createElement('div');
    t.className='sjtoast';
    t.textContent=msg;
    document.body.appendChild(t);
    setTimeout(()=>t.classList.add('show'), 30);
    setTimeout(()=>{ t.classList.remove('show'); setTimeout(()=>t.remove(), 240); }, 2300);
  }

  function openModal(el){
    if(!el) return;
    el.classList.add('is-open');
    el.setAttribute('aria-hidden','false');
  }
  function closeModal(el){
    if(!el) return;
    el.classList.remove('is-open');
    el.setAttribute('aria-hidden','true');
  }

  function showBuyConfirm({ badge='BUY FEATURE', title='Confirm purchase', message='', priceText='0 CHIP', okText='BUY NOW' } = {}){
    if(!sjConfirm) return Promise.resolve(window.confirm(`${title}
${message}
${priceText}`));
    sjConfirmBadge.textContent = badge;
    sjConfirmTitle.textContent = title;
    sjConfirmMessage.textContent = message;
    sjConfirmPrice.textContent = priceText;
    sjConfirmOk.textContent = okText;
    sjConfirm.classList.add('is-show');
    sjConfirm.setAttribute('aria-hidden','false');
    return new Promise((resolve)=>{
      const close = (ans)=>{
        sjConfirm.classList.remove('is-show');
        sjConfirm.setAttribute('aria-hidden','true');
        sjConfirmOk.removeEventListener('click', onOk);
        sjConfirmCancel.removeEventListener('click', onCancel);
        sjConfirm.removeEventListener('click', onBackdrop);
        resolve(ans);
      };
      const onOk = ()=>close(true);
      const onCancel = ()=>close(false);
      const onBackdrop = (e)=>{ if(e.target === sjConfirm || e.target.classList.contains('sjconfirm__backdrop')) close(false); };
      sjConfirmOk.addEventListener('click', onOk, { once:true });
      sjConfirmCancel.addEventListener('click', onCancel, { once:true });
      sjConfirm.addEventListener('click', onBackdrop);
    });
  }

  document.addEventListener('click',(e)=>{
    const btn = e.target.closest('[data-close]');
    if(!btn) return;
    const id = btn.getAttribute('data-close');
    const el = document.getElementById(id);
    if(el) closeModal(el);
  });
  if(btnRules) btnRules.addEventListener('click', ()=>openModal(modalRules));
  if(btnPay) btnPay.addEventListener('click', ()=>{ updatePaytable(); openModal(modalPay); });
  [modalRules, modalPay, modalFsSummary].forEach(m=>{
    if(!m) return;
    m.addEventListener('click',(e)=>{ if(e.target === m) closeModal(m); });
  });

  function clampBet(v){
    v = Number(v||0);
    if(!Number.isFinite(v)) v = 1;
    v = Math.floor(v);
    if(v < 1) v = 1;
    if(v > 40000) v = 40000;
    return v;
  }
  function bumpBet(delta){
    if(!betInput) return;
    if(betLocked){
      toast('You cannot change the bet during a Scatter round');
      if(betLockedValue != null) betInput.value = betLockedValue;
      return;
    }
    betInput.value = clampBet(Number(betInput.value)+delta);
    updatePaytable();
  }
  if(betMinus) betMinus.addEventListener('click', ()=>{ clickSfx(); bumpBet(-1); });
  if(betPlus) betPlus.addEventListener('click', ()=>{ clickSfx(); bumpBet(1); });
  if(betInput) betInput.addEventListener('change', ()=>{
    if(betLocked){
      toast('You cannot change the bet during a Scatter round');
      if(betLockedValue != null) betInput.value = betLockedValue;
      return;
    }
    betInput.value = clampBet(betInput.value);
    updatePaytable();
  });

  // --- Grid rendering ---
  function ensureGrid(){
    if(!reelsEl) return;
    reelsEl.innerHTML = '';
    for(let r=0;r<REELS;r++){
      const col = document.createElement('div');
      col.className='reel';
      col.dataset.reel = String(r);
      for(let y=0;y<ROWS;y++){
        const cell = document.createElement('div');
        cell.className='cell';
        cell.dataset.pos = `${r},${y}`;

        const tile = document.createElement('div');
        tile.className='cell__tile';

        const img = document.createElement('img');
        img.className='cell__img';
        img.alt='';

        tile.appendChild(img);
        cell.appendChild(tile);
        col.appendChild(cell);
      }
      reelsEl.appendChild(col);
    }
  }

  function setSprite(img, sym){
    const fn = SPRITE[sym] || SPRITE.FA;
    img.src = SPRITE_BASE + fn;
  }

  function paintCell(cell, sym, gold, isDrop){
    cell.dataset.sym = sym || '';
    cell.classList.toggle('is-gold', !!gold);
    cell.classList.toggle('is-drop', !!isDrop);
    cell.classList.toggle('is-scatter', sym === 'SCATTER');
    cell.classList.remove('is-win','is-explode');

    const img = cell.querySelector('img');
    if(img){
      setSprite(img, sym);
    }
  }

  function renderGrid(grid2d, gold2d, prevGrid){
    if(!grid2d || !reelsEl) return;

    for(let r=0;r<REELS;r++){
      for(let y=0;y<ROWS;y++){
        const cell = reelsEl.querySelector(`.cell[data-pos="${r},${y}"]`);
        if(!cell) continue;

        const sym = (grid2d[r] && grid2d[r][y]) ? grid2d[r][y] : 'FA';
        const gold = (gold2d && gold2d[r] && gold2d[r][y]) ? true : false;

        const prev = prevGrid && prevGrid[r] ? prevGrid[r][y] : null;
        const isDrop = prev != null && prev !== sym;
        paintCell(cell, sym, gold, isDrop);
      }
    }

    // clear drop marker after animation
    setTimeout(()=>{
      reelsEl.querySelectorAll('.cell.is-drop').forEach(el=>el.classList.remove('is-drop'));
    }, 320);
  }

  function highlight(posList){
    if(!posList || !posList.length) return;
    posList.forEach(p=>{
      const r=p[0], y=p[1];
      const cell = reelsEl.querySelector(`.cell[data-pos="${r},${y}"]`);
      if(cell) cell.classList.add('is-win');
    });
  }
  function clearHighlight(){
    reelsEl.querySelectorAll('.cell.is-win').forEach(el=>el.classList.remove('is-win'));
  }
  function explode(posList){
    if(!posList || !posList.length) return;
    boom(posList.length);
    posList.forEach(p=>{
      const r=p[0], y=p[1];
      const cell = reelsEl.querySelector(`.cell[data-pos="${r},${y}"]`);
      if(cell) cell.classList.add('is-crack');
    });
    setTimeout(()=>{
      posList.forEach(p=>{
        const r=p[0], y=p[1];
        const cell = reelsEl.querySelector(`.cell[data-pos="${r},${y}"]`);
        if(cell){
          spawnCoins(cell, 8);
          cell.classList.add('is-explode');
        }
      });
    }, 120);
  }
  function spawnCoins(cell, count){
    if(!cell) return;
    const n = Math.max(4, Math.min(12, Number(count||8)));
    cell.querySelectorAll('.sjCoin').forEach(x=>x.remove());
    for(let i=0;i<n;i++){
      const coin = document.createElement('span');
      coin.className = 'sjCoin';
      const angle = Math.round((360 / n) * i + (Math.random() * 26 - 13));
      const distX = 12 + Math.random() * 22;
      const distY = 20 + Math.random() * 34;
      const tx = Math.cos(angle * Math.PI / 180) * distX;
      const ty = Math.abs(Math.sin(angle * Math.PI / 180)) * distY + 14;
      coin.style.setProperty('--rot', `${angle}deg`);
      coin.style.setProperty('--tx', `${tx.toFixed(1)}px`);
      coin.style.setProperty('--ty', `${ty.toFixed(1)}px`);
      const size = 8 + Math.random() * 8;
      coin.style.width = `${size}px`;
      coin.style.height = `${size}px`;
      coin.style.animationDuration = `${260 + Math.random() * 180}ms`;
      cell.appendChild(coin);
      coin.addEventListener('animationend', ()=>coin.remove(), { once:true });
    }
  }
  function clearExplode(){
    reelsEl.querySelectorAll('.cell').forEach(el=>{
      el.classList.remove('is-explode','is-crack');
      el.querySelectorAll('.sjCoin').forEach(x=>x.remove());
    });
  }

  // Multiplier ladder differs between base and Scatter (Free Spins) modes.
  let ladder = [1,2,3,5];
  let multMaxIdx = 0;

  function setMultMode(isFreeSpin){
    ladder = isFreeSpin ? [2,4,6,10] : [1,2,3,5];
    multMaxIdx = 0;
    if(multBar){
      const items = Array.from(multBar.querySelectorAll('.sjmult__item'));
      items.forEach((it, i)=>{
        const v = ladder[i] != null ? ladder[i] : ladder[ladder.length-1];
        it.setAttribute('data-m', String(v));
        it.textContent = 'x' + v;
      });
    }
    renderMult();
  }

  function multIndexFor(value){
    const idx = ladder.indexOf(Number(value||0));
    if(idx >= 0) return idx;
    // if server returns something unexpected, approximate
    if(Number(value||0) >= ladder[ladder.length-1]) return ladder.length-1;
    return 0;
  }

  function pushMult(value){
    const idx = multIndexFor(value);
    if(idx > multMaxIdx) multMaxIdx = idx;
    renderMult();
  }

  function renderMult(){
    if(!multBar) return;
    const items = Array.from(multBar.querySelectorAll('.sjmult__item'));
    items.forEach((it, i)=> it.classList.toggle('is-on', i <= multMaxIdx));
  }

  function resetMult(){
    multMaxIdx = 0;
    renderMult();
  }

  
  function updatePaytable(){
    const bet = clampBet(betInput ? betInput.value : 2);
    if(betInput) betInput.value = bet;

    // Update Buy Scatter cost (bet * 75)
    if(buyScatterCostEl){
      buyScatterCostEl.textContent = fmt(bet * 75);
    }
    const items = document.querySelectorAll('#sjPaytable .ptitem');
    items.forEach(it=>{
      const sym = it.getAttribute('data-sym');
      const payEl = it.querySelector('.ptitem__pay');
      if(!payEl) return;

      if(sym === 'SCATTER'){
        const s3 = Math.max(1, Math.floor(bet * SCATTER_PAY[3] / PAY_DIV));
        const s4 = Math.max(1, Math.floor(bet * SCATTER_PAY[4] / PAY_DIV));
        const s5 = Math.max(1, Math.floor(bet * SCATTER_PAY[5] / PAY_DIV));
        payEl.textContent = `3: ${fmt(s3)} • 4: ${fmt(s4)} • 5: ${fmt(s5)} (+1.0x bet for each Scatter beyond 5, including Free Spins)`;
        return;
      }

      const base = PAYTABLE[sym];
      if(!base) return;
      const v3 = Math.max(1, Math.floor(bet * base[3] / PAY_DIV));
      const v4 = Math.max(1, Math.floor(bet * base[4] / PAY_DIV));
      const v5 = Math.max(1, Math.floor(bet * base[5] / PAY_DIV));
      payEl.textContent = `3: ${fmt(v3)} • 4: ${fmt(v4)} • 5: ${fmt(v5)} (+1.0x bet for each symbol beyond 5)`;
    });
  }

function resetResult(){
    if(roundWinEl) roundWinEl.textContent = '0';
    if(cascadeWinEl) cascadeWinEl.textContent = '0';
    if(cascadeListEl) cascadeListEl.innerHTML = '';
    if(jpRow) jpRow.style.display = 'none';
    if(jpWinEl) jpWinEl.textContent = '0';
    setMsg('Waiting');
  }

  function startRolling(){
    if(!reelsEl) return {
      stopImmediate: ()=>{},
      stopWithFinal: async ()=>{}
    };

    const reelEls = Array.from(reelsEl.querySelectorAll('.reel'));
    const syms = Object.keys(SPRITE);

    reelsEl.classList.add('is-spinning');

    const intervals = [];
    reelEls.forEach((reel, rIdx)=>{
      reel.classList.add('is-reel-spinning');
      const cells = Array.from(reel.querySelectorAll('.cell'));
      const t = setInterval(()=>{
        for(const cell of cells){
          const sym = syms[Math.floor(Math.random()*syms.length)];
          paintCell(cell, sym, false, false);
        }
      }, 45 + (rIdx*3)); // slight per-reel skew
      intervals.push(t);
    });

    const stopImmediate = ()=>{
      intervals.forEach(t=>clearInterval(t));
      reelEls.forEach(reel=>reel.classList.remove('is-reel-spinning','is-reel-stopping'));
      reelsEl.classList.remove('is-spinning');
    };

    const stopWithFinal = async (grid2d)=>{
      // Stop reels one by one for a more natural slot feel
      for(let r=0;r<reelEls.length;r++){
        const reel = reelEls[r];
        clearInterval(intervals[r]);
        reel.classList.remove('is-reel-spinning');
        reel.classList.add('is-reel-stopping');

        const cells = Array.from(reel.querySelectorAll('.cell'));
        for(let y=0;y<cells.length;y++){
          const sym = (grid2d && grid2d[r] && grid2d[r][y]) ? grid2d[r][y] : syms[Math.floor(Math.random()*syms.length)];
          paintCell(cells[y], sym, false, false);
          await new Promise(rr=>setTimeout(rr, 35));
        }

        await new Promise(rr=>setTimeout(rr, 85));
        reel.classList.remove('is-reel-stopping');
      }
      reelsEl.classList.remove('is-spinning');
    };

    return { stopImmediate, stopWithFinal };
  }

  async function playSteps(steps){
    if(!steps || !steps.length) return;

    let prev = lastGrid;

    for(let i=0;i<steps.length;i++){
      const st = steps[i] || {};
      const grid = st.grid;
      const gold = st.goldMask;
      const mult = Number(st.multiplier || 1);
      const wins = st.wins || [];
      const stepWin = Number(st.stepWin || 0);

      pushMult(mult);
      if(cascadeWinEl) cascadeWinEl.textContent = fmt(stepWin);
      if(cascadeListEl){
        const item = document.createElement('div');
        item.className = 'sjcascades__item';
        const cNo = Number(st.cascade || (i+1));
        item.innerHTML = `<div>Cascade ${cNo} <span>(x${mult})</span></div><div>+${fmt(stepWin)}</div>`;
        cascadeListEl.prepend(item);
        // keep last 8 items
        const kids = cascadeListEl.querySelectorAll('.sjcascades__item');
        if(kids.length > 8){ for(let k=8;k<kids.length;k++) kids[k].remove(); }
      }

      renderGrid(grid, gold, prev);
      prev = grid;

      await new Promise(r=>setTimeout(r, 140));

      if(wins.length){
        const allPos = [];
        wins.forEach(w=>{
          (w.positions||[]).forEach(p=>allPos.push(p));
        });

        highlight(allPos);
        await new Promise(r=>setTimeout(r, 520));

        explode(allPos);
        await new Promise(r=>setTimeout(r, 260));

        clearHighlight();
        clearExplode();
      } else {
        await new Promise(r=>setTimeout(r, 240));
      }
    }

    lastGrid = prev;
  }

  async function spinOnce(opts){
    if(isBusy) return { ok:false, reason:'busy' };
    if(!reelsEl) return { ok:false, reason:'no_ui' };

    opts = opts || {};
    const buyScatter = !!opts.buyScatter;

    // UI feedback
    clickSfx();

    const bet = clampBet(betInput ? betInput.value : 0);
    if(betInput) betInput.value = bet;
    updatePaytable();

    // Fast client-side check (server will re-check)
    const fsRemain = parseNum(fsEl ? fsEl.textContent : 0);
    const balance = parseNum(balEl ? balEl.textContent : 0);
    if(buyScatter && fsRemain > 0){
      toast('You are in a Scatter round (Free Spins) and cannot purchase more right now.');
      setMsg('Scatter round active');
      return { ok:false, reason:'in_fs' };
    }
    if(fsRemain <= 0){
      const need = buyScatter ? (bet * 75) : bet;
      if(balance < need){
        toast(buyScatter ? 'Insufficient chips to buy Scatter.' : 'Insufficient chips to spin. Add more chips or lower your bet.');
        setMsg('Insufficient chips');
        return { ok:false, reason:'insufficient' };
      }
    }


    const fsBefore = fsEl ? parseNum(fsEl.textContent) : 0;
    const spinStartedInFs = fsBefore > 0;
    isBusy = true;
    btnSpin && btnSpin.classList.add('is-busy');
    btnSpin && (btnSpin.disabled = true);
    updateBuyScatterState();

    setMultMode(fsRemain > 0);
    resetMult();
    resetResult();
    setMsg('Spinning...');

    rollingCtl = startRolling();
    const minRollMs = 900;
    const t0 = Date.now();

    try{
      currentAbort = new AbortController();
      const res = await fetch(api, {
        method:'POST',
        headers:{'Content-Type':'application/json'},
        body: JSON.stringify({bet, buyScatter}),
        signal: currentAbort.signal
      });

      const waitLeft = Math.max(0, minRollMs - (Date.now() - t0));
      if(waitLeft) await new Promise(r=>setTimeout(r, waitLeft));

      // Handle non-OK early (stop rolling immediately)
      if(!res.ok){
        try{
          rollingCtl && rollingCtl.stopImmediate();
        }catch(e){}
        rollingCtl = null;

        if(res.status === 401){
          toast('You must sign in to play.');
          setMsg('Not signed in');
          const next = encodeURIComponent(window.location.pathname);
          window.location.href = `/auth/login?next=${next}`;
          return { ok:false, reason:'unauth' };
        }
        let dataErr = null;
        try{ dataErr = await res.json(); }catch(e){}

        const code = dataErr && dataErr.code ? dataErr.code : 'ERROR';
        const msg = dataErr && dataErr.message ? dataErr.message : 'Spin error';
        if(code === 'INSUFFICIENT_CHIPS'){
          toast('Insufficient chips to spin.');
          setMsg('Insufficient chips');
        } else {
          toast(msg);
          setMsg(msg);
        }
        return { ok:false, reason: code };
      }

      const data = await res.json();
      // Backend is authoritative about whether this spin started in Free Spins.
      // This prevents stale UI counters from treating a retrigger as a brand-new Scatter session.
      const serverWasInFs = (data && typeof data.wasInFreeSpins !== 'undefined')
        ? !!data.wasInFreeSpins
        : spinStartedInFs;
      const freeSpinsTriggered = (data && typeof data.freeSpinsTriggered !== 'undefined')
        ? !!data.freeSpinsTriggered
        : (!serverWasInFs && Number(data && data.freeSpinsAwarded || 0) > 0);
      const freeSpinsRetriggered = (data && typeof data.freeSpinsRetriggered !== 'undefined')
        ? !!data.freeSpinsRetriggered
        : (serverWasInFs && Number(data && data.freeSpinsAwarded || 0) > 0);

      // Stop rolling with the first grid snapshot for a smoother "reel stop"
      const firstGrid = (data && data.steps && data.steps.length) ? data.steps[0].grid : null;
      try{
        if(firstGrid) await (rollingCtl && rollingCtl.stopWithFinal(firstGrid));
        else rollingCtl && rollingCtl.stopImmediate();
      }catch(e){
        rollingCtl && rollingCtl.stopImmediate();
      }
      rollingCtl = null;

      // Update HUD
      if(data && typeof data.jackpotPool !== 'undefined' && jpEl) jpEl.textContent = fmt(data.jackpotPool);
      if(data && typeof data.balance !== 'undefined' && balEl) balEl.textContent = fmt(data.balance);
      let newFs = 0;
      if(data && typeof data.freeSpinsRemaining !== 'undefined' && fsEl && fsBox){
        const fs = Number(data.freeSpinsRemaining||0);
        if(fs > 0){ fsBox.style.display='block'; fsEl.textContent = String(fs); }
        else { fsBox.style.display='none'; fsEl.textContent='0'; }
        newFs = fs;
      }

      if(rootEl){
        if(newFs > 0) rootEl.classList.add('is-scatter');
        else rootEl.classList.remove('is-scatter');
      }

      // Lock bet as soon as we enter Scatter / Free Spins.
      if(newFs > 0){
        const cur = clampBet(betInput ? betInput.value : 2);
        // keep the first bet that triggered Scatter
        setBetLocked(true, betLockedValue != null ? betLockedValue : cur);
      }else{
        setBetLocked(false);
      }

      const steps = (data && data.steps) ? data.steps : [];
      // Determine whether THIS spin was a Scatter/Free-Spin spin:
      // base spins always start at x1, free spins start at x2.
      const spinIsFS = steps.length > 0 && Number(steps[0].multiplier || 1) > 1;
      // Keep the multiplier bar consistent with the mode the spin started in.
      setMultMode(serverWasInFs);

      // Enable/disable Buy Scatter button (note: it will be re-evaluated again in finally after isBusy=false)
      updateBuyScatterState();

      if(roundWinEl) roundWinEl.textContent = fmt(data.win || 0);

      if(data && data.jackpotHit){
        if(jpRow) jpRow.style.display='flex';
        if(jpWinEl) jpWinEl.textContent = fmt(data.jackpotWin || 0);
      } else {
        if(jpRow) jpRow.style.display='none';
        if(jpWinEl) jpWinEl.textContent = '0';
      }

      let prev = null;

      for(let i=0;i<steps.length;i++){
        const st = steps[i] || {};
        const grid = st.grid;
        const gold = st.goldMask;
        const mult = Number(st.multiplier || 1);
        const wins = st.wins || [];
        const stepWin = Number(st.stepWin || 0);

        pushMult(mult);

        if(cascadeWinEl) cascadeWinEl.textContent = fmt(stepWin);
        if(cascadeListEl){
          const item = document.createElement('div');
          item.className = 'sjcascades__item';
          const cNo = Number(st.cascade || (i+1));
          item.innerHTML = `<div>Cascade ${cNo} <span>(x${mult})</span></div><div>+${fmt(stepWin)}</div>`;
          cascadeListEl.prepend(item);
          const kids = cascadeListEl.querySelectorAll('.sjcascades__item');
          if(kids.length > 8) kids[kids.length-1].remove();
        }

        renderGrid(grid, gold, prev);
        prev = grid;

        await new Promise(r=>setTimeout(r, 140));

        if(wins.length){
          const allPos = [];
          wins.forEach(w=>{
            (w.positions||[]).forEach(p=>allPos.push(p));
          });

          highlight(allPos);
          await new Promise(r=>setTimeout(r, 520));

          explode(allPos);
          await new Promise(r=>setTimeout(r, 260));

          clearHighlight();
          clearExplode();
        }
      }

      // Final message
      if((data && data.win) > 0 || (data && data.jackpotWin) > 0){
        setMsg('You win!');
      }else{
        setMsg('Better luck next time');
      }


      // Scatter session accounting:
      // - Count wins only for spins that the SERVER says started in Free Spins.
      if(serverWasInFs){
        scatterSessionTotal += Number(data.win || 0);
      }

      // Start a new Scatter session only once, from a base/purchase spin.
      if(freeSpinsTriggered && newFs > 0){
        scatterSessionActive = true;
        scatterSessionTotal = 0;
        // As in Quyet Chien, stop base Auto only on the first trigger.
        // Retriggers inside the current Free Spins session keep running normally.
        if(autoRunning) autoStopRequested = true;
        toast(`Scatter round started! You received ${Number(data.freeSpinsAwarded || newFs)} Free Spins.`);
        blip();
        setMultMode(true);
        resetMult();
      } else if(freeSpinsRetriggered && newFs > 0){
        // Retrigger stays inside the current session: only append turns.
        scatterSessionActive = true;
        const extra = Number(data.freeSpinsAwarded || 0);
        toast(`Scatter appeared! +${extra} spins, ${newFs} remaining.`);
        setMsg(`Added ${extra} Scatter spins`);
      }

      // End only after a spin that actually started in the existing session.
      if(serverWasInFs && newFs <= 0){
        if(fsTotalEl) fsTotalEl.textContent = fmt(scatterSessionTotal);
        openModal(modalFsSummary);
        scatterSessionActive = false;
        scatterSessionTotal = 0;
        setMultMode(false);
        resetMult();
      }
      return { ok:true };
    }catch(err){
      const aborted = err && err.name === 'AbortError';
      try{
        rollingCtl && rollingCtl.stopImmediate();
      }catch(e){}
      rollingCtl = null;

      if(aborted){
        setMsg('Stopped');
        return { ok:false, reason:'aborted' };
      }

      toast('Spin error: ' + (err && err.message ? err.message : err));
      setMsg('Spin error');
      return { ok:false, reason:'error' };
    }finally{
      currentAbort = null;
      isBusy = false;
      btnSpin && btnSpin.classList.remove('is-busy');
      btnSpin && (btnSpin.disabled = false);
      // Fix: previously the button could remain disabled after leaving Scatter because it was disabled while isBusy=true
      updateBuyScatterState();
      // Re-apply disabled state for bet controls (isBusy changed)
      setBetLocked(betLocked, betLockedValue);
    }
  }

  async function startAuto(){
    if(autoRunning) return;
    const n = Math.max(1, Math.min(5000, parseInt(autoCountEl ? autoCountEl.value : '10', 10) || 10));
    autoRemain = n;
    autoInitial = n;
    autoStopRequested = false;
    autoRunning = true;
    autoStartBtn && (autoStartBtn.disabled = true);
    autoStopBtn && (autoStopBtn.disabled = false);

    // Show remaining spins directly in the input so the player can see how many are left.
    if(autoCountEl) autoCountEl.value = String(autoRemain);
    updateBuyScatterState();

    setMsg(`Auto: ${autoRemain} spins remaining`);

    while(autoRunning && !autoStopRequested && autoRemain > 0){
      const r = await spinOnce();
      if(!r.ok){
        // Stop auto on critical error
        if(r.reason === 'unauth' || r.reason === 'INSUFFICIENT_CHIPS' || r.reason === 'insufficient'){
          break;
        }
      } else {
        autoRemain -= 1;
        if(autoCountEl) autoCountEl.value = String(autoRemain);
      }

      if(autoRemain > 0 && !autoStopRequested){
        setMsg(`Auto: ${autoRemain} spins remaining`);
        await new Promise(r=>setTimeout(r, 240));
      }
    }

    stopAuto(true);
  }

  function stopAuto(fromLoop){
    autoStopRequested = true;
    autoRunning = false;
    autoStartBtn && (autoStartBtn.disabled = false);
    autoStopBtn && (autoStopBtn.disabled = true);

    updateBuyScatterState();

    // Best-effort: abort in-flight request / rolling so user can stop quickly
    try{ if(currentAbort) currentAbort.abort(); }catch(e){}
    try{ if(rollingCtl) rollingCtl.stopImmediate(); }catch(e){}
    rollingCtl = null;

    if(!fromLoop) setMsg('Auto stopped');
  }

  // Restore Scatter/FreeSpins UI state after refresh.
  // The server keeps Scatter state in HttpSession; after refresh the UI resets to default.
  // This call syncs UI with the server so the player doesn't "lose" Scatter on reload.
  async function restoreServerState(){
    if(!fsEl || !fsBox) return;
    try{
      const res = await fetch(apiState, { method: 'GET', headers: { 'Accept': 'application/json' } });
      if(res.status === 401){
        // Not logged in -> ignore (login flow will handle)
        return;
      }
      if(!res.ok) return;

      const st = await res.json();
      const fs = Number(st && st.freeSpinsRemaining ? st.freeSpinsRemaining : 0);
      const lockedBet = (st && st.lockedBet != null) ? Number(st.lockedBet) : null;

      if(fs > 0){
        scatterSessionActive = true;
        fsBox.style.display = 'block';
        fsEl.textContent = String(fs);
        if(rootEl) rootEl.classList.add('is-scatter');

        // Lock bet to server-side value if present
        if(lockedBet && Number.isFinite(lockedBet) && lockedBet > 0){
          setBetLocked(true, clampBet(lockedBet));
        } else {
          // fallback: lock to current UI bet
          const cur = clampBet(betInput ? betInput.value : 2);
          setBetLocked(true, cur);
        }

        // While in Scatter, multiplier ladder should be Free-Spin ladder for next spin.
        setMultMode(true);
        resetMult();
        setMsg('Scatter round active (Free Spins)');
      } else {
        scatterSessionActive = false;
        fsBox.style.display = 'none';
        fsEl.textContent = '0';
        if(rootEl) rootEl.classList.remove('is-scatter');
        setBetLocked(false);
        setMultMode(false);
        resetMult();
      }

      updateBuyScatterState();
    } catch(e){
      // ignore
    }
  }
  
  // init
  ensureGrid();
  updatePaytable();
  setMultMode(false);
  updateBuyScatterState();
  renderGrid([
    ['FA','ZH','WAN','BAM3','DOT2'],
    ['DOT2','FRAME','DOT5','DOT3','BAM1'],
    ['BAM1','WILD','FA','ZH','WAN'],
    ['WAN','DOT2','FRAME','DOT5','DOT3'],
    ['DOT3','BAM3','BAM1','SCATTER','FRAME']
  ], null, null);
  
  // IMPORTANT: restore Scatter/FreeSpins status if the user refreshes mid-session.
  restoreServerState();
  loadRuleConfig();
  // Sound toggle (must be user-gesture initiated)
  try{
    const saved = localStorage.getItem('SLOTS_MJ_SOUND');
    if(saved === '1') setSound(true);
  }catch(e){}
  if(soundBtn){
    soundBtn.addEventListener('click', ()=>{
      setSound(!audioEnabled);
      try{ localStorage.setItem('SLOTS_MJ_SOUND', audioEnabled ? '1' : '0'); }catch(e){}
    });
  }

  if(btnSpin) btnSpin.addEventListener('click', spinOnce);
  if(buyScatterBtn) buyScatterBtn.addEventListener('click', async ()=>{
    if(autoRunning || isBusy) return;
    const bet = clampBet(betInput ? betInput.value : 2);
    const price = bet * 75;
    const ok = await showBuyConfirm({
      badge:'BUY SCATTER',
      title:'Buy Scatter Round',
      message:'You are about to use chips to purchase the Mahjong Ways Free Spins feature. Chips will be deducted immediately after confirmation.',
      priceText:`${fmt(price)} CHIP`,
      okText:'BUY NOW'
    });
    if(!ok) return;
    spinOnce({buyScatter:true});
  });
  if(autoStartBtn) autoStartBtn.addEventListener('click', ()=>{ clickSfx(); startAuto(); });
  if(autoStopBtn) autoStopBtn.addEventListener('click', ()=>{ clickSfx(); stopAuto(false); });

  document.addEventListener('keydown', (e)=>{
    if(e.code === 'Space'){
      const active = document.activeElement;
      if(active && (active.tagName==='INPUT' || active.tagName==='TEXTAREA')) return;
      e.preventDefault();
      if(autoRunning) return;
      spinOnce();
    }
    if(e.code === 'Escape'){
      closeModal(modalRules);
      closeModal(modalPay);
      if(autoRunning) stopAuto(false);
    }
  });

})();
