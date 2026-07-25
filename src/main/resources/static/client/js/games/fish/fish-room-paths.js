export function randomRange(min, max) { return min + Math.random() * (max - min); }
export function clamp(v, min, max) { return Math.min(max, Math.max(min, v)); }

function normalizedServerPoint(target, baseW, baseH) {
  const x = Number(target?.x);
  const y = Number(target?.y);
  if (!Number.isFinite(x) || !Number.isFinite(y)) return null;
  return { x, y };
}

export function pickStageEdge(target, baseW, baseH) {
  const server = normalizedServerPoint(target, baseW, baseH);
  if (server) {
    if (server.x < 0) return { x: -150, y: clamp(server.y, 55, baseH - 55) };
    if (server.x > baseW) return { x: baseW + 150, y: clamp(server.y, 55, baseH - 55) };
    if (server.y < 0) return { x: clamp(server.x, 70, baseW - 70), y: -130 };
    if (server.y > baseH) return { x: clamp(server.x, 70, baseW - 70), y: baseH + 130 };
  }

  const heading = Number(target?.heading || 0);
  const vx = Math.cos(heading);
  const vy = Math.sin(heading);
  if (Math.abs(vy) > Math.abs(vx) * 1.12) {
    return vy >= 0
      ? { x: randomRange(80, baseW - 80), y: -130 }
      : { x: randomRange(80, baseW - 80), y: baseH + 130 };
  }
  return vx >= 0
    ? { x: -150, y: randomRange(65, baseH - 90) }
    : { x: baseW + 150, y: randomRange(65, baseH - 90) };
}

export function pickOppositeEdge(start, baseW, baseH) {
  if (start.x < 0) return { x: baseW + 150, y: randomRange(60, baseH - 80) };
  if (start.x > baseW) return { x: -150, y: randomRange(60, baseH - 80) };
  if (start.y < 0) return { x: randomRange(80, baseW - 80), y: baseH + 140 };
  return { x: randomRange(80, baseW - 80), y: -140 };
}

export function makeFishPath(target, baseW, baseH) {
  const start = pickStageEdge(target, baseW, baseH);
  const end = pickOppositeEdge(start, baseW, baseH);
  const pathType = String(target?.pathType || '').toUpperCase();
  const arcBoost = pathType === 'ARC' ? randomRange(120, 230) : randomRange(30, 110);
  const horizontal = start.x < 0 || start.x > baseW;

  let c1 = {
    x: start.x + (end.x - start.x) * .31 + randomRange(-190, 190),
    y: start.y + (end.y - start.y) * .31 + randomRange(-140, 140)
  };
  let c2 = {
    x: start.x + (end.x - start.x) * .68 + randomRange(-190, 190),
    y: start.y + (end.y - start.y) * .68 + randomRange(-140, 140)
  };

  if (pathType === 'ARC') {
    if (horizontal) {
      const sign = Math.random() < .5 ? -1 : 1;
      c1.y += arcBoost * sign;
      c2.y -= arcBoost * sign * .75;
    } else {
      const sign = Math.random() < .5 ? -1 : 1;
      c1.x += arcBoost * sign;
      c2.x -= arcBoost * sign * .75;
    }
  }

  c1 = { x: clamp(c1.x, -260, baseW + 260), y: clamp(c1.y, -220, baseH + 220) };
  c2 = { x: clamp(c2.x, -260, baseW + 260), y: clamp(c2.y, -220, baseH + 220) };
  const speed = Number(target?.speed || 8);
  const duration = clamp(18 - speed * .28 + randomRange(-2.4, 3.2), 8, 24);
  return {
    start,
    c1,
    c2,
    end,
    wiggle: pathType === 'ARC' ? randomRange(18, 34) : randomRange(8, 22),
    duration
  };
}

export function bezier(p0, p1, p2, p3, t) {
  const nt = 1 - t;
  return {
    x: nt ** 3 * p0.x + 3 * nt ** 2 * t * p1.x + 3 * nt * t ** 2 * p2.x + t ** 3 * p3.x,
    y: nt ** 3 * p0.y + 3 * nt ** 2 * t * p1.y + 3 * nt * t ** 2 * p2.y + t ** 3 * p3.y
  };
}

export function bezierTangent(p0, p1, p2, p3, t) {
  const nt = 1 - t;
  return {
    x: 3 * nt ** 2 * (p1.x - p0.x) + 6 * nt * t * (p2.x - p1.x) + 3 * t ** 2 * (p3.x - p2.x),
    y: 3 * nt ** 2 * (p1.y - p0.y) + 6 * nt * t * (p2.y - p1.y) + 3 * t ** 2 * (p3.y - p2.y)
  };
}
