// Escape Velocity's two pictures in DFramework Web, drawn as the desktop's EscapeDrawings draws them
// (dframework-escape-core), with Special Relativity's Pen: the planet with the rocket's path after its engines stop,
// and a graph of its height against time with escape velocity marked. Each keeps inside its box at any size.

import type { Pen } from '../relativity/drawings';
import { wrap } from '../relativity/drawings';
import type { Launch } from './escape';
import {
  TEXT, atEscapeVelocityText, curve, distance, escapeCurve, escapes, graphSeconds, highestPoint,
  highestText, pathText, step, tick, timeAxis, timeToTop, timeUnitFor, yourSpeedText,
} from './escape';

const GAP = 6;

/** How far above the surface the path picture reaches, in the planet's radii. */
export const PICTURE_RADII = 3;

// ------------------------------------------------------------------ the path

export function drawPath(pen: Pen, width: number, height: number, at: Launch): void {
  const top = heading(pen, TEXT.PATH_HEADING, width);
  const bottom = caption(pen, pathText(at), width, height) - GAP;
  const plotTop = top + GAP + pen.lineHeight();
  const radiusPx = Math.min((bottom - plotTop) / (PICTURE_RADII + 1), width / 2 - GAP);
  if (radiusPx < 6) {
    return;
  }
  const cx = width / 2;
  const surface = bottom - radiusPx;
  const perRadius = radiusPx;
  const p = at.planet;

  for (let i = 1; i <= PICTURE_RADII; i++) {
    const y = surface - i * perRadius;
    pen.ink('grid');
    pen.line(0, y, width, y, 1, true);
    pen.ink('muted');
    pen.text(distance(i * p.radius), 0, y - 3, false);
  }

  const steps = 48;
  const xs: number[] = [];
  const ys: number[] = [];
  for (let i = 0; i <= steps; i++) {
    const a = Math.PI * i / steps;
    xs.push(cx - Math.cos(a) * radiusPx);
    ys.push(bottom - Math.sin(a) * radiusPx);
  }
  pen.ink('accentFill');
  pen.polygon(xs, ys, true);
  pen.ink('accent');
  pen.polyline(xs, ys, 1.5);
  pen.line(cx - radiusPx, bottom, cx + radiusPx, bottom, 1.5, false);
  pen.ink('text');
  pen.text(p.label, cx - pen.textWidth(p.label, true) / 2, bottom - radiusPx / 3 + pen.ascent() / 2, true);

  const rocketHeight = Math.max(10, Math.min(22, perRadius * 0.6));
  pen.ink('text');
  if (escapes(at)) {
    const end = plotTop;
    pen.line(cx, surface, cx, end + 8, 2, false);
    arrowUp(pen, cx, end);
    rocketUp(pen, cx + 14, end + rocketHeight + 4, rocketHeight);
    pen.ink('text');
    label(pen, TEXT.KEEPS_GOING, cx + 26, end + pen.ascent() + 2, width);
  } else if (at.speed === 0) {
    rocketUp(pen, cx, surface, rocketHeight);
  } else {
    const rise = highestPoint(at) / p.radius * perRadius;
    const offTop = rise > PICTURE_RADII * perRadius;
    const peak = offTop ? plotTop : surface - Math.max(rise, 4);
    const left = cx - 6;
    const right = cx + 6;
    pen.line(left, surface, left, peak + 6, 2, false);
    pen.line(right, peak + 6, right, surface, 2, false);
    const turn = 12;
    const tx: number[] = [];
    const ty: number[] = [];
    for (let i = 0; i <= turn; i++) {
      const a = Math.PI * i / turn;
      tx.push(cx - Math.cos(a) * 6);
      ty.push(peak + 6 - Math.sin(a) * 6);
    }
    if (!offTop) {
      pen.polyline(tx, ty, 2);
    }
    const middle = (surface + peak) / 2;
    if (surface - peak > 30) {
      arrowUp(pen, left, middle - 4);
      arrowDown(pen, right, middle + 4);
    }
    if (offTop) {
      label(pen, TEXT.HIGHER, cx + 16, peak + pen.ascent() + 2, width);
    } else {
      pen.ink('grid');
      pen.line(cx + 10, peak, width, peak, 1, true);
      pen.ink('text');
      rocketUp(pen, cx - 22, Math.min(peak + rocketHeight, surface), rocketHeight);
      label(pen, highestText(at), cx + 14, Math.max(plotTop + pen.ascent(), peak - 4), width);
    }
  }
}

/** A rocket pointing up, its base at (cx, base). */
export function rocketUp(pen: Pen, cx: number, base: number, height: number): void {
  const w = height * 0.36;
  const bodyTop = base - height * 0.72;
  const tip = base - height;
  const bodyX = [cx - w / 2, cx - w / 2, cx, cx + w / 2, cx + w / 2];
  const bodyY = [base, bodyTop, tip, bodyTop, base];
  const leftFinX = [cx - w / 2, cx - w, cx - w / 2];
  const finY = [base - height * 0.3, base, base];
  const rightFinX = [cx + w / 2, cx + w, cx + w / 2];
  for (const fill of [true, false]) {
    pen.ink(fill ? 'accentFill' : 'accent');
    pen.polygon(bodyX, bodyY, fill);
    pen.polygon(leftFinX, finY, fill);
    pen.polygon(rightFinX, finY, fill);
  }
  const window = w * 0.5;
  pen.oval(cx - window / 2, base - height * 0.58, window, window, false);
}

function arrowUp(pen: Pen, x: number, y: number): void {
  pen.ink('text');
  pen.polygon([x, x - 5, x + 5], [y, y + 8, y + 8], true);
}

function arrowDown(pen: Pen, x: number, y: number): void {
  pen.ink('text');
  pen.polygon([x, x - 5, x + 5], [y, y - 8, y - 8], true);
}

function label(pen: Pen, words: string, x: number, baseline: number, width: number): void {
  const w = pen.textWidth(words, false);
  pen.ink('text');
  pen.text(words, Math.max(0, Math.min(x, width - w)), baseline, false);
}

// ------------------------------------------------------------------ the graph

export function drawHeightGraph(pen: Pen, width: number, height: number, at: Launch): void {
  const top = heading(pen, TEXT.GRAPH_HEADING, width);
  const line = pen.lineHeight();

  const keyY = top + GAP + pen.ascent();
  pen.ink('accent');
  pen.line(0, keyY - pen.ascent() / 3, 20, keyY - pen.ascent() / 3, 2.5, false);
  pen.ink('text');
  pen.text(fit(pen, yourSpeedText(at), TEXT.YOUR_SPEED, width - 26), 26, keyY, false);
  const keyY2 = keyY + line;
  pen.ink('text');
  dashed(pen, [0, 20], [keyY2 - pen.ascent() / 3, keyY2 - pen.ascent() / 3], 1.5);
  pen.text(fit(pen, atEscapeVelocityText(at.planet), TEXT.AT_ESCAPE_VELOCITY, width - 26), 26, keyY2, false);

  const span = graphSeconds(at);
  const unit = timeUnitFor(span);
  const yours = curve(at, 240);
  const escape = escapeCurve(at, 240);
  let highest = 0;
  for (const [, h] of yours) {
    highest = Math.max(highest, h);
  }
  if (escapes(at)) {
    highest = Math.max(highest, escape[escape.length - 1][1]);
  }
  const maxKm = Math.max(highest * 1.12, 1) / 1000;
  const yStep = step(maxKm);
  const yMax = Math.ceil(maxKm / yStep) * yStep;
  const xMaxUnits = span / unit.seconds;
  const xStep = step(xMaxUnits);

  const left = pen.textWidth(tick(yMax), false) + GAP;
  const right = width - pen.textWidth(tick(xStep * Math.floor(xMaxUnits / xStep)), false) / 2 - 2;
  // The axis title a line under the key, and the plot far enough below it for the top tick's label.
  const titleY = keyY2 + line;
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
    const words = tick(v);
    pen.text(words, left - GAP - pen.textWidth(words, false), y + pen.ascent() / 2 - 1, false);
  }
  for (let v = 0; v <= xMaxUnits + 1e-9; v += xStep) {
    const x = left + plotWidth * v / xMaxUnits;
    pen.ink('grid');
    pen.line(x, plotTop, x, plotBottom, 1, false);
    pen.ink('muted');
    centred(pen, tick(v), x, plotBottom + pen.ascent() + 2, 0, width);
  }
  pen.ink('muted');
  centred(pen, timeAxis(unit), left + plotWidth / 2, plotBottom + line + pen.ascent() + 2, 0, width);

  const [ex, ey] = toPlot(escape, span, yMax * 1000, left, plotWidth, plotBottom, plotHeight);
  pen.ink('text');
  dashed(pen, ex, ey, 1.5);
  const [yx, yy] = toPlot(yours, span, yMax * 1000, left, plotWidth, plotBottom, plotHeight);
  pen.ink('accent');
  pen.polyline(yx, yy, 2.5);

  if (!escapes(at) && at.speed > 0) {
    const x = left + plotWidth * timeToTop(at) / span;
    const y = plotBottom - plotHeight * highestPoint(at) / (yMax * 1000);
    pen.ink('text');
    pen.oval(x - 4, y - 4, 8, 8, true);
    const mark = highestText(at);
    const w = pen.textWidth(mark, true);
    pen.text(mark, Math.max(left + 2, Math.min(x - w / 2, right - w)), Math.max(plotTop + pen.ascent(), y - 8), true);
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

/** A line through the points, drawn in dashes 6 long with gaps of 4. */
export function dashed(pen: Pen, xs: number[], ys: number[], lineWidth: number): void {
  const on = 6;
  const off = 4;
  let along = 0;
  for (let i = 1; i < xs.length; i++) {
    const x0 = xs[i - 1];
    const y0 = ys[i - 1];
    const dx = xs[i] - x0;
    const dy = ys[i] - y0;
    const length = Math.hypot(dx, dy);
    let done = 0;
    while (done < length) {
      const phase = along % (on + off);
      const piece = Math.min(length - done, phase < on ? on - phase : on + off - phase);
      if (phase < on) {
        const f0 = done / length;
        const f1 = (done + piece) / length;
        pen.line(x0 + dx * f0, y0 + dy * f0, x0 + dx * f1, y0 + dy * f1, lineWidth, false);
      }
      done += piece;
      along += piece;
    }
  }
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

function centred(pen: Pen, words: string, centre: number, baseline: number, from: number, to: number): void {
  const w = pen.textWidth(words, false);
  pen.text(words, Math.max(from, Math.min(centre - w / 2, to - w)), baseline, false);
}

