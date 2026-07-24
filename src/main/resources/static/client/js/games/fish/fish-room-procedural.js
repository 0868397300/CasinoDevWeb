const PALETTES = {
  BOSS_RUBY: [0xff334e, 0xff9c45, 0xffe07a, 0x7b112e],
  LEGEND_GOLD: [0xffd447, 0xff7b28, 0xfff3a3, 0x8d3e12],
  SPECIAL_VIOLET: [0xa866ff, 0xff58c8, 0x6cecff, 0x361a75],
  GOLDEN: [0xffd83d, 0xff8b27, 0xfff2a1, 0x86510f],
  REEF_BLUE: [0x35cfff, 0x236cf3, 0x9ff8ff, 0x153b86],
  CORAL_ORANGE: [0xff7650, 0xffc342, 0xfff0a8, 0x8a2d28],
  LEAF_GREEN: [0x47d67b, 0x16a98e, 0xc5ff9d, 0x176b55],
  PEARL_PINK: [0xff78ba, 0xb95cff, 0xffd0ef, 0x6f2c7f]
};

function paletteFor(target) {
  return PALETTES[target.paletteKey] || PALETTES.REEF_BLUE;
}

function styleKey(target) {
  return String(target.animationStyle || 'FISH').toUpperCase();
}

function fillStroke(graphics, fill, stroke = 0xffffff, strokeAlpha = .35, width = 2) {
  graphics.fill({ color: fill, alpha: 1 });
  graphics.stroke({ color: stroke, width, alpha: strokeAlpha });
  return graphics;
}

function addScaleMarks(PIXI, parent, color, count = 4, startX = -15, step = 12) {
  for (let i = 0; i < count; i++) {
    const mark = new PIXI.Graphics();
    mark.arc(startX + i * step, 0, 10, -1.0, 1.0).stroke({ color, width: 1.4, alpha: .42 });
    parent.addChild(mark);
  }
}

function buildStandardFish(PIXI, root, target, p, scale) {
  const body = new PIXI.Graphics();
  body.ellipse(0, 0, 54 * scale, 27 * scale);
  fillStroke(body, p[0], p[2], .45, 2.2);

  const belly = new PIXI.Graphics();
  belly.ellipse(9 * scale, 8 * scale, 34 * scale, 13 * scale).fill({ color: p[2], alpha: .22 });

  const tail = new PIXI.Container();
  tail.x = -49 * scale;
  const tailShape = new PIXI.Graphics();
  tailShape.poly([
    0, 0,
    -34 * scale, -24 * scale,
    -28 * scale, 0,
    -34 * scale, 24 * scale
  ]);
  fillStroke(tailShape, p[1], p[2], .42, 1.8);
  tail.addChild(tailShape);

  const dorsal = new PIXI.Graphics();
  dorsal.poly([-16 * scale, -21 * scale, 1 * scale, -43 * scale, 18 * scale, -20 * scale]);
  dorsal.fill({ color: p[1], alpha: .88 }).stroke({ color: p[2], width: 1.4, alpha: .4 });

  const fin = new PIXI.Container();
  fin.x = 3 * scale;
  fin.y = 10 * scale;
  const finShape = new PIXI.Graphics();
  finShape.poly([0, 0, -18 * scale, 24 * scale, 18 * scale, 10 * scale]);
  finShape.fill({ color: p[1], alpha: .72 }).stroke({ color: p[2], width: 1.2, alpha: .34 });
  fin.addChild(finShape);

  const eyeWhite = new PIXI.Graphics();
  eyeWhite.circle(31 * scale, -7 * scale, 6.2 * scale).fill({ color: 0xffffff, alpha: .96 });
  const pupil = new PIXI.Graphics();
  pupil.circle(33 * scale, -7 * scale, 2.8 * scale).fill({ color: 0x031627, alpha: 1 });
  const eyeShine = new PIXI.Graphics();
  eyeShine.circle(34 * scale, -8.5 * scale, 1 * scale).fill({ color: 0xffffff, alpha: .95 });

  const mouth = new PIXI.Graphics();
  mouth.arc(49 * scale, 4 * scale, 6 * scale, 2.7, 3.75).stroke({ color: p[3], width: 1.6, alpha: .7 });
  const gill = new PIXI.Graphics();
  gill.arc(22 * scale, 2 * scale, 13 * scale, -1.2, 1.2).stroke({ color: p[3], width: 1.4, alpha: .38 });

  root.addChild(tail, dorsal, body, belly, fin, eyeWhite, pupil, eyeShine, mouth, gill);
  addScaleMarks(PIXI, root, p[2], target.isBoss ? 6 : 4, -22 * scale, 11 * scale);
  return { body, tail, fins: [fin, dorsal], tentacles: [], segments: [], eye: eyeWhite, pupil };
}

function buildPuffer(PIXI, root, target, p, scale) {
  const body = new PIXI.Graphics();
  body.circle(0, 0, 36 * scale);
  fillStroke(body, p[0], p[2], .48, 2.2);
  for (let i = 0; i < 16; i++) {
    const a = (Math.PI * 2 * i) / 16;
    const spike = new PIXI.Graphics();
    spike.poly([
      Math.cos(a) * 30 * scale, Math.sin(a) * 30 * scale,
      Math.cos(a - .12) * 48 * scale, Math.sin(a - .12) * 48 * scale,
      Math.cos(a + .12) * 48 * scale, Math.sin(a + .12) * 48 * scale
    ]).fill({ color: p[1], alpha: .78 });
    root.addChild(spike);
  }
  const tail = new PIXI.Container();
  tail.x = -31 * scale;
  const shape = new PIXI.Graphics();
  shape.poly([0, 0, -26 * scale, -18 * scale, -22 * scale, 0, -26 * scale, 18 * scale])
    .fill({ color: p[1], alpha: .9 });
  tail.addChild(shape);
  const eye = new PIXI.Graphics();
  eye.circle(18 * scale, -8 * scale, 6 * scale).fill({ color: 0xffffff });
  const pupil = new PIXI.Graphics();
  pupil.circle(20 * scale, -8 * scale, 3 * scale).fill({ color: 0x071725 });
  root.addChild(tail, body, eye, pupil);
  return { body, tail, fins: [], tentacles: [], segments: [], eye, pupil };
}

function buildTurtle(PIXI, root, target, p, scale) {
  const shell = new PIXI.Graphics();
  shell.ellipse(-4 * scale, 0, 47 * scale, 31 * scale);
  fillStroke(shell, p[0], p[2], .48, 2.2);
  const shellInner = new PIXI.Graphics();
  shellInner.ellipse(-5 * scale, 0, 35 * scale, 23 * scale).fill({ color: p[3], alpha: .24 });
  for (let i = 0; i < 5; i++) {
    const ring = new PIXI.Graphics();
    ring.poly([
      (-22 + i * 10) * scale, -7 * scale,
      (-17 + i * 10) * scale, -16 * scale,
      (-8 + i * 10) * scale, -7 * scale,
      (-12 + i * 10) * scale, 5 * scale
    ]).stroke({ color: p[2], width: 1.2, alpha: .38 });
    root.addChild(ring);
  }
  const head = new PIXI.Graphics();
  head.ellipse(43 * scale, -1 * scale, 17 * scale, 14 * scale);
  fillStroke(head, p[1], p[2], .4, 1.8);
  const eye = new PIXI.Graphics();
  eye.circle(49 * scale, -6 * scale, 3.6 * scale).fill({ color: 0xffffff });
  const pupil = new PIXI.Graphics();
  pupil.circle(50 * scale, -6 * scale, 1.7 * scale).fill({ color: 0x071725 });
  const tail = new PIXI.Container();
  tail.x = -48 * scale;
  const tailShape = new PIXI.Graphics();
  tailShape.poly([0, 0, -19 * scale, -8 * scale, -17 * scale, 8 * scale]).fill({ color: p[1], alpha: .9 });
  tail.addChild(tailShape);
  const fins = [];
  [[-15, -22, -.35], [15, -22, .2], [-14, 23, .35], [16, 23, -.2]].forEach(([x, y, rot], idx) => {
    const fin = new PIXI.Container();
    fin.x = x * scale; fin.y = y * scale; fin.rotation = rot;
    const shape = new PIXI.Graphics();
    shape.ellipse(0, 0, (idx < 2 ? 22 : 18) * scale, 8 * scale).fill({ color: p[1], alpha: .82 });
    fin.addChild(shape); fins.push(fin); root.addChild(fin);
  });
  root.addChild(tail, shell, shellInner, head, eye, pupil);
  return { body: shell, tail, fins, tentacles: [], segments: [], eye, pupil };
}

function buildJelly(PIXI, root, target, p, scale) {
  const bell = new PIXI.Graphics();
  bell.moveTo(-34 * scale, 8 * scale)
    .bezierCurveTo(-34 * scale, -30 * scale, 34 * scale, -30 * scale, 34 * scale, 8 * scale)
    .quadraticCurveTo(18 * scale, 25 * scale, 0, 12 * scale)
    .quadraticCurveTo(-18 * scale, 25 * scale, -34 * scale, 8 * scale)
    .closePath();
  fillStroke(bell, p[0], p[2], .5, 2.2);
  const core = new PIXI.Graphics();
  core.ellipse(0, -4 * scale, 20 * scale, 12 * scale).fill({ color: p[2], alpha: .26 });
  const tentacles = [];
  for (let i = 0; i < 7; i++) {
    const t = new PIXI.Graphics();
    t.moveTo((-25 + i * 8.2) * scale, 11 * scale)
      .bezierCurveTo((-35 + i * 9) * scale, 28 * scale, (-16 + i * 7) * scale, 42 * scale, (-24 + i * 8) * scale, 58 * scale)
      .stroke({ color: i % 2 ? p[1] : p[2], width: (i % 2 ? 2.2 : 1.5) * scale, alpha: .72 });
    tentacles.push(t); root.addChild(t);
  }
  const eye = new PIXI.Graphics();
  eye.circle(11 * scale, -5 * scale, 4 * scale).fill({ color: 0xffffff, alpha: .9 });
  const pupil = new PIXI.Graphics();
  pupil.circle(12 * scale, -5 * scale, 1.8 * scale).fill({ color: 0x071725 });
  root.addChild(bell, core, eye, pupil);
  return { body: bell, tail: null, fins: [], tentacles, segments: [], eye, pupil };
}

function buildSquid(PIXI, root, target, p, scale) {
  const mantle = new PIXI.Graphics();
  mantle.moveTo(42 * scale, 0)
    .bezierCurveTo(20 * scale, -32 * scale, -28 * scale, -30 * scale, -35 * scale, 0)
    .bezierCurveTo(-28 * scale, 30 * scale, 20 * scale, 32 * scale, 42 * scale, 0)
    .closePath();
  fillStroke(mantle, p[0], p[2], .44, 2.1);
  const fins = [];
  [-1, 1].forEach((sign) => {
    const fin = new PIXI.Container();
    const shape = new PIXI.Graphics();
    shape.poly([-16 * scale, sign * 20 * scale, -38 * scale, sign * 38 * scale, 2 * scale, sign * 25 * scale])
      .fill({ color: p[1], alpha: .72 });
    fin.addChild(shape); fins.push(fin); root.addChild(fin);
  });
  const tentacles = [];
  for (let i = 0; i < 6; i++) {
    const t = new PIXI.Graphics();
    const y = (-17 + i * 6.8) * scale;
    t.moveTo(-31 * scale, y)
      .bezierCurveTo(-50 * scale, y - 4 * scale, -61 * scale, y + 8 * scale, -76 * scale, y + (i % 2 ? 8 : -8) * scale)
      .stroke({ color: i % 2 ? p[1] : p[2], width: 2.6 * scale, alpha: .82 });
    tentacles.push(t); root.addChild(t);
  }
  const eye = new PIXI.Graphics();
  eye.ellipse(17 * scale, -8 * scale, 7 * scale, 5 * scale).fill({ color: 0xffffff });
  const pupil = new PIXI.Graphics();
  pupil.ellipse(19 * scale, -8 * scale, 2.4 * scale, 3.7 * scale).fill({ color: 0x071725 });
  root.addChild(mantle, eye, pupil);
  return { body: mantle, tail: null, fins, tentacles, segments: [], eye, pupil };
}

function buildRay(PIXI, root, target, p, scale) {
  const body = new PIXI.Graphics();
  body.moveTo(48 * scale, 0)
    .quadraticCurveTo(2, -42 * scale, -50 * scale, -3 * scale)
    .quadraticCurveTo(0, 42 * scale, 48 * scale, 0)
    .closePath();
  fillStroke(body, p[0], p[2], .45, 2.0);
  const tail = new PIXI.Container();
  tail.x = -47 * scale;
  const line = new PIXI.Graphics();
  line.moveTo(0, 0).bezierCurveTo(-35 * scale, 4 * scale, -55 * scale, -9 * scale, -82 * scale, 3 * scale)
    .stroke({ color: p[1], width: 4 * scale, alpha: .85 });
  tail.addChild(line);
  const eye = new PIXI.Graphics();
  eye.circle(19 * scale, -9 * scale, 3.5 * scale).fill({ color: 0xffffff });
  const pupil = new PIXI.Graphics();
  pupil.circle(20 * scale, -9 * scale, 1.5 * scale).fill({ color: 0x071725 });
  root.addChild(tail, body, eye, pupil);
  return { body, tail, fins: [body], tentacles: [], segments: [], eye, pupil };
}

function buildCrustacean(PIXI, root, target, p, scale) {
  const body = new PIXI.Graphics();
  body.ellipse(0, 0, 39 * scale, 24 * scale);
  fillStroke(body, p[0], p[2], .44, 2.1);
  const segments = [];
  for (let i = 0; i < 4; i++) {
    const seg = new PIXI.Graphics();
    seg.arc((-18 + i * 12) * scale, 0, 15 * scale, -1.0, 1.0)
      .stroke({ color: p[2], width: 1.6, alpha: .45 });
    segments.push(seg); root.addChild(seg);
  }
  const fins = [];
  [-1, 1].forEach((sign) => {
    const claw = new PIXI.Container();
    claw.x = 30 * scale; claw.y = sign * 17 * scale;
    const arm = new PIXI.Graphics();
    arm.moveTo(0, 0).lineTo(20 * scale, sign * 10 * scale).stroke({ color: p[1], width: 6 * scale, alpha: .95 });
    const pinch = new PIXI.Graphics();
    pinch.arc(26 * scale, sign * 12 * scale, 10 * scale, sign > 0 ? 2.7 : -2.7, sign > 0 ? 5.6 : -5.6)
      .stroke({ color: p[1], width: 5 * scale, alpha: .95 });
    claw.addChild(arm, pinch); fins.push(claw); root.addChild(claw);
  });
  for (let i = 0; i < 4; i++) {
    [-1, 1].forEach((sign) => {
      const leg = new PIXI.Graphics();
      leg.moveTo((-18 + i * 11) * scale, sign * 14 * scale)
        .lineTo((-25 + i * 12) * scale, sign * 29 * scale)
        .stroke({ color: p[1], width: 3 * scale, alpha: .82 });
      root.addChild(leg); fins.push(leg);
    });
  }
  const eye = new PIXI.Graphics();
  eye.circle(22 * scale, -10 * scale, 4.2 * scale).fill({ color: 0xffffff });
  const pupil = new PIXI.Graphics();
  pupil.circle(23 * scale, -10 * scale, 1.8 * scale).fill({ color: 0x071725 });
  root.addChild(body, eye, pupil);
  return { body, tail: null, fins, tentacles: [], segments, eye, pupil };
}

function buildDragon(PIXI, root, target, p, scale) {
  const segments = [];
  for (let i = 0; i < 7; i++) {
    const seg = new PIXI.Container();
    seg.x = (30 - i * 14) * scale;
    const circle = new PIXI.Graphics();
    circle.ellipse(0, 0, (21 - i * 1.25) * scale, (16 - i * .8) * scale);
    fillStroke(circle, i % 2 ? p[1] : p[0], p[2], .32, 1.4);
    const crest = new PIXI.Graphics();
    crest.poly([0, -13 * scale, -7 * scale, -26 * scale, 8 * scale, -15 * scale]).fill({ color: p[2], alpha: .72 });
    seg.addChild(circle, crest); root.addChild(seg); segments.push(seg);
  }
  const head = new PIXI.Graphics();
  head.ellipse(43 * scale, 0, 25 * scale, 19 * scale);
  fillStroke(head, p[0], p[2], .48, 2.2);
  const horn1 = new PIXI.Graphics();
  horn1.poly([33 * scale, -15 * scale, 24 * scale, -34 * scale, 43 * scale, -18 * scale]).fill({ color: p[2], alpha: .9 });
  const horn2 = new PIXI.Graphics();
  horn2.poly([48 * scale, -15 * scale, 55 * scale, -31 * scale, 58 * scale, -13 * scale]).fill({ color: p[2], alpha: .9 });
  const eye = new PIXI.Graphics();
  eye.circle(50 * scale, -6 * scale, 4.5 * scale).fill({ color: 0xffffff });
  const pupil = new PIXI.Graphics();
  pupil.ellipse(52 * scale, -6 * scale, 1.5 * scale, 3 * scale).fill({ color: 0x071725 });
  const tail = segments[segments.length - 1];
  root.addChild(head, horn1, horn2, eye, pupil);
  return { body: head, tail, fins: [], tentacles: [], segments, eye, pupil };
}

export function createProceduralFish(PIXI, target, style = {}) {
  const palette = paletteFor(target);
  const root = new PIXI.Container();
  const visual = new PIXI.Container();
  root.addChild(visual);

  const sizeMul = Number(style.sizeMul || 1) * Number(target.size || 1);
  const scale = Math.max(.55, Math.min(target.isBoss ? 1.45 : 1.18, sizeMul * .72));

  const aura = new PIXI.Graphics();
  aura.ellipse(0, 0, 65 * scale, 31 * scale).fill({ color: Number(style.glow || palette[2]), alpha: target.isBoss ? .18 : .085 });
  aura.blendMode = 'add';
  root.addChildAt(aura, 0);

  const shadow = new PIXI.Graphics();
  shadow.ellipse(-7 * scale, 13 * scale, 53 * scale, 16 * scale).fill({ color: 0x00121f, alpha: .20 });
  root.addChildAt(shadow, 1);

  const type = styleKey(target);
  let parts;
  if (type === 'TURTLE') parts = buildTurtle(PIXI, visual, target, palette, scale);
  else if (type === 'JELLY') parts = buildJelly(PIXI, visual, target, palette, scale);
  else if (type === 'SQUID') parts = buildSquid(PIXI, visual, target, palette, scale);
  else if (type === 'RAY') parts = buildRay(PIXI, visual, target, palette, scale);
  else if (type === 'CRUSTACEAN') parts = buildCrustacean(PIXI, visual, target, palette, scale);
  else if (type === 'DRAGON') parts = buildDragon(PIXI, visual, target, palette, scale);
  else if (type === 'PUFFER') parts = buildPuffer(PIXI, visual, target, palette, scale);
  else parts = buildStandardFish(PIXI, visual, target, palette, scale);

  const label = new PIXI.Text({
    text: target.rewardLabel || '',
    style: {
      fontFamily: 'Arial, sans-serif',
      fontSize: Math.round(12 * Math.max(.82, scale)),
      fontWeight: '900',
      fill: 0xffef92,
      stroke: { color: 0x02101e, width: 4 },
      align: 'center'
    }
  });
  label.anchor.set(.5);
  label.y = 42 * scale;
  root.addChild(label);

  return {
    root,
    visual,
    aura,
    shadow,
    label,
    scale,
    palette,
    type,
    ...parts
  };
}

export function animateProceduralFish(entity, timeSeconds, tangent, frozen = false) {
  const p = entity.procedural;
  if (!p) return;
  const seed = Number(entity.target?.seed || entity.wobbleSeed || 0);
  const speed = entity.target?.isBoss ? 4.4 : 7.8;
  const phase = timeSeconds * speed + seed;
  const swim = Math.sin(phase);
  const flap = Math.sin(phase * 1.17 + .7);
  p.visual.scale.x = 1;
  p.visual.scale.y = 1 + (frozen ? 0 : Math.sin(phase * .5) * .018);
  p.visual.skew.y = frozen ? 0 : swim * .018;
  p.aura.scale.set(1 + Math.sin(timeSeconds * 3 + seed) * .055);
  p.aura.alpha = (entity.target?.isBoss ? .22 : .10) + Math.sin(timeSeconds * 2.4 + seed) * .025;

  if (p.tail && !p.tail.destroyed) {
    p.tail.rotation = frozen ? 0 : swim * (p.type === 'DRAGON' ? .22 : .42);
    p.tail.scale.y = 1 + Math.abs(swim) * .08;
  }
  (p.fins || []).forEach((fin, i) => {
    if (!fin || fin.destroyed) return;
    fin.rotation += frozen ? 0 : Math.sin(phase * .84 + i * 1.3) * .012;
  });
  (p.tentacles || []).forEach((tentacle, i) => {
    if (!tentacle || tentacle.destroyed) return;
    tentacle.skew.x = frozen ? 0 : Math.sin(phase * .55 + i * .72) * .14;
    tentacle.scale.y = 1 + (frozen ? 0 : Math.sin(phase * .46 + i) * .08);
  });
  (p.segments || []).forEach((segment, i) => {
    if (!segment || segment.destroyed) return;
    segment.y = frozen ? 0 : Math.sin(phase * .52 - i * .58) * (2.2 + i * .25) * p.scale;
    segment.rotation = frozen ? 0 : Math.sin(phase * .58 - i * .5) * .07;
  });

  if (p.eye && p.pupil) {
    const blink = Math.sin(timeSeconds * .72 + seed * .31) > .986 ? .12 : 1;
    p.eye.scale.y = blink;
    p.pupil.scale.y = blink;
  }
}
