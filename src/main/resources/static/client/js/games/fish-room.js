import { buildFishAssetHelpers } from './fish/fish-room-assets.js?v=20260724fishscaleorientationcors1';
import { bezier, bezierTangent, makeFishPath, randomRange } from './fish/fish-room-paths.js?v=20260724fishscaleorientationcors1';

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
  const animateFishSprite = typeof fishAssetHelpers.animateFishSprite === 'function'
    ? fishAssetHelpers.animateFishSprite
    : (() => {});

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
  let marineSnowParticles = [];
  let ambientLightRays = [];
  let distantSchool = [];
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
  let lightningAim = false;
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
    JOIN: 'JOIN',
    FIRE: 'FIRE',
    HIT: 'HIT',
    KILL: 'KILL',
    SKILL: 'SKILL',
    JACKPOT: 'JACKPOT',
    INFO: 'NOTICE'
  };
  
  function fmt(value) {
    return new Intl.NumberFormat('en-US').format(Math.max(0, Math.round(Number(value || 0))));
  }
  function fmtShort(value) {
    const n = Number(value || 0);
    if (n >= 1_000_000) return (n / 1_000_000).toFixed(2) + 'M';
    if (n >= 1_000) return (n / 1_000).toFixed(1) + 'K';
    return fmt(n);
  }
  function clamp(v, min, max) { return Math.min(max, Math.max(min, v)); }
  function nextFrame() { return new Promise((resolve) => requestAnimationFrame(() => resolve())); }

  // Match Flutter's fish sizing in the shared 1600x900 world. The previous
  // web-only 92px base plus payout boosts made COMMON fish nearly boss-sized.
  function fishVisualWidth(target = {}) {
    const stageScale = clamp(Math.min(BASE_W / 1100, BASE_H / 560), .72, 1.35);
    const size = Number(target.size || 1);
    const group = String(target.targetGroup || 'COMMON').toUpperCase();

    if (target.isBoss) {
      return clamp(104 * clamp(size, .82, 1.60) * stageScale, 92, 178);
    }
    if (target.isJackpot) {
      return clamp(74 * clamp(size, .78, 1.42) * stageScale, 62, 116);
    }

    const premium = group === 'SPECIAL' || group === 'GOLD' || group === 'GOLDEN';
    const base = premium ? 43 : 32;
    return clamp(
      base * clamp(size, .68, premium ? 1.24 : 1.14) * stageScale,
      premium ? 34 : 24,
      premium ? 60 : 45
    );
  }

  function updateFishFacing(entity, vx) {
    if (!Number.isFinite(entity.facing) || entity.facing === 0) {
      entity.facing = Number(vx || 0) < 0 ? -1 : 1;
    }
    // Hysteresis prevents rapid left/right flicker on near-vertical curves.
    if (vx > 18) entity.facing = 1;
    else if (vx < -18) entity.facing = -1;
    return entity.facing;
  }

  function fishVisualTilt(entity, motion, phase = 0) {
    if (isApexBoss(entity?.target)) return Math.sin(phase * .38) * .045;
    const horizontal = Math.max(34, Math.abs(Number(motion?.vx || 0)));
    return clamp(Math.atan2(Number(motion?.vy || 0), horizontal), -.36, .36);
  }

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

  function independentSwimRate(target = {}) {
    const base = target.isBoss ? 2.7 : target.isJackpot ? 3.5 : 4.2;
    return base + stableUnit(target.seed, 1) * (target.isBoss ? 0.8 : 2.0);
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
      entity.visualX = Number(entity.anchorX ?? target.x ?? 0);
      entity.visualY = Number(entity.anchorY ?? target.y ?? 0);
      entity.visualVx = Number(target.vx || 0);
      entity.visualVy = Number(target.vy || 0);
      entity.visualRotation = Math.atan2(entity.visualVy, entity.visualVx || 1);
      entity.lastMotionAt = now;
      entity.motionReady = true;
    }

    // A long frame must not turn into a large position jump. The visual clock
    // stays continuous while the authoritative room still advances at 20 Hz.
    const dt = clamp((now - Number(entity.lastMotionAt || now)) / 1000, 1 / 240, 1 / 24);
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

    entity.life += dt;
    const serverVx = Number(target.vx ?? (Math.cos(Number(target.heading || 0)) * Number(target.speed || 0)));
    const serverVy = Number(target.vy ?? (Math.sin(Number(target.heading || 0)) * Number(target.speed || 0)));

    // Snapshot-to-snapshot measured velocity also contains the server path sway
    // that base vx/vy cannot describe. Blending both prevents the visible
    // "stop, nudge, stop" motion on curved paths.
    const measuredVx = Number.isFinite(entity.measuredVx) ? entity.measuredVx : serverVx;
    const measuredVy = Number.isFinite(entity.measuredVy) ? entity.measuredVy : serverVy;
    const blended = limitVector(
      serverVx * 0.62 + measuredVx * 0.38,
      serverVy * 0.62 + measuredVy * 0.38,
      620
    );
    const authorityVx = blended.x;
    const authorityVy = blended.y;

    // Do not freeze prediction after 420 ms. A browser can briefly miss one
    // WebSocket frame; continuing along velocity is much smoother than being
    // pulled back to an expired anchor until the next packet arrives.
    const packetAge = clamp((now - Number(entity.syncedAt || now)) / 1000, 0, 1.6);
    const desiredX = Number(entity.anchorX || 0) + authorityVx * packetAge;
    const desiredY = Number(entity.anchorY || 0) + authorityVy * packetAge;

    const velocityFollow = 1 - Math.exp(-Number(entity.velocityResponse || 4.2) * dt);
    entity.visualVx += (authorityVx - entity.visualVx) * velocityFollow;
    entity.visualVy += (authorityVy - entity.visualVy) * velocityFollow;
    entity.visualX += entity.visualVx * dt;
    entity.visualY += entity.visualVy * dt;

    const errorX = desiredX - entity.visualX;
    const errorY = desiredY - entity.visualY;
    const errorLength = Math.hypot(errorX, errorY);
    if (errorLength > 0.75) {
      const correctionRate = errorLength > 180 ? 5.4 : errorLength > 55 ? 3.0 : 1.35;
      const correctionFactor = 1 - Math.exp(-correctionRate * dt);
      const correction = limitVector(
        errorX * correctionFactor,
        errorY * correctionFactor,
        (errorLength > 180 ? 520 : 150) * dt
      );
      entity.visualX += correction.x;
      entity.visualY += correction.y;
    }

    // Only reconnect-sized errors receive extra recovery. Normal 4 Hz packets
    // never restart the fish or inject error into velocity.
    if (errorLength > 520) {
      const recovery = 1 - Math.exp(-3.2 * dt);
      entity.visualX += errorX * recovery;
      entity.visualY += errorY * recovery;
    }

    const desiredRotation = Math.atan2(entity.visualVy || authorityVy, entity.visualVx || authorityVx || 1);
    entity.visualRotation += shortestAngleDelta(entity.visualRotation, desiredRotation) *
      (1 - Math.exp(-Number(entity.turnResponse || 6.6) * dt));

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
    mainCannon.classList.toggle('is-lightning', isEnergyReady(player()) || lightningAim || lightningCasting);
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
      if (!res.ok) throw new Error(data?.message || data?.error || `Error ${res.status}`);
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
      [els.furyBtn, 'Torpedo', 'FURY_MODE', 'torpedo'],
      [els.freezeBtn, 'Freeze', 'FREEZE_BOMB', 'freeze'],
      [els.lightningBtn, 'Lightning', 'LIGHTNING_NET', 'lightning'],
      [els.drillBtn, 'Vortex', 'DRILL_BULLET', 'vortex']
    ];
    mapping.forEach(([btn, label, code, kind]) => {
      if (!btn) return;
      const cost = skillChipCost(code);
      const remain = Math.ceil((Number(cooldowns()[code] || 0)) / 1000);
      const extra = code === 'LIGHTNING_NET'
        ? `<small>${lightningAim ? 'SELECT POINT' : (isEnergyReady(player()) || lightningCasting ? 'READY' : 'CHARGING')}</small>`
        : remain > 0 ? `<small>CD ${remain}s</small>` : `<small>${fmt(cost)} chip</small>`;
      btn.innerHTML = `<span class="fish-skill-emblem fish-skill-emblem--${kind}" aria-hidden="true"><i></i></span><b>${label}</b>${extra}`;
      btn.classList.toggle('is-active', code === 'FREEZE_BOMB' && !!player().freezeActive);
      btn.classList.toggle('is-active', code === 'DRILL_BULLET' && vortexAim);
      btn.classList.toggle('is-active', code === 'LIGHTNING_NET' && lightningCasting);
      btn.disabled = code !== 'LIGHTNING_NET' && remain > 0;
    });
    els.furyBtn?.classList.toggle('is-armed', torpedoAim);
    els.lightningBtn?.classList.toggle('is-armed', lightningAim);
    els.drillBtn?.classList.toggle('is-armed', vortexAim);
  }

  async function initStage() {
    try {
      if (!window.PIXI) {
        throw new Error('PixiJS is not ready');
      }
      app = new PIXI.Application();
      await app.init({ width: BASE_W, height: BASE_H, backgroundAlpha: 0, antialias: true, autoDensity: true, preference: 'webgl', powerPreference: 'high-performance', resolution: Math.min(window.devicePixelRatio || 1, 1.0) });
      stageHost.innerHTML = '';
      stageHost.appendChild(app.canvas);

      decorLayer = new PIXI.Container();
      bubbleLayer = new PIXI.Container();
      fishLayer = new PIXI.Container();
      bulletLayer = new PIXI.Container();
      fxLayer = new PIXI.Container();
      app.stage.eventMode = 'none';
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
      console.warn('[FISH] Switching to built-in renderer:', err);
      initDomFallback();
    }
  }

  function syncDomFallbackScale() {
    if (!domFallback || !domFishLayer || !domFxLayer) return;
    const rect = stageRect();
    if (!rect.width || !rect.height) return;
    const transform = `scale(${rect.width / BASE_W}, ${rect.height / BASE_H})`;
    [domFishLayer, domFxLayer].forEach((layer) => {
      layer.style.width = `${BASE_W}px`;
      layer.style.height = `${BASE_H}px`;
      layer.style.transformOrigin = '0 0';
      layer.style.transform = transform;
    });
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
    syncDomFallbackScale();
    if (!domAnimationFrame) domAnimationFrame = requestAnimationFrame(domFallbackTick);
    setStatus('Using the built-in fish renderer - no CDN dependency.');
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
      const phase = entity.life * Number(entity.swimRate || 4.2) + entity.wobbleSeed;
      entity.container.x = motion.x;
      entity.container.y = motion.y;
      entity.container.rotation = fishVisualTilt(entity, motion, phase);
      const facing = isApexBoss(target) ? 1 : updateFishFacing(entity, motion.vx);
      const size = domFishSize(target);
      entity.dom.style.width = `${size.w}px`;
      entity.dom.style.height = `${size.h}px`;
      entity.dom.style.setProperty('--fish-facing', String(facing));
      entity.dom.style.transform = `translate3d(${entity.container.x - size.w / 2}px, ${entity.container.y - size.h / 2}px, 0) rotate(${entity.container.rotation}rad)`;
      const bodyCycle = (Math.PI * 2) / Math.max(0.1, Number(entity.swimRate || 4.2) * 1.72);
      entity.dom.style.setProperty('--fish-speed', `${clamp(bodyCycle, .48, 1.2).toFixed(3)}s`);
      entity.dom.style.setProperty('--fish-bob', `${(Math.sin(phase * .78) * size.h * .018).toFixed(2)}px`);
      if (entity.bossAuraDom) {
        const auraPulse = 1 + Math.sin(phase * .72) * .075;
        entity.bossAuraDom.style.transform = `translate(-50%,-50%) rotate(${-entity.container.rotation}rad) scale(${auraPulse})`;
      }
    });
    domAnimationFrame = requestAnimationFrame(domFallbackTick);
  }

  function isApexBoss(target = {}) {
    return String(target.targetCode || '').toUpperCase() === 'BOSS_OCEAN_KRAKEN';
  }

  function domFishSize(target) {
    const w = fishVisualWidth(target);
    const apex = isApexBoss(target);
    return { w, h: w * (apex ? .98 : .72) };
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
    const apexBoss = isApexBoss(target);
    dom.className = `fish-dom-entity ${target?.isBoss ? 'is-boss' : ''} ${apexBoss ? 'is-apex-boss' : ''}`;
    let bossAuraDom = null;
    if (apexBoss) {
      bossAuraDom = document.createElement('div');
      bossAuraDom.className = 'fish-apex-aura';
      bossAuraDom.innerHTML = `
        <i class="fish-apex-aura__ring fish-apex-aura__ring--cyan"></i>
        <i class="fish-apex-aura__ring fish-apex-aura__ring--gold"></i>
        <i class="fish-apex-aura__ring fish-apex-aura__ring--violet"></i>
        <b class="fish-apex-aura__spark s1"></b><b class="fish-apex-aura__spark s2"></b>
        <b class="fish-apex-aura__spark s3"></b><b class="fish-apex-aura__spark s4"></b>
        <b class="fish-apex-aura__spark s5"></b><b class="fish-apex-aura__spark s6"></b>
        <b class="fish-apex-aura__spark s7"></b><b class="fish-apex-aura__spark s8"></b>`;
      dom.appendChild(bossAuraDom);
    }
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
      id: target.instanceId, target, dom, bossAuraDom,
      container: { x, y, rotation: 0, alpha: 1, scale: { x: 1, y: 1 } },
      procedural: null, sprite: null, aura: null, bodyFallback: null, shadow: null,
      life: 0, wobbleSeed: Number(target.seed || 0) * .017,
      removed: false, deathLock: false, lastServerHp: Number(target.hp || target.maxHp || 1),
      serverTimeMs, syncedAt: performance.now(), anchorX: x, anchorY: y,
      visualX: x, visualY: y,
      visualVx: Number(target.vx || 0), visualVy: Number(target.vy || 0),
      facing: Number(target.vx || 0) < 0 ? -1 : 1,
      measuredVx: Number(target.vx || 0), measuredVy: Number(target.vy || 0),
      visualRotation: Math.atan2(Number(target.vy || 0), Number(target.vx || 1)),
      lastMotionAt: performance.now(), motionReady: true,
      swimRate: independentSwimRate(target),
      velocityResponse: 5.0 + stableUnit(target.seed, 3) * 2.5,
      positionGain: 6.8 + stableUnit(target.seed, 4) * 3.2,
      turnResponse: 6.0 + stableUnit(target.seed, 5) * 3.0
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
    ambientLightRays = [];
    distantSchool = [];

    const glow1 = new PIXI.Graphics();
    glow1.circle(360, 160, 220).fill({ color: 0x8feaff, alpha: 0.055 });
    const glow2 = new PIXI.Graphics();
    glow2.circle(1250, 250, 190).fill({ color: 0xffd16e, alpha: 0.045 });
    decorLayer.addChild(glow1, glow2);

    // Moving volumetric light columns. They are very low-alpha and stay behind
    // fish, so the ocean feels deep without washing out the gameplay.
    for (let i = 0; i < 6; i++) {
      const ray = new PIXI.Graphics();
      const width = 125 + i * 23;
      ray.poly([
        -width * .18, -40,
        width * .18, -40,
        width * .62, BASE_H + 40,
        -width * .44, BASE_H + 40
      ]).fill({ color: i % 2 ? 0x8ceaff : 0xb9f7ff, alpha: .024 + (i % 3) * .012 });
      ray.blendMode = 'add';
      ray.x = 140 + i * 285;
      ray.y = -10;
      decorLayer.addChild(ray);
      ambientLightRays.push({ sprite: ray, baseX: ray.x, seed: i * 1.27, speed: .00018 + i * .00001 });
    }

    // Seabed silhouettes and sea grass create parallax like the reference clip.
    const seabed = new PIXI.Graphics();
    seabed.moveTo(0, 830)
      .bezierCurveTo(180, 742, 325, 900, 510, 818)
      .bezierCurveTo(710, 735, 910, 895, 1115, 808)
      .bezierCurveTo(1300, 742, 1460, 875, 1600, 810)
      .lineTo(1600, 930).lineTo(0, 930).closePath()
      .fill({ color: 0x071d31, alpha: .72 });
    decorLayer.addChild(seabed);

    for (let i = 0; i < 18; i++) {
      const grass = new PIXI.Graphics();
      const h = 42 + (i % 5) * 18;
      grass.moveTo(0, 0)
        .bezierCurveTo(-8, -h * .36, 13, -h * .72, (i % 2 ? 6 : -6), -h)
        .stroke({ color: i % 3 ? 0x0f5362 : 0x2b6a63, width: 4 + (i % 2), alpha: .38 });
      grass.x = 25 + i * 92;
      grass.y = 868 + Math.sin(i) * 10;
      decorLayer.addChild(grass);
    }

    // Tiny distant schools move slowly and remain intentionally blurred/small.
    for (let i = 0; i < 16; i++) {
      const silhouette = new PIXI.Graphics();
      const sc = .55 + (i % 4) * .13;
      silhouette.ellipse(0, 0, 11 * sc, 4.2 * sc).fill({ color: 0x7ad8e9, alpha: .12 });
      silhouette.poly([-10 * sc, 0, -17 * sc, -5 * sc, -17 * sc, 5 * sc])
        .fill({ color: 0x7ad8e9, alpha: .10 });
      silhouette.x = (i * 137) % BASE_W;
      silhouette.y = 120 + (i * 83) % 520;
      decorLayer.addChild(silhouette);
      distantSchool.push({
        sprite: silhouette,
        speed: .12 + (i % 5) * .045,
        seed: i * 2.13,
        baseY: silhouette.y
      });
    }
  }

  function buildBubbles() {
    bubbleParticles = [];
    marineSnowParticles = [];
    for (let i = 0; i < 22; i++) {
      const g = new PIXI.Graphics();
      const r = 1.8 + Math.random() * 5.2;
      g.circle(0, 0, r)
        .stroke({ color: 0xd9fbff, width: 1, alpha: 0.38 })
        .fill({ color: 0xffffff, alpha: 0.035 });
      g.x = Math.random() * BASE_W;
      g.y = Math.random() * BASE_H;
      g.alpha = 0.15 + Math.random() * 0.38;
      bubbleParticles.push({
        sprite: g,
        speed: 0.38 + Math.random() * 1.25,
        sway: .6 + Math.random() * 1.7,
        seed: Math.random() * Math.PI * 2
      });
      bubbleLayer.addChild(g);
    }

    for (let i = 0; i < 46; i++) {
      const p = new PIXI.Graphics();
      const r = .7 + Math.random() * 1.8;
      p.circle(0, 0, r).fill({
        color: i % 5 === 0 ? 0xffe8a5 : 0xc7f7ff,
        alpha: .10 + Math.random() * .20
      });
      p.blendMode = 'add';
      p.x = Math.random() * BASE_W;
      p.y = Math.random() * BASE_H;
      bubbleLayer.addChild(p);
      marineSnowParticles.push({
        sprite: p,
        speedX: -.10 + Math.random() * .20,
        speedY: .08 + Math.random() * .26,
        seed: Math.random() * 20
      });
    }
  }

  function rewardLabel(t) {
    const minM = Number(t.payoutMinMult || 0);
    const maxM = Number(t.payoutMaxMult || minM || 0);
    // A long range such as 40-250x becomes unreadable while the fish turns and
    // was mistaken for a broken font. Match the mobile presentation by showing
    // one stable representative multiplier (the rounded midpoint).
    const value = Math.abs(minM - maxM) < 0.001 ? minM : (minM + maxM) / 2;
    const rounded = Math.abs(value - Math.round(value)) < 0.05
      ? Math.round(value)
      : Math.round(value * 10) / 10;
    return `${rounded}x`;
  }

  function createRewardBadge(target, spriteHeight, apexBoss) {
    const root = new PIXI.Container();
    root.eventMode = 'none';
    root.roundPixels = true;

    const text = new PIXI.Text({
      text: rewardLabel(target),
      style: {
        fontFamily: 'Arial Black, Arial, sans-serif',
        fontSize: target.isBoss ? 17 : 13,
        fontWeight: '900',
        fill: 0xffef92,
        stroke: { color: 0x020b13, width: 2 },
        align: 'center',
        letterSpacing: 0
      }
    });
    text.anchor.set(.5);
    text.resolution = Math.min(2, Math.max(1, Number(window.devicePixelRatio || 1)));

    const badgeWidth = Math.max(34, Math.ceil(text.width + 16));
    const badgeHeight = target.isBoss ? 26 : 22;
    const background = new PIXI.Graphics();
    background
      .roundRect(-badgeWidth / 2, -badgeHeight / 2, badgeWidth, badgeHeight, badgeHeight / 2)
      .fill({ color: 0x061625, alpha: .94 })
      .stroke({ color: target.isBoss ? 0xffd45d : 0x6fefff, width: 1.5, alpha: .82 });

    root.addChild(background, text);
    root.y = Math.max(30, spriteHeight * (apexBoss ? .48 : .50));
    root.badgeText = text;
    return root;
  }

  function createApexBossFx(visualWidth) {
    const root = new PIXI.Container();
    root.eventMode = 'none';
    root.blendMode = 'add';

    const glow = new PIXI.Graphics();
    glow.ellipse(0, 0, visualWidth * .74, visualWidth * .45).fill({ color: 0x67f6ff, alpha: .085 });
    glow.ellipse(0, 0, visualWidth * .58, visualWidth * .34).fill({ color: 0x9a6bff, alpha: .09 });

    const outer = new PIXI.Graphics();
    outer.ellipse(0, 0, visualWidth * .66, visualWidth * .37).stroke({ color: 0x67f6ff, width: Math.max(3, visualWidth * .007), alpha: .72 });
    const middle = new PIXI.Graphics();
    middle.ellipse(0, 0, visualWidth * .58, visualWidth * .32).stroke({ color: 0xffd966, width: Math.max(3, visualWidth * .006), alpha: .72 });
    const inner = new PIXI.Graphics();
    inner.ellipse(0, 0, visualWidth * .50, visualWidth * .27).stroke({ color: 0x9a6bff, width: Math.max(2, visualWidth * .005), alpha: .66 });

    const rays = new PIXI.Graphics();
    for (let i = 0; i < 6; i++) {
      const a = (Math.PI * 2 * i) / 6;
      rays.moveTo(Math.cos(a) * visualWidth * .45, Math.sin(a) * visualWidth * .25);
      rays.lineTo(Math.cos(a) * visualWidth * .68, Math.sin(a) * visualWidth * .39);
      rays.stroke({ color: i % 2 ? 0xffd966 : 0x67f6ff, width: Math.max(2, visualWidth * .004), alpha: .42 });
    }

    const sparks = Array.from({ length: 8 }, (_, i) => {
      const spark = new PIXI.Graphics();
      const color = i % 3 === 0 ? 0xffd966 : i % 3 === 1 ? 0x67f6ff : 0x9a6bff;
      spark.circle(0, 0, Math.max(5, visualWidth * .018)).fill({ color, alpha: .23 });
      spark.circle(0, 0, Math.max(2, visualWidth * .006)).fill({ color: 0xffffff, alpha: .95 });
      spark.blendMode = 'add';
      root.addChild(spark);
      return spark;
    });

    root.addChildAt(glow, 0);
    root.addChild(outer, middle, inner, rays);
    return { root, glow, outer, middle, inner, rays, sparks };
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
    const apexBoss = isApexBoss(target);
    // Use the same size curve as Flutter. Payout range changes the badge/aura,
    // never the animal's body size, so a 5x puffer cannot inflate like a boss.
    const visualWidth = fishVisualWidth(target);
    sprite.width = visualWidth;
    sprite.height = visualWidth * (apexBoss ? .98 : .72);
    sprite.roundPixels = false;
    const group = String(target.targetGroup || '').toUpperCase();
    const auraAlpha = target.isBoss ? (apexBoss ? .075 : .11) : target.isJackpot ? .085 : group === 'SPECIAL' ? .052 : group === 'GOLD' || group === 'GOLDEN' ? .032 : 0;
    aura.clear()
      .ellipse(0, 0, visualWidth * (apexBoss ? .72 : .56), visualWidth * (apexBoss ? .48 : .30))
      .fill({ color: style.glow, alpha: auraAlpha });
    shadow.clear()
      .ellipse(0, visualWidth * .18, visualWidth * .43, visualWidth * .12)
      .fill({ color: 0x001426, alpha: .25 });

    const label = createRewardBadge(target, sprite.height, apexBoss);

    const bossFx = apexBoss ? createApexBossFx(visualWidth) : null;
    if (bossFx) container.addChild(bossFx.root);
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
      auraBaseScale: 1,
      bossFx,
      label,
      bodyFallback: null,
      shadow,
      visualWidth,
      spritePath: path,
      life: 0,
      wobbleSeed: Number(target.seed || 0) * .017,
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
      facing: Number(target.vx || 0) < 0 ? -1 : 1,
      measuredVx: Number(target.vx || 0),
      measuredVy: Number(target.vy || 0),
      visualRotation: Math.atan2(Number(target.vy || 0), Number(target.vx || 1)),
      lastMotionAt: performance.now(),
      motionReady: true,
      // Independent cadence and spring response are deterministic per fish.
      // They do not alter authoritative hit/payout logic.
      swimRate: independentSwimRate(target),
      velocityResponse: 5.0 + stableUnit(target.seed, 3) * 2.5,
      positionGain: 6.8 + stableUnit(target.seed, 4) * 3.2,
      turnResponse: 6.0 + stableUnit(target.seed, 5) * 3.0
    };

    container.x = startX;
    container.y = startY;
    syncFishVisual(entity, target, true, serverTimeMs);
    enhanceFishSprite(PIXI, entity, path);
    return entity;
  }

  function syncFishVisual(entity, target, initial = false, serverTimeMs = Number(state?.serverTimeMs || Date.now())) {
    const incomingServerTime = Number(serverTimeMs || Date.now());
    const receivedAt = performance.now();
    const nextX = Number(target.x || 0);
    const nextY = Number(target.y || 0);
    const previousTarget = entity.target || {};
    if (initial || incomingServerTime >= Number(entity.serverTimeMs || 0)) {
      if (!initial && Number.isFinite(entity.anchorX) && Number.isFinite(entity.anchorY)) {
        const elapsed = clamp((receivedAt - Number(entity.syncedAt || receivedAt)) / 1000, 0.04, 1.5);
        const measured = limitVector(
          (nextX - Number(entity.anchorX || 0)) / elapsed,
          (nextY - Number(entity.anchorY || 0)) / elapsed,
          620
        );
        entity.measuredVx = Number.isFinite(entity.measuredVx)
          ? entity.measuredVx * 0.28 + measured.x * 0.72
          : measured.x;
        entity.measuredVy = Number.isFinite(entity.measuredVy)
          ? entity.measuredVy * 0.28 + measured.y * 0.72
          : measured.y;
      }
      entity.anchorX = nextX;
      entity.anchorY = nextY;
      entity.serverTimeMs = incomingServerTime;
      entity.syncedAt = receivedAt;
    }
    entity.target = { ...previousTarget, ...target };
    if (initial) {
      entity.visualX = nextX;
      entity.visualY = nextY;
      entity.visualVx = Number(target.vx || 0);
      entity.visualVy = Number(target.vy || 0);
      entity.measuredVx = entity.visualVx;
      entity.measuredVy = entity.visualVy;
      entity.facing = entity.visualVx < 0 ? -1 : 1;
      entity.visualRotation = Math.atan2(entity.visualVy, entity.visualVx || 1);
      entity.container.x = nextX;
      entity.container.y = nextY;
    }
  }

  function showFloat(delta, x, y, kind = delta >= 0 ? 'plus' : 'minus') {
    const el = document.createElement('div');
    el.className = `fish-floating-chip fish-floating-chip--${kind}`;
    el.textContent = kind === 'points' ? `+${fmt(delta)} points` : `${delta >= 0 ? '+' : ''}${fmt(delta)}`;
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

  function cannonMuzzlePoint(aimPoint = pointer) {
    const pivot = cannonPivotPoint();
    const dx = Number(aimPoint?.x || pivot.x) - pivot.x;
    const dy = Number(aimPoint?.y || 0) - pivot.y;
    const distance = Math.max(0.001, Math.hypot(dx, dy));
    const stage = stageHost?.getBoundingClientRect?.();
    const cannon = mainCannon?.getBoundingClientRect?.();
    // Use the rendered cannon size but compute the tip mathematically on the
    // exact aim vector. Transparent padding inside the turret PNG can no longer
    // move the bullet origin off-axis.
    const barrelPx = cannon ? Math.max(38, Math.min(cannon.width, cannon.height) * 0.68) : 72;
    const barrelStage = stage && stage.height > 0 ? barrelPx * (BASE_H / stage.height) : 84;
    const travel = Math.min(barrelStage, distance * 0.42);
    return {
      x: clamp(pivot.x + (dx / distance) * travel, 0, BASE_W),
      y: clamp(pivot.y + (dy / distance) * travel, 0, BASE_H)
    };
  }

  function cannonPivotPoint() {
    const stage = stageHost?.getBoundingClientRect?.();
    const cannon = mainCannon?.getBoundingClientRect?.();
    if (!stage || !cannon || stage.width <= 0 || stage.height <= 0) {
      return { x: BASE_W / 2, y: BASE_H - 28 };
    }
    const clientX = cannon.left + cannon.width * .5;
    const clientY = cannon.bottom - cannon.height * .14;
    return {
      x: clamp(((clientX - stage.left) / stage.width) * BASE_W, 0, BASE_W),
      y: clamp(((clientY - stage.top) / stage.height) * BASE_H, 0, BASE_H)
    };
  }
  function rotateCannonTo(x, y) {
    if (!mainCannonBarrel) return;
    const pivot = cannonPivotPoint();
    const angle = Math.atan2(y - pivot.y, x - pivot.x) * 180 / Math.PI + 90;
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
    const distance = Math.hypot(to.x - from.x, to.y - from.y);
    const duration = clamp(distance / 3100, .20, .36);
    if (domFallback) {
      const bullet = document.createElement('div');
      bullet.className = 'fish-dom-bullet';
      bullet.style.left = `${from.x}px`; bullet.style.top = `${from.y}px`;
      const angle = Math.atan2(to.y - from.y, to.x - from.x);
      bullet.style.width = `${distance}px`;
      bullet.style.transform = `translateY(-50%) rotate(${angle}rad) scaleX(0)`;
      domFxLayer.appendChild(bullet);
      bullet.animate([
        { transform: `translateY(-50%) rotate(${angle}rad) scaleX(0)`, opacity: .35 },
        { transform: `translateY(-50%) rotate(${angle}rad) scaleX(1)`, opacity: 1, offset: .82 },
        { transform: `translateY(-50%) rotate(${angle}rad) scaleX(1)`, opacity: 0 }
      ], { duration: duration * 1000, easing: 'cubic-bezier(.16,.84,.3,1)', transformOrigin: 'left center' })
        .finished.finally(() => { bullet.remove(); spawnWebNet(to.x, to.y, level); });
      return;
    }

    const trail = new PIXI.Graphics();
    trail.moveTo(from.x, from.y).lineTo(to.x, to.y).stroke({ color: 0x9cf5ff, width: 3.2, alpha: .34 });
    trail.moveTo(from.x, from.y).lineTo(to.x, to.y).stroke({ color: 0xffffff, width: 1.1, alpha: .72 });
    bulletLayer.addChild(trail);
    gsap.to(trail, { alpha: 0, duration: duration + .12, ease: 'power1.out', onComplete: () => destroyDisplayObjectSafe(trail) });

    const g = acquireBulletGraphic();
    g.x = from.x;
    g.y = from.y;
    bulletLayer.addChild(g);
    gsap.to(g, {
      x: to.x,
      y: to.y,
      duration,
      ease: 'power2.out',
      onComplete: () => {
        spawnWebNet(to.x, to.y, level);
        releaseBulletGraphic(g);
      }
    });
  }

  function balanceStagePoint() {
    const rect = els.balancePocket?.getBoundingClientRect?.();
    if (!rect || rect.width <= 0) return { x: 120, y: BASE_H - 72 };
    return toStagePoint(rect.left + rect.width * .5, rect.top + rect.height * .55);
  }

  function rewardCoinCount(payout = 0, target = {}) {
    const reward = Math.max(0, Number(payout || 0));
    const multiplier = Math.max(1, Number(target?.payoutMaxMult || target?.payoutMinMult || 1));
    const amountWeight = reward > 0 ? Math.log2(reward + 1) * 1.9 : Math.log2(multiplier + 1) * 2.1;
    return Math.round(clamp(9 + amountWeight * 1.08 + (target?.isBoss ? 14 : target?.isJackpot ? 10 : 0), 10, 56));
  }

  function pulseWallet() {
    const card = els.balancePocket?.closest?.('.fish-wallet-card');
    if (!card) return;
    card.classList.remove('is-coin-arrival');
    void card.offsetWidth;
    card.classList.add('is-coin-arrival');
    setTimeout(() => card.classList.remove('is-coin-arrival'), 760);
  }

  function createDomCoinFlight(x, y, count, flyToWallet) {
    if (!floatingLayer) return;
    const start = fromStagePoint(x, y);
    const stage = stageRect();
    const wallet = els.balancePocket?.getBoundingClientRect?.();
    const end = wallet
      ? { x: wallet.left + wallet.width * .5, y: wallet.top + wallet.height * .55 }
      : { x: stage.left + 100, y: stage.bottom - 70 };
    const visible = Math.min(count, 38);
    for (let i = 0; i < visible; i++) {
      const coin = document.createElement('i');
      coin.className = 'fish-reward-coin';
      coin.style.left = `${start.x}px`;
      coin.style.top = `${start.y}px`;
      floatingLayer.appendChild(coin);
      const angle = (Math.PI * 2 * i) / visible + Math.random() * .45;
      const spread = 36 + Math.random() * 78;
      const sx = Math.cos(angle) * spread;
      const sy = Math.sin(angle) * spread - 24 - Math.random() * 34;
      const delay = i * 22;
      if (flyToWallet) {
        coin.animate([
          { transform: 'translate(-50%,-50%) scale(.45) rotateY(0deg)', opacity: 0 },
          { transform: `translate(calc(-50% + ${sx}px),calc(-50% + ${sy}px)) scale(1) rotateY(360deg)`, opacity: 1, offset: .35 },
          { transform: `translate(calc(-50% + ${end.x - start.x}px),calc(-50% + ${end.y - start.y}px)) scale(.35) rotateY(900deg)`, opacity: .2 }
        ], { duration: 1280 + (i % 6) * 75, delay, easing: 'cubic-bezier(.16,.68,.24,1)', fill: 'forwards' })
          .finished.finally(() => coin.remove());
      } else {
        coin.animate([
          { transform: 'translate(-50%,-50%) scale(.3)', opacity: 0 },
          { transform: `translate(calc(-50% + ${sx}px),calc(-50% + ${sy}px)) scale(1) rotateY(540deg)`, opacity: 1, offset: .45 },
          { transform: `translate(calc(-50% + ${sx * 1.15}px),calc(-50% + ${sy * .7 + 80}px)) scale(.55) rotateY(900deg)`, opacity: 0 }
        ], { duration: 1050, delay, easing: 'cubic-bezier(.2,.75,.3,1)', fill: 'forwards' })
          .finished.finally(() => coin.remove());
      }
    }
    if (flyToWallet) setTimeout(() => { pulseWallet(); playFx('coin'); }, 1320);
  }

  function createCoinBurst(x, y, count = 9, flyToWallet = false) {
    if (domFallback) {
      createDomCoinFlight(x, y, count, flyToWallet);
      domBurst('coins', x, y, '#ffd45c', 60 + Math.min(60, count * 2));
      return;
    }
    const destination = balanceStagePoint();
    const visible = Math.min(count, 52);
    for (let i = 0; i < visible; i++) {
      const coin = new PIXI.Container();
      const disc = new PIXI.Graphics();
      disc.circle(0, 0, 10)
        .fill({ color: 0xffc83e, alpha: .98 })
        .stroke({ color: 0xfff1a4, width: 1.5, alpha: .96 });
      disc.circle(-1.5, -1.5, 5.3).stroke({ color: 0xffe16d, width: 1, alpha: .9 });
      disc.moveTo(-2.2, -4).lineTo(2.2, -4).lineTo(3.6, 0).lineTo(2.2, 4).lineTo(-2.2, 4).lineTo(-3.6, 0).closePath()
        .stroke({ color: 0xfff3b0, width: .7, alpha: .65 });
      const shine = new PIXI.Graphics();
      shine.ellipse(-3.2, -3.8, 3.0, 1.55).fill({ color: 0xffffff, alpha: .78 });
      coin.addChild(disc, shine);
      coin.x = x;
      coin.y = y;
      coin.alpha = 0;
      coin.blendMode = 'normal';
      fxLayer.addChild(coin);

      const angle = (Math.PI * 2 * i) / visible + Math.random() * .48;
      const spread = 42 + Math.random() * 72;
      const scatterX = x + Math.cos(angle) * spread;
      const scatterY = y + Math.sin(angle) * spread - 22 - Math.random() * 30;
      const delay = i * .019;
      gsap.to(coin, { alpha: 1, duration: .08, delay });
      gsap.to(coin, { rotation: (i % 2 ? 1 : -1) * (Math.PI * 5 + Math.random() * 4), duration: 1.25 + Math.random() * .35, delay, ease: 'none' });
      gsap.to(coin.scale, { x: 1.08, y: .72, duration: .16, repeat: 3, yoyo: true, delay, ease: 'sine.inOut' });

      if (!flyToWallet) {
        gsap.to(coin, {
          x: scatterX,
          y: scatterY + 62,
          alpha: 0,
          duration: .96 + Math.random() * .24,
          delay,
          ease: 'power2.out',
          onComplete: () => destroyDisplayObjectSafe(coin, { children: true })
        });
        continue;
      }

      const controlX = scatterX + (destination.x - scatterX) * .35 + (Math.random() * 120 - 60);
      const controlY = Math.min(scatterY, destination.y) - 65 - Math.random() * 75;
      const proxy = { t: 0 };
      gsap.to(coin, { x: scatterX, y: scatterY, duration: .40, delay, ease: 'power2.out' });
      gsap.to(proxy, {
        t: 1,
        duration: .88 + Math.random() * .30,
        delay: .36 + delay,
        ease: 'power2.in',
        onUpdate: () => {
          const t = proxy.t;
          const u = 1 - t;
          coin.x = u * u * scatterX + 2 * u * t * controlX + t * t * destination.x;
          coin.y = u * u * scatterY + 2 * u * t * controlY + t * t * destination.y;
          coin.alpha = t > .82 ? (1 - t) / .18 : 1;
          const scale = 1 - t * .58;
          coin.scale.set(Math.max(.22, scale), Math.max(.22, scale * (.72 + Math.abs(Math.sin(t * 22)) * .28)));
        },
        onComplete: () => destroyDisplayObjectSafe(coin, { children: true })
      });
    }
    if (flyToWallet) setTimeout(() => { pulseWallet(); playFx('coin'); }, 1480);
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
      createCoinBurst(entity.container.x, entity.container.y, rewardCoinCount(reward, entity.target || {}), reward > 0);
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
    createCoinBurst(container.x, container.y, rewardCoinCount(reward, target), reward > 0);
    createImpact(container.x, container.y, target.isBoss ? 0xff8c5a : 0xffdf72);
    createImpact(container.x, container.y, 0xffffff);
    const shardCount = target.isBoss ? 34 : 18;
    for (let i = 0; i < shardCount; i++) {
      const shard = new PIXI.Graphics();
      const hue = i % 4 === 0 ? 0xffffff : i % 3 === 0 ? 0xff8b43 : 0xffda55;
      const radius = 1.5 + Math.random() * (target.isBoss ? 4.4 : 3.1);
      shard.star(0, 0, i % 3 === 0 ? 4 : 3, radius * 1.8, radius * .42).fill({ color: hue, alpha: .96 });
      shard.x = container.x;
      shard.y = container.y;
      shard.blendMode = 'add';
      fxLayer.addChild(shard);
      const angle = Math.random() * Math.PI * 2;
      const distance = 34 + Math.random() * (target.isBoss ? 135 : 82);
      gsap.to(shard, {
        x: container.x + Math.cos(angle) * distance,
        y: container.y + Math.sin(angle) * distance + 18,
        alpha: 0,
        rotation: Math.random() * Math.PI * 5,
        duration: .48 + Math.random() * .42,
        ease: 'power2.out',
        onComplete: () => destroyDisplayObjectSafe(shard, { children: true })
      });
    }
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
          showBanner('boss', `${target.name} appears!`);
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
          <h3>Fish Hunter Rules</h3>
          <ol>
            <li>Choose a bullet level that fits your balance, then tap/click a fish to shoot.</li>
            <li>Larger fish have more HP and bigger rewards. Bosses pay more than regular fish.</li>
            <li>You can use Target Lock, Auto Fire, Torpedo, Freeze, and Lightning if the room allows them.</li>
            <li>Jackpots unlock based on room conditions and bet level. Taking down the right lucky target can grant an extra jackpot.</li>
            <li>Winnings = bullet cost x the fish payout multiplier from the active configuration.</li>
          </ol>
          <div class="fish-help-rulebook__note">
            <b>Room configuration:</b> ${escapeHtml(cfgName(cfg))}<br>
            <b>Engine:</b> ${escapeHtml(rule.engine || 'FISH_ARCADE')} ·
            <b>Scene:</b> ${escapeHtml(rule.sceneCode || state?.sceneCode || state?.roomCode || 'FISH')}
          </div>
        </div>`;
      helpPageNo.textContent = 'Rules';
      els.helpPrev && (els.helpPrev.disabled = true);
      els.helpNext && (els.helpNext.disabled = true);
      return;
    }

    const payoutRows = Object.entries(fishPayout).map(([k, v]) => ({
      name: String(k),
      rewardLabel: `x${v}`,
      description: 'Payout rates come from the active odds profile.'
    }));
    const displayRows = [...rows, ...payoutRows];
    helpPages.innerHTML = `
      <div class="fish-help-all-rates">
        <div class="fish-help-all-rates__head">
          <h3>Fish Reward List</h3>
          <span>${escapeHtml(cfgName(cfg))}</span>
        </div>
        <div class="fish-help-all-rates__grid">
          ${displayRows.length ? displayRows.map((row) => `
            <div class="fish-help-entry fish-help-entry--card">
              <strong>${escapeHtml(row.name || row.code || 'Target')}</strong>
              <span>${escapeHtml(row.rewardLabel || row.reward || '')}</span>
              <small>${escapeHtml(row.description || row.group || '')}</small>
            </div>`).join('') : '<div class="fish-help-empty">No fish list data from the server yet.</div>'}
        </div>
      </div>`;
    helpPageNo.textContent = `${displayRows.length} items`;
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
    const payoutPreview = Object.entries(fishPayout).slice(0,4).map(([k,v]) => `${k}: x${v}`).join(' • ') || 'By fish type in DB';
    els.liveConfig.querySelector('.fish-live-config__grid').innerHTML = `
      <div class="fish-live-config__item"><span>Engine</span><b>${rule.engine || 'FISH_ARCADE'}</b></div>
      <div class="fish-live-config__item"><span>Scene</span><b>${rule.sceneCode || state?.sceneCode || state?.roomCode || 'FISH'}</b></div>
      <div class="fish-live-config__item"><span>Current bullet</span><b>${fmtShort(ps.bulletCost || 0)} chip</b></div>
      <div class="fish-live-config__item"><span>Cannon Lv</span><b>${ps.cannonLevel || 1}</b></div>
      <div class="fish-live-config__item fish-live-config__wide"><span>Fish payouts</span><b>${payoutPreview}</b></div>`;
  }

  function renderRealtimeUi() {
    const ps = player();
    const energy = Number(ps.energy || 0);
    const energyMax = Math.max(1, Number(ps.energyMax || 1));
    const energyPct = lightningCasting ? 100 : clamp(Math.round((energy * 100) / energyMax), 0, 100);
    ps.energyReady = energy >= energyMax || energyPct >= 99 || lightningCasting;
    if (els.roomName) els.roomName.textContent = state?.roomName || 'Fish Lobby';
    if (els.balancePocket) els.balancePocket.textContent = fmt(ps.balance || state?.currentBalance || 0);
    if (els.points) els.points.textContent = fmt(ps.pointBalance || 0);
    if (els.online) els.online.textContent = fmt(state?.onlinePlayers || 0);
    if (els.fishCount) els.fishCount.textContent = fmt(state?.fishCount || 0);
    if (els.announcement) els.announcement.textContent = state?.announcement || 'Loading...';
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
        ? 'Lightning is firing in sequence.'
        : energyPct >= 100 ? 'The energy bar is full. Click to fire 10 large lightning shots.' : 'Hit fish to charge the lightning energy bar.';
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

    marineSnowParticles.forEach((p) => {
      if (!p?.sprite || p.sprite.destroyed) return;
      p.sprite.x += p.speedX + Math.sin(now * .00042 + p.seed) * .055;
      p.sprite.y += p.speedY;
      if (p.sprite.y > BASE_H + 8) p.sprite.y = -8;
      if (p.sprite.x < -8) p.sprite.x = BASE_W + 8;
      else if (p.sprite.x > BASE_W + 8) p.sprite.x = -8;
      p.sprite.alpha = .12 + (Math.sin(now * .001 + p.seed) + 1) * .07;
    });

    ambientLightRays.forEach((ray) => {
      if (!ray?.sprite || ray.sprite.destroyed) return;
      ray.sprite.x = ray.baseX + Math.sin(now * ray.speed + ray.seed) * 56;
      ray.sprite.alpha = .72 + Math.sin(now * .00031 + ray.seed) * .18;
    });

    distantSchool.forEach((f) => {
      if (!f?.sprite || f.sprite.destroyed) return;
      f.sprite.x += f.speed;
      f.sprite.y = f.baseY + Math.sin(now * .0007 + f.seed) * 9;
      if (f.sprite.x > BASE_W + 30) f.sprite.x = -30;
    });

    const frozen = !!player().freezeActive || !!state?.globalFreezeActive;
    fishMap.forEach((entity) => {
      if (!entity?.container || entity.container.destroyed || !entity.sprite || entity.sprite.destroyed) return;
      if (entity.deathLock) return;

      const motion = stepFishEntity(entity, now, frozen);
      const phase = entity.life * Number(entity.swimRate || 4.2) + entity.wobbleSeed;
      // Lightweight segmented rigs replace the old 24-32 canvas-frame
      // AnimatedSprite pipeline. The same ticker now bends the tail/tentacles
      // without creating hundreds of GPU textures when a room opens.
      animateFishSprite(entity, phase, frozen);

      entity.container.x = motion.x;
      entity.container.y = motion.y;
      entity.container.rotation = fishVisualTilt(entity, motion, phase);
      const facing = isApexBoss(entity.target) ? 1 : updateFishFacing(entity, motion.vx);

      const breathe = frozen ? 1 : 1 + Math.sin(phase * .54) * (isApexBoss(entity.target) ? .012 : .018);
      // Keep labels, reward badges and shadows readable. Only the animal body
      // breathes; scaling the whole entity made every badge wobble and rotate.
      entity.container.scale.set(1);
      if (entity.sprite && !entity.sprite.destroyed) {
        // Assets face right. Flip only on the X axis instead of rotating the
        // whole sprite by PI, which previously made fish swim upside-down.
        entity.sprite.scale.set(facing * breathe, 1 / breathe);
        entity.sprite.y = frozen ? 0 : Math.sin(phase * .78) * Number(entity.visualWidth || entity.sprite.width || 90) * .018;
      }
      if (entity.label && !entity.label.destroyed) entity.label.rotation = -entity.container.rotation;
      if (entity.shadow && !entity.shadow.destroyed) entity.shadow.rotation = -entity.container.rotation;
      if (entity.aura && !entity.aura.destroyed) entity.aura.rotation = -entity.container.rotation;
      if (entity.aura && !entity.aura.destroyed) {
        const auraScale = Number(entity.auraBaseScale || 1) * (1 + Math.sin(phase * .7) * .055);
        entity.aura.scale.set(auraScale);
      }
      if (entity.bossFx?.root && !entity.bossFx.root.destroyed) {
        const bossFx = entity.bossFx;
        const pulse = 1 + Math.sin(phase * .72) * .075;
        // Counter-rotate the halo so it remains an independent ocean energy
        // field while the Kraken turns underneath it.
        bossFx.root.rotation = -entity.container.rotation;
        bossFx.root.scale.set(pulse);
        bossFx.outer.rotation = phase * .10;
        bossFx.middle.rotation = -phase * .135;
        bossFx.inner.rotation = phase * .17;
        bossFx.rays.rotation = -phase * .13;
        bossFx.sparks.forEach((spark, i) => {
          const a = phase * .22 + (Math.PI * 2 * i) / bossFx.sparks.length;
          spark.x = Math.cos(a) * Number(entity.visualWidth || 810) * (.64 + (i % 2 ? 0 : .025));
          spark.y = Math.sin(a) * Number(entity.visualWidth || 810) * .37;
          spark.alpha = .62 + Math.sin(phase * 1.7 + i) * .22;
        });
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
            .catch((error) => console.warn('[FISH] Could not prewarm sprite:', error));
        };
        if ('requestIdleCallback' in window) {
          window.requestIdleCallback(warm, { timeout: 900 });
        } else {
          window.setTimeout(warm, 120);
        }
      }
      if (!silent) {
        const rn = dynamicRuleName(state.ruleConfig || {});
        setStatus((state.banner || 'The ocean is alive.') + (rn ? ` • ${rn}` : ''));
      }
    } catch (err) {
      setStatus(err.message || 'Could not load room state.');
    }
  }

  async function doFire(targetId = null, aimPoint = null) {
    if (lightningCasting || torpedoAim || lightningAim || vortexAim) return;
    const ps = player();
    const lockedEntity = targetId && fishMap.get(targetId) ? fishMap.get(targetId) : null;
    const rawAim = aimPoint || (lockedEntity ? { x: lockedEntity.container.x, y: lockedEntity.container.y } : { ...pointer });
    const aim = { x: Number(rawAim.x), y: Number(rawAim.y) };

    // Rotate to the immutable click point first, let CSS apply the transform,
    // then read the real barrel tip. This keeps the projectile path exactly on
    // the cursor even when the user clicks immediately after a fast mouse move.
    rotateCannonTo(aim.x, aim.y);
    await nextFrame();
    const muzzle = cannonMuzzlePoint(aim);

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
        showBanner('hit', payload.result.targetName || 'Target down');
        playFx('coin');
      } else {
        playFx('hit');
      }
      setStatus(payload.message || state?.announcement || 'Fire!');
    } catch (err) {
      setStatus(err.message || 'Could not fire.');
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
      setStatus(next.message || `Cannon level changed to Lv ${nextLevel}`);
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
      setStatus(payload.message || 'The ocean is frozen for 5 seconds.');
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
    lightningAim = false;
    vortexAim = false;
    stageWrap.classList.remove('is-lightning-aim', 'is-vortex-aim');
    torpedoAim = !torpedoAim;
    stageWrap.classList.toggle('is-torpedo-aim', torpedoAim);
    updateSkillLabels();
    applyCannonSkin();
    setStatus(torpedoAim ? 'Pick a blast point for the torpedo, then click on the stage.' : 'Torpedo aim canceled.');
  }

  async function castTorpedo(point) {
    torpedoAim = false;
    stageWrap.classList.remove('is-torpedo-aim');
    updateSkillLabels();
    try {
      const payload = await api(`/api/games/FISH_01/rooms/${roomCode}/skill`, 'POST', {
        skillCode: 'FURY_MODE',
        clickX: point.x,
        clickY: point.y
      });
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
      if (payload?.result?.payout > 0) { showCenterReward(payload.result.payout); createCoinBurst(point.x, point.y, rewardCoinCount(payload.result.payout, { payoutMaxMult: 80 }), true); }
      mergeActionState(payload.state);
      renderUi();
      syncTargets(state.targets || state.fishes || []);
      setStatus(payload.message || 'The torpedo has exploded.');
      showBanner('hit', 'Torpedo exploded');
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

  function armLightning() {
    if (lightningCasting) return;
    if (!isEnergyReady(player())) return setStatus('The lightning meter is not full yet.');
    torpedoAim = false;
    vortexAim = false;
    stageWrap.classList.remove('is-torpedo-aim', 'is-vortex-aim');
    lightningAim = !lightningAim;
    stageWrap.classList.toggle('is-lightning-aim', lightningAim);
    updateSkillLabels();
    applyCannonSkin();
    setStatus(lightningAim ? 'Choose where to fire Lightning.' : 'Lightning aim canceled.');
  }

  async function castLightning(point) {
    if (lightningCasting || !isEnergyReady(player())) return setStatus('The lightning meter is not full yet.');

    lightningAim = false;
    stageWrap.classList.remove('is-lightning-aim');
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
      return setStatus(err.message || 'Lightning failed.');
    }

    playFx('skill');
    stagePulse('lightning', 1500);
    overlayFlash('lightning', 1450);
    setStatus('Fired 10 large lightning shots.');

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
      if (payload?.result?.payout > 0) { showCenterReward(payload.result.payout); createCoinBurst(target.x, target.y, rewardCoinCount(payload.result.payout, { payoutMaxMult: 120 }), true); }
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
    lightningAim = false;
    stageWrap.classList.remove('is-torpedo-aim', 'is-lightning-aim');
    vortexAim = !vortexAim;
    stageWrap.classList.toggle('is-vortex-aim', vortexAim);
    updateSkillLabels();
    applyCannonSkin();
    setStatus(vortexAim ? 'Choose where to drop the Abyssal Vortex.' : 'Abyssal Vortex aim canceled.');
  }

  async function castVortex(point) {
    vortexAim = false;
    stageWrap.classList.remove('is-vortex-aim');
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
        if (payload?.result?.payout > 0) { showCenterReward(payload.result.payout); createCoinBurst(point.x, point.y, rewardCoinCount(payload.result.payout, { payoutMaxMult: 100 }), true); }
      }, 860);
      mergeActionState(payload.state);
      syncTargets(state.targets || state.fishes || []);
      renderUi();
      setStatus(payload.message || 'The Abyssal Vortex swallowed the target zone.');
      showBanner('hit', 'Abyssal Vortex');
    } catch (err) {
      setStatus(err.message || 'Could not activate the Abyssal Vortex.');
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
    window.addEventListener('resize', syncDomFallbackScale, { passive: true });
    if (leftDock) {
      menuToggleBtn = document.createElement('button');
      menuToggleBtn.type = 'button';
      menuToggleBtn.className = 'fish-menu-collapse';
      menuToggleBtn.textContent = '☰ Menu';
      const syncMenuLabel = () => { if (menuToggleBtn) menuToggleBtn.textContent = leftDock.classList.contains('is-collapsed') ? '☰ Open menu' : '☰ Menu'; };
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
      const exactAim = toStagePoint(e.clientX, e.clientY);
      pointer = exactAim;
      rotateCannonTo(exactAim.x, exactAim.y);

      if (lightningAim) return castLightning(exactAim);
      if (torpedoAim) return castTorpedo(exactAim);
      if (vortexAim) return castVortex(exactAim);

      let nearest = null;
      let dist = Infinity;
      fishMap.forEach((entity) => {
        if (entity.deathLock || entity.removed) return;
        const d = Math.hypot(entity.container.x - pointer.x, entity.container.y - pointer.y);
        const renderedWidth = Number(entity.visualWidth || domFishSize(entity.target || {}).w || 92);
        const hitRadius = Math.max(
          120,
          netRadiusForLevel(player().cannonLevel || 1) + 24,
          renderedWidth * .52
        );
        if (d <= hitRadius && d < dist) {
          dist = d;
          nearest = entity;
        }
      });

      await doFire(nearest?.id || null, exactAim);
    });

    els.minus?.addEventListener('click', () => changeCannon(-1));
    els.plus?.addEventListener('click', () => changeCannon(1));
    els.autoBtn?.addEventListener('click', toggleAuto);
    els.lockBtn?.addEventListener('click', toggleLock);
    els.furyBtn?.addEventListener('click', armTorpedo);
    els.freezeBtn?.addEventListener('click', useFreeze);
    const triggerLightningAim = (e) => {
      e?.preventDefault?.();
      e?.stopPropagation?.();
      armLightning();
    };
    els.lightningBtn?.addEventListener('click', triggerLightningAim);
    els.energyWrap?.addEventListener('click', triggerLightningAim);
    els.drillBtn?.addEventListener('click', armVortex);
    els.soundBtn?.addEventListener('click', () => {
      audioEnabled = !audioEnabled;
      if (els.soundBtn) els.soundBtn.textContent = audioEnabled ? '🔊' : '🔇';
      setStatus(audioEnabled ? 'Sound on.' : 'Sound off.');
    });
    els.fullscreenBtn?.addEventListener('click', async () => {
      try {
        if (!document.fullscreenElement) await document.documentElement.requestFullscreen();
        else await document.exitFullscreen();
      } catch (_) {
        setStatus('The browser does not allow fullscreen mode.');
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
    els.eventBtn?.addEventListener('click', () => showBanner('hit', 'This event will continue in a later phase.'));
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
      setStatus(err.message || 'Could not enter the room.');
    }
    await refreshState(true);
    connectRealtime();
    scheduleAutoFire();
    syncTimer = setInterval(() => refreshState(true), 4000);
  }

  bootstrap();
})();
