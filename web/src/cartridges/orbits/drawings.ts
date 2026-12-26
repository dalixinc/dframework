// Orbits' two pictures in DFramework Web, drawn as the desktop's OrbitDrawings draws them (dframework-orbits-core),
// with Special Relativity's Pen: the planet, to scale, with the rocket's path after its engines stop, and a graph of
// its height against time with the circular orbital speed and escape velocity marked. Each keeps inside its box.

import type { Pen } from '../relativity/drawings';
import { wrap } from '../relativity/drawings';
import { dashed } from '../escape/drawings';
import { step, tick, timeAxis, timeUnitFor } from '../escape/escape';
import type { Orbit } from './orbits';
import {
  TEXT, atCircularText, atEscapeText, curve, escapeCurve, farSideText, graphSeconds, highestPoint, kind, lowestPoint,
  path, pathText, period, position, startDistance, timeToLand, yourSpeedText,
} from './orbits';

const GAP = 6;

/** How far from the planet's centre a path that leaves is drawn: 3 times the starting distance. */
export const REACH = 3;
/** The furthest from the planet's centre the path picture shows: 5 times the starting distance. */
export const VIEW = 5;

interface Frame { cx: number; cy: number; scale: number; left: number; top: number; right: number; bottom: number }

const fx = (f: Frame, metres: number) => f.cx + metres * f.scale;
const fy = (f: Frame, metres: number) => f.cy - metres * f.scale;
const inside = (f: Frame, x: number, y: number) => x >= f.left && x <= f.right && y >= f.top && y <= f.bottom;

// ------------------------------------------------------------------ the path

export function drawPath(pen: Pen, width: number, height: number, at: Orbit): void {
  const top = heading(pen, TEXT.PATH_HEADING, width) + GAP;
  const bottom = caption(pen, pathText(at), width, height) - GAP;
  if (bottom - top < 40 || width < 60) {
    return;
  }
  const r0 = startDistance(at);
  const radius = at.planet.radius;
  const points = path(at, 360, REACH * r0);

  const limit = VIEW * r0;
  let minX = -r0;
  let maxX = r0;
  let minY = -r0;
  let maxY = r0;
  for (const [x, y] of points) {
    minX = Math.min(minX, Math.max(-limit, x));
    maxX = Math.max(maxX, Math.min(limit, x));
    minY = Math.min(minY, Math.max(-limit, y));
    maxY = Math.max(maxY, Math.min(limit, y));
  }
  // Room above the start for its label, and going round, under the far side for its.
  const labelRoom = pen.lineHeight() + 4;
  const areaTop = top + labelRoom;
  const farLabel = kind(at) === 'ellipse' || kind(at) === 'lowEllipse';
  const areaBottom = farLabel ? bottom - labelRoom : bottom;
  const scale = Math.min(width / (maxX - minX), (areaBottom - areaTop) / (maxY - minY)) * 0.96;
  const frame: Frame = {
    cx: width / 2 - (minX + maxX) / 2 * scale,
    cy: (areaTop + areaBottom) / 2 + (minY + maxY) / 2 * scale,
    scale, left: 0, top, right: width, bottom,
  };

  const round = 96;
  const circle = (r: number): [number[], number[]] => {
    const xs: number[] = [];
    const ys: number[] = [];
    for (let i = 0; i <= round; i++) {
      const a = 2 * Math.PI * i / round;
      xs.push(fx(frame, r * Math.sin(a)));
      ys.push(fy(frame, r * Math.cos(a)));
    }
    return [xs, ys];
  };
  const [cxs, cys] = circle(r0);
  pen.ink('muted');
  dashed(pen, cxs, cys, 1);

  const [pxs, pys] = circle(radius);
  pen.ink('accentFill');
  pen.polygon(pxs, pys, true);
  pen.ink('accent');
  pen.polyline(pxs, pys, 1.5);
  const name = at.planet.label;
  const radiusPx = radius * scale;
  pen.ink('text');
  if (pen.textWidth(name, true) < 1.6 * radiusPx) {
    pen.text(name, fx(frame, 0) - pen.textWidth(name, true) / 2, fy(frame, 0) + pen.ascent() / 2, true);
  }

  pen.ink('text');
  const end = runs(pen, frame, points, 2);

  const startX = fx(frame, 0);
  const startY = fy(frame, r0);
  const which = kind(at);
  if (which === 'fallsBack') {
    if (points.length > 1 && timeToLand(at) >= 1) {
      const [x, y] = points[points.length - 1];
      const lx = fx(frame, x);
      const ly = fy(frame, y);
      pen.ink('text');
      pen.line(lx - 5, ly - 5, lx + 5, ly + 5, 2, false);
      pen.line(lx - 5, ly + 5, lx + 5, ly - 5, 2, false);
      label(pen, TEXT.LANDS, lx + 8, ly + pen.ascent() / 2, frame);
    }
  } else if (which === 'lowEllipse' || which === 'ellipse') {
    const [x, y] = position(at, which === 'lowEllipse' ? 2 * Math.PI : Math.PI);
    const px = fx(frame, x);
    const py = fy(frame, y);
    if (inside(frame, px, py)) {
      pen.ink('text');
      pen.oval(px - 4, py - 4, 8, 8, true);
      const words = farSideText(at);
      label(pen, words, px - pen.textWidth(words, false) / 2, py + pen.ascent() + 6, frame);
    }
  } else if (end) {
    arrow(pen, end[0], end[1], end[2], end[3]);
    const words = TEXT.LEAVES;
    const w = pen.textWidth(words, false);
    // On the side the path doesn't come from: below it going down, above it going up.
    label(pen, words, end[0] - w, end[3] > 0 ? end[1] + pen.ascent() + 8 : end[1] - 10, frame);
  }

  rocket(pen, startX, startY, Math.max(12, Math.min(22, radiusPx * 0.25)));
  pen.ink('text');
  const stop = TEXT.ENGINES_STOP;
  const w = pen.textWidth(stop, false);
  pen.text(stop, Math.max(0, Math.min(startX - w / 2, width - w)), Math.max(top + pen.ascent(), startY - 14), false);
}

function runs(pen: Pen, frame: Frame, points: [number, number][], lineWidth: number): number[] | null {
  let xs: number[] = [];
  let ys: number[] = [];
  let last: number[] | null = null;
  let px = NaN;
  let py = NaN;
  const flush = () => {
    if (xs.length > 1) {
      pen.polyline(xs, ys, lineWidth);
    }
    xs = [];
    ys = [];
  };
  for (const [mx, my] of points) {
    const x = fx(frame, mx);
    const y = fy(frame, my);
    if (inside(frame, x, y)) {
      xs.push(x);
      ys.push(y);
      if (!Number.isNaN(px)) {
        last = [x, y, x - px, y - py];
      }
    } else {
      flush();
    }
    px = x;
    py = y;
  }
  flush();
  return last;
}

/** A rocket pointing right, its middle at (x, y). */
export function rocket(pen: Pen, x: number, y: number, length: number): void {
  const half = length / 2;
  const body = length * 0.18;
  const bodyX = [x - half, x + half * 0.4, x + half, x + half * 0.4, x - half];
  const bodyY = [y - body, y - body, y, y + body, y + body];
  const finX = [x - half * 0.4, x - half, x - half];
  const upperY = [y - body, y - body * 2.4, y - body];
  const lowerY = [y + body, y + body * 2.4, y + body];
  for (const fill of [true, false]) {
    pen.ink(fill ? 'accentFill' : 'accent');
    pen.polygon(bodyX, bodyY, fill);
    pen.polygon(finX, upperY, fill);
    pen.polygon(finX, lowerY, fill);
  }
  pen.oval(x + half * 0.05 - body / 2, y - body / 2, body, body, false);
}

function arrow(pen: Pen, x: number, y: number, dx: number, dy: number): void {
  const length = Math.hypot(dx, dy);
  if (length === 0) {
    return;
  }
  const ux = dx / length;
  const uy = dy / length;
  pen.ink('text');
  pen.polygon([x + ux * 4, x - ux * 6 - uy * 5, x - ux * 6 + uy * 5],
    [y + uy * 4, y - uy * 6 + ux * 5, y - uy * 6 - ux * 5], true);
}

function label(pen: Pen, words: string, x: number, baseline: number, frame: Frame): void {
  const w = pen.textWidth(words, false);
  pen.ink('text');
  pen.text(words, Math.max(frame.left, Math.min(x, frame.right - w)),
    Math.max(frame.top + pen.ascent(), Math.min(baseline, frame.bottom)), false);
}

// ------------------------------------------------------------------ the graph

export function drawHeightGraph(pen: Pen, width: number, height: number, at: Orbit): void {
  const top = heading(pen, TEXT.GRAPH_HEADING, width);
  const line = pen.lineHeight();

  const keyY = top + GAP + pen.ascent();
  pen.ink('accent');
  pen.line(0, keyY - pen.ascent() / 3, 20, keyY - pen.ascent() / 3, 2.5, false);
  pen.ink('text');
  pen.text(fit(pen, yourSpeedText(at), TEXT.YOUR_SPEED, width - 26), 26, keyY, false);
  const keyY2 = keyY + line;
  pen.ink('muted');
  pen.line(0, keyY2 - pen.ascent() / 3, 20, keyY2 - pen.ascent() / 3, 1.5, true);
  pen.ink('text');
  pen.text(fit(pen, atCircularText(at), TEXT.AT_CIRCULAR, width - 26), 26, keyY2, false);
  const keyY3 = keyY2 + line;
  pen.ink('text');
  dashed(pen, [0, 20], [keyY3 - pen.ascent() / 3, keyY3 - pen.ascent() / 3], 1.5);
  pen.text(fit(pen, atEscapeText(at), TEXT.AT_ESCAPE, width - 26), 26, keyY3, false);

  const span = graphSeconds(at);
  const unit = timeUnitFor(span);
  const yours = curve(at, 360);
  const escape = escapeCurve(at, 360);
  let highest = at.height;
  for (const [, h] of yours) {
    highest = Math.max(highest, h);
  }
  const maxKm = Math.max(highest * 1.12, 1000) / 1000;
  const yStep = step(maxKm);
  const yMax = Math.ceil(maxKm / yStep) * yStep;
  const xMaxUnits = span / unit.seconds;
  const xStep = step(xMaxUnits);

  let widest = 0;
  for (let v = 0; v <= yMax + yStep / 2; v += yStep) {
    widest = Math.max(widest, pen.textWidth(tick(v), false));
  }
  const left = widest + GAP;
  const right = width - pen.textWidth(tick(xStep * Math.floor(xMaxUnits / xStep)), false) / 2 - 2;
  const titleY = keyY3 + line;
  const plotTop = titleY + pen.ascent();
  const plotBottom = height - 2 * line - 2;
  if (plotBottom - plotTop < 30 || right - left < 60) {
    return;
  }
  const plotWidth = right - left;
  const plotHeight = plotBottom - plotTop;

  pen.ink('muted');
  pen.text(TEXT.HEIGHT_AXIS, 0, titleY, false);
  for (let v = 0; v <= yMax + yStep / 2; v += yStep) {
    const y = plotBottom - plotHeight * v / yMax;
    pen.ink('grid');
    pen.line(left, y, right, y, 1, false);
    pen.ink('muted');
    const label = tick(v);
    pen.text(label, left - GAP - pen.textWidth(label, false), y + pen.ascent() / 2 - 1, false);
  }
  for (let v = 0; v <= xMaxUnits + 1e-9; v += xStep) {
    const x = left + plotWidth * v / xMaxUnits;
    pen.ink('grid');
    pen.line(x, plotTop, x, plotBottom, 1, false);
    pen.ink('muted');
    centred(pen, tick(v), x, plotBottom + pen.ascent() + 2, width);
  }
  pen.ink('muted');
  centred(pen, timeAxis(unit), left + plotWidth / 2, plotBottom + line + pen.ascent() + 2, width);

  const maxMetres = yMax * 1000;
  const circleY = plotBottom - plotHeight * at.height / maxMetres;
  pen.ink('muted');
  pen.line(left, circleY, right, circleY, 1.5, true);
  const [ex, ey] = toPlot(escape, span, maxMetres, left, plotWidth, plotBottom, plotHeight);
  pen.ink('text');
  dashed(pen, ex, ey, 1.5);
  const [yx, yy] = toPlot(yours, span, maxMetres, left, plotWidth, plotBottom, plotHeight);
  pen.ink('accent');
  pen.polyline(yx, yy, 2.5);

  const which = kind(at);
  if (which === 'ellipse' || which === 'lowEllipse') {
    const x = left + plotWidth * (period(at) / 2) / span;
    const far = which === 'ellipse' ? highestPoint(at) : lowestPoint(at);
    const y = plotBottom - plotHeight * far / maxMetres;
    pen.ink('text');
    pen.oval(x - 4, y - 4, 8, 8, true);
    if (which === 'ellipse') {
      // Above the top of the curve. A dip has no room for words beside it: the path picture names it.
      const mark = farSideText(at);
      const w = pen.textWidth(mark, true);
      pen.text(mark, Math.max(left + 2, Math.min(x - w / 2, right - w)), Math.max(plotTop + pen.ascent(), y - 8), true);
    }
  }
}

function toPlot(points: [number, number][], span: number, maxMetres: number, left: number, width: number,
  bottom: number, height: number): [number[], number[]] {
  const kept: [number, number][] = [];
  let before: [number, number] | null = null;
  for (const p of points) {
    if (p[1] > maxMetres) {
      if (before) {
        const f = (maxMetres - before[1]) / (p[1] - before[1]);
        kept.push([before[0] + f * (p[0] - before[0]), maxMetres]);
      }
      break;
    }
    kept.push(p);
    before = p;
  }
  return [kept.map(([t]) => left + width * t / span), kept.map(([, h]) => bottom - height * h / maxMetres)];
}

// ------------------------------------------------------------------ words

function heading(pen: Pen, words: string, width: number): number {
  pen.ink('text');
  const lines = wrap(pen, words, width);
  lines.forEach((l, i) => pen.text(l, 0, i * pen.lineHeight() + pen.ascent(), true));
  return lines.length * pen.lineHeight();
}

function caption(pen: Pen, words: string, width: number, height: number): number {
  const lines = wrap(pen, words, width);
  const start = height - lines.length * pen.lineHeight();
  pen.ink('text');
  lines.forEach((l, i) => pen.text(l, 0, start + i * pen.lineHeight() + pen.ascent(), false));
  return start;
}

const fit = (pen: Pen, words: string, shorter: string, width: number) =>
  (pen.textWidth(words, false) <= width ? words : shorter);

function centred(pen: Pen, words: string, centre: number, baseline: number, to: number): void {
  const w = pen.textWidth(words, false);
  pen.text(words, Math.max(0, Math.min(centre - w / 2, to - w)), baseline, false);
}
