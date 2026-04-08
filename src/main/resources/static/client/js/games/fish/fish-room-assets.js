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
    boss_ocean_kraken: asset('boss_squid_right.png'),
    boss_squid_king: asset('boss_squid_right.png'),
    boss_treasure_crab: asset('boss_crab.png'),
    boss_ruby_turtle: asset('boss_ruby_turtle.png'),
    legend_rainbow_fish: asset('legend_fish.png'),
    legend_rainbow_dragon: asset('legend_dragon.png'),
    boss_golden_dragon: asset('legend_dragon.png')
  };

  const groupFallback = {
    COMMON: spriteFiles.fish_clown,
    NORMAL: spriteFiles.fish_clown,
    GOLD: spriteFiles.gold_dragonfish,
    GOLDEN: spriteFiles.gold_dragonfish,
    SPECIAL: spriteFiles.special_armor_fish,
    BOSS: spriteFiles.boss_ocean_kraken,
    JACKPOT: spriteFiles.legend_rainbow_fish,
    LEGENDARY: spriteFiles.legend_rainbow_dragon
  };

  function resolveSpritePath(target) {
    const combined = `${target?.spriteKey || ''} ${target?.targetCode || ''} ${target?.name || ''}`.toLowerCase();
    for (const [key, path] of Object.entries(spriteFiles)) if (combined.includes(key)) return path;
    if (combined.includes('clown')) return spriteFiles.fish_clown;
    if (combined.includes('puffer') || combined.includes('nóc')) return spriteFiles.fish_puffer;
    if (combined.includes('jelly') || combined.includes('sứa')) return spriteFiles.fish_jelly;
    if (combined.includes('lobster') || combined.includes('tôm')) return spriteFiles.fish_lobster;
    if (combined.includes('turtle') || combined.includes('rùa')) return combined.includes('special') ? spriteFiles.special_fortune_turtle : spriteFiles.fish_turtle;
    if (combined.includes('angel') || combined.includes('thiên')) return spriteFiles.fish_angel;
    if (combined.includes('green') || combined.includes('lá')) return spriteFiles.fish_guppy;
    if (combined.includes('dragon')) return target?.isBoss ? spriteFiles.legend_rainbow_dragon : spriteFiles.gold_dragonfish;
    if (combined.includes('catfish')) return spriteFiles.gold_catfish;
    if (combined.includes('sting')) return spriteFiles.gold_stingray;
    if (combined.includes('armor')) return spriteFiles.special_armor_fish;
    if (combined.includes('purple')) return spriteFiles.special_purple_fin;
    if (combined.includes('squid') || combined.includes('mực') || combined.includes('kraken')) return spriteFiles.boss_ocean_kraken;
    if (combined.includes('crab') || combined.includes('cua')) return spriteFiles.boss_treasure_crab;
    if (combined.includes('rainbow') || combined.includes('ngũ sắc')) return target?.isBoss ? spriteFiles.legend_rainbow_dragon : spriteFiles.legend_rainbow_fish;
    return groupFallback[String(target?.targetGroup || '').toUpperCase()] || groupFallback.COMMON;
  }

  function typeStyle(group, target = {}) {
    const g = String(group || '').toUpperCase();
    const avg = ((Number(target.payoutMinMult || 0) + Number(target.payoutMaxMult || 0)) / 2) || 0;
    const boost = avg >= 160 ? 0.75 : avg >= 80 ? 0.45 : avg >= 40 ? 0.22 : 0;
    if (g === 'BOSS') return { sizeMul: 1.55 + boost, glow: 0xff6b4a, premium: true, alpha: 0.08 };
    if (g === 'JACKPOT' || g === 'LEGENDARY') return { sizeMul: 1.42 + boost, glow: 0xffdf66, premium: true, alpha: 0.06 };
    if (g === 'SPECIAL') return { sizeMul: 1.18 + boost, glow: 0xc585ff, premium: true, alpha: 0.04 };
    if (g === 'GOLD' || g === 'GOLDEN') return { sizeMul: 1.08 + boost, glow: 0xffc95e, premium: avg >= 55, alpha: 0.03 };
    return { sizeMul: 0.82 + boost, glow: 0x8feaff, premium: false, alpha: 0.0 };
  }

  const imageCache = new Map();
  const frameCache = new Map();

  function loadImage(path) {
    if (imageCache.has(path)) return imageCache.get(path);
    const p = new Promise((resolve, reject) => {
      const img = new Image();
      img.onload = () => resolve(img);
      img.onerror = reject;
      img.src = path;
    });
    imageCache.set(path, p);
    return p;
  }

  function createFramesFromImage(PIXI, img, path) {
    if (frameCache.has(path)) return frameCache.get(path);
    const w = img.naturalWidth || img.width || 64;
    const h = img.naturalHeight || img.height || 64;
    const boxW = Math.ceil(w * 1.28);
    const boxH = Math.ceil(h * 1.22);
    const phases = [
      { rotate: -0.04, scaleY: 0.97, offsetY: -2 },
      { rotate: -0.01, scaleY: 1.03, offsetY: 0 },
      { rotate: 0.03, scaleY: 0.98, offsetY: 1 },
      { rotate: 0.01, scaleY: 1.02, offsetY: -1 }
    ];
    const frames = phases.map((phase) => {
      const canvas = document.createElement('canvas');
      canvas.width = boxW;
      canvas.height = boxH;
      const ctx = canvas.getContext('2d');
      ctx.clearRect(0, 0, boxW, boxH);
      ctx.save();
      ctx.translate(boxW / 2, boxH / 2 + phase.offsetY);
      ctx.rotate(phase.rotate);
      ctx.scale(1, phase.scaleY);
      ctx.drawImage(img, -w / 2, -h / 2, w, h);
      ctx.restore();
      return PIXI.Texture.from(canvas);
    });
    frameCache.set(path, frames);
    return frames;
  }

  async function enhanceFishSprite(PIXI, entity, path) {
    try {
      const img = await loadImage(path);
      if (!entity || entity.removed || !entity.container) return;
      const frames = createFramesFromImage(PIXI, img, path);
      if (!frames?.length) return;
      const animated = new PIXI.AnimatedSprite(frames);
      animated.anchor.set(0.5);
      animated.animationSpeed = 0.09 + Math.random() * 0.03;
      animated.play();
      animated.width = entity.sprite.width;
      animated.height = entity.sprite.height;
      animated.scale.set(entity.sprite.scale.x, entity.sprite.scale.y);
      animated.alpha = 1;
      animated.blendMode = 'normal';
      animated.filters = entity.sprite.filters || null;
      const idx = entity.container.getChildIndex(entity.sprite);
      entity.container.removeChild(entity.sprite);
      entity.sprite.destroy();
      entity.container.addChildAt(animated, idx);
      entity.sprite = animated;
      if (entity.shadow && frames[0]) entity.shadow.texture = frames[0];
      if (entity.bodyFallback) entity.bodyFallback.visible = false;
    } catch (_) {
      // keep fallback sprite
    }
  }

  return { spriteFiles, groupFallback, resolveSpritePath, typeStyle, enhanceFishSprite };
}
