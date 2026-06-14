import { buildFishAssetHelpers } from './fish/fish-room-assets.js';
import { bezier, bezierTangent, makeFishPath, randomRange } from './fish/fish-room-paths.js';

(() => {
  const root = document.querySelector('.fish-room');
  if (!root) return;

  const roomCode = root.dataset.room || 'FISH_R01';
  const assetBase = (root.dataset.assetBase || '/client/img/fish/').replace(/\/?$/, '/');
  const asset = (name) => `${assetBase}${name}`;
  const stageWrap = document.getElementById('fishStageWrap');
  const stageHost = document.getElementById('fishPixiStage');
  const floatingLayer = document.getElementById('fishFloatingLayer');
  const skillOverlay = document.getElementById('fishSkillOverlay');
  const crosshair = document.getElementById('fishCrosshair');
  const helpPanel = document.getElementById('fishHelpPanel');
  const helpPages = document.getElementById('fishHelpPages');
  const helpPageNo = document.getElementById('fishHelpPageNo');
  const bossAlert = document.getElementById('fishBossAlert');
  const hitBanner = document.getElementById('fishHitBanner');
  const mainCannon = document.getElementById('fishMainCannon');
  const mainCannonBarrel = mainCannon?.querySelector('.fish-main-cannon__turret');

  const els = {
    roomName: document.getElementById('fishRoomName'),
    balancePocket: document.getElementById('fishBalancePocket'),
    bulletCostSide: document.getElementById('fishBulletCostSide'),
    cannonLevelSide: document.getElementById('fishCannonLevelSide'),
    points: document.getElementById('fishPoints'),
    online: document.getElementById('fishOnline'),
    fishCount: document.getElementById('fishCount'),
    energyFill: document.getElementById('fishEnergyFill'),
    energyHint: document.getElementById('fishEnergyHint'),
    energyWrap: document.getElementById('fishEnergyBarWrap'),
    announcement: document.getElementById('fishAnnouncement'),
    cannonLevel: document.getElementById('fishCannonLevel'),
    bulletCost: document.getElementById('fishBulletCost'),
    lockedTarget: document.getElementById('fishLockedTarget'),
    jackpots: document.getElementById('fishJackpots'),
    feed: document.getElementById('fishFeed'),
    status: document.getElementById('fishStatusBox'),
    minus: document.getElementById('fishMinus'),
    plus: document.getElementById('fishPlus'),
    autoBtn: document.getElementById('fishAutoBtn'),
    lockBtn: document.getElementById('fishLockBtn'),
    furyBtn: document.getElementById('fishFuryBtn'),
    freezeBtn: document.getElementById('fishFreezeBtn'),
    lightningBtn: document.getElementById('fishLightningBtn'),
    drillBtn: document.getElementById('fishDrillBtn'),
    helpBtn: document.getElementById('fishHelpToggle'),
    helpClose: document.getElementById('fishHelpClose'),
    helpPrev: document.getElementById('fishHelpPrev'),
    helpNext: document.getElementById('fishHelpNext'),
    soundBtn: document.getElementById('fishSoundBtn'),
    eventBtn: document.getElementById('fishEventBtn'),
    liveConfig: document.getElementById('fishLiveConfig')
  };

  const { resolveSpritePath: spritePathFor, typeStyle, enhanceFishSprite } = buildFishAssetHelpers(assetBase);

  const BASE_W = 1600;
  const BASE_H = 900;

  let state = null;
  let app = null;
  let fishLayer = null;
  let bulletLayer = null;
  let fxLayer = null;
  let bubbleLayer = null;
  let decorLayer = null;
  let fishMap = new Map();
  let bubbleParticles = [];
  let lastTick = performance.now();
  let autoTimer = null;
  let syncTimer = null;
  let fishSocket = null;
  let helpTab = 'rates';
  let helpPageIndex = 0;
  let audioEnabled = true;
  let audioCtx = null;
  let pointer = { x: BASE_W / 2, y: BASE_H * 0.6 };
  let torpedoAim = false;
  let vortexAim = false;
  let lightningCasting = false;
  let lightningMoveHandler = null;
  let rewardPopupTimer = null;
  let announcedBoss = new Set();
  let leftDock = document.querySelector('.fish-left-dock');
  let menuToggleBtn = null;
  let persistentLaserEl = null;

  const FEED_LABELS = {
    JOIN: 'VÀO BÀN',
    FIRE: 'KHAI HỎA',
    HIT: 'TRÚNG',
    KILL: 'HẠ CÁ',
    SKILL: 'KỸ NĂNG',
    JACKPOT: 'JACKPOT',
    INFO: 'THÔNG BÁO'
  };
  
  function fmt(value) {
    return new Intl.NumberFormat('vi-VN').format(Math.max(0, Math.round(Number(value || 0))));
  }
  function fmtShort(value) {
    const n = Number(value || 0);
    if (n >= 1_000_000) return (n / 1_000_000).toFixed(2).replace('.', ',') + 'M';
    if (n >= 1_000) return (n / 1_000).toFixed(1).replace('.', ',') + 'K';
    return fmt(n);
  }
  function clamp(v, min, max) { return Math.min(max, Math.max(min, v)); }
  function player() { return state?.playerState || state?.player || {}; }
  function cooldowns() { return player().cooldowns || {}; }
  function setStatus(text) { if (text && els.status) els.status.textContent = text; }

  function dynamicRuleName(ruleConfig) {
    return ruleConfig?.ruleset?.config?.name || ruleConfig?.oddsProfile?.name || '';
  }

  function isEnergyReady(ps = player()) {
    const energy = Number(ps?.energy || 0);
    const max = Math.max(1, Number(ps?.energyMax || 1));
    const pct = Number(ps?.energyPercent || 0) || ((energy * 100) / max);
    return lightningCasting || energy >= max || pct >= 99;
  }

  function stageRect() { return stageHost.getBoundingClientRect(); }
  function toStagePoint(clientX, clientY) {
    const rect = stageRect();
    return {
      x: clamp(((clientX - rect.left) / rect.width) * BASE_W, 0, BASE_W),
      y: clamp(((clientY - rect.top) / rect.height) * BASE_H, 0, BASE_H)
    };
  }
  function fromStagePoint(x, y) {
    const rect = stageRect();
    return {
      x: rect.left + (x / BASE_W) * rect.width,
      y: rect.top + (y / BASE_H) * rect.height
    };
  }

  function ensureAudio() {
    if (!audioEnabled) return null;
    if (!audioCtx) {
      const Ctx = window.AudioContext || window.webkitAudioContext;
      if (Ctx) audioCtx = new Ctx();
    }
    if (audioCtx?.state === 'suspended') audioCtx.resume();
    return audioCtx;
  }
  function tone(freq = 440, duration = 0.08, type = 'sine', gain = 0.035, slideTo = null) {
    const ac = ensureAudio();
    if (!ac) return;
    const osc = ac.createOscillator();
    const g = ac.createGain();
    osc.type = type;
    osc.frequency.setValueAtTime(freq, ac.currentTime);
    if (slideTo) osc.frequency.exponentialRampToValueAtTime(slideTo, ac.currentTime + duration);
    g.gain.setValueAtTime(0.0001, ac.currentTime);
    g.gain.exponentialRampToValueAtTime(gain, ac.currentTime + 0.01);
    g.gain.exponentialRampToValueAtTime(0.0001, ac.currentTime + duration);
    osc.connect(g); g.connect(ac.destination);
    osc.start(); osc.stop(ac.currentTime + duration + 0.02);
  }
  function playFx(kind) {
    if (!audioEnabled) return;
    if (kind === 'fire') { tone(520, 0.05, 'triangle', 0.03, 220); tone(180, 0.08, 'sine', 0.02, 120); }
    else if (kind === 'hit') { tone(640, 0.06, 'square', 0.02, 420); }
    else if (kind === 'kill') { tone(760, 0.08, 'triangle', 0.03, 1180); tone(980, 0.16, 'sine', 0.025, 1600); }
    else if (kind === 'skill') { tone(320, 0.08, 'sawtooth', 0.03, 820); tone(760, 0.15, 'triangle', 0.025, 1400); }
    else if (kind === 'coin') { tone(880, 0.05, 'triangle', 0.03, 1320); tone(1320, 0.11, 'sine', 0.02, 1760); }
    else if (kind === 'freeze') { tone(410, 0.18, 'sine', 0.025, 120); }
  }

  function variantForLevel(level) {
    const lv = Number(level || 1);
    if (lv <= 1) return 1; if (lv <= 2) return 2; if (lv <= 3) return 3; if (lv <= 4) return 4;
    if (lv <= 5) return 5; if (lv <= 7) return 6; if (lv <= 9) return 7; return 8;
  }
  function bulletScaleForLevel(level) { return 1 + (variantForLevel(level) - 1) * 0.11; }
  function applyCannonSkin() {
    if (!mainCannon) return;
    const lv = Number(player().cannonLevel || 1);
    const variant = variantForLevel(lv);
    mainCannon.className = `fish-main-cannon fish-main-cannon--v${variant}`;
    mainCannon.style.setProperty('--bullet-scale', bulletScaleForLevel(lv).toFixed(2));
    mainCannon.classList.toggle('is-lightning', isEnergyReady(player()) || lightningCasting);
    const lbl = document.getElementById('fishBulletCostLabel');
    if (lbl) { lbl.textContent = ''; lbl.parentElement?.setAttribute('hidden', 'hidden'); }
    const leftBet = document.getElementById('fishLeftBet');
    if (leftBet) leftBet.textContent = fmtShort(player().bulletCost || 0);
  }

  function api(path, method = 'GET', body) {
    return fetch(path, {
      method,
      headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
      body: body === undefined ? undefined : JSON.stringify(body)
    }).then(async (res) => {
      const text = await res.text();
      const data = text ? JSON.parse(text) : null;
      if (!res.ok) throw new Error(data?.message || data?.error || `Lỗi ${res.status}`);
      return data;
    });
  }

  function skillChipCost(code) {
    const costs = player().skillCosts || {};
    if (code in costs) return Number(costs[code] || 0);
    const bet = Number(player().bulletCost || 0);
    switch (code) {
      case 'FURY_MODE': return bet * 40;
      case 'FREEZE_BOMB': return bet * 60;
      case 'DRILL_BULLET': return bet * 100;
      case 'LIGHTNING_NET': return 0;
      default: return 0;
    }
  }

  function updateSkillLabels() {
    const mapping = [
      [els.furyBtn, 'Ngư lôi', 'FURY_MODE'],
      [els.freezeBtn, 'Đóng băng', 'FREEZE_BOMB'],
      [els.lightningBtn, 'Lôi ngư sét', 'LIGHTNING_NET'],
      [els.drillBtn, 'Vực Xoáy', 'DRILL_BULLET']
    ];
    mapping.forEach(([btn, label, code]) => {
      if (!btn) return;
      const cost = skillChipCost(code);
      const remain = Math.ceil((Number(cooldowns()[code] || 0)) / 1000);
      const icon = btn.dataset.icon || btn.querySelector('span')?.textContent || '';
      btn.dataset.icon = icon;
      const extra = code === 'LIGHTNING_NET'
        ? `<small>${isEnergyReady(player()) || lightningCasting ? 'SẴN SÀNG' : 'ĐANG TÍCH'}</small>`
        : remain > 0 ? `<small>CD ${remain}s</small>` : `<small>${fmt(cost)} chip</small>`;
      btn.innerHTML = `<span>${icon}</span><b>${label}</b>${extra}`;
      btn.classList.toggle('is-active', code === 'FREEZE_BOMB' && !!player().freezeActive);
      btn.classList.toggle('is-active', code === 'DRILL_BULLET' && vortexAim);
      btn.classList.toggle('is-active', code === 'LIGHTNING_NET' && (lightningCasting || isEnergyReady(player())));
      btn.disabled = code !== 'LIGHTNING_NET' && remain > 0;
    });
    els.furyBtn?.classList.toggle('is-armed', torpedoAim);
    els.drillBtn?.classList.toggle('is-armed', vortexAim);
  }

  async function initStage() {
    if (!window.PIXI) {
      setStatus('Không tải được PixiJS. Kiểm tra mạng rồi vào lại phòng.');
      return;
    }
    app = new PIXI.Application();
    await app.init({ width: BASE_W, height: BASE_H, backgroundAlpha: 0, antialias: true, resolution: Math.min(window.devicePixelRatio || 1, 2) });
    stageHost.innerHTML = '';
    stageHost.appendChild(app.canvas);

    decorLayer = new PIXI.Container();
    bubbleLayer = new PIXI.Container();
    fishLayer = new PIXI.Container();
    bulletLayer = new PIXI.Container();
    fxLayer = new PIXI.Container();
    app.stage.addChild(decorLayer, bubbleLayer, fishLayer, bulletLayer, fxLayer);

    buildDecor();
    buildBubbles();
    app.ticker.add(onTick);
  }

  function buildDecor() {
    const glow1 = new PIXI.Graphics();
    glow1.circle(360, 160, 180).fill({ color: 0x8feaff, alpha: 0.08 });
    const glow2 = new PIXI.Graphics();
    glow2.circle(1250, 250, 150).fill({ color: 0xffd16e, alpha: 0.07 });
    const coralL = new PIXI.Graphics();
    coralL.roundRect(0, 760, 330, 160, 64).fill({ color: 0x163c4a, alpha: 0.58 });
    const coralR = new PIXI.Graphics();
    coralR.roundRect(1260, 760, 340, 160, 64).fill({ color: 0x10384d, alpha: 0.56 });
    decorLayer.addChild(glow1, glow2, coralL, coralR);
  }

  function buildBubbles() {
    bubbleParticles = [];
    for (let i = 0; i < 34; i++) {
      const g = new PIXI.Graphics();
      const r = 2 + Math.random() * 6;
      g.circle(0, 0, r).stroke({ color: 0xd9fbff, width: 1, alpha: 0.45 }).fill({ color: 0xffffff, alpha: 0.06 });
      g.x = Math.random() * BASE_W;
      g.y = Math.random() * BASE_H;
      g.alpha = 0.2 + Math.random() * 0.45;
      bubbleParticles.push({ sprite: g, speed: 0.5 + Math.random() * 1.6, sway: Math.random() * 2, seed: Math.random() * Math.PI * 2 });
      bubbleLayer.addChild(g);
    }
  }

  function rewardLabel(t) {
    const minM = Number(t.payoutMinMult || 0);
    const maxM = Number(t.payoutMaxMult || 0);
    return Math.abs(minM - maxM) < 0.001 ? `${minM}x` : `${minM}-${maxM}x`;
  }

  function createFishEntity(target) {
    const style = typeStyle(target.targetGroup, target);
    const container = new PIXI.Container();
    container.eventMode = 'none';

    const aura = new PIXI.Graphics();
    aura.ellipse(0, 0, 52 * style.sizeMul, 24 * style.sizeMul).fill({ color: style.glow, alpha: Math.max(0.02, style.alpha * 0.22) });
    const fishTexturePath = spritePathFor(target);
    const sprite = PIXI.Sprite.from(fishTexturePath);
    sprite.anchor.set(0.5);
    sprite.tint = 0xffffff;
    sprite.alpha = 1;
    sprite.blendMode = 'normal';

    const baseH = clamp(52 * style.sizeMul * Number(target.size || 1), 28, target.isBoss ? 150 : 110);
    const shadow = PIXI.Sprite.from(fishTexturePath);
    shadow.anchor.set(0.5);
    shadow.tint = style.glow;
    shadow.alpha = 0.01;

    const bodyFallback = new PIXI.Graphics();
    bodyFallback.ellipse(-4, 0, 52, 24).fill({ color: 0x8feaff, alpha: 0.16 });
    bodyFallback.poly([24, 0, 66, -20, 66, 20]).fill({ color: 0x8feaff, alpha: 0.14 });
    bodyFallback.circle(-26, -6, 4).fill({ color: 0xffffff, alpha: 0.55 });
    bodyFallback.visible = false;

    const applySpriteSize = () => {
      const tex = sprite.texture;
      const ratio = tex?.height > 0 ? tex.width / tex.height : 1.3;
      sprite.height = baseH;
      sprite.width = baseH * ratio;
      shadow.width = sprite.width * 1.03;
      shadow.height = sprite.height * 1.03;
      bodyFallback.scale.set(sprite.width / 120, sprite.height / 70);
      bodyFallback.visible = !(tex?.width > 1 && tex?.height > 1);
    };
    applySpriteSize();

    const texBase = sprite.texture?.baseTexture || sprite.texture?.source;
    if (texBase?.once) {
      texBase.once('loaded', applySpriteSize);
      texBase.once('error', () => { bodyFallback.visible = true; });
    }

    if (PIXI.ColorMatrixFilter) {
      sprite.filters = [new PIXI.ColorMatrixFilter()];
      sprite.filters[0].brightness(1.08, false);
      sprite.filters[0].contrast(1.05, false);
      sprite.filters[0].saturate(1.08, false);
    }

    container.addChild(aura, shadow, bodyFallback, sprite);
    fishLayer.addChild(container);

    const entity = {
      id: target.instanceId,
      target,
      container,
      sprite,
      aura,
      bodyFallback,
      shadow,
      life: 0,
      wobbleSeed: Math.random() * Math.PI * 2,
      bobSeed: Math.random() * Math.PI * 2,
      pulseSeed: Math.random() * Math.PI * 2,
      phase: Math.random() * 0.9,
      duration: 12 + Math.random() * 10,
      removed: false,
      path: makeFishPath(target, BASE_W, BASE_H),
      deathLock: false,
      lastServerHp: Number(target.hp || target.maxHp || 1)
    };

    syncFishVisual(entity, target, true);
    enhanceFishSprite(PIXI, entity, fishTexturePath);
    return entity;
  }

  function syncFishVisual(entity, target, initial = false) {
    entity.target = { ...entity.target, ...target };
    const pos = bezier(entity.path.start, entity.path.c1, entity.path.c2, entity.path.end, entity.phase);
    entity.container.x = initial ? pos.x : entity.container.x;
    entity.container.y = initial ? pos.y : entity.container.y;
  }

  function showFloat(delta, x, y, kind = delta >= 0 ? 'plus' : 'minus') {
    const el = document.createElement('div');
    el.className = `fish-floating-chip fish-floating-chip--${kind}`;
    el.textContent = kind === 'points' ? `+${fmt(delta)} điểm` : `${delta >= 0 ? '+' : ''}${fmt(delta)}`;
    const p = fromStagePoint(x, y);
    el.style.left = `${p.x}px`;
    el.style.top = `${p.y}px`;
    floatingLayer.appendChild(el);
    setTimeout(() => el.remove(), 1150);
  }

  function showCenterReward(delta) {
    if (!delta || delta <= 0) return;
    clearTimeout(rewardPopupTimer);
    const old = floatingLayer.querySelector('.fish-reward-popup');
    if (old) old.remove();
    const el = document.createElement('div');
    el.className = 'fish-reward-popup';
    el.innerHTML = `<span>+${fmt(delta)}</span><small>chip</small>`;
    floatingLayer.appendChild(el);
    rewardPopupTimer = setTimeout(() => el.remove(), 1200);
  }

  function overlayFlash(type) {
    skillOverlay.innerHTML = `<div class="fish-${type}" style="left:50%;top:50%"></div>`;
    setTimeout(() => { skillOverlay.innerHTML = ''; }, 1100);
  }

  function laserBeam(x1, y1, x2, y2) {
    const el = document.createElement('div');
    el.className = 'fish-laser-beam';
    el.innerHTML = '<span></span>';
    const p1 = fromStagePoint(x1, y1);
    const p2 = fromStagePoint(x2, y2);
    const dx = p2.x - p1.x;
    const dy = p2.y - p1.y;
    const len = Math.hypot(dx, dy);
    el.style.left = `${p1.x}px`;
    el.style.top = `${p1.y}px`;
    el.style.width = `${len}px`;
    el.style.transform = `rotate(${Math.atan2(dy, dx)}rad)`;
    floatingLayer.appendChild(el);
    setTimeout(() => el.remove(), 110);
  }

  function ensurePersistentLaser() {
    if (persistentLaserEl) return persistentLaserEl;
    persistentLaserEl = document.createElement('div');
    persistentLaserEl.className = 'fish-laser-beam';
    persistentLaserEl.innerHTML = '<span></span>';
    persistentLaserEl.style.display = 'none';
    floatingLayer.appendChild(persistentLaserEl);
    return persistentLaserEl;
  }

  function drawPersistentLaser(x1, y1, x2, y2) {
    const el = ensurePersistentLaser();
    const p1 = fromStagePoint(x1, y1);
    const p2 = fromStagePoint(x2, y2);
    const dx = p2.x - p1.x;
    const dy = p2.y - p1.y;
    el.style.display = 'block';
    el.style.left = `${p1.x}px`;
    el.style.top = `${p1.y}px`;
    el.style.width = `${Math.max(40, Math.hypot(dx, dy))}px`;
    el.style.transform = `rotate(${Math.atan2(dy, dx)}rad)`;
  }

  function hidePersistentLaser() {
    if (persistentLaserEl) persistentLaserEl.style.display = 'none';
  }

  function killTweensSafe(...targets) {
    targets.flat().forEach((target) => {
      if (!target) return;
      try { gsap.killTweensOf(target); } catch (_) {}
    });
  }

  function destroyDisplayObjectSafe(node, options = { children: true }) {
    if (!node || node.destroyed) return;
    killTweensSafe(node, node.position, node.scale, node.pivot, node.skew);
    if (Array.isArray(node.children)) {
      node.children.forEach((child) => destroyDisplayObjectSafe(child, options));
    }
    try { node.destroy(options); } catch (_) {}
  }

  function distancePointToSegment(px, py, x1, y1, x2, y2) {
    const dx = x2 - x1;
    const dy = y2 - y1;
    const len2 = dx * dx + dy * dy;
    if (len2 === 0) return Math.hypot(px - x1, py - y1);
    let t = ((px - x1) * dx + (py - y1) * dy) / len2;
    t = Math.max(0, Math.min(1, t));
    const sx = x1 + t * dx;
    const sy = y1 + t * dy;
    return Math.hypot(px - sx, py - sy);
  }

  function showBanner(type, text) {
    const wrap = type === 'boss' ? bossAlert : hitBanner;
    const cls = type === 'boss' ? 'fish-boss-alert__text' : 'fish-hit-banner__text';
    wrap.innerHTML = `<div class="${cls}">${text}</div>`;
    setTimeout(() => { if (wrap.innerHTML.includes(text)) wrap.innerHTML = ''; }, 1400);
  }

  function cannonMuzzlePoint() { return { x: BASE_W / 2, y: BASE_H - 138 }; }
  function rotateCannonTo(x, y) {
    if (!mainCannonBarrel) return;
    const base = cannonMuzzlePoint();
    const angle = Math.atan2(y - base.y, x - base.x) * 180 / Math.PI + 90;
    mainCannonBarrel.style.transform = `translateX(-50%) rotate(${angle}deg)`;
  }

  function updateCrosshair(clientX, clientY) {
    const rect = stageRect();
    crosshair.style.display = 'block';
    crosshair.style.left = `${clientX - rect.left}px`;
    crosshair.style.top = `${clientY - rect.top}px`;
  }

  function netRadiusForLevel(level) {
    const lv = Number(level || 1);
    return 38 + lv * 6;
  }

  function spawnWebNet(x, y, level = 1) {
    const radius = netRadiusForLevel(level);
    const ring = new PIXI.Graphics();
    ring.circle(0, 0, radius).stroke({ color: 0xdffaff, width: 3, alpha: 0.95 });

    const web = new PIXI.Graphics();
    for (let i = 0; i < 8; i++) {
      const a = (Math.PI * 2 * i) / 8;
      web.moveTo(0, 0).lineTo(Math.cos(a) * radius, Math.sin(a) * radius)
         .stroke({ color: 0xb8f3ff, width: 1.5, alpha: 0.9 });
    }
    for (let r = radius * 0.33; r < radius; r += radius * 0.33) {
      web.circle(0, 0, r).stroke({ color: 0xcff7ff, width: 1, alpha: 0.7 });
    }

    const net = new PIXI.Container();
    net.x = x;
    net.y = y;
    net.addChild(ring, web);
    fxLayer.addChild(net);

    gsap.fromTo(net.scale, { x: 0.25, y: 0.25 }, { x: 1, y: 1, duration: 0.18, ease: 'power2.out' });
    gsap.to(net, { alpha: 0, duration: 0.28, delay: 0.08, onComplete: () => destroyDisplayObjectSafe(net, { children: true }) });
    setTimeout(() => destroyDisplayObjectSafe(net, { children: true }), 900);
  }

  function createBullet(from, to, level = 1) {
    const g = new PIXI.Graphics();
    g.circle(0, 0, 6).fill({ color: 0xffffff, alpha: 0.95 });
    g.circle(0, 0, 16).fill({ color: 0x79e4ff, alpha: 0.15 });
    g.x = from.x;
    g.y = from.y;
    bulletLayer.addChild(g);

    gsap.to(g, {
      x: to.x,
      y: to.y,
      duration: 0.16,
      ease: 'power1.out',
      onComplete: () => {
        spawnWebNet(to.x, to.y, level);
        destroyDisplayObjectSafe(g, { children: true });
      }
    });
  }

  function createCoinBurst(x, y, count = 9) {
    for (let i = 0; i < count; i++) {
      const coin = new PIXI.Graphics();
      coin.circle(0, 0, 6).fill({ color: 0xffd45c, alpha: 0.96 }).stroke({ color: 0xffefb0, width: 1, alpha: 0.9 });
      coin.x = x; coin.y = y;
      fxLayer.addChild(coin);
      const ang = (Math.PI * 2 * i) / count + Math.random() * 0.38;
      const dist = 45 + Math.random() * 65;
      gsap.to(coin, { x: x + Math.cos(ang) * dist, y: y + Math.sin(ang) * dist - 18, duration: 0.48, ease: 'power2.out' });
      gsap.to(coin, { alpha: 0, duration: 0.52, delay: 0.12, onComplete: () => destroyDisplayObjectSafe(coin, { children: true }) });
    }
  }

  function createImpact(x, y, color = 0xffdf72) {
    const ring = new PIXI.Graphics();
    ring.circle(0, 0, 18).stroke({ color, width: 3, alpha: 0.95 });
    ring.x = x; ring.y = y;
    fxLayer.addChild(ring);
    gsap.fromTo(ring.scale, { x: 0.35, y: 0.35 }, { x: 1.8, y: 1.8, duration: 0.28, ease: 'power2.out' });
    gsap.to(ring, { alpha: 0, duration: 0.3, onComplete: () => destroyDisplayObjectSafe(ring, { children: true }) });
  }

  function animateFishDeath(entity, payout = 0) {
    if (!entity || entity.deathLock) return;
    entity.deathLock = true;
    const { container, target, sprite, aura } = entity;
    killTweensSafe(container, container?.scale, sprite, sprite?.scale, aura, entity.shadow, entity.shadow?.scale, entity.bodyFallback, entity.bodyFallback?.scale);
    playFx('kill');
    const halo = new PIXI.Graphics();
    halo.circle(0, 0, target.isBoss ? 80 : 46).stroke({ color: 0xffef9a, alpha: 0.98, width: target.isBoss ? 6 : 4 }).fill({ color: 0xffd86d, alpha: 0.14 });
    halo.x = container.x;
    halo.y = container.y;
    fxLayer.addChild(halo);
    const reward = payout || Math.round((target.payoutMinMult || 1) * (player().bulletCost || 1));
    createCoinBurst(container.x, container.y, target.isBoss ? 20 : 12);
    createImpact(container.x, container.y, target.isBoss ? 0xff8c5a : 0xffdf72);
    createImpact(container.x, container.y, 0xffffff);
    showFloat(reward, container.x, container.y - 24, 'plus');
    showCenterReward(reward);
    gsap.fromTo(halo.scale, { x: 0.2, y: 0.2 }, { x: 1.7, y: 1.7, duration: 0.46, ease: 'power2.out' });
    gsap.to(halo, { alpha: 0, duration: 0.5, onComplete: () => destroyDisplayObjectSafe(halo, { children: true }) });
    setTimeout(() => destroyDisplayObjectSafe(halo, { children: true }), 1000);
    if (sprite) gsap.fromTo(sprite, { alpha: 1 }, { alpha: 0.08, duration: 0.42, ease: 'power1.out' });
    if (aura) gsap.to(aura, { alpha: 0, duration: 0.38, ease: 'power1.out' });
    gsap.fromTo(container, { alpha: 1 }, { alpha: 0, rotation: container.rotation + 0.4 * (target.direction || 1), duration: 0.48, ease: 'power1.out' });
    gsap.to(container.scale, { x: Math.max(0.05, container.scale.x * 0.16), y: Math.max(0.05, container.scale.y * 0.16), duration: 0.48, ease: 'power1.out', onComplete: () => removeFishEntity(entity.id) });
  }

  function removeFishEntity(id) {
    const entity = fishMap.get(id);
    if (!entity) return;
    entity.removed = true;
    killTweensSafe(entity.container, entity.container?.scale, entity.sprite, entity.sprite?.scale, entity.aura, entity.shadow, entity.bodyFallback);
    destroyDisplayObjectSafe(entity.container, { children: true });
    fishMap.delete(id);
  }

  function syncTargets(targets = []) {
    const nextIds = new Set();
    targets.forEach((target) => {
      nextIds.add(target.instanceId);
      let entity = fishMap.get(target.instanceId);
      if (!entity) {
        entity = createFishEntity(target);
        fishMap.set(target.instanceId, entity);
        if (target.isBoss && !announcedBoss.has(target.targetCode)) {
          announcedBoss.add(target.targetCode);
          showBanner('boss', `${target.name} xuất hiện!`);
        }
      } else {
        if (Number(target.hp || 0) < Number(entity.lastServerHp || target.hp || 0)) createImpact(entity.container.x, entity.container.y, 0x8df7ff);
        syncFishVisual(entity, target);
        entity.lastServerHp = Number(target.hp || 0);
      }
    });
    [...fishMap.keys()].forEach((id) => { if (!nextIds.has(id) && fishMap.has(id)) removeFishEntity(id); });
  }

  function renderJackpots() {
    const jackpots = state?.jackpots || [];
    els.jackpots.innerHTML = jackpots.map((j) => `<div class="fish-jackpot-pill ${j.unlockedInRoom ? 'is-on' : ''}"><span>${j.name || j.tierCode}</span><b>${fmt(j.currentPoolBalance || j.currentPool || 0)}</b></div>`).join('');
  }

  function renderFeed() {
    if (!els.feed) return;
    const feed = state?.feed || [];
    els.feed.innerHTML = feed.slice(0, 8).map((row) => `<div class="fish-feed-item"><span>${FEED_LABELS[row.type] || row.type || 'LOG'}</span><b>${row.text || ''}</b></div>`).join('');
  }

  function escapeHtml(value) {
    return String(value == null ? '' : value)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;')
      .replace(/'/g, '&#039;');
  }

  function flattenHelpRows() {
    const pages = state?.helpPages || {};
    return Object.entries(pages).flatMap(([group, rows]) => (rows || []).map(row => ({ ...row, group })));
  }

  function renderHelp() {
    if (!helpPages) return;
    const rows = flattenHelpRows();
    const cfg = state?.ruleConfig || {};
    const rule = cfgRule(cfg);
    const odds = cfgOdds(cfg);
    const fishPayout = odds.fishPayout || odds.payoutTable || {};

    if (helpTab === 'details') {
      helpPages.innerHTML = `
        <div class="fish-help-rulebook">
          <h3>Luật chơi Bắn Cá</h3>
          <ol>
            <li>Chọn mức đạn phù hợp với số dư, sau đó chạm/click vào cá để bắn.</li>
            <li>Cá càng lớn thì máu càng cao và thưởng càng lớn. Boss có thưởng cao hơn cá thường.</li>
            <li>Có thể dùng Khóa mục tiêu, Tự động bắn, Ngư lôi, Đóng băng và Điện kích nếu phòng cho phép.</li>
            <li>Jackpot mở theo điều kiện phòng và mức cược. Khi hạ đúng mục tiêu may mắn có thể nhận thêm jackpot.</li>
            <li>Tiền thắng = chi phí đạn × hệ số thưởng của cá theo cấu hình đang áp dụng.</li>
          </ol>
          <div class="fish-help-rulebook__note">
            <b>Cấu hình phòng:</b> ${escapeHtml(cfgName(cfg))}<br>
            <b>Engine:</b> ${escapeHtml(rule.engine || 'FISH_ARCADE')} ·
            <b>Scene:</b> ${escapeHtml(rule.sceneCode || state?.sceneCode || state?.roomCode || 'FISH')}
          </div>
        </div>`;
      helpPageNo.textContent = 'Luật chơi';
      els.helpPrev && (els.helpPrev.disabled = true);
      els.helpNext && (els.helpNext.disabled = true);
      return;
    }

    const payoutRows = Object.entries(fishPayout).map(([k, v]) => ({
      name: String(k),
      rewardLabel: `x${v}`,
      description: 'Tỉ lệ thưởng lấy từ odds profile đang áp dụng.'
    }));
    const displayRows = [...rows, ...payoutRows];
    helpPages.innerHTML = `
      <div class="fish-help-all-rates">
        <div class="fish-help-all-rates__head">
          <h3>Danh sách thưởng cá</h3>
          <span>${escapeHtml(cfgName(cfg))}</span>
        </div>
        <div class="fish-help-all-rates__grid">
          ${displayRows.length ? displayRows.map((row) => `
            <div class="fish-help-entry fish-help-entry--card">
              <strong>${escapeHtml(row.name || row.code || 'Mục tiêu')}</strong>
              <span>${escapeHtml(row.rewardLabel || row.reward || '')}</span>
              <small>${escapeHtml(row.description || row.group || '')}</small>
            </div>`).join('') : '<div class="fish-help-empty">Chưa có dữ liệu danh sách cá từ server.</div>'}
        </div>
      </div>`;
    helpPageNo.textContent = `${displayRows.length} mục`;
    els.helpPrev && (els.helpPrev.disabled = true);
    els.helpNext && (els.helpNext.disabled = true);
  }


  function cfgName(cfg){ return cfg?.oddsProfile?.name || cfg?.oddsProfile?.code || cfg?.ruleset?.config?.name || ('Ruleset v' + (cfg?.ruleset?.version || '?')); }
  function cfgRule(cfg){ return cfg?.ruleset?.config || {}; }
  function cfgOdds(cfg){ return cfg?.oddsProfile?.params || cfg?.odds || {}; }
  function renderLiveConfig(){
    if(!els.liveConfig) return;
    const cfg = state?.ruleConfig || {};
    const rule = cfgRule(cfg), odds = cfgOdds(cfg), ps = player();
    els.liveConfig.querySelector('small').textContent = cfgName(cfg);
    const fishPayout = odds.fishPayout || odds.payoutTable || {};
    const payoutPreview = Object.entries(fishPayout).slice(0,4).map(([k,v]) => `${k}: x${v}`).join(' • ') || 'Theo loại cá trong DB';
    els.liveConfig.querySelector('.fish-live-config__grid').innerHTML = `
      <div class="fish-live-config__item"><span>Engine</span><b>${rule.engine || 'FISH_ARCADE'}</b></div>
      <div class="fish-live-config__item"><span>Scene</span><b>${rule.sceneCode || state?.sceneCode || state?.roomCode || 'FISH'}</b></div>
      <div class="fish-live-config__item"><span>Đạn hiện tại</span><b>${fmtShort(ps.bulletCost || 0)} chip</b></div>
      <div class="fish-live-config__item"><span>LV pháo</span><b>${ps.cannonLevel || 1}</b></div>
      <div class="fish-live-config__item fish-live-config__wide"><span>Payout cá</span><b>${payoutPreview}</b></div>`;
  }

  function renderUi() {
    const ps = player();
    const energy = Number(ps.energy || 0);
    const energyMax = Math.max(1, Number(ps.energyMax || 1));
    const energyPct = lightningCasting ? 100 : clamp(Math.round((energy * 100) / energyMax), 0, 100);
    ps.energyReady = energy >= energyMax || energyPct >= 99 || lightningCasting;
    if (els.roomName) els.roomName.textContent = state?.roomName || 'Sảnh bắn cá';
    if (els.balancePocket) els.balancePocket.textContent = fmt(ps.balance || state?.currentBalance || 0);
    if (els.points) els.points.textContent = fmt(ps.pointBalance || 0);
    if (els.online) els.online.textContent = fmt(state?.onlinePlayers || 0);
    if (els.fishCount) els.fishCount.textContent = fmt(state?.fishCount || 0);
    if (els.announcement) els.announcement.textContent = state?.announcement || 'Đang tải...';
    if (els.cannonLevel) els.cannonLevel.textContent = fmt(ps.cannonLevel || 1);
    if (els.cannonLevelSide) els.cannonLevelSide.textContent = fmt(ps.cannonLevel || 1);
    if (els.bulletCost) els.bulletCost.textContent = fmtShort(ps.bulletCost || 0);
    if (els.bulletCostSide) els.bulletCostSide.textContent = fmtShort(ps.bulletCost || 0);
    if (els.lockedTarget) els.lockedTarget.textContent = ps.lockedTarget ? (ps.lockedTargetId || '--') : '--';
    if (els.energyFill) {
      els.energyFill.style.width = `${energyPct}%`;
      els.energyFill.classList.toggle('is-full', energyPct >= 100);
      els.energyFill.dataset.pct = `${energyPct}`;
    }
    if (els.energyHint) {
      els.energyHint.textContent = lightningCasting
        ? 'Lôi ngư sét đang phóng liên hoàn.'
        : energyPct >= 100 ? 'Thanh năng lượng đã đầy. Click để phóng 10 lôi ngư sét cỡ lớn.' : 'Bắn trúng cá để tích thanh năng lượng lôi ngư sét.';
    }
    els.energyWrap?.classList.toggle('is-charged', energyPct >= 100 || lightningCasting);
    stageWrap.classList.toggle('is-frozen', !!ps.freezeActive);
    stageWrap.classList.toggle('is-lightning-cast', lightningCasting);
    els.autoBtn?.classList.toggle('is-active', !!ps.autoFire);
    els.lockBtn?.classList.toggle('is-active', !!ps.lockTarget);
    renderJackpots();
    renderFeed();
    renderHelp();
    renderLiveConfig();
    updateSkillLabels();
    applyCannonSkin();
  }

  function onTick(ticker) {
    const now = performance.now();
    const dt = Math.min(0.04, (now - lastTick) / 1000);
    lastTick = now;

    bubbleParticles.forEach((b) => {
      if (!b?.sprite || b.sprite.destroyed) return;
      b.sprite.y -= b.speed;
      b.sprite.x += Math.sin(now * 0.0012 + b.seed) * 0.14 * b.sway;
      if (b.sprite.y < -20) {
        b.sprite.y = BASE_H + 20;
        b.sprite.x = Math.random() * BASE_W;
      }
    });

    const frozen = !!player().freezeActive;
    fishMap.forEach((entity) => {
      if (!entity?.container || entity.container.destroyed || !entity.sprite || entity.sprite.destroyed) return;
      entity.life += dt;
      if (!frozen && !entity.deathLock) entity.phase = (entity.phase + dt / entity.duration) % 1;
      const pos = bezier(entity.path.start, entity.path.c1, entity.path.c2, entity.path.end, entity.phase);
      const tangent = bezierTangent(entity.path.start, entity.path.c1, entity.path.c2, entity.path.end, entity.phase);
      const wiggle = Math.sin(entity.life * 3.4 + entity.wobbleSeed) * entity.path.wiggle;
      if (!entity.deathLock) {
        if (!frozen) {
          entity.container.x = pos.x;
          entity.container.y = pos.y + wiggle;
        }
        entity.container.rotation = Math.atan2(tangent.y, tangent.x);
        const sx = (tangent.x >= 0 ? 1 : -1) * (1 + Math.sin(entity.life * 10 + entity.wobbleSeed) * 0.05);
        const sy = 1 + Math.cos(entity.life * 8 + entity.bobSeed) * 0.07;
        if (entity.sprite?.scale) {
          entity.sprite.scale.x = sx;
          entity.sprite.scale.y = sy;
        }
        if (entity.shadow?.scale) { entity.shadow.scale.x = sx; entity.shadow.scale.y = sy; }
        if (entity.bodyFallback?.scale && entity.bodyFallback.visible) {
          entity.bodyFallback.scale.x = Math.abs(sx) * (entity.sprite.width / 120);
          entity.bodyFallback.scale.y = sy * (entity.sprite.height / 70);
        }
        if (entity.aura?.scale) entity.aura.scale.set(1 + Math.sin(entity.life * 4 + entity.pulseSeed) * 0.06);
      }
    });
  }

  async function refreshState(silent = false) {
    try {
      const next = await api(`/api/games/FISH_01/rooms/${roomCode}/state`);
      state = next;
      syncTargets(state.targets || state.fishes || []);
      renderUi();
      if (!silent) {
        const rn = dynamicRuleName(state.ruleConfig || {});
        setStatus((state.banner || 'Đại dương đang sôi động.') + (rn ? ` • ${rn}` : ''));
      }
    } catch (err) {
      setStatus(err.message || 'Không tải được trạng thái phòng.');
    }
  }

  async function doFire(targetId = null, aimPoint = null) {
    if (lightningCasting || torpedoAim || vortexAim) return;
    const ps = player();
    const muzzle = cannonMuzzlePoint();
    const lockedEntity = targetId && fishMap.get(targetId) ? fishMap.get(targetId) : null;
    const aim = aimPoint || (lockedEntity ? { x: lockedEntity.container.x, y: lockedEntity.container.y } : { ...pointer });
    try {
      const payload = await api(`/api/games/FISH_01/rooms/${roomCode}/fire`, 'POST', {
        cannonLevel: ps.cannonLevel,
        bulletCost: ps.bulletCost,
        targetInstanceId: targetId,
        autoFire: !!ps.autoFire,
        lockTarget: !!ps.lockTarget,
        fireMode: ps.lockTarget ? 'LOCK' : (ps.autoFire ? 'AUTO' : 'MANUAL'),
        clickX: aim.x,
        clickY: aim.y
      });
      createBullet(muzzle, aim, ps.cannonLevel || 1);
      playFx('fire');
      state = payload.state || state;
      const killedEntity = payload.result?.targetInstanceId ? fishMap.get(payload.result.targetInstanceId) : lockedEntity;
      if (payload.result?.killed && killedEntity && !killedEntity.deathLock) {
        animateFishDeath(killedEntity, (payload.result?.payout || 0) + (payload.result?.jackpotWin || 0));
        setTimeout(() => refreshState(true), 120);
      }
      renderUi();
      syncTargets(state.targets || state.fishes || []);
      if (payload.result?.killed) {
        showBanner('hit', payload.result.targetName || 'Hạ mục tiêu');
        playFx('coin');
      } else {
        playFx('hit');
      }
      setStatus(payload.message || state?.announcement || 'Khai hỏa.');
    } catch (err) {
      setStatus(err.message || 'Không thể khai hỏa.');
    }
  }

  async function toggleAuto() {
    try {
      const next = await api(`/api/games/FISH_01/rooms/${roomCode}/auto`, 'POST', { enabled: !player().autoFire });
      state = next.state || next;
      renderUi();
      scheduleAutoFire();
    } catch (err) { setStatus(err.message); }
  }
  async function toggleLock() {
    try {
      const next = await api(`/api/games/FISH_01/rooms/${roomCode}/lock`, 'POST', { enabled: !player().lockTarget });
      state = next.state || next;
      renderUi();
    } catch (err) { setStatus(err.message); }
  }
  async function changeCannon(diff) {
    const nextLevel = clamp(Number(player().cannonLevel || 1) + diff, Number(player().minCannonLevel || 1), Number(player().maxCannonLevel || 10));
    try {
      const next = await api(`/api/games/FISH_01/rooms/${roomCode}/cannon`, 'POST', { level: nextLevel });
      state = next.state || next;
      renderUi();
      setStatus(next.message || `Đổi cấp pháo Lv ${nextLevel}`);
    } catch (err) { setStatus(err.message); }
  }

  function spawnFreezeWave() {
    const wave = new PIXI.Graphics();
    wave.circle(0, 0, 40).stroke({ color: 0xaef3ff, width: 4, alpha: 0.95 });
    const center = cannonMuzzlePoint();
    wave.x = center.x; wave.y = center.y;
    fxLayer.addChild(wave);
    gsap.fromTo(wave.scale, { x: 0.4, y: 0.4 }, { x: 18, y: 11, duration: 0.75, ease: 'power2.out' });
    gsap.to(wave, { alpha: 0, duration: 0.75, onComplete: () => destroyDisplayObjectSafe(wave, { children: true }) });
  }

  async function useFreeze() {
    if (Number(cooldowns().FREEZE_BOMB || 0) > 0) return;
    try {
      const payload = await api(`/api/games/FISH_01/rooms/${roomCode}/skill`, 'POST', { skillCode: 'FREEZE_BOMB' });
      spawnFreezeWave();
      playFx('freeze');
      state = payload.state || state;
      syncTargets(state.targets || state.fishes || []);
      renderUi();
      setStatus(payload.message || 'Đại dương đã đóng băng 5 giây.');
      overlayFlash('freeze-wave');
    } catch (err) { setStatus(err.message); }
  }

  function fireTorpedoTo(point) {
    const torpedo = new PIXI.Container();
    const body = new PIXI.Graphics();
    body.roundRect(-28, -8, 56, 16, 10).fill({ color: 0x4dc7ff, alpha: 0.98 }).stroke({ color: 0xc7f7ff, width: 2, alpha: 0.95 });
    const nose = new PIXI.Graphics();
    nose.poly([28, 0, 42, -7, 42, 7]).fill({ color: 0xffd15c, alpha: 0.96 });
    const flame = new PIXI.Graphics();
    flame.poly([-28, 0, -42, -6, -42, 6]).fill({ color: 0xff8d5a, alpha: 0.85 });
    torpedo.addChild(body, nose, flame);
    const start = cannonMuzzlePoint();
    torpedo.x = start.x; torpedo.y = start.y;
    torpedo.rotation = Math.atan2(point.y - start.y, point.x - start.x);
    bulletLayer.addChild(torpedo);
    createImpact(start.x, start.y, 0x74e3ff);
    gsap.to(torpedo, {
      x: point.x,
      y: point.y,
      duration: 0.4,
      ease: 'power2.out',
      onComplete: () => {
        killTweensSafe(torpedo, torpedo.scale);
        destroyDisplayObjectSafe(torpedo, { children: true });
        spawnTorpedoExplosion(point.x, point.y);
      }
    });
  }

  function spawnTorpedoExplosion(x, y) {
    const ring = new PIXI.Graphics();
    ring.circle(0, 0, 38).stroke({ color: 0xffd06b, width: 4, alpha: 0.95 }).fill({ color: 0xff933f, alpha: 0.15 });
    ring.x = x; ring.y = y;
    fxLayer.addChild(ring);
    createCoinBurst(x, y, 12);
    gsap.fromTo(ring.scale, { x: 0.15, y: 0.15 }, { x: 3.8, y: 3.8, duration: 0.5, ease: 'power2.out' });
    gsap.to(ring, { alpha: 0, duration: 0.5, onComplete: () => destroyDisplayObjectSafe(ring, { children: true }) });
  }

  function armTorpedo() {
    if (Number(cooldowns().FURY_MODE || 0) > 0) return;
    vortexAim = false;
    torpedoAim = !torpedoAim;
    stageWrap.classList.toggle('is-torpedo-aim', torpedoAim);
    updateSkillLabels();
    setStatus(torpedoAim ? 'Ngắm điểm nổ cho ngư lôi rồi click vào màn chơi.' : 'Đã hủy ngắm ngư lôi.');
  }

  async function castTorpedo(point) {
    torpedoAim = false;
    stageWrap.classList.remove('is-torpedo-aim');
    updateSkillLabels();
    try {
      const payload = await api(`/api/games/FISH_01/rooms/${roomCode}/skill`, 'POST', { skillCode: 'FURY_MODE' });
      fireTorpedoTo(point);
      playFx('skill');
      const victimIds = payload?.result?.victimIds || [];
      const localVictims = victimIds.length
        ? victimIds.map((id) => fishMap.get(id)).filter(Boolean)
        : [...fishMap.values()]
          .filter((f) => !f.deathLock && !f.removed)
          .sort((a, b) => Math.hypot(a.container.x - point.x, a.container.y - point.y) - Math.hypot(b.container.x - point.x, b.container.y - point.y))
          .slice(0, 8);
      localVictims.forEach((entity, idx) => setTimeout(() => {
        if (entity && !entity.deathLock && !entity.removed) animateFishDeath(entity, Math.round((entity.target?.payoutMaxMult || 1) * Math.max(player().bulletCost || 1, 1)));
      }, idx * 45));
      state = payload.state || state;
      renderUi();
      syncTargets(state.targets || state.fishes || []);
      setStatus(payload.message || 'Ngư lôi đã phát nổ.');
      showBanner('hit', 'Ngư lôi phát nổ');
    } catch (err) { setStatus(err.message); }
  }

  function spawnThunderBurst(x, y, scale = 1) {
    const ring = new PIXI.Graphics();
    ring.circle(0, 0, 48 * scale).stroke({ color: 0xffdc6e, width: 6, alpha: 0.95 }).fill({ color: 0x8feaff, alpha: 0.14 });
    ring.x = x; ring.y = y;
    fxLayer.addChild(ring);

    for (let i = 0; i < 7; i++) {
      const bolt = new PIXI.Graphics();
      const a = (Math.PI * 2 * i) / 7 + Math.random() * 0.35;
      const r1 = 24 * scale;
      const r2 = 82 * scale;
      bolt.moveTo(Math.cos(a) * r1, Math.sin(a) * r1);
      bolt.lineTo(Math.cos(a + 0.12) * (r1 + r2 * 0.36), Math.sin(a + 0.12) * (r1 + r2 * 0.36));
      bolt.lineTo(Math.cos(a - 0.08) * r2, Math.sin(a - 0.08) * r2);
      bolt.stroke({ color: 0x9df5ff, width: 3, alpha: 0.95 });
      bolt.x = x; bolt.y = y;
      fxLayer.addChild(bolt);
      gsap.to(bolt, { alpha: 0, duration: 0.28, onComplete: () => destroyDisplayObjectSafe(bolt, { children: true }) });
    }

    createCoinBurst(x, y, Math.round(12 * scale));
    createImpact(x, y, 0xffd86b);
    createImpact(x, y, 0x8feaff);
    gsap.fromTo(ring.scale, { x: 0.22, y: 0.22 }, { x: 2.8, y: 2.8, duration: 0.46, ease: 'power2.out' });
    gsap.to(ring, { alpha: 0, duration: 0.5, onComplete: () => destroyDisplayObjectSafe(ring, { children: true }) });
    setTimeout(() => destroyDisplayObjectSafe(ring, { children: true }), 900);
  }

  function launchThunderTorpedo(point, delay = 0) {
    const torpedo = new PIXI.Container();
    const body = new PIXI.Graphics();
    body.roundRect(-40, -11, 80, 22, 12).fill({ color: 0x5ed6ff, alpha: 0.98 }).stroke({ color: 0xe6fbff, width: 2.5, alpha: 0.95 });
    const nose = new PIXI.Graphics();
    nose.poly([40, 0, 58, -10, 58, 10]).fill({ color: 0xffd96a, alpha: 0.98 });
    const fin = new PIXI.Graphics();
    fin.poly([-10, 0, -24, -10, -24, 10]).fill({ color: 0x7f8fff, alpha: 0.82 });
    const flame = new PIXI.Graphics();
    flame.poly([-40, 0, -62, -8, -62, 8]).fill({ color: 0x9bf4ff, alpha: 0.85 });
    torpedo.addChild(body, nose, fin, flame);
    const start = cannonMuzzlePoint();
    torpedo.x = start.x; torpedo.y = start.y;
    torpedo.rotation = Math.atan2(point.y - start.y, point.x - start.x);
    bulletLayer.addChild(torpedo);

    gsap.fromTo(torpedo.scale, { x: 0.9, y: 0.9 }, { x: 1.16, y: 1.16, duration: 0.22, repeat: 3, yoyo: true, delay });
    gsap.to(torpedo, {
      x: point.x,
      y: point.y,
      duration: 0.34,
      delay,
      ease: 'power2.out',
      onComplete: () => {
        try { destroyDisplayObjectSafe(torpedo, { children: true }); } catch (_) {}
        spawnThunderBurst(point.x, point.y, 1.15);
      }
    });
  }

  async function castLightning(point) {
    if (lightningCasting || !isEnergyReady(player())) return setStatus('Thanh điện kích chưa đầy.');

    lightningCasting = true;
    stageWrap.classList.add('is-lightning-cast');
    mainCannon?.classList.add('is-lightning');
    renderUi();

    const target = point || { ...pointer };
    rotateCannonTo(target.x, target.y);
    let payload = null;
    try {
      payload = await api(`/api/games/FISH_01/rooms/${roomCode}/skill`, 'POST', {
        skillCode: 'LIGHTNING_NET',
        clickX: target.x,
        clickY: target.y
      });
    } catch (err) {
      lightningCasting = false;
      stageWrap.classList.remove('is-lightning-cast');
      mainCannon?.classList.remove('is-lightning');
      renderUi();
      return setStatus(err.message || 'Lôi ngư sét thất bại.');
    }

    playFx('skill');
    setStatus('Đã phóng 10 lôi ngư sét cỡ lớn.');

    const victimIds = payload?.result?.victimIds || [];
    const localVictims = (victimIds.length
      ? victimIds.map((id) => fishMap.get(id)).filter(Boolean)
      : [...fishMap.values()]
        .filter((f) => !f.deathLock && !f.removed)
        .sort((a, b) => Math.hypot(a.container.x - target.x, a.container.y - target.y) - Math.hypot(b.container.x - target.x, b.container.y - target.y))
        .slice(0, 10));

    const points = localVictims.length
      ? localVictims.map((entity, idx) => ({
          x: entity.container.x + (Math.random() * 34 - 17),
          y: entity.container.y + (Math.random() * 34 - 17),
          entity,
          idx
        }))
      : Array.from({ length: 10 }, (_, idx) => ({
          x: target.x + Math.cos((Math.PI * 2 * idx) / 10) * (30 + Math.random() * 110),
          y: target.y + Math.sin((Math.PI * 2 * idx) / 10) * (30 + Math.random() * 110),
          entity: null,
          idx
        }));

    points.slice(0, 10).forEach((p, idx) => launchThunderTorpedo({ x: p.x, y: p.y }, idx * 0.06));

    setTimeout(() => {
      localVictims.forEach((entity) => {
        if (entity && !entity.deathLock && !entity.removed) {
          animateFishDeath(entity, Math.round((entity.target?.payoutMaxMult || 1) * Math.max(player().bulletCost || 1, 1)));
        }
      });
      if (payload?.result?.payout > 0) showCenterReward(payload.result.payout);
    }, 520);

    setTimeout(() => {
      lightningCasting = false;
      stageWrap.classList.remove('is-lightning-cast');
      mainCannon?.classList.remove('is-lightning');
      state = payload.state || state;
      syncTargets(state.targets || state.fishes || []);
      renderUi();
    }, 1180);
  }

  function spawnAbyssVortex(x, y, victims = []) {
    const radius = 210;
    const shell = new PIXI.Container();
    shell.x = x;
    shell.y = y;
    fxLayer.addChild(shell);

    const core = new PIXI.Graphics();
    core.circle(0, 0, 34).fill({ color: 0x112f6f, alpha: 0.95 });
    core.circle(0, 0, 72).fill({ color: 0x1e73ff, alpha: 0.24 });
    core.circle(0, 0, radius).stroke({ color: 0x8ceeff, width: 4, alpha: 0.9 });
    shell.addChild(core);

    for (let i = 0; i < 5; i++) {
      const ring = new PIXI.Graphics();
      ring.circle(0, 0, 80 + i * 24).stroke({ color: 0x79d8ff, width: 2, alpha: 0.28 - i * 0.03 });
      shell.addChild(ring);
      gsap.to(ring, { rotation: (i % 2 === 0 ? 1 : -1) * Math.PI * 2, duration: 1.6 + i * 0.18, repeat: 1, ease: 'none' });
    }

    for (let i = 0; i < 12; i++) {
      const tendril = new PIXI.Graphics();
      const angle = (Math.PI * 2 * i) / 12;
      tendril.moveTo(Math.cos(angle) * radius, Math.sin(angle) * radius);
      tendril.quadraticCurveTo(Math.cos(angle + 0.35) * (radius * 0.55), Math.sin(angle + 0.35) * (radius * 0.55), 0, 0);
      tendril.stroke({ color: i % 3 === 0 ? 0xc7f7ff : 0x4ecbff, width: 3, alpha: 0.68 });
      shell.addChild(tendril);
      gsap.to(tendril, { rotation: (i % 2 === 0 ? 1 : -1) * Math.PI * 1.5, duration: 1.35, ease: 'power1.inOut' });
    }

    victims.forEach((entity, idx) => {
      if (!entity || entity.deathLock || entity.removed) return;
      killTweensSafe(entity.container, entity.container?.scale);
      gsap.to(entity.container, {
        x: x + (Math.random() * 30 - 15),
        y: y + (Math.random() * 30 - 15),
        duration: 0.42 + idx * 0.02,
        ease: 'power2.in',
        overwrite: 'auto'
      });
    });

    createImpact(x, y, 0x7beaff);
    playFx('skill');
    gsap.fromTo(shell.scale, { x: 0.22, y: 0.22 }, { x: 1.02, y: 1.02, duration: 0.22, ease: 'power2.out' });
    gsap.to(shell, { alpha: 0, duration: 0.46, delay: 0.95, onComplete: () => destroyDisplayObjectSafe(shell, { children: true }) });
    setTimeout(() => createCoinBurst(x, y, 18), 720);
    setTimeout(() => createImpact(x, y, 0xffdf72), 820);
  }

  function armVortex() {
    if (Number(cooldowns().DRILL_BULLET || 0) > 0) return;
    torpedoAim = false;
    stageWrap.classList.remove('is-torpedo-aim');
    vortexAim = !vortexAim;
    updateSkillLabels();
    setStatus(vortexAim ? 'Chọn vị trí thả Vực Xoáy Hải Vương.' : 'Đã hủy ngắm Vực Xoáy Hải Vương.');
  }

  async function castVortex(point) {
    vortexAim = false;
    updateSkillLabels();
    rotateCannonTo(point.x, point.y);
    try {
      const payload = await api(`/api/games/FISH_01/rooms/${roomCode}/skill`, 'POST', {
        skillCode: 'DRILL_BULLET',
        clickX: point.x,
        clickY: point.y
      });
      const victimIds = payload?.result?.victimIds || [];
      const serverVictims = victimIds.length
        ? victimIds.map((id) => fishMap.get(id)).filter(Boolean)
        : [...fishMap.values()]
          .filter((f) => !f.deathLock && !f.removed && Math.hypot(f.container.x - point.x, f.container.y - point.y) <= 220)
          .sort((a, b) => Math.hypot(a.container.x - point.x, a.container.y - point.y) - Math.hypot(b.container.x - point.x, b.container.y - point.y))
          .slice(0, 12);
      spawnAbyssVortex(point.x, point.y, serverVictims);
      setTimeout(() => {
        serverVictims.forEach((entity) => {
          if (entity && !entity.deathLock && !entity.removed) {
            animateFishDeath(entity, Math.round((entity.target?.payoutMaxMult || 1) * Math.max(player().bulletCost || 1, 1)));
          }
        });
        if (payload?.result?.payout > 0) showCenterReward(payload.result.payout);
      }, 860);
      state = payload.state || state;
      syncTargets(state.targets || state.fishes || []);
      renderUi();
      setStatus(payload.message || 'Vực Xoáy Hải Vương đã nuốt trọn vùng ngắm.');
      showBanner('hit', 'Vực Xoáy Hải Vương');
    } catch (err) {
      setStatus(err.message || 'Không thể kích hoạt Vực Xoáy Hải Vương.');
    }
  }

  function pickAutoTargetId() {
    const alive = [...fishMap.values()].filter((f) => !f.deathLock && !f.removed);
    if (!alive.length) return null;
    const lockedId = player().lockedTargetId || player().lockedTargetInstanceId;
    if (player().lockTarget && lockedId && fishMap.has(lockedId)) return lockedId;
    alive.sort((a, b) => {
      const va = Number(a.target?.payoutMaxMult || a.target?.payoutMinMult || 0);
      const vb = Number(b.target?.payoutMaxMult || b.target?.payoutMinMult || 0);
      if (vb !== va) return vb - va;
      return Math.hypot(a.container.x - BASE_W / 2, a.container.y - BASE_H * 0.55) - Math.hypot(b.container.x - BASE_W / 2, b.container.y - BASE_H * 0.55);
    });
    return alive[0]?.id || null;
  }

  function scheduleAutoFire() {
    clearInterval(autoTimer);
    if (!player().autoFire) return;
    autoTimer = setInterval(() => {
      const targetId = pickAutoTargetId();
      if (targetId) doFire(targetId);
    }, 360);
  }

  function bindEvents() {
    menuToggleBtn = document.createElement('button');
    menuToggleBtn.type = 'button';
    menuToggleBtn.className = 'fish-menu-collapse';
    menuToggleBtn.textContent = '☰ Menu';
    const syncMenuLabel = () => { if (menuToggleBtn) menuToggleBtn.textContent = leftDock?.classList.contains('is-collapsed') ? '☰ Mở menu' : '☰ Menu'; };
    menuToggleBtn.addEventListener('click', () => { leftDock?.classList.toggle('is-collapsed'); syncMenuLabel(); });
    stageWrap.appendChild(menuToggleBtn);
    if (window.innerWidth < 1500) leftDock?.classList.add('is-collapsed');
    syncMenuLabel();

    stageHost.addEventListener('pointermove', (e) => {
      pointer = toStagePoint(e.clientX, e.clientY);
      updateCrosshair(e.clientX, e.clientY);
      rotateCannonTo(pointer.x, pointer.y);
    });
    stageHost.addEventListener('pointerenter', (e) => updateCrosshair(e.clientX, e.clientY));
    stageHost.addEventListener('pointerleave', () => { crosshair.style.display = 'none'; });
    stageHost.addEventListener('click', async (e) => {
      pointer = toStagePoint(e.clientX, e.clientY);

      if (torpedoAim) return castTorpedo(pointer);
      if (vortexAim) return castVortex(pointer);

      let nearest = null;
      let dist = Infinity;
      fishMap.forEach((entity) => {
        if (entity.deathLock || entity.removed) return;
        const d = Math.hypot(entity.container.x - pointer.x, entity.container.y - pointer.y);
        if (d < dist) {
          dist = d;
          nearest = entity;
        }
      });

      await doFire(dist <= Math.max(120, netRadiusForLevel(player().cannonLevel || 1) + 24) ? nearest?.id || null : null, pointer);
    });

    els.minus?.addEventListener('click', () => changeCannon(-1));
    els.plus?.addEventListener('click', () => changeCannon(1));
    els.autoBtn?.addEventListener('click', toggleAuto);
    els.lockBtn?.addEventListener('click', toggleLock);
    els.furyBtn?.addEventListener('click', armTorpedo);
    els.freezeBtn?.addEventListener('click', useFreeze);
    const triggerLightning = (e) => {
      if (!isEnergyReady(player()) || lightningCasting) return;
      e?.preventDefault?.();
      e?.stopPropagation?.();
      castLightning(pointer);
    };
    els.lightningBtn?.addEventListener('pointerdown', triggerLightning);
    els.lightningBtn?.addEventListener('click', triggerLightning);
    els.energyWrap?.addEventListener('pointerdown', triggerLightning);
    els.energyWrap?.addEventListener('click', triggerLightning);
    els.drillBtn?.addEventListener('click', armVortex);
    els.soundBtn?.addEventListener('click', () => {
      audioEnabled = !audioEnabled;
	  if (els.soundBtn) {
	    els.soundBtn.innerHTML = `<span>${audioEnabled ? '🔊' : '🔇'}</span><b>Âm nhạc</b>`;
	  }
      setStatus(audioEnabled ? 'Đã bật âm.' : 'Đã tắt âm.');
    });
    els.helpBtn?.addEventListener('click', () => { helpPanel.classList.add('is-open'); helpPanel.style.display = ''; renderHelp(); renderLiveConfig(); });
    els.helpClose?.addEventListener('click', () => helpPanel.classList.remove('is-open'));
    els.helpPrev?.addEventListener('click', () => { helpPageIndex = Math.max(0, helpPageIndex - 1); renderHelp(); });
    els.helpNext?.addEventListener('click', () => {
      const len = Math.max(1, flattenHelpRows().length);
      helpPageIndex = Math.min(Math.max(0, len - 1), helpPageIndex + 1);
      renderHelp();
    });
    document.querySelectorAll('.fish-help-side__btn').forEach((btn) => btn.addEventListener('click', () => {
      document.querySelectorAll('.fish-help-side__btn').forEach((b) => b.classList.remove('is-active'));
      btn.classList.add('is-active');
      helpTab = btn.dataset.tab || 'rates';
      helpPageIndex = 0;
      renderHelp();
    }));
    els.eventBtn?.addEventListener('click', () => showBanner('hit', 'Sự kiện đang được nối tiếp ở giai đoạn sau.'));
  }


  function connectRealtime() {
    if (!(window.SockJS && window.Stomp)) return;
    try {
      if (fishSocket && fishSocket.connected) return;
      const socket = new SockJS('/game-ws');
      const stomp = Stomp.over(socket);
      stomp.debug = () => {};
      stomp.connect({}, () => {
        fishSocket = stomp;
        stomp.subscribe(`/topic/fish/room/${roomCode}`, msg => {
          try {
            const data = JSON.parse(msg.body);
            if (data) {
              state = data;
              syncTargets(state.targets || state.fishes || []);
              renderUi();
            }
          } catch (err) {
            console.error(err);
          }
        });
      }, () => setTimeout(connectRealtime, 2500));
    } catch (err) {
      console.error(err);
    }
  }

  async function bootstrap() {
    await initStage();
    bindEvents();
    try {
      await api(`/api/games/FISH_01/rooms/${roomCode}/join`, 'POST');
    } catch (err) {
      setStatus(err.message || 'Không thể vào phòng.');
    }
    await refreshState(true);
    connectRealtime();
    scheduleAutoFire();
    syncTimer = setInterval(() => refreshState(true), 4000);
  }

  bootstrap();
})();
