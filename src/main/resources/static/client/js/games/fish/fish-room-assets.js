export function buildFishAssetHelpers(assetBase) {
  const asset = (name) => `${String(assetBase || '/client/img/fish/').replace(/\/?$/, '/')}${name}`;
  const spriteFiles = {
    fish_clown: asset('fish_clown.png'),
    fish_puffer: asset('fish_puffer.png'),
    fish_guppy: asset('fish_green_leaf.png'),
    fish_leaf: asset('fish_green_leaf.png'),
    fish_round: asset('fish_round_green.png'),
    fish_angel: asset('fish_blue_angel.png'),
    fish_jelly: asset('fish_jelly.png'),
    fish_lobster: asset('fish_lobster.png'),
    fish_turtle: asset('fish_turtle.png'),
    gold_dragonfish: asset('gold_dragon.png'),
    gold_catfish: asset('gold_catfish.png'),
    gold_stingray: asset('gold_stingray.png'),
    special_armor_fish: asset('special_armor.png'),
    special_purple_fin: asset('special_purple.png'),
    special_fortune_turtle: asset('special_turtle.png'),
    boss_ocean_kraken: asset('fish_jelly.png'),
    boss_squid_king: asset('legend_dragon.png'),
    boss_treasure_crab: asset('fish_lobster.png'),
    boss_ruby_turtle: asset('special_turtle.png'),
    legend_rainbow_fish: asset('legend_fish.png'),
    legend_rainbow_dragon: asset('legend_dragon.png'),
    boss_golden_dragon: asset('legend_dragon.png')
  };

  const groupFallback = {
    COMMON: spriteFiles.fish_clown,
    NORMAL: spriteFiles.fish_clown,
    GOLD: spriteFiles.gold_catfish,
    GOLDEN: spriteFiles.gold_dragonfish,
    SPECIAL: spriteFiles.special_fortune_turtle,
    BOSS: spriteFiles.legend_rainbow_dragon,
    JACKPOT: spriteFiles.legend_rainbow_dragon,
    LEGENDARY: spriteFiles.legend_rainbow_dragon
  };

  function resolveSpritePath(target) {
    const combined = `${target?.spriteKey || ''} ${target?.targetCode || ''} ${target?.name || ''} ${target?.animationStyle || ''}`.toLowerCase();
    if (combined.includes('puffer') || combined.includes('nóc')) return spriteFiles.fish_puffer;
    if (combined.includes('jelly') || combined.includes('sứa')) return spriteFiles.fish_jelly;
    if (combined.includes('lobster') || combined.includes('crab') || combined.includes('tôm') || combined.includes('cua')) return spriteFiles.fish_lobster;
    if (combined.includes('turtle') || combined.includes('rùa')) return target?.isBoss || target?.isJackpot ? spriteFiles.special_fortune_turtle : spriteFiles.fish_turtle;
    if (combined.includes('angel') || combined.includes('thiên')) return spriteFiles.fish_angel;
    if (combined.includes('green') || combined.includes('leaf') || combined.includes('lá')) return spriteFiles.fish_guppy;
    if (combined.includes('round')) return spriteFiles.fish_round;
    if (combined.includes('sting') || combined.includes('ray')) return spriteFiles.gold_stingray;
    if (combined.includes('dragon')) return target?.isBoss || target?.isJackpot ? spriteFiles.legend_rainbow_dragon : spriteFiles.gold_dragonfish;
    if (combined.includes('catfish')) return spriteFiles.gold_catfish;
    if (combined.includes('armor')) return spriteFiles.gold_stingray;
    if (combined.includes('purple')) return spriteFiles.gold_dragonfish;
    if (target?.isBoss || target?.isJackpot) return spriteFiles.legend_rainbow_dragon;
    return groupFallback[String(target?.targetGroup || '').toUpperCase()] || groupFallback.COMMON;
  }

  function typeStyle(group, target = {}) {
    const g = String(group || '').toUpperCase();
    const avg = ((Number(target.payoutMinMult || 0) + Number(target.payoutMaxMult || 0)) / 2) || 0;
    const boost = avg >= 160 ? 0.46 : avg >= 80 ? 0.28 : avg >= 40 ? 0.15 : 0;
    if (g === 'BOSS') return { sizeMul: 1.35 + boost, glow: 0xff6b4a, premium: true };
    if (g === 'JACKPOT' || g === 'LEGENDARY') return { sizeMul: 1.26 + boost, glow: 0xffdf66, premium: true };
    if (g === 'SPECIAL') return { sizeMul: 1.10 + boost, glow: 0xc585ff, premium: true };
    if (g === 'GOLD' || g === 'GOLDEN') return { sizeMul: 1.02 + boost, glow: 0xffc95e, premium: avg >= 55 };
    return { sizeMul: 0.82 + boost, glow: 0x8feaff, premium: false };
  }

  const imageCache = new Map();
  const frameCache = new Map();
  const frameBuildPromises = new Map();
  const frameBuildQueue = [];
  let frameBuildBusy = false;

  function scheduleIdle(task) {
    if (typeof window !== 'undefined' && typeof window.requestIdleCallback === 'function') {
      window.requestIdleCallback(task, { timeout: 220 });
    } else {
      setTimeout(task, 12);
    }
  }

  function pumpFrameBuildQueue() {
    if (frameBuildBusy || frameBuildQueue.length === 0) return;
    frameBuildBusy = true;
    scheduleIdle(() => {
      const job = frameBuildQueue.shift();
      try {
        const frames = createFramesFromImage(job.PIXI, job.img, job.path);
        job.resolve(frames);
      } catch (error) {
        frameBuildPromises.delete(job.path);
        job.reject(error);
      } finally {
        frameBuildBusy = false;
        pumpFrameBuildQueue();
      }
    });
  }

  function queueFrameBuild(PIXI, img, path, priority = false) {
    if (frameCache.has(path)) return Promise.resolve(frameCache.get(path));
    if (frameBuildPromises.has(path)) return frameBuildPromises.get(path);
    const promise = new Promise((resolve, reject) => {
      const job = { PIXI, img, path, resolve, reject };
      if (priority) frameBuildQueue.unshift(job);
      else frameBuildQueue.push(job);
      pumpFrameBuildQueue();
    });
    frameBuildPromises.set(path, promise);
    promise.finally(() => frameBuildPromises.delete(path));
    return promise;
  }

  function loadImage(path) {
    if (imageCache.has(path)) return imageCache.get(path);
    const promise = new Promise((resolve, reject) => {
      const img = new Image();
      img.decoding = 'async';
      img.onload = () => resolve(img);
      img.onerror = reject;
      img.src = path;
    });
    imageCache.set(path, promise);
    return promise;
  }

  function alphaBounds(img) {
    const c = document.createElement('canvas');
    c.width = img.naturalWidth || img.width || 64;
    c.height = img.naturalHeight || img.height || 64;
    const ctx = c.getContext('2d', { willReadFrequently: true });
    ctx.drawImage(img, 0, 0);
    try {
      const data = ctx.getImageData(0, 0, c.width, c.height).data;
      let minX = c.width, minY = c.height, maxX = 0, maxY = 0;
      for (let y = 0; y < c.height; y += 2) {
        for (let x = 0; x < c.width; x += 2) {
          if (data[(y * c.width + x) * 4 + 3] > 18) {
            minX = Math.min(minX, x); minY = Math.min(minY, y);
            maxX = Math.max(maxX, x); maxY = Math.max(maxY, y);
          }
        }
      }
      if (minX <= maxX && minY <= maxY) {
        const pad = 3;
        return {
          x: Math.max(0, minX - pad), y: Math.max(0, minY - pad),
          w: Math.min(c.width, maxX + pad) - Math.max(0, minX - pad),
          h: Math.min(c.height, maxY + pad) - Math.max(0, minY - pad)
        };
      }
    } catch (_) {}
    return { x: 0, y: 0, w: c.width, h: c.height };
  }

  function createFramesFromImage(PIXI, img, path) {
    if (frameCache.has(path)) return frameCache.get(path);
    const crop = alphaBounds(img);
    const maxW = 290;
    const scale = Math.min(1, maxW / Math.max(1, crop.w));
    const w = Math.max(42, Math.round(crop.w * scale));
    const h = Math.max(32, Math.round(crop.h * scale));
    const boxW = Math.ceil(w * 1.18);
    const boxH = Math.ceil(h * 1.30);
    const slices = 7;
    const frameCount = 12;
    const frames = [];

    for (let f = 0; f < frameCount; f++) {
      const phase = (f / frameCount) * Math.PI * 2;
      const canvas = document.createElement('canvas');
      canvas.width = boxW;
      canvas.height = boxH;
      const ctx = canvas.getContext('2d');
      ctx.imageSmoothingEnabled = true;
      ctx.imageSmoothingQuality = 'high';
      const dstLeft = (boxW - w) / 2;
      const dstTop = (boxH - h) / 2;
      const srcSlice = crop.w / slices;
      const dstSlice = w / slices;
      for (let i = 0; i < slices; i++) {
        const t = i / (slices - 1);
        const tailWeight = Math.pow(1 - t, 1.7);
        const yWave = Math.sin(phase - i * .64) * h * .055 * tailWeight;
        const stretch = 1 + Math.sin(phase - i * .64) * .025 * tailWeight;
        ctx.drawImage(
          img,
          crop.x + i * srcSlice, crop.y, srcSlice + 1, crop.h,
          dstLeft + i * dstSlice - .5, dstTop + yWave, dstSlice + 1, h * stretch
        );
      }
      frames.push(PIXI.Texture.from(canvas));
    }
    frameCache.set(path, frames);
    return frames;
  }

  async function prewarmFishFrames(PIXI, requestedPaths = null) {
    const paths = [...new Set(requestedPaths?.length ? requestedPaths : Object.values(spriteFiles))];
    for (const path of paths) {
      try {
        const img = await loadImage(path);
        await queueFrameBuild(PIXI, img, path, false);
      } catch (_) {
        // A missing optional species falls back to the static texture.
      }
    }
  }

  async function enhanceFishSprite(PIXI, entity, path) {
    try {
      const img = await loadImage(path);
      if (!entity || entity.removed || !entity.container || entity.container.destroyed) return;
      const frames = await queueFrameBuild(PIXI, img, path, true);
      const animated = new PIXI.AnimatedSprite(frames);
      animated.anchor.set(.5);
      // Keep the exact 12-frame body-wave artwork, but drive all fish from the
      // room's single ticker. One AnimatedSprite ticker per fish becomes costly
      // once 30-42 targets are visible.
      animated.animationSpeed = entity.target?.isBoss ? .075 : .12;
      animated.autoUpdate = false;
      animated.stop();
      animated.gotoAndStop(0);
      animated.width = entity.visualWidth || entity.sprite?.width || 100;
      animated.height = animated.width * (frames[0].height / Math.max(1, frames[0].width));
      animated.alpha = 1;
      animated.blendMode = 'normal';
      if (entity.sprite && !entity.sprite.destroyed) {
        const idx = entity.container.getChildIndex(entity.sprite);
        entity.container.removeChild(entity.sprite);
        entity.sprite.destroy();
        entity.container.addChildAt(animated, Math.max(0, idx));
      } else {
        entity.container.addChild(animated);
      }
      entity.sprite = animated;
      entity.spritePath = path;
      entity.spriteFrameRate = entity.target?.isBoss ? 4.5 : 7.2;
    } catch (error) {
      console.warn('[FISH] Không dựng được sprite động:', path, error);
    }
  }

  return {
    spriteFiles,
    groupFallback,
    resolveSpritePath,
    typeStyle,
    enhanceFishSprite,
    prewarmFishFrames,
    loadImage
  };
}
