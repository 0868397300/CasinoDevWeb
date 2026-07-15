import { buildFishAssetHelpers } from './fish/fish-room-assets.js?v=20260715fishindependent1';
import { bezier, bezierTangent, makeFishPath, randomRange } from './fish/fish-room-paths.js?v=20260715fishindependent1';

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
  const mainCannonMuzzle = mainCannon?.querySelector('.fish-main-cannon__muzzle');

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
    liveConfig: document.getElementById('fishLiveConfig'),
    fullscreenBtn: document.getElementById('fishFullscreenBtn')
  };

  const fishAssetHelpers = buildFishAssetHelpers(assetBase);
  const spritePathFor = typeof fishAssetHelpers.resolveSpritePath === 'function'
    ? fishAssetHelpers.resolveSpritePath
    : (() => asset('fish_clown.png'));
  const typeStyle = typeof fishAssetHelpers.typeStyle === 'function'
    ? fishAssetHelpers.typeStyle
    : (() => ({ sizeMul: 1, glow: 0x8feaff, premium: false }));
  const enhanceFishSprite = typeof fishAssetHelpers.enhanceFishSprite === 'function'
    ? fishAssetHelpers.enhanceFishSprite
    : (async () => {});
  const prewarmFishFrames = typeof fishAssetHelpers.prewarmFishFrames === 'function'
    ? fishAssetHelpers.prewarmFishFrames
    : (async () => {});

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
  let domFallback = false;
  let domFishLayer = null;
  let domFxLayer = null;
  let domAnimationFrame = 0;
  let pendingRealtimeState = null;
  let realtimeApplyFrame = 0;
  let fullUiTimer = 0;
  let lastFullUiAt = 0;
  const bulletPool = [];
  const impactPool = [];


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
  function limitVector(x, y, maxLength) {
    const length = Math.hypot(x, y);
    if (length <= maxLength || length <= 0.001) return { x, y };
    const scale = maxLength / length;
    return { x: x * scale, y: y * scale };
  }


  function stableUnit(seed, salt = 0) {
    const value = Math.sin((Number(seed || 0) + salt * 91.173) * 12.9898) * 43758.5453;
    return value - Math.floor(value);
  }

  function shortestAngleDelta(from, to) {
    let delta = (to - from + Math.PI) % (Math.PI * 2) - Math.PI;
    if (delta < -Math.PI) delta += Math.PI * 2;
    return delta;
  }

  /**
   * Every fish owns an independent visual integrator. Server snapshots only
   * adjust its desired anchor/velocity; they never restart a shared tween for
   * the whole school. A single compositor ticker still schedules frames because
   * one requestAnimationFrame per fish would increase jank rather than remove it.
   */
  function stepFishEntity(entity, now, frozen) {
    const target = entity.target || {};
    if (!entity.motionReady) {
      entity.visualX = Number(entity.anchorX || target.x || 0);
      entity.visualY = Number(entity.anchorY || target.y || 0);
      entity.visualVx = Number(target.vx || 0);
      entity.visualVy = Number(target.vy || 0);
      entity.visualRotation = Math.atan2(entity.visualVy, entity.visualVx) + Math.PI;
      entity.lastMotionAt = now;
      entity.motionReady = true;
    }

    const dt = clamp((now - Number(entity.lastMotionAt || now)) / 1000, 0.001, 0.05);
    entity.lastMotionAt = now;
    if (frozen) {
      return {
        x: entity.visualX,
        y: entity.visualY,
        vx: entity.visualVx,
        vy: entity.visualVy,
        rotation: entity.visualRotation,
        speed: Math.max(0.001, Math.hypot(entity.visualVx, entity.visualVy))
      };
    }

    entity.life += dt * Number(entity.swimRate || 1);
    const authorityVx = Number(target.vx ?? (Math.cos(Number(target.heading || 0)) * Number(target.speed || 0)));
    const authorityVy = Number(target.vy ?? (Math.sin(Number(target.heading || 0)) * Number(target.speed || 0)));
    const packetAge = clamp((now - Number(entity.syncedAt || now)) / 1000, 0, 0.42);
    const desiredX = Number(entity.anchorX || 0) + authorityVx * packetAge;
    const desiredY = Number(entity.anchorY || 0) + authorityVy * packetAge;

    const velocityFollow = 1 - Math.exp(-Number(entity.velocityResponse || 6.2) * dt);
    entity.visualVx += (authorityVx - entity.visualVx) * velocityFollow;
    entity.visualVy += (authorityVy - entity.visualVy) * velocityFollow;

    const errorX = desiredX - entity.visualX;
    const errorY = desiredY - entity.visualY;
    const positionGain = Number(entity.positionGain || 8.5);
    entity.visualVx += errorX * positionGain * dt;
    entity.visualVy += errorY * positionGain * dt;

    const authoritySpeed = Math.max(22, Math.hypot(authorityVx, authorityVy));
    const maxVisualSpeed = Math.max(110, authoritySpeed * 2.35);
    const limited = limitVector(entity.visualVx, entity.visualVy, maxVisualSpeed);
    entity.visualVx = limited.x;
    entity.visualVy = limited.y;

    entity.visualX += entity.visualVx * dt;
    entity.visualY += entity.visualVy * dt;

    // A very large discrepancy means a reconnect/room reset. Correct it softly
    // over several frames instead of teleporting every fish together.
    const errorLength = Math.hypot(errorX, errorY);
    if (errorLength > 320) {
      const recovery = 1 - Math.exp(-3.4 * dt);
      entity.visualX += errorX * recovery;
      entity.visualY += errorY * recovery;
    }

    const desiredRotation = Math.atan2(entity.visualVy || authorityVy, entity.visualVx || authorityVx) + Math.PI;
    entity.visualRotation += shortestAngleDelta(entity.visualRotation, desiredRotation) *
      (1 - Math.exp(-Number(entity.turnResponse || 7.5) * dt));

    return {
      x: entity.visualX,
      y: entity.visualY,
      vx: entity.visualVx,
      vy: entity.visualVy,
      rotation: entity.visualRotation,
      speed: Math.max(0.001, Math.hypot(entity.visualVx, entity.visualVy))
    };
  }

  function mergeActionState(next) {
    if (!next) return;
    const previous = state || {};
    const previousTargets = previous.targets || previous.fishes || [];
    const personal = next.playerState || next.player || previous.playerState || previous.player || {};
    state = {
      ...previous,
      ...next,
      targets: (next.targets && next.targets.length) ? next.targets : previousTargets,
      fishes: (next.fishes && next.fishes.length) ? next.fishes : previousTargets,
      playerState: personal,
      player: personal,
      jackpots: (next.jackpots && next.jackpots.length) ? next.jackpots : (previous.jackpots || []),
      skills: (next.skills && next.skills.length) ? next.skills : (previous.skills || []),
      ruleConfig: next.ruleConfig || previous.ruleConfig || {},
      helpPages: next.helpPages || previous.helpPages || {}
    };
  }

  function scheduleFullUiRender(delay = 90) {
    if (fullUiTimer) return;
    fullUiTimer = window.setTimeout(() => {
      fullUiTimer = 0;
      lastFullUiAt = performance.now();
      renderUi();
    }, delay);
  }

  function applyRealtimeSnapshot(data) {
    pendingRealtimeState = data;
    if (realtimeApplyFrame) return;
    realtimeApplyFrame = requestAnimationFrame(() => {
      realtimeApplyFrame = 0;
      const latest = pendingRealtimeState;
      pendingRealtimeState = null;
      if (!latest) return;
      const previous = state || {};
      const personal = previous.playerState || previous.player || {};
      state = { ...previous, ...latest };
      if (!latest.playerState && !latest.player) {
        state.playerState = personal;
        state.player = personal;
      }
      if (!latest.skills) state.skills = previous.skills || [];
      if (!latest.ruleConfig) state.ruleConfig = previous.ruleConfig || {};
      if (!latest.helpPages) state.helpPages = previous.helpPages || {};
      if (!latest.jackpots) state.jackpots = previous.jackpots || [];
      if (latest.targets || latest.fishes) {
        syncTargets(latest.targets || latest.fishes || [], Number(latest.serverTimeMs || Date.now()));
      }
      renderRealtimeUi();
    });
  }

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
    try {
      if (!window.PIXI) {
        throw new Error('PixiJS chưa sẵn sàng');
      }
      app = new PIXI.Application();
      await app.init({ width: BASE_W, height: BASE_H, backgroundAlpha: 0, antialias: true, resolution: Math.min(window.devicePixelRatio || 1, 1.5) });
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
      // A single 60 FPS ticker drives every fish. On 120/144 Hz monitors this
      // prevents the same scene from being rendered twice as often for no
      // visible benefit, while preserving all existing frames and effects.
      app.ticker.maxFPS = 60;
      app.ticker.minFPS = 30;
      app.ticker.add(onTick);
    } catch (err) {
      console.warn('[FISH] Chuyển sang renderer nội bộ:', err);
      initDomFallback();
    }
  }

  function initDomFallback() {
    if (domFallback && domFishLayer?.isConnected) return;
    domFallback = true;
    try { app?.ticker?.stop?.(); app?.destroy?.(true, { children: true }); } catch (_) {}
    app = null; fishLayer = null; bulletLayer = null; fxLayer = null; bubbleLayer = null; decorLayer = null;
    stageHost.innerHTML = '';
    domFishLayer = document.createElement('div');
    domFishLayer.className = 'fish-dom-layer fish-dom-layer--fish';
    domFxLayer = document.createElement('div');
    domFxLayer.className = 'fish-dom-layer fish-dom-layer--fx';
    stageHost.append(domFishLayer, domFxLayer);
    if (!domAnimationFrame) domAnimationFrame = requestAnimationFrame(domFallbackTick);
    setStatus('Đang dùng bộ dựng cá nội bộ — không phụ thuộc CDN.');
  }

  function domFallbackTick(now) {
    if (!domFallback) return;
    const dt = Math.min(0.04, Math.max(0.001, (now - lastTick) / 1000));
    lastTick = now;
    const frozen = !!player().freezeActive || !!state?.globalFreezeActive;
    fishMap.forEach((entity) => {
      if (!entity || entity.removed || entity.deathLock || !entity.dom) return;
      const motion = stepFishEntity(entity, now, frozen);
      const target = entity.target || {};
      const normalX = -motion.vy / motion.speed;
      const normalY = motion.vx / motion.speed;
      const swimWave = frozen ? 0 : Math.sin(entity.life * 3.1 + entity.wobbleSeed) *
        Math.min(5, Number(target.pathAmp || 12) * 0.22);
      entity.container.x = motion.x + normalX * swimWave;
      entity.container.y = motion.y + normalY * swimWave;
      entity.container.rotation = motion.rotation;
      const size = domFishSize(target);
      entity.dom.style.width = `${size.w}px`;
      entity.dom.style.height = `${size.h}px`;
      entity.dom.style.transform = `translate3d(${entity.container.x - size.w / 2}px, ${entity.container.y - size.h / 2}px, 0) rotate(${entity.container.rotation}rad)`;
      entity.dom.style.setProperty('--fish-speed', `${Math.max(.42, 1.2 - Math.min(1, motion.speed / 130))}s`);
    });
    domAnimationFrame = requestAnimationFrame(domFallbackTick);
  }

  function domFishSize(target) {
    const group = String(target?.targetGroup || '').toUpperCase();
    const mul = Number(target?.size || 1);
    const base = group === 'BOSS' ? 190 : group === 'JACKPOT' || group === 'LEGENDARY' ? 160 : group === 'SPECIAL' ? 128 : group === 'GOLD' ? 112 : 92;
    const w = clamp(base * Math.min(1.45, Math.max(.72, mul)), 68, 250);
    return { w, h: w * .62 };
  }

  function fishPalette(target) {
    const text = String(target?.paletteKey || target?.targetCode || target?.name || 'fish');
    let hash = 0;
    for (let i = 0; i < text.length; i++) hash = ((hash << 5) - hash + text.charCodeAt(i)) | 0;
    const hue = Math.abs(hash) % 360;
    return [`hsl(${hue} 82% 62%)`, `hsl(${(hue + 42) % 360} 88% 72%)`, `hsl(${hue} 70% 30%)`];
  }

  function fishSvg(target) {
    const kind = String(target?.animationStyle || target?.targetGroup || target?.targetCode || 'FISH').toUpperCase();
    const [c1, c2, c3] = fishPalette(target);
    const common = `style="--fish-c1:${c1};--fish-c2:${c2};--fish-c3:${c3}" viewBox="0 0 180 110" aria-hidden="true"`;
    if (kind.includes('TURTLE')) return `<svg ${common}><g class="fish-dom-swim"><ellipse class="fish-shell" cx="87" cy="56" rx="48" ry="30"/><ellipse class="fish-shell-inner" cx="87" cy="56" rx="35" ry="21"/><g class="fish-flipper"><ellipse cx="72" cy="27" rx="24" ry="8"/><ellipse cx="72" cy="85" rx="24" ry="8"/></g><ellipse class="fish-head" cx="142" cy="55" rx="19" ry="15"/><circle class="fish-eye" cx="150" cy="50" r="5"/><circle class="fish-pupil" cx="152" cy="50" r="2"/><path class="fish-tail" d="M38 55 L12 36 L17 55 L12 74 Z"/></g></svg>`;
    if (kind.includes('JELLY')) return `<svg ${common}><g class="fish-dom-swim"><path class="fish-body" d="M47 55 C48 15 132 15 133 55 C118 78 62 78 47 55Z"/><ellipse class="fish-glow" cx="90" cy="48" rx="26" ry="18"/><g class="fish-tentacles"><path d="M60 62 C42 78 72 87 53 105"/><path d="M75 64 C60 80 90 90 72 106"/><path d="M91 64 C78 82 106 90 90 108"/><path d="M107 64 C94 82 123 91 108 106"/><path d="M122 61 C108 79 139 88 125 103"/></g></g></svg>`;
    if (kind.includes('SQUID') || kind.includes('OCTO') || kind.includes('KRAKEN')) return `<svg ${common}><g class="fish-dom-swim"><path class="fish-body" d="M146 55 C126 20 70 20 48 55 C70 90 126 90 146 55Z"/><g class="fish-tentacles"><path d="M54 45 C28 30 31 75 6 57"/><path d="M53 51 C24 43 34 84 9 78"/><path d="M53 59 C26 70 38 96 11 94"/><path d="M56 66 C35 84 47 103 23 107"/></g><circle class="fish-eye" cx="118" cy="45" r="7"/><circle class="fish-pupil" cx="121" cy="45" r="3"/></g></svg>`;
    if (kind.includes('RAY')) return `<svg ${common}><g class="fish-dom-swim"><path class="fish-ray" d="M154 55 Q92 5 30 51 Q92 105 154 55Z"/><path class="fish-ray-tail" d="M31 54 C4 43 7 76 -10 63"/><circle class="fish-eye" cx="123" cy="45" r="5"/><circle class="fish-pupil" cx="125" cy="45" r="2"/></g></svg>`;
    if (kind.includes('CRAB') || kind.includes('LOBSTER') || kind.includes('CRUST')) return `<svg ${common}><g class="fish-dom-swim"><ellipse class="fish-body" cx="92" cy="58" rx="43" ry="27"/><g class="fish-claws"><path d="M126 47 C154 24 168 40 153 53"/><path d="M126 68 C154 90 168 74 153 62"/></g><g class="fish-legs"><path d="M64 76 L46 96 M78 80 L68 104 M96 81 L96 106 M111 77 L124 99"/></g><circle class="fish-eye" cx="116" cy="45" r="5"/><circle class="fish-pupil" cx="118" cy="45" r="2"/></g></svg>`;
    if (kind.includes('DRAGON')) return `<svg ${common}><g class="fish-dom-swim"><g class="fish-dragon-body"><circle cx="42" cy="58" r="16"/><circle cx="60" cy="48" r="18"/><circle cx="80" cy="58" r="20"/><circle cx="101" cy="48" r="22"/></g><path class="fish-dragon-head" d="M100 31 C143 19 168 36 160 60 C153 82 120 86 99 68Z"/><path class="fish-tail" d="M30 58 L5 35 L13 59 L5 82 Z"/><circle class="fish-eye" cx="142" cy="43" r="6"/><circle class="fish-pupil" cx="145" cy="43" r="2.5"/></g></svg>`;
    return `<svg ${common}><g class="fish-dom-swim"><ellipse class="fish-shadow" cx="92" cy="75" rx="57" ry="13"/><path class="fish-tail" d="M43 55 C18 22 8 28 18 55 C8 83 20 89 43 55Z"/><path class="fish-fin fish-fin--top" d="M76 31 Q94 5 111 34Z"/><path class="fish-fin fish-fin--bottom" d="M78 76 Q96 101 111 72Z"/><path class="fish-body" d="M38 55 C57 17 132 18 159 55 C132 93 57 94 38 55Z"/><path class="fish-belly" d="M56 62 C82 83 129 81 151 58 C129 87 78 94 56 62Z"/><circle class="fish-eye" cx="132" cy="44" r="7"/><circle class="fish-pupil" cx="135" cy="44" r="3"/><path class="fish-mouth" d="M153 60 Q161 65 153 69"/></g></svg>`;
  }

  function createDomFishEntity(target, serverTimeMs) {
    const dom = document.createElement('div');
    dom.className = `fish-dom-entity ${target?.isBoss ? 'is-boss' : ''}`;
    const img = document.createElement('img');
    img.className = 'fish-dom-sprite';
    img.src = spritePathFor(target);
    img.alt = '';
    img.draggable = false;
    dom.appendChild(img);
    const badge = document.createElement('span');
    badge.className = 'fish-dom-reward';
    badge.textContent = rewardLabel(target);
    dom.appendChild(badge);
    domFishLayer.appendChild(dom);
    const x = Number(target.x || 0), y = Number(target.y || 0);
    return {
      id: target.instanceId, target, dom,
      container: { x, y, rotation: 0, alpha: 1, scale: { x: 1, y: 1 } },
      procedural: null, sprite: null, aura: null, bodyFallback: null, shadow: null,
      life: 0, wobbleSeed: Number(target.seed || 0) + Math.random() * Math.PI * 2,
      removed: false, deathLock: false, lastServerHp: Number(target.hp || target.maxHp || 1),
      serverTimeMs, syncedAt: performance.now(), anchorX: x, anchorY: y,
      visualX: x, visualY: y,
      visualVx: Number(target.vx || 0), visualVy: Number(target.vy || 0),
      visualRotation: Math.atan2(Number(target.vy || 0), Number(target.vx || 1)) + Math.PI,
      lastMotionAt: performance.now(), motionReady: true,
      swimRate: (target.isBoss ? 0.74 : 0.92) + stableUnit(target.seed, 1) * 0.34,
      spriteFrameRate: (target.isBoss ? 7.2 : 9.1) + stableUnit(target.seed, 2) * 2.8,
      velocityResponse: 5.2 + stableUnit(target.seed, 3) * 2.7,
      positionGain: 7.0 + stableUnit(target.seed, 4) * 3.8,
      turnResponse: 6.2 + stableUnit(target.seed, 5) * 3.4
    };
  }

  function domBurst(kind, x, y, color = '#8ff5ff', radius = 72) {
    if (!domFallback || !domFxLayer) return;
    const el = document.createElement('div');
    el.className = `fish-dom-burst fish-dom-burst--${kind}`;
    el.style.left = `${x}px`; el.style.top = `${y}px`;
    el.style.setProperty('--burst-color', color);
    el.style.setProperty('--burst-size', `${radius}px`);
    domFxLayer.appendChild(el);
    el.animate([
      { transform: 'translate(-50%,-50%) scale(.15)', opacity: 1 },
      { transform: 'translate(-50%,-50%) scale(1)', opacity: .9, offset: .45 },
      { transform: 'translate(-50%,-50%) scale(1.8)', opacity: 0 }
    ], { duration: kind === 'vortex' ? 1300 : 620, easing: 'cubic-bezier(.18,.8,.25,1)' }).finished.finally(() => el.remove());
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
    for (let i = 0; i < 20; i++) {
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

  function createFishEntity(target, serverTimeMs = Number(state?.serverTimeMs || Date.now())) {
    if (domFallback) return createDomFishEntity(target, serverTimeMs);
    const style = typeStyle(target.targetGroup, target);
    const path = spritePathFor(target);
    const container = new PIXI.Container();
    container.eventMode = 'none';

    const aura = new PIXI.Graphics();
    aura.ellipse(0, 0, 72, 38).fill({ color: style.glow, alpha: target.isBoss ? .18 : target.isJackpot ? .14 : .06 });
    aura.blendMode = 'add';
    const shadow = new PIXI.Graphics();
    shadow.ellipse(0, 18, 56, 16).fill({ color: 0x001426, alpha: .28 });

    const sprite = PIXI.Sprite.from(path);
    sprite.anchor.set(.5);
    const avg = ((Number(target.payoutMinMult || 0) + Number(target.payoutMaxMult || 0)) / 2) || 0;
    const base = target.isBoss ? 188 : target.isJackpot ? 158 : String(target.targetGroup || '').toUpperCase() === 'SPECIAL' ? 128 : avg >= 80 ? 118 : 92;
    const visualWidth = clamp(base * Number(target.size || 1) * Number(style.sizeMul || 1), 62, target.isBoss ? 270 : 220);
    sprite.width = visualWidth;
    sprite.height = visualWidth * .68;

    const label = new PIXI.Text({
      text: rewardLabel(target),
      style: {
        fontFamily: 'Arial, sans-serif', fontSize: target.isBoss ? 17 : 13,
        fontWeight: '900', fill: 0xffef92,
        stroke: { color: 0x02101e, width: 4 }, align: 'center'
      }
    });
    label.anchor.set(.5);
    label.y = Math.max(30, sprite.height * .46);

    container.addChild(aura, shadow, sprite, label);
    fishLayer.addChild(container);

    const startX = Number(target.x || 0);
    const startY = Number(target.y || 0);
    const entity = {
      id: target.instanceId,
      target,
      container,
      procedural: null,
      sprite,
      aura,
      label,
      bodyFallback: null,
      shadow,
      visualWidth,
      spritePath: path,
      life: 0,
      wobbleSeed: Number(target.seed || 0) + Math.random() * Math.PI * 2,
      removed: false,
      deathLock: false,
      lastServerHp: Number(target.hp || target.maxHp || 1),
      serverTimeMs,
      syncedAt: performance.now(),
      anchorX: startX,
      anchorY: startY,
      visualX: startX,
      visualY: startY,
      visualVx: Number(target.vx || 0),
      visualVy: Number(target.vy || 0),
      visualRotation: Math.atan2(Number(target.vy || 0), Number(target.vx || 1)) + Math.PI,
      lastMotionAt: performance.now(),
      motionReady: true,
      // Independent cadence and spring response are deterministic per fish.
      // They do not alter authoritative hit/payout logic.
      swimRate: (target.isBoss ? 0.74 : 0.92) + stableUnit(target.seed, 1) * 0.34,
      spriteFrameRate: (target.isBoss ? 7.2 : 9.1) + stableUnit(target.seed, 2) * 2.8,
      velocityResponse: 5.2 + stableUnit(target.seed, 3) * 2.7,
      positionGain: 7.0 + stableUnit(target.seed, 4) * 3.8,
      turnResponse: 6.2 + stableUnit(target.seed, 5) * 3.4
    };

    container.x = startX;
    container.y = startY;
    syncFishVisual(entity, target, true, serverTimeMs);
    enhanceFishSprite(PIXI, entity, path);
    return entity;
  }

  function syncFishVisual(entity, target, initial = false, serverTimeMs = Number(state?.serverTimeMs || Date.now())) {
    const incomingServerTime = Number(serverTimeMs || Date.now());
    const nextX = Number(target.x || 0);
    const nextY = Number(target.y || 0);
    const previousTarget = entity.target || {};
    if (initial || incomingServerTime >= Number(entity.serverTimeMs || 0)) {
      entity.anchorX = nextX;
      entity.anchorY = nextY;
      entity.serverTimeMs = incomingServerTime;
      entity.syncedAt = performance.now();
    }
    entity.target = { ...previousTarget, ...target };
    if (initial) {
      entity.visualX = nextX;
      entity.visualY = nextY;
      entity.visualVx = Number(target.vx || 0);
      entity.visualVy = Number(target.vy || 0);
      entity.visualRotation = Math.atan2(entity.visualVy, entity.visualVx || 1) + Math.PI;
      entity.container.x = nextX;
      entity.container.y = nextY;
    }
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

  function overlayFlash(type, duration = 1200) {
    if (!skillOverlay) return;
    skillOverlay.innerHTML = `
      <div class="fish-skill-flash fish-skill-flash--${type}">
        <i></i><i></i><i></i><span></span>
      </div>`;
    setTimeout(() => { if (skillOverlay) skillOverlay.innerHTML = ''; }, duration);
  }

  function stagePulse(kind, duration = 900) {
    if (!stageWrap) return;
    const cls = `fish-stage-fx--${kind}`;
    stageWrap.classList.remove(cls);
    void stageWrap.offsetWidth;
    stageWrap.classList.add(cls);
    setTimeout(() => stageWrap?.classList.remove(cls), duration);
  }

  function spawnShockRings(x, y, colors = [0x8feaff, 0xffffff], maxRadius = 180, count = 3) {
    const shell = new PIXI.Container();
    shell.x = x;
    shell.y = y;
    fxLayer.addChild(shell);
    for (let i = 0; i < count; i++) {
      const ring = new PIXI.Graphics();
      ring.circle(0, 0, 22 + i * 12).stroke({
        color: colors[i % colors.length],
        width: Math.max(1.5, 5 - i),
        alpha: 0.92 - i * 0.16
      });
      shell.addChild(ring);
      gsap.fromTo(ring.scale, { x: 0.2, y: 0.2 }, {
        x: maxRadius / (22 + i * 12),
        y: maxRadius / (22 + i * 12),
        duration: 0.48 + i * 0.11,
        delay: i * 0.06,
        ease: 'power3.out'
      });
      gsap.to(ring, { alpha: 0, duration: 0.42, delay: 0.2 + i * 0.08 });
    }
    setTimeout(() => destroyDisplayObjectSafe(shell, { children: true }), 1200);
  }

  function spawnFxParticles(x, y, count = 22, colors = [0xffffff, 0x75eaff], options = {}) {
    const {
      minSpeed = 45,
      maxSpeed = 180,
      minSize = 2,
      maxSize = 7,
      gravity = 40,
      duration = 0.72,
      blend = 'add'
    } = options;
    const shell = new PIXI.Container();
    shell.x = x;
    shell.y = y;
    fxLayer.addChild(shell);
    for (let i = 0; i < count; i++) {
      const p = new PIXI.Graphics();
      const radius = randomRange(minSize, maxSize);
      const color = colors[i % colors.length];
      p.circle(0, 0, radius).fill({ color, alpha: 0.92 });
      if (blend === 'add') p.blendMode = 'add';
      shell.addChild(p);
      const angle = Math.random() * Math.PI * 2;
      const speed = randomRange(minSpeed, maxSpeed);
      gsap.to(p, {
        x: Math.cos(angle) * speed,
        y: Math.sin(angle) * speed + gravity,
        alpha: 0,
        rotation: randomRange(-4, 4),
        duration: duration * randomRange(0.75, 1.18),
        ease: 'power2.out'
      });
      gsap.to(p.scale, { x: 0.12, y: 0.12, duration, ease: 'power2.in' });
    }
    setTimeout(() => destroyDisplayObjectSafe(shell, { children: true }), duration * 1500 + 300);
  }

  function spawnIceShards(x, y, count = 30) {
    const shell = new PIXI.Container();
    shell.x = x;
    shell.y = y;
    fxLayer.addChild(shell);
    for (let i = 0; i < count; i++) {
      const shard = new PIXI.Graphics();
      const h = randomRange(10, 28);
      shard.poly([0, -h, h * 0.35, 0, 0, h, -h * 0.35, 0])
        .fill({ color: i % 3 === 0 ? 0xffffff : 0xbef7ff, alpha: 0.82 });
      shard.blendMode = 'add';
      shell.addChild(shard);
      const angle = Math.random() * Math.PI * 2;
      const distance = randomRange(100, 420);
      gsap.fromTo(shard.scale, { x: 0.15, y: 0.15 }, {
        x: randomRange(0.55, 1.2),
        y: randomRange(0.55, 1.2),
        duration: 0.22
      });
      gsap.to(shard, {
        x: Math.cos(angle) * distance,
        y: Math.sin(angle) * distance * 0.58,
        rotation: randomRange(-5, 5),
        alpha: 0,
        duration: randomRange(0.75, 1.25),
        ease: 'power3.out'
      });
    }
    setTimeout(() => destroyDisplayObjectSafe(shell, { children: true }), 1500);
  }

  function spawnLightningArc(from, to, delay = 0, color = 0xa8f7ff) {
    if (domFallback) { domBurst('lightning', to.x, to.y, '#9df5ff', 90); return; }
    const bolt = new PIXI.Graphics();
    const segments = 9;
    bolt.moveTo(from.x, from.y);
    for (let i = 1; i < segments; i++) {
      const t = i / segments;
      const x = from.x + (to.x - from.x) * t + randomRange(-24, 24) * (1 - t * 0.4);
      const y = from.y + (to.y - from.y) * t;
      bolt.lineTo(x, y);
    }
    bolt.lineTo(to.x, to.y);
    bolt.stroke({ color, width: 4, alpha: 0.95 });
    bolt.blendMode = 'add';
    fxLayer.addChild(bolt);
    bolt.alpha = 0;
    gsap.to(bolt, { alpha: 1, duration: 0.04, delay });
    gsap.to(bolt, {
      alpha: 0,
      duration: 0.24,
      delay: delay + 0.09,
      onComplete: () => destroyDisplayObjectSafe(bolt, { children: true })
    });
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

  function cannonMuzzlePoint() {
    const stage = stageHost?.getBoundingClientRect?.();
    const muzzle = mainCannonMuzzle?.getBoundingClientRect?.();
    const turret = mainCannonBarrel?.getBoundingClientRect?.();
    const source = muzzle && muzzle.width > 0 && muzzle.height > 0 ? muzzle : turret;
    if (!stage || !source || stage.width <= 0 || stage.height <= 0) {
      return { x: BASE_W / 2, y: BASE_H - 42 };
    }
    const clientX = source.left + source.width / 2;
    // The dedicated muzzle node is already placed at the physical barrel tip.
    const clientY = source.top + source.height / 2;
    return {
      x: clamp(((clientX - stage.left) / stage.width) * BASE_W, 0, BASE_W),
      y: clamp(((clientY - stage.top) / stage.height) * BASE_H, 0, BASE_H)
    };
  }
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
    if (domFallback) { domBurst('net', x, y, '#dffaff', radius); return; }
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

  function acquireBulletGraphic() {
    const g = bulletPool.pop() || new PIXI.Graphics();
    killTweensSafe(g, g.position, g.scale);
    g.clear();
    g.circle(0, 0, 6).fill({ color: 0xffffff, alpha: 0.95 });
    g.circle(0, 0, 16).fill({ color: 0x79e4ff, alpha: 0.15 });
    g.alpha = 1;
    g.visible = true;
    g.scale.set(1);
    return g;
  }

  function releaseBulletGraphic(g) {
    if (!g || g.destroyed) return;
    killTweensSafe(g, g.position, g.scale);
    g.parent?.removeChild(g);
    g.visible = false;
    if (bulletPool.length < 24) bulletPool.push(g);
    else destroyDisplayObjectSafe(g, { children: true });
  }

  function acquireImpactGraphic(color) {
    const ring = impactPool.pop() || new PIXI.Graphics();
    killTweensSafe(ring, ring.position, ring.scale);
    ring.clear();
    ring.circle(0, 0, 18).stroke({ color, width: 3, alpha: 0.95 });
    ring.alpha = 1;
    ring.visible = true;
    ring.scale.set(1);
    return ring;
  }

  function releaseImpactGraphic(ring) {
    if (!ring || ring.destroyed) return;
    killTweensSafe(ring, ring.position, ring.scale);
    ring.parent?.removeChild(ring);
    ring.visible = false;
    if (impactPool.length < 32) impactPool.push(ring);
    else destroyDisplayObjectSafe(ring, { children: true });
  }

  function createBullet(from, to, level = 1) {
    if (domFallback) {
      const bullet = document.createElement('div');
      bullet.className = 'fish-dom-bullet';
      bullet.style.left = `${from.x}px`; bullet.style.top = `${from.y}px`;
      const angle = Math.atan2(to.y - from.y, to.x - from.x);
      const distance = Math.hypot(to.x - from.x, to.y - from.y);
      bullet.style.width = `${distance}px`;
      bullet.style.transform = `translateY(-50%) rotate(${angle}rad) scaleX(0)`;
      domFxLayer.appendChild(bullet);
      bullet.animate([
        { transform: `translateY(-50%) rotate(${angle}rad) scaleX(0)`, opacity: 1 },
        { transform: `translateY(-50%) rotate(${angle}rad) scaleX(1)`, opacity: 1, offset: .72 },
        { transform: `translateY(-50%) rotate(${angle}rad) scaleX(1)`, opacity: 0 }
      ], { duration: 190, easing: 'ease-out', transformOrigin: 'left center' }).finished.finally(() => { bullet.remove(); spawnWebNet(to.x, to.y, level); });
      return;
    }
    const g = acquireBulletGraphic();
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
        releaseBulletGraphic(g);
      }
    });
  }

  function createCoinBurst(x, y, count = 9) {
    if (domFallback) { domBurst('coins', x, y, '#ffd45c', 60 + Math.min(60, count * 3)); return; }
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
    if (domFallback) { domBurst('impact', x, y, `#${Number(color).toString(16).padStart(6, '0')}`, 54); return; }
    const ring = acquireImpactGraphic(color);
    ring.x = x; ring.y = y;
    fxLayer.addChild(ring);
    gsap.fromTo(ring.scale, { x: 0.35, y: 0.35 }, { x: 1.8, y: 1.8, duration: 0.28, ease: 'power2.out' });
    gsap.to(ring, { alpha: 0, duration: 0.3, onComplete: () => releaseImpactGraphic(ring) });
  }

  function animateFishDeath(entity, payout = 0) {
    if (!entity || entity.deathLock) return;
    entity.deathLock = true;
    if (domFallback) {
      playFx('kill');
      const reward = Math.max(0, Number(payout || 0));
      createCoinBurst(entity.container.x, entity.container.y, entity.target?.isBoss ? 20 : 12);
      createImpact(entity.container.x, entity.container.y, entity.target?.isBoss ? 0xff8c5a : 0xffdf72);
      if (reward > 0) { showFloat(reward, entity.container.x, entity.container.y - 24, 'plus'); showCenterReward(reward); }
      entity.dom?.animate([
        { transform: entity.dom.style.transform, filter: 'brightness(1)', opacity: 1 },
        { transform: `${entity.dom.style.transform} scale(.2) rotate(35deg)`, filter: 'brightness(2)', opacity: 0 }
      ], { duration: 480, easing: 'ease-in' }).finished.finally(() => removeFishEntity(entity.id));
      return;
    }
    const { container, target, sprite, aura } = entity;
    killTweensSafe(container, container?.scale, sprite, sprite?.scale, aura, entity.shadow, entity.shadow?.scale, entity.bodyFallback, entity.bodyFallback?.scale);
    playFx('kill');
    const halo = new PIXI.Graphics();
    halo.circle(0, 0, target.isBoss ? 80 : 46).stroke({ color: 0xffef9a, alpha: 0.98, width: target.isBoss ? 6 : 4 }).fill({ color: 0xffd86d, alpha: 0.14 });
    halo.x = container.x;
    halo.y = container.y;
    fxLayer.addChild(halo);
    const reward = Math.max(0, Number(payout || 0));
    createCoinBurst(container.x, container.y, target.isBoss ? 20 : 12);
    createImpact(container.x, container.y, target.isBoss ? 0xff8c5a : 0xffdf72);
    createImpact(container.x, container.y, 0xffffff);
    if (reward > 0) {
      showFloat(reward, container.x, container.y - 24, 'plus');
      showCenterReward(reward);
    }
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
    if (domFallback) {
      entity.removed = true;
      entity.dom?.remove();
      fishMap.delete(id);
      return;
    }
    entity.removed = true;
    killTweensSafe(entity.container, entity.container?.scale, entity.sprite, entity.sprite?.scale, entity.aura, entity.shadow, entity.bodyFallback);
    destroyDisplayObjectSafe(entity.container, { children: true });
    fishMap.delete(id);
  }

  function syncTargets(targets = [], serverTimeMs = Number(state?.serverTimeMs || Date.now())) {
    const nextIds = new Set();
    targets.forEach((target) => {
      nextIds.add(target.instanceId);
      let entity = fishMap.get(target.instanceId);
      if (!entity) {
        entity = createFishEntity(target, serverTimeMs);
        fishMap.set(target.instanceId, entity);
        if (target.isBoss && !announcedBoss.has(target.targetCode)) {
          announcedBoss.add(target.targetCode);
          showBanner('boss', `${target.name} xuất hiện!`);
        }
      } else {
        if (Number(target.hp || 0) < Number(entity.lastServerHp || target.hp || 0)) createImpact(entity.container.x, entity.container.y, 0x8df7ff);
        syncFishVisual(entity, target, false, serverTimeMs);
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

  function renderRealtimeUi() {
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
    updateSkillLabels();
    applyCannonSkin();
  }

  function renderUi() {
    renderRealtimeUi();
    renderJackpots();
    renderFeed();
    renderHelp();
    renderLiveConfig();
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

    const frozen = !!player().freezeActive || !!state?.globalFreezeActive;
    fishMap.forEach((entity) => {
      if (!entity?.container || entity.container.destroyed || !entity.sprite || entity.sprite.destroyed) return;
      if (entity.deathLock) return;

      const motion = stepFishEntity(entity, now, frozen);
      if (!frozen && entity.sprite?.textures?.length && entity.spriteFrameRate) {
        const frame = Math.floor(entity.life * entity.spriteFrameRate) % entity.sprite.textures.length;
        if (entity.sprite.currentFrame !== frame) entity.sprite.gotoAndStop(frame);
      }

      const target = entity.target || {};
      const normalX = -motion.vy / motion.speed;
      const normalY = motion.vx / motion.speed;
      const independentWave = frozen ? 0 : Math.sin(entity.life * 3.1 + entity.wobbleSeed) *
        Math.min(5, Number(target.pathAmp || 12) * 0.22);
      entity.container.x = motion.x + normalX * independentWave;
      entity.container.y = motion.y + normalY * independentWave;
      entity.container.rotation = motion.rotation;

      const breathe = frozen ? 1 : 1 + Math.sin(entity.life * 2.2 + entity.wobbleSeed) * .018;
      entity.container.scale.set(breathe, 1 / breathe);
      if (entity.aura && !entity.aura.destroyed) {
        entity.aura.scale.set(1 + Math.sin(entity.life * 1.9 + entity.wobbleSeed) * .055);
      }
    });
  }

  async function refreshState(silent = false) {
    try {
      const next = await api(`/api/games/FISH_01/rooms/${roomCode}/state`);
      state = next;
      const visibleTargets = state.targets || state.fishes || [];
      // Show fish immediately with their static textures. The exact cinematic
      // body-wave frames are warmed in small idle-time batches and swapped in
      // asynchronously, so a cold cache can never leave the ocean empty or
      // freeze the first several seconds of gameplay.
      syncTargets(visibleTargets);
      renderUi();
      if (!domFallback && app && window.PIXI) {
        const warm = () => {
          Promise.resolve(prewarmFishFrames(PIXI, visibleTargets.map(spritePathFor)))
            .catch((error) => console.warn('[FISH] Không thể prewarm sprite:', error));
        };
        if ('requestIdleCallback' in window) {
          window.requestIdleCallback(warm, { timeout: 900 });
        } else {
          window.setTimeout(warm, 120);
        }
      }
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

    // Input must feel immediate. The projectile is visual prediction only; kill and
    // payout still come exclusively from Spring's authoritative response.
    createBullet(muzzle, aim, ps.cannonLevel || 1);
    createImpact(muzzle.x, muzzle.y, 0x8ff5ff);
    playFx('fire');

    try {
      const payload = await api(`/api/games/FISH_01/rooms/${roomCode}/fire`, 'POST', {
        clientRequestId: (crypto?.randomUUID?.() || `web-fish-${Date.now()}-${Math.random()}`),
        cannonLevel: ps.cannonLevel,
        bulletCost: ps.bulletCost,
        targetInstanceId: targetId,
        autoFire: !!ps.autoFire,
        lockTarget: !!ps.lockTarget,
        fireMode: ps.lockTarget ? 'LOCK' : (ps.autoFire ? 'AUTO' : 'MANUAL'),
        clickX: aim.x,
        clickY: aim.y
      });
      if (payload.state) mergeActionState(payload.state);
      const killedEntity = payload.result?.targetInstanceId ? fishMap.get(payload.result.targetInstanceId) : lockedEntity;
      if (payload.result?.killed && killedEntity && !killedEntity.deathLock) {
        animateFishDeath(killedEntity, (payload.result?.payout || 0) + (payload.result?.jackpotWin || 0));
        setTimeout(() => refreshState(true), 320);
      }
      renderUi();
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
      mergeActionState(next.state || next);
      renderUi();
      scheduleAutoFire();
    } catch (err) { setStatus(err.message); }
  }
  async function toggleLock() {
    try {
      const next = await api(`/api/games/FISH_01/rooms/${roomCode}/lock`, 'POST', { enabled: !player().lockTarget });
      mergeActionState(next.state || next);
      renderUi();
    } catch (err) { setStatus(err.message); }
  }
  async function changeCannon(diff) {
    const nextLevel = clamp(Number(player().cannonLevel || 1) + diff, Number(player().minCannonLevel || 1), Number(player().maxCannonLevel || 10));
    try {
      const next = await api(`/api/games/FISH_01/rooms/${roomCode}/cannon`, 'POST', { level: nextLevel });
      mergeActionState(next.state || next);
      renderUi();
      setStatus(next.message || `Đổi cấp pháo Lv ${nextLevel}`);
    } catch (err) { setStatus(err.message); }
  }

  function spawnFreezeWave() {
    const center = cannonMuzzlePoint();
    if (domFallback) { domBurst('freeze', BASE_W / 2, BASE_H / 2, '#bff8ff', 480); overlayFlash('freeze-wave', 1450); return; }
    const stageCenter = { x: BASE_W / 2, y: BASE_H / 2 };
    const wave = new PIXI.Graphics();
    wave.circle(0, 0, 36).stroke({ color: 0xe6fdff, width: 6, alpha: 0.98 });
    wave.circle(0, 0, 64).stroke({ color: 0x8cecff, width: 3, alpha: 0.75 });
    wave.x = center.x;
    wave.y = center.y;
    wave.blendMode = 'add';
    fxLayer.addChild(wave);

    gsap.fromTo(wave.scale, { x: 0.28, y: 0.28 }, {
      x: 20,
      y: 12,
      duration: 0.82,
      ease: 'power3.out'
    });
    gsap.to(wave, {
      x: stageCenter.x,
      y: stageCenter.y,
      alpha: 0,
      duration: 0.86,
      onComplete: () => destroyDisplayObjectSafe(wave, { children: true })
    });

    spawnShockRings(stageCenter.x, stageCenter.y, [0xffffff, 0xa8f7ff, 0x59bfff], 520, 4);
    spawnIceShards(stageCenter.x, stageCenter.y, 44);
    spawnFxParticles(stageCenter.x, stageCenter.y, 34, [0xffffff, 0xc7f9ff, 0x72dfff], {
      minSpeed: 80,
      maxSpeed: 360,
      minSize: 2,
      maxSize: 6,
      gravity: -20,
      duration: 1.1
    });
    stagePulse('freeze', 1400);
    overlayFlash('freeze-wave', 1450);
  }

  async function useFreeze() {
    if (Number(cooldowns().FREEZE_BOMB || 0) > 0) return;
    try {
      const payload = await api(`/api/games/FISH_01/rooms/${roomCode}/skill`, 'POST', { skillCode: 'FREEZE_BOMB' });
      spawnFreezeWave();
      playFx('freeze');
      mergeActionState(payload.state);
      syncTargets(state.targets || state.fishes || []);
      renderUi();
      setStatus(payload.message || 'Đại dương đã đóng băng 5 giây.');
    } catch (err) { setStatus(err.message); }
  }

  function fireTorpedoTo(point) {
    if (domFallback) { const start = cannonMuzzlePoint(); createBullet(start, point, 10); setTimeout(() => spawnTorpedoExplosion(point.x, point.y), 190); return; }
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
    if (domFallback) { domBurst('torpedo', x, y, '#ff9c42', 190); createCoinBurst(x, y, 18); overlayFlash('torpedo', 900); return; }
    const core = new PIXI.Graphics();
    core.circle(0, 0, 28).fill({ color: 0xffffff, alpha: 0.98 });
    core.circle(0, 0, 74).fill({ color: 0xffa43d, alpha: 0.34 });
    core.circle(0, 0, 128).fill({ color: 0xff6036, alpha: 0.12 });
    core.x = x;
    core.y = y;
    core.blendMode = 'add';
    fxLayer.addChild(core);

    spawnShockRings(x, y, [0xffffff, 0xffe067, 0xff7c3e], 260, 4);
    spawnFxParticles(x, y, 46, [0xffffff, 0xffdc68, 0xff8d42, 0x62eaff], {
      minSpeed: 100,
      maxSpeed: 420,
      minSize: 2,
      maxSize: 9,
      gravity: 90,
      duration: 1.0
    });
    createCoinBurst(x, y, 18);
    createImpact(x, y, 0xffffff);
    createImpact(x, y, 0xff9c42);
    stagePulse('torpedo', 720);
    overlayFlash('torpedo', 900);

    gsap.fromTo(core.scale, { x: 0.18, y: 0.18 }, {
      x: 1.4,
      y: 1.4,
      duration: 0.26,
      ease: 'power3.out'
    });
    gsap.to(core, {
      alpha: 0,
      duration: 0.46,
      delay: 0.12,
      onComplete: () => destroyDisplayObjectSafe(core, { children: true })
    });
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
        if (entity && !entity.deathLock && !entity.removed) animateFishDeath(entity, 0);
      }, idx * 45));
      if (payload?.result?.payout > 0) showCenterReward(payload.result.payout);
      mergeActionState(payload.state);
      renderUi();
      syncTargets(state.targets || state.fishes || []);
      setStatus(payload.message || 'Ngư lôi đã phát nổ.');
      showBanner('hit', 'Ngư lôi phát nổ');
    } catch (err) { setStatus(err.message); }
  }

  function spawnThunderBurst(x, y, scale = 1) {
    if (domFallback) { domBurst('lightning', x, y, '#9df5ff', 120 * scale); return; }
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
    if (domFallback) { setTimeout(() => { createBullet(cannonMuzzlePoint(), point, 8); setTimeout(() => spawnThunderBurst(point.x, point.y, 1.15), 180); }, delay * 1000); return; }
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
    stagePulse('lightning', 1500);
    overlayFlash('lightning', 1450);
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

    points.slice(0, 10).forEach((p, idx) => {
      launchThunderTorpedo({ x: p.x, y: p.y }, idx * 0.06);
      spawnLightningArc(
        { x: p.x + randomRange(-80, 80), y: -40 },
        { x: p.x, y: p.y },
        0.16 + idx * 0.045,
        idx % 2 === 0 ? 0xffffff : 0x86f1ff
      );
    });

    setTimeout(() => {
      localVictims.forEach((entity) => {
        if (entity && !entity.deathLock && !entity.removed) {
          animateFishDeath(entity, 0);
        }
      });
      if (payload?.result?.payout > 0) showCenterReward(payload.result.payout);
    }, 520);

    setTimeout(() => {
      lightningCasting = false;
      stageWrap.classList.remove('is-lightning-cast');
      mainCannon?.classList.remove('is-lightning');
      mergeActionState(payload.state);
      syncTargets(state.targets || state.fishes || []);
      renderUi();
    }, 1180);
  }

  function spawnAbyssVortex(x, y, victims = []) {
    if (domFallback) { domBurst('vortex', x, y, '#9b62ff', 230); overlayFlash('vortex', 1500); return; }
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
    spawnShockRings(x, y, [0xb78cff, 0x78e8ff, 0xffffff], 250, 4);
    spawnFxParticles(x, y, 40, [0xffffff, 0x86eaff, 0xb77cff], {
      minSpeed: 50,
      maxSpeed: 210,
      minSize: 2,
      maxSize: 7,
      gravity: -10,
      duration: 1.25
    });
    stagePulse('vortex', 1450);
    overlayFlash('vortex', 1450);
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
            animateFishDeath(entity, 0);
          }
        });
        if (payload?.result?.payout > 0) showCenterReward(payload.result.payout);
      }, 860);
      mergeActionState(payload.state);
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
    if (leftDock) {
      menuToggleBtn = document.createElement('button');
      menuToggleBtn.type = 'button';
      menuToggleBtn.className = 'fish-menu-collapse';
      menuToggleBtn.textContent = '☰ Menu';
      const syncMenuLabel = () => { if (menuToggleBtn) menuToggleBtn.textContent = leftDock.classList.contains('is-collapsed') ? '☰ Mở menu' : '☰ Menu'; };
      menuToggleBtn.addEventListener('click', () => { leftDock.classList.toggle('is-collapsed'); syncMenuLabel(); });
      stageWrap.appendChild(menuToggleBtn);
      if (window.innerWidth < 1500) leftDock.classList.add('is-collapsed');
      syncMenuLabel();
    }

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
      if (els.soundBtn) els.soundBtn.textContent = audioEnabled ? '🔊' : '🔇';
      setStatus(audioEnabled ? 'Đã bật âm.' : 'Đã tắt âm.');
    });
    els.fullscreenBtn?.addEventListener('click', async () => {
      try {
        if (!document.fullscreenElement) await document.documentElement.requestFullscreen();
        else await document.exitFullscreen();
      } catch (_) {
        setStatus('Trình duyệt không cho phép bật toàn màn hình.');
      }
    });
    document.addEventListener('fullscreenchange', () => {
      if (els.fullscreenBtn) els.fullscreenBtn.textContent = document.fullscreenElement ? '🗗' : '⛶';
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
            if (data) applyRealtimeSnapshot(data);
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
