// General Relativity's pictures in DFramework Web, ported line for line from the desktop's GravityDrawings, so both
// draw the same: two for each part, the first on the left and the second on the right.

import type { Ink, Pen } from '../relativity/drawings';
import { wrap } from '../relativity/drawings';
import { step, tick } from '../escape/escape';
import type { Body, Lift, Place } from './gravity';
import {
  CLOSEST, DROP_HEIGHT, FURTHEST, MAX_HEIGHT, SATNAV_HEIGHT, TEXT, atTheEdge, ballHeight, body, clocksCaption,
  curvedCaption, curvedHeading, dropTime, highClock, microsecondsADay, microsecondsNumber, outsideCaption,
  outsideHeading, sunBendArcseconds,
} from './gravity';

const GAP = 6;
/** How deep the Moon's dip is drawn, as a share of the deepest, the Sun's. */
export const SHALLOWEST = 0.2;
/** Where the moving object crosses the grid, in front of the mass. */
export const PATH_OFFSET = -0.42;

export function drawLeft(pen: Pen, width: number, height: number, place: Place): void {
  switch (place.part) {
    case 'EQUIVALENCE': outside(pen, width, height, place.lift); break;
    case 'CURVED_SPACETIME': grid(pen, width, height, null); break;
    case 'LIGHT_BENDING': ray(pen, width, height, place.closest); break;
    case 'TIME_DILATION': clocks(pen, width, height, place.height); break;
  }
}

export function drawRight(pen: Pen, width: number, height: number, place: Place): void {
  switch (place.part) {
    case 'EQUIVALENCE': inside(pen, width, height); break;
    case 'CURVED_SPACETIME': grid(pen, width, height, body(place.body)); break;
    case 'LIGHT_BENDING': bendGraph(pen, width, height, place.closest); break;
    case 'TIME_DILATION': gainGraph(pen, width, height, place.height); break;
  }
}

// ------------------------------------------------------------------ 1. the lift

function outside(pen: Pen, width: number, height: number, lift: Lift): void {
  const top = heading(pen, outsideHeading(lift), width) + GAP;
  const bottom = caption(pen, outsideCaption(lift), width, height) - GAP;
  const room = bottom - top;
  if (room < 60 || width < 80) {
    return;
  }
  const liftH = Math.min(room * 0.55, width * 0.5);
  const liftW = liftH * 0.7;
  const cx = width / 2;
  let liftTop: number;
  if (lift === 'ON_EARTH') {
    const groundY = bottom - Math.max(pen.lineHeight() + 8, room * 0.22);
    liftTop = groundY - liftH;
    const r = width * 2.2;
    const dome = arc(cx, groundY + r, r, width, bottom);
    pen.ink('accentFill');
    pen.polygon(dome[0], dome[1], true);
    pen.ink('accent');
    pen.polyline(dome[0].slice(0, -2), dome[1].slice(0, -2), 1.5);
    pen.ink('text');
    centred(pen, TEXT.EARTH, cx, Math.min(bottom - 2, groundY + 4 + pen.ascent()
      + (bottom - groundY - pen.lineHeight()) / 2), width);
    arrowLabel(pen, cx + liftW / 2 + 16, liftTop + liftH * 0.2, liftTop + liftH * 0.8, TEXT.GRAVITY_PULLS, width);
  } else {
    pen.ink('muted');
    for (let i = 0; i < 26; i++) {
      const x = 2 + ((i * 73.13) % 1) * (width - 4);
      const y = top + 2 + ((i * 41.71 + 0.37) % 1) * (room - 4);
      pen.oval(x - 1.2, y - 1.2, 2.4, 2.4, true);
    }
    const engineH = liftH * 0.22;
    const flameH = Math.min(liftH * 0.3, room - liftH - engineH - 4);
    liftTop = top + (room - liftH - engineH - Math.max(0, flameH)) / 2;
    const engineTop = liftTop + liftH;
    pen.ink('text');
    pen.polygon([cx - liftW * 0.3, cx + liftW * 0.3, cx + liftW * 0.42, cx - liftW * 0.42],
      [engineTop, engineTop, engineTop + engineH, engineTop + engineH], true);
    if (flameH > 4) {
      pen.ink('accent');
      pen.polygon([cx - liftW * 0.34, cx + liftW * 0.34, cx],
        [engineTop + engineH, engineTop + engineH, engineTop + engineH + flameH], true);
    }
    arrowLabel(pen, cx + liftW / 2 + 16, liftTop + liftH * 0.8, liftTop + liftH * 0.2, TEXT.ROCKET_PUSHES, width);
  }
  pen.ink('text');
  pen.polygon([cx - liftW / 2, cx + liftW / 2, cx + liftW / 2, cx - liftW / 2],
    [liftTop, liftTop, liftTop + liftH, liftTop + liftH], false);
  figure(pen, cx - liftW * 0.15, liftTop + liftH, liftH * 0.6);
  pen.ink('muted');
  centred(pen, TEXT.LIFT, cx, liftTop + pen.ascent() + 3, width);
}

function inside(pen: Pen, width: number, height: number): void {
  const top = heading(pen, TEXT.INSIDE_HEADING, width) + GAP;
  const bottom = caption(pen, TEXT.INSIDE_CAPTION, width, height) - GAP;
  const room = bottom - top;
  if (room < 60 || width < 80) {
    return;
  }
  const liftH = room;
  const liftW = Math.min(width, liftH * 1.3);
  const left = (width - liftW) / 2;
  const floor = top + liftH;
  pen.ink('text');
  pen.polygon([left, left + liftW, left + liftW, left], [top, top, floor, floor], false);
  pen.line(left, floor, left + liftW, floor, 2.5, false);

  const metre = liftH / 2.5;
  const personX = left + liftW * 0.3;
  const person = Math.min(1.75 * metre, liftH - 4);
  figure(pen, personX, floor, person);
  const handY = floor - DROP_HEIGHT * metre;
  const ballX = personX + person * 0.32;
  const ball = Math.max(4, Math.min(12, metre * 0.12));
  pen.ink('text');
  pen.line(personX, handY, ballX - ball / 2, handY, 2, false);
  const marks = Math.floor(dropTime() * 10);
  for (let i = 0; i <= marks + 1; i++) {
    const t = Math.min(i / 10, dropTime());
    const y = floor - ballHeight(t) * metre - ball / 2;
    const last = i === marks + 1;
    pen.ink(last ? 'accent' : 'muted');
    pen.oval(ballX - ball / 2, y - ball / 2, ball, ball, last);
  }
  pen.ink('muted');
  const labelX = ballX + ball;
  if (labelX + pen.textWidth(TEXT.LET_GO, false) < left + liftW - 2) {
    pen.text(TEXT.LET_GO, labelX + 4, handY + pen.ascent() / 2 - 1, false);
    const floorWords = `${TEXT.FLOOR}, ${dropTime().toFixed(2)} seconds`;
    if (labelX + 4 + pen.textWidth(floorWords, false) < left + liftW - 2) {
      pen.text(floorWords, labelX + 4, floor - 6, false);
    }
  }
}

function figure(pen: Pen, x: number, floor: number, tall: number): void {
  const head = tall * 0.14;
  pen.ink('text');
  pen.oval(x - head / 2, floor - tall, head, head, false);
  const neck = floor - tall + head;
  const hip = floor - tall * 0.48;
  pen.line(x, neck, x, hip, 2, false);
  pen.line(x, hip, x - tall * 0.12, floor, 2, false);
  pen.line(x, hip, x + tall * 0.12, floor, 2, false);
  pen.line(x, neck + tall * 0.1, x - tall * 0.14, neck + tall * 0.32, 2, false);
}

function arrowLabel(pen: Pen, x: number, fromY: number, toY: number, words: string, width: number): void {
  pen.ink('accent');
  pen.line(x, fromY, x, toY, 2.5, false);
  const dir = Math.sign(toY - fromY);
  pen.polygon([x - 6, x + 6, x], [toY - dir * 9, toY - dir * 9, toY + dir * 2], true);
  pen.ink('text');
  const lines = wrap(pen, words, Math.max(10, width - x - 10));
  const y = (fromY + toY) / 2 - (lines.length - 1) * pen.lineHeight() / 2 + pen.ascent() / 2;
  if (width - x - 10 >= pen.textWidth('Gravity', false)) {
    lines.forEach((l, i) => pen.text(l, x + 10, y + i * pen.lineHeight(), false));
  }
}

// ------------------------------------------------------------------ 2. curved spacetime

/** How deep a body's dip is drawn, from SHALLOWEST for the Moon to 1 for the Sun, by its mass. */
export function depth(b: Body): number {
  const low = Math.log10(body('MOON').mass);
  const high = Math.log10(body('SUN').mass);
  return SHALLOWEST + (1 - SHALLOWEST) * (Math.log10(b.mass) - low) / (high - low);
}

export function dip(x: number, z: number, d: number): number {
  const s = 0.2;
  const edge = 1 / Math.sqrt(2 + s * s);
  const here = 1 / Math.sqrt(x * x + z * z + s * s);
  return d * Math.max(0, here - edge) / (1 / s - edge);
}

export function objectPath(d: number): [number, number][] {
  const points: [number, number][] = [];
  let x = -1;
  let z = PATH_OFFSET;
  let vx = 1;
  let vz = 0;
  const pull = 0.17 * d;
  const dt = 0.002;
  points.push([x, z]);
  for (let i = 0; i < 4000 && Math.abs(x) <= 1 && Math.abs(z) <= 1; i++) {
    const r2 = x * x + z * z + 0.02;
    const r3 = r2 * Math.sqrt(r2);
    vx -= pull * x / r3 * dt;
    vz -= pull * z / r3 * dt;
    x += vx * dt;
    z += vz * dt;
    if (i % 10 === 9) {
      points.push([x, z]);
    }
  }
  return points;
}

function grid(pen: Pen, width: number, height: number, b: Body | null): void {
  const top = heading(pen, b ? curvedHeading(b) : TEXT.FLAT_HEADING, width) + GAP;
  const bottom = caption(pen, b ? curvedCaption(b) : TEXT.FLAT_CAPTION, width, height) - GAP;
  const room = bottom - top;
  if (room < 60 || width < 80) {
    return;
  }
  const d = b ? depth(b) : 0;
  const sx = (gx: number, gz: number) => width / 2 + gx * width * 0.42 + gz * width * 0.06;
  const sy = (gz: number, down: number) => top + room * 0.36 - gz * room * 0.3 + down * room * 0.6;
  const lines = 10;
  const samples = 40;
  pen.ink('muted');
  for (let i = 0; i <= lines; i++) {
    const fixedAt = -1 + 2 * i / lines;
    const ax: number[] = [];
    const ay: number[] = [];
    const bx: number[] = [];
    const by: number[] = [];
    for (let j = 0; j <= samples; j++) {
      const run = -1 + 2 * j / samples;
      ax.push(sx(run, fixedAt));
      ay.push(sy(fixedAt, dip(run, fixedAt, d)));
      bx.push(sx(fixedAt, run));
      by.push(sy(run, dip(fixedAt, run, d)));
    }
    pen.polyline(ax, ay, 1);
    pen.polyline(bx, by, 1);
  }
  if (b) {
    const size = 8 + 18 * d;
    const mx = sx(0, 0);
    const my = sy(0, d);
    pen.ink('accentFill');
    pen.oval(mx - size / 2, my - size, size, size, true);
    pen.ink('accent');
    pen.oval(mx - size / 2, my - size, size, size, false);
  }
  const path = objectPath(d);
  const px: number[] = [];
  const py: number[] = [];
  for (const [x0, z0] of path) {
    const cx = Math.max(-1, Math.min(1, x0));
    const cz = Math.max(-1, Math.min(1, z0));
    px.push(sx(cx, cz));
    py.push(sy(cz, dip(cx, cz, d)));
  }
  pen.ink('accent');
  pen.polyline(px, py, 2.5);
  const n = px.length;
  if (n >= 2) {
    arrow(pen, px[n - 1], py[n - 1], px[n - 1] - px[n - 2], py[n - 1] - py[n - 2]);
    pen.ink('text');
    pen.oval(px[0] - 4, py[0] - 4, 8, 8, true);
  }
}

// ------------------------------------------------------------------ 3. light bending

function ray(pen: Pen, width: number, height: number, closest: number): void {
  const top = heading(pen, TEXT.RAY_HEADING, width) + GAP;
  const bottom = caption(pen, TEXT.RAY_CAPTION, width, height) - GAP;
  const room = bottom - top;
  const line = pen.lineHeight();
  if (room < 80 || width < 120) {
    return;
  }
  // The light passes at the same height whatever the distance, with room above for where the star appears and
  // below for its ends, which bend down most when it passes closest. The Sun is below it, as far as chosen, and
  // small enough that 10 of its radii, and its name under it, still fit.
  const passY = top + 2 * line + 0.3 * (room - 2 * line);
  const sunR = Math.max(3, Math.min(width * 0.08, (bottom - line - 2 - passY) / (FURTHEST + 1)));
  const sunX = width * 0.5;
  const sunY = passY + closest * sunR;
  const starX = 8;
  const earthX = width - 10;
  const above = passY - top - 2 * line;
  const below = bottom - 2 * line - 8 - passY;
  // The most that fits, at the Sun's edge, then less in proportion further out, as the real bend is.
  const slope = Math.max(0, Math.min(0.22, Math.min(above, below) / Math.max(earthX - sunX, sunX - starX))) / closest;
  const c = sunR * 1.2;
  const n = 80;
  const xs: number[] = [];
  const ys: number[] = [];
  for (let i = 0; i <= n; i++) {
    const x = starX + (earthX - starX) * i / n;
    xs.push(x);
    ys.push(passY + slope * (Math.sqrt((x - sunX) * (x - sunX) + c * c) - c));
  }
  const starY = ys[0];
  const earthY = ys[n];
  const arriving = (ys[n] - ys[n - 1]) / (xs[n] - xs[n - 1]);
  const seenY = earthY - arriving * (earthX - starX);

  pen.ink('accentFill');
  pen.oval(sunX - sunR, sunY - sunR, 2 * sunR, 2 * sunR, true);
  pen.ink('accent');
  pen.oval(sunX - sunR, sunY - sunR, 2 * sunR, 2 * sunR, false);
  pen.ink('text');
  centred(pen, TEXT.THE_SUN, sunX, Math.min(bottom, sunY + sunR + pen.ascent() + 2), width);

  pen.ink('muted');
  pen.line(earthX, earthY, starX, seenY, 1.5, true);
  pen.ink('accent');
  pen.polyline(xs, ys, 2.5);
  arrow(pen, xs[n], ys[n], xs[n] - xs[n - 1], ys[n] - ys[n - 1]);

  star(pen, starX, starY, 'text', true);
  star(pen, starX, seenY, 'muted', false);
  pen.ink('text');
  if (Math.abs(starY - seenY) >= line) {
    pen.text(fit(pen, TEXT.TRUE_STAR, width - starX - 10), starX + 8, starY + pen.ascent() + 4, false);
    pen.ink('muted');
    pen.text(fit(pen, TEXT.SEEN_STAR, width - starX - 10), starX + 8, seenY - 6, false);
  }
  pen.ink('text');
  pen.oval(earthX - 5, earthY - 5, 10, 10, true);
  pen.text(TEXT.EARTH, earthX - pen.textWidth(TEXT.EARTH, false), earthY + pen.ascent() + 7, false);
}

const fit = (pen: Pen, words: string, width: number) => (pen.textWidth(words, false) <= width ? words : '');

function star(pen: Pen, x: number, y: number, ink: Ink, fill: boolean): void {
  pen.ink(ink);
  const r = 5;
  const xs: number[] = [];
  const ys: number[] = [];
  for (let i = 0; i < 10; i++) {
    const a = Math.PI / 2 + i * Math.PI / 5;
    const rr = i % 2 === 0 ? r : r * 0.45;
    xs.push(x + rr * Math.cos(a));
    ys.push(y - rr * Math.sin(a));
  }
  pen.polygon(xs, ys, fill);
}

function bendGraph(pen: Pen, width: number, height: number, closest: number): void {
  const top = heading(pen, TEXT.BEND_HEADING, width) + GAP;
  const axes = drawAxes(pen, width, height, top, TEXT.BEND_AXIS, TEXT.CLOSEST_AXIS, 0, 2, 0.5, 0, FURTHEST, 1, true);
  if (!axes) {
    return;
  }
  const n = 180;
  const xs: number[] = [];
  const ys: number[] = [];
  for (let i = 0; i <= n; i++) {
    const b = CLOSEST + (FURTHEST - CLOSEST) * i / n;
    xs.push(axes.x(b));
    ys.push(axes.y(sunBendArcseconds(b)));
  }
  pen.ink('accent');
  pen.polyline(xs, ys, 2.5);
  const edge = atTheEdge();
  pen.ink('muted');
  const ex = xs[0] + 8;
  // Only when the mark is away from the edge: near it, the mark's own number says the same.
  if (closest >= 2 && ex + pen.textWidth(edge, false) <= axes.right) {
    pen.text(edge, ex, ys[0] + pen.ascent() / 2, false);
  }
  const x = axes.x(closest);
  const y = axes.y(sunBendArcseconds(closest));
  pen.ink('text');
  pen.oval(x - 4.5, y - 4.5, 9, 9, true);
  mark(pen, sunBendArcseconds(closest).toFixed(2), x, y, axes);
}

// ------------------------------------------------------------------ 4. clocks and gravity

function clocks(pen: Pen, width: number, height: number, metres: number): void {
  const top = heading(pen, TEXT.CLOCKS_HEADING, width) + GAP;
  const bottom = caption(pen, clocksCaption(metres), width, height) - GAP;
  const room = bottom - top;
  const line = pen.lineHeight();
  if (room < 80 || width < 100) {
    return;
  }
  const clock = Math.max(10, Math.min(28, room * 0.14));
  const groundY = bottom - Math.max(line + 6, room * 0.16);
  const cx = width * 0.3;
  const r = width * 2.2;
  const dome = arc(width / 2, groundY + r, r, width, bottom);
  pen.ink('accentFill');
  pen.polygon(dome[0], dome[1], true);
  pen.ink('accent');
  pen.polyline(dome[0].slice(0, -2), dome[1].slice(0, -2), 1.5);
  pen.ink('text');
  centred(pen, TEXT.EARTH, width / 2, Math.min(bottom - 2, groundY + (bottom - groundY) / 2 + pen.ascent() / 2 + 2),
    width);

  const most = Math.max(40_000_000, metres);
  const highest = groundY - clock - (top + clock + line);
  const up = metres <= 0 ? 0 : highest * Math.sqrt(metres / most);
  const lowY = groundY - clock;
  const highY = lowY - Math.max(up, metres > 0 ? 2 * clock + 4 : 0);
  if (metres > 0) {
    pen.ink('muted');
    pen.line(cx, lowY - clock, cx, highY + clock, 1.5, true);
    face(pen, cx, highY, clock);
    label(pen, highClock(metres), cx + clock + 8, highY, width);
  }
  face(pen, cx, lowY, clock);
  label(pen, metres > 0 ? TEXT.SURFACE_CLOCK : TEXT.AT_SURFACE, cx + clock + 8, lowY, width);
}

function face(pen: Pen, x: number, y: number, r: number): void {
  pen.ink('accentFill');
  pen.oval(x - r, y - r, 2 * r, 2 * r, true);
  pen.ink('text');
  pen.oval(x - r, y - r, 2 * r, 2 * r, false);
  for (let i = 0; i < 12; i++) {
    const a = i * Math.PI / 6;
    pen.line(x + Math.sin(a) * r * 0.82, y - Math.cos(a) * r * 0.82, x + Math.sin(a) * r * 0.95,
      y - Math.cos(a) * r * 0.95, 1, false);
  }
  const hour = (10 + 10 / 60) * Math.PI / 6;
  const minute = 10 * Math.PI / 30;
  pen.line(x, y, x + Math.sin(hour) * r * 0.5, y - Math.cos(hour) * r * 0.5, 2, false);
  pen.line(x, y, x + Math.sin(minute) * r * 0.78, y - Math.cos(minute) * r * 0.78, 1.5, false);
}

function label(pen: Pen, words: string, x: number, y: number, width: number): void {
  pen.ink('text');
  const lines = wrap(pen, words, Math.max(10, width - x));
  const start = y - (lines.length - 1) * pen.lineHeight() / 2 + pen.ascent() / 2 - 1;
  lines.forEach((l, i) => {
    if (pen.textWidth(l, false) <= width - x) {
      pen.text(l, x, start + i * pen.lineHeight(), false);
    }
  });
}

export function gainGraphKilometres(metres: number): number {
  const km = Math.max(40_000, metres / 1000 * 1.1);
  const s = step(km);
  return Math.min(MAX_HEIGHT / 1000, Math.ceil(km / s) * s);
}

function gainGraph(pen: Pen, width: number, height: number, metres: number): void {
  const top = heading(pen, TEXT.GAIN_HEADING, width) + GAP;
  const xMax = gainGraphKilometres(metres);
  const xStep = step(xMax);
  const most = microsecondsADay(xMax * 1000) * 1.1;
  const yStep = step(most);
  const yMax = Math.ceil(most / yStep) * yStep;
  const axes = drawAxes(pen, width, height, top, TEXT.GAIN_AXIS, TEXT.HEIGHT_AXIS, 0, yMax, yStep, 0, xMax, xStep,
    false);
  if (!axes) {
    return;
  }
  const sx = axes.x(SATNAV_HEIGHT / 1000);
  pen.ink('muted');
  pen.line(sx, axes.top, sx, axes.bottom, 1.5, true);
  const w = pen.textWidth(TEXT.SATNAV, false);
  if (w + 6 <= axes.right - axes.left) {
    pen.text(TEXT.SATNAV, Math.min(sx + 4, axes.right - w), axes.top + pen.ascent(), false);
  }
  const n = 180;
  const xs: number[] = [];
  const ys: number[] = [];
  for (let i = 0; i <= n; i++) {
    const km = xMax * i / n;
    xs.push(axes.x(km));
    ys.push(axes.y(microsecondsADay(km * 1000)));
  }
  pen.ink('accent');
  pen.polyline(xs, ys, 2.5);
  const x = axes.x(metres / 1000);
  const y = axes.y(microsecondsADay(metres));
  pen.ink('text');
  pen.oval(x - 4.5, y - 4.5, 9, 9, true);
  mark(pen, microsecondsNumber(microsecondsADay(metres)), x, y, axes);
}

// ------------------------------------------------------------------ shared pieces

interface Axes { left: number; top: number; right: number; bottom: number; x(v: number): number; y(v: number): number }

function drawAxes(pen: Pen, width: number, height: number, top: number, yTitle: string, xTitle: string,
  yFrom: number, yMax: number, yStep: number, xFrom: number, xMax: number, xStep: number, fromOne: boolean,
): Axes | null {
  const line = pen.lineHeight();
  let widest = 0;
  for (let v = yFrom; v <= yMax + yStep / 2; v += yStep) {
    widest = Math.max(widest, pen.textWidth(tick(v), false));
  }
  const left = widest + GAP;
  const right = width - pen.textWidth(tick(xMax), false) / 2 - 2;
  const titleY = top + pen.ascent();
  const plotTop = titleY + line * 0.6;
  const plotBottom = height - 2 * line - 2;
  if (plotBottom - plotTop < 30 || right - left < 60) {
    return null;
  }
  const from = fromOne ? CLOSEST : xFrom;
  const axes: Axes = {
    left, top: plotTop, right, bottom: plotBottom,
    x: (v) => left + (right - left) * (v - from) / (xMax - from),
    y: (v) => plotBottom - (plotBottom - plotTop) * v / yMax,
  };
  pen.ink('muted');
  pen.text(fitOr(pen, yTitle, width), 0, titleY, false);
  for (let v = yFrom; v <= yMax + yStep / 2; v += yStep) {
    const y = axes.y(v);
    pen.ink('grid');
    pen.line(left, y, right, y, 1, false);
    pen.ink('muted');
    const t = tick(v);
    pen.text(t, left - GAP - pen.textWidth(t, false), y + pen.ascent() / 2 - 1, false);
  }
  for (let v = from; v <= xMax + 1e-9; v += xStep) {
    const x = axes.x(v);
    pen.ink('grid');
    pen.line(x, plotTop, x, plotBottom, 1, false);
    pen.ink('muted');
    centred(pen, tick(v), x, plotBottom + pen.ascent() + 2, width);
  }
  pen.ink('muted');
  centred(pen, fitOr(pen, xTitle, width), left + (right - left) / 2, plotBottom + line + pen.ascent() + 2, width);
  return axes;
}

function fitOr(pen: Pen, words: string, width: number): string {
  if (pen.textWidth(words, false) <= width) {
    return words;
  }
  const comma = words.indexOf(',');
  return comma > 0 && pen.textWidth(words.slice(0, comma), false) <= width ? words.slice(0, comma) : '';
}

function mark(pen: Pen, value: string, x: number, y: number, axes: Axes): void {
  const w = pen.textWidth(value, true);
  const tx = x + 8 + w <= axes.right ? x + 8 : x - 8 - w;
  const ty = Math.max(axes.top + pen.ascent(), y - 8);
  pen.ink('text');
  pen.text(value, Math.max(axes.left + 2, tx), ty, true);
}

function arc(cx: number, cy: number, r: number, width: number, bottom: number): [number[], number[]] {
  const n = 48;
  const xs: number[] = [];
  const ys: number[] = [];
  for (let i = 0; i <= n; i++) {
    const x = width * i / n;
    const dx = x - cx;
    xs.push(x);
    ys.push(Math.min(bottom, cy - Math.sqrt(Math.max(0, r * r - dx * dx))));
  }
  xs.push(width, 0);
  ys.push(bottom, bottom);
  return [xs, ys];
}

function arrow(pen: Pen, x: number, y: number, dx: number, dy: number): void {
  const length = Math.hypot(dx, dy);
  if (length === 0) {
    return;
  }
  const ux = dx / length;
  const uy = dy / length;
  const size = 9;
  pen.polygon([x, x - ux * size - uy * size * 0.5, x - ux * size + uy * size * 0.5],
    [y, y - uy * size + ux * size * 0.5, y - uy * size - ux * size * 0.5], true);
}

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

function centred(pen: Pen, text: string, centre: number, baseline: number, to: number): void {
  const w = pen.textWidth(text, false);
  pen.text(text, Math.max(0, Math.min(centre - w / 2, to - w)), baseline, false);
}

