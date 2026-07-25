export function buildFishAssetHelpers(assetBase) {
  const asset = (name) => `${String(assetBase || '/client/img/fish/').replace(/\/?$/, '/')}${name}?v=20260724fishscaleorientationcors1`;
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
    fish_seahorse: asset('fish_seahorse.png'),
    fish_crystal: asset('fish_crystal.png'),
    fish_coral: asset('fish_coral.png'),
    fish_swordfish: asset('fish_swordfish.png'),
    fish_manta: asset('fish_manta.png'),
    fish_fire_dragon: asset('fish_fire_dragon.png'),
    gold_dragonfish: asset('gold_dragon.png'),
    gold_catfish: asset('gold_catfish.png'),
    gold_stingray: asset('gold_stingray.png'),
    special_armor_fish: asset('special_armor.png'),
    special_purple_fin: asset('special_purple.png'),
    special_fortune_turtle: asset('special_turtle.png'),
    boss_ocean_kraken: asset('boss_kraken.png'),
    boss_squid_king: asset('boss_kraken.png'),
    boss_treasure_crab: asset('boss_crab.png'),
    boss_ruby_turtle: asset('boss_ruby_turtle.png'),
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
    const code = String(target?.targetCode || '').toUpperCase();
    if (code === 'BOSS_OCEAN_KRAKEN' || combined.includes('kraken') || combined.includes('squid') || combined.includes('b\u1EA1ch tu\u1ED9c')) return spriteFiles.boss_ocean_kraken;
    if (combined.includes('seahorse') || combined.includes('h\u1EA3i m\u00E3')) return spriteFiles.fish_seahorse;
    if (combined.includes('puffer') || combined.includes('n\u00F3c')) return spriteFiles.fish_puffer;
    if (combined.includes('jelly') || combined.includes('s\u1EE9a')) return spriteFiles.fish_jelly;
    if (combined.includes('lobster') || combined.includes('t\u00F4m')) return spriteFiles.fish_lobster;
    if (combined.includes('crab') || combined.includes('cua')) return target?.isBoss ? spriteFiles.boss_treasure_crab : spriteFiles.fish_lobster;
    if (combined.includes('turtle') || combined.includes('r\u00F9a')) return target?.isBoss || target?.isJackpot ? spriteFiles.special_fortune_turtle : spriteFiles.fish_turtle;
    if (combined.includes('angel') || combined.includes('thi\u00EAn th\u1EA7n')) return spriteFiles.fish_angel;
    if (combined.includes('crystal') || combined.includes('pha l\u00EA') || combined.includes('b\u0103ng')) return spriteFiles.fish_crystal;
    if (combined.includes('coral') || combined.includes('san h\u00F4')) return spriteFiles.fish_coral;
    if (combined.includes('green') || combined.includes('leaf') || combined.includes('l\u00E1')) return spriteFiles.fish_guppy;
    if (combined.includes('round') || combined.includes('butterfly')) return spriteFiles.fish_round;
    if (combined.includes('sting') || combined.includes('ray') || String(target?.animationStyle || '').toUpperCase() === 'RAY') return spriteFiles.fish_manta;
    if (combined.includes('sword') || combined.includes('ki\u1EBFm') || combined.includes('catfish')) return spriteFiles.fish_swordfish;
    if (combined.includes('dragon') || String(target?.animationStyle || '').toUpperCase() === 'DRAGON') return target?.isBoss || target?.isJackpot ? spriteFiles.legend_rainbow_dragon : spriteFiles.fish_fire_dragon;
    if (combined.includes('armor') || combined.includes('gi\u00E1p')) return spriteFiles.special_armor_fish;
    if (combined.includes('purple') || combined.includes('t\u00EDm')) return spriteFiles.special_purple_fin;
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

  function animationProfile(path = '') {
    const name = String(path).split('/').pop().toLowerCase();
    if (name.includes('kraken') || name.includes('squid')) return { mode: 'kraken', slices: 8, maxW: 620, amplitude: .020 };
    if (name.includes('manta') || name.includes('stingray')) return { mode: 'soft', slices: 4, maxW: 440, amplitude: .028 };
    if (name.includes('jelly') || name.includes('seahorse')) return { mode: 'soft', slices: 4, maxW: 360, amplitude: .030 };
    if (name.includes('dragon')) return { mode: 'fish', slices: 5, maxW: 470, amplitude: .052 };
    return { mode: 'fish', slices: 4, maxW: 400, amplitude: .045 };
  }

  const imageCache = new Map();
  const rigCache = new Map();
  const rigPromises = new Map();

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
      let minX = c.width, minY = c.height, maxX = -1, maxY = -1;
      for (let y = 0; y < c.height; y += 2) {
        for (let x = 0; x < c.width; x += 2) {
          if (data[(y * c.width + x) * 4 + 3] > 10) {
            minX = Math.min(minX, x); minY = Math.min(minY, y);
            maxX = Math.max(maxX, x); maxY = Math.max(maxY, y);
          }
        }
      }
      if (maxX >= minX && maxY >= minY) {
        const pad = 2;
        const x = Math.max(0, minX - pad), y = Math.max(0, minY - pad);
        return { x, y, w: Math.min(c.width, maxX + pad + 1) - x, h: Math.min(c.height, maxY + pad + 1) - y };
      }
    } catch (_) {}
    return { x: 0, y: 0, w: c.width, h: c.height };
  }

  function buildRigTextures(PIXI, img, path) {
    if (rigCache.has(path)) return rigCache.get(path);
    const crop = alphaBounds(img);
    const profile = animationProfile(path);
    const scale = Math.min(1, profile.maxW / Math.max(1, crop.w));
    const scaledW = Math.max(48, Math.round(crop.w * scale));
    const scaledH = Math.max(36, Math.round(crop.h * scale));
    const textures = [];
    const horizontal = profile.mode === 'kraken';

    for (let i = 0; i < profile.slices; i++) {
      const canvas = document.createElement('canvas');
      const ctx = canvas.getContext('2d');
      ctx.imageSmoothingEnabled = true;
      ctx.imageSmoothingQuality = 'high';
      if (horizontal) {
        const srcH = crop.h / profile.slices;
        const dstH = scaledH / profile.slices;
        canvas.width = scaledW;
        canvas.height = Math.max(3, Math.ceil(dstH + 2));
        ctx.drawImage(img, crop.x, crop.y + i * srcH, crop.w, srcH + 1, 0, 0, scaledW, dstH + 1);
      } else {
        const srcW = crop.w / profile.slices;
        const dstW = scaledW / profile.slices;
        canvas.width = Math.max(3, Math.ceil(dstW + 2));
        canvas.height = scaledH;
        ctx.drawImage(img, crop.x + i * srcW, crop.y, srcW + 1, crop.h, 0, 0, dstW + 1, scaledH);
      }
      textures.push(PIXI.Texture.from(canvas));
    }
    const rig = { textures, profile, aspect: scaledH / scaledW };
    rigCache.set(path, rig);
    return rig;
  }

  function getRig(PIXI, path) {
    if (rigCache.has(path)) return Promise.resolve(rigCache.get(path));
    if (rigPromises.has(path)) return rigPromises.get(path);
    const promise = loadImage(path)
      .then((img) => buildRigTextures(PIXI, img, path))
      .finally(() => rigPromises.delete(path));
    rigPromises.set(path, promise);
    return promise;
  }

  async function prewarmFishFrames(PIXI, requestedPaths = null) {
    const paths = [...new Set(requestedPaths?.length ? requestedPaths : Object.values(spriteFiles))];
    // Build at most one rig per idle turn. This prevents a cold room from
    // blocking the browser while still warming the species that are on screen.
    for (const path of paths) {
      try {
        await getRig(PIXI, path);
        await new Promise((resolve) => {
          if (typeof requestIdleCallback === 'function') requestIdleCallback(() => resolve(), { timeout: 80 });
          else setTimeout(resolve, 0);
        });
      } catch (_) {}
    }
  }

  async function enhanceFishSprite(PIXI, entity, path) {
    try {
      const rig = await getRig(PIXI, path);
      if (!entity || entity.removed || !entity.container || entity.container.destroyed) return;
      const body = new PIXI.Container();
      body.eventMode = 'none';
      const width = Number(entity.visualWidth || entity.sprite?.width || 100);
      const height = width * rig.aspect;
      const slices = [];
      const count = rig.textures.length;
      rig.textures.forEach((texture, i) => {
        const slice = new PIXI.Sprite(texture);
        slice.anchor.set(.5);
        slice.roundPixels = false;
        if (rig.profile.mode === 'kraken') {
          slice.width = width;
          slice.height = height / count + 1.5;
          slice.y = -height / 2 + (i + .5) * height / count;
          slice._fishBaseX = 0;
          slice._fishBaseY = slice.y;
        } else {
          slice.width = width / count + 1.5;
          slice.height = height;
          slice.x = -width / 2 + (i + .5) * width / count;
          slice._fishBaseX = slice.x;
          slice._fishBaseY = 0;
        }
        body.addChild(slice);
        slices.push(slice);
      });
      body._fishWidth = width;
      body._fishHeight = height;
      body._fishMode = rig.profile.mode;
      body._fishAmplitude = rig.profile.amplitude;

      const original = entity.sprite;
      const idx = original && !original.destroyed ? entity.container.getChildIndex(original) : entity.container.children.length;
      if (original && !original.destroyed) {
        entity.container.removeChild(original);
        original.destroy();
      }
      entity.container.addChildAt(body, Math.max(0, idx));
      entity.sprite = body;
      entity.swimRig = { body, slices, mode: rig.profile.mode, amplitude: rig.profile.amplitude, width, height };
      entity.spritePath = path;
    } catch (error) {
      console.warn('[FISH] Unable to build fish rig:', path, error);
    }
  }

  function animateFishSprite(entity, phase, frozen) {
    const rig = entity?.swimRig;
    if (!rig?.slices?.length) return;
    const count = rig.slices.length;
    rig.slices.forEach((slice, i) => {
      if (!slice || slice.destroyed) return;
      if (frozen) {
        slice.x = Number(slice._fishBaseX || 0);
        slice.y = Number(slice._fishBaseY || 0);
        slice.scale.set(1);
        return;
      }
      if (rig.mode === 'kraken') {
        const depth = i / Math.max(1, count - 1);
        const weight = Math.pow(depth, 1.65);
        slice.x = Number(slice._fishBaseX || 0) + Math.sin(phase * .92 - i * .46) * rig.width * rig.amplitude * weight;
        slice.y = Number(slice._fishBaseY || 0) + Math.cos(phase * .71 - i * .33) * rig.height * .006 * weight;
        slice.scale.x = 1 + Math.sin(phase - i * .39) * .012 * weight;
      } else if (rig.mode === 'soft') {
        const t = i / Math.max(1, count - 1);
        const weight = Math.pow(1 - t, 1.25);
        slice.y = Number(slice._fishBaseY || 0) + Math.sin(phase * 1.36 - i * .54) * rig.height * rig.amplitude * weight;
        slice.scale.y = 1 + Math.sin(phase * 1.12 - i * .42) * .018;
      } else {
        const t = i / Math.max(1, count - 1);
        const tailWeight = Math.pow(1 - t, 1.75);
        slice.y = Number(slice._fishBaseY || 0) + Math.sin(phase * 1.72 - i * .58) * rig.height * rig.amplitude * tailWeight;
        slice.scale.y = 1 + Math.sin(phase * 1.72 - i * .58) * .018 * tailWeight;
      }
    });
  }

  return {
    spriteFiles,
    groupFallback,
    resolveSpritePath,
    typeStyle,
    enhanceFishSprite,
    prewarmFishFrames,
    animateFishSprite,
    loadImage
  };
}
