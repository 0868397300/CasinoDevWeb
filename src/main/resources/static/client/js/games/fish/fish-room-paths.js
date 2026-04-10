export function randomRange(min, max) { return min + Math.random() * (max - min); }
export function clamp(v, min, max) { return Math.min(max, Math.max(min, v)); }

export function pickStageEdge(direction, pathType, baseW, baseH) {
  const vertical = String(pathType || '').toUpperCase() === 'VERTICAL';
  const edges = vertical
    ? [{ x: randomRange(80, baseW - 80), y: -120 }, { x: randomRange(80, baseW - 80), y: baseH + 120 }]
    : direction >= 0
      ? [{ x: -150, y: randomRange(70, baseH - 220) }, { x: baseW + 150, y: randomRange(70, baseH - 220) }]
      : [{ x: baseW + 150, y: randomRange(70, baseH - 220) }, { x: -150, y: randomRange(70, baseH - 220) }];
  return edges[0];
}

export function pickOppositeEdge(start, baseW, baseH) {
  if (start.x < 0) return { x: baseW + 150, y: randomRange(60, baseH - 240) };
  if (start.x > baseW) return { x: -150, y: randomRange(60, baseH - 240) };
  if (start.y < 0) return { x: randomRange(80, baseW - 80), y: baseH + 140 };
  return { x: randomRange(80, baseW - 80), y: -140 };
}

export function makeFishPath(target, baseW, baseH) {
  const start = pickStageEdge(Number(target.direction || 1), target.pathType, baseW, baseH);
  const end = pickOppositeEdge(start, baseW, baseH);
  const cx1 = clamp((start.x + end.x) * 0.35 + randomRange(-260, 260), -220, baseW + 220);
  const cy1 = clamp((start.y + end.y) * 0.35 + randomRange(-180, 180), -180, baseH + 180);
  const cx2 = clamp((start.x + end.x) * 0.65 + randomRange(-260, 260), -220, baseW + 220);
  const cy2 = clamp((start.y + end.y) * 0.65 + randomRange(-180, 180), -180, baseH + 180);
  if ((target.pathType || '').toUpperCase() === 'VERTICAL') return { start, c1: { x: cx1, y: cy1 }, c2: { x: cx2, y: cy2 }, end, wiggle: 10 + Math.random() * 20 };
  if ((target.pathType || '').toUpperCase() === 'ARC') return { start, c1: { x: cx1, y: cy1 - 120 }, c2: { x: cx2, y: cy2 + 120 }, end, wiggle: 18 + Math.random() * 24 };
  return { start, c1: { x: cx1, y: cy1 }, c2: { x: cx2, y: cy2 }, end, wiggle: 10 + Math.random() * 18 };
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
