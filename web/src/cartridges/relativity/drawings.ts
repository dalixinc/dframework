// Special Relativity's four pictures in DFramework Web, drawn as the desktop's Drawings draws them
// (dframework-relativity-core): the rocket at rest beside the same rocket moving, the two clocks, and the two
// graphs. Each is drawn with a Pen into a box from (0, 0) to (width, height), keeps inside it, and says what it
// shows in words underneath. canvasPen draws on a <canvas>; the tests use a pen that records.

import type { Relativity } from './relativity';
import { TEXT, curve, fraction, lengthRatio, lengthText, markText, secondsText, timeRatio, timeText } from './relativity';

export type Ink = 'text' | 'muted' | 'grid' | 'accent' | 'accentFill';

export interface Pen {
  ink(ink: Ink): void;
  line(x1: number, y1: number, x2: number, y2: number, width: number, dashed: boolean): void;
  polyline(xs: number[], ys: number[], width: number): void;
  polygon(xs: number[], ys: number[], fill: boolean): void;
  oval(x: number, y: number, width: number, height: number, fill: boolean): void;
  /** Text with its baseline at y. */
  text(text: string, x: number, y: number, bold: boolean): void;
  textWidth(text: string, bold: boolean): number;
  lineHeight(): number;
  ascent(): number;
}

const GAP = 6;

// ------------------------------------------------------------------ length

export function drawLength(pen: Pen, width: number, height: number, at: Relativity): void {
  const top = heading(pen, TEXT.LENGTH_HEADING, width);
  const bottom = caption(pen, lengthText(at), width, height);
  const line = pen.lineHeight();
  const rocketHeight = Math.max(8, Math.min(40, (bottom - top - 2 * line - 3 * GAP) / 2));
  const full = Math.max(20, width - 2 * GAP);
  const x = GAP;

  let y = top + GAP;
  pen.ink('muted');
  pen.text(TEXT.AT_REST, x, y + pen.ascent(), false);
  const restTop = y + line;
  rocket(pen, x, restTop, full, rocketHeight);

  y = restTop + rocketHeight + GAP;
  pen.ink('muted');
  pen.text(TEXT.MOVING, x, y + pen.ascent(), false);
  arrow(pen, width, y + pen.ascent());
  const movingTop = y + line;
  rocket(pen, x, movingTop, full * lengthRatio(at), rocketHeight);

  pen.ink('grid');
  pen.line(x, restTop, x, movingTop + rocketHeight, 1, true);
  pen.line(x + full, restTop, x + full, movingTop + rocketHeight, 1, true);
}

function arrow(pen: Pen, width: number, baseline: number): void {
  const words = TEXT.DIRECTION;
  const arrowLength = 24;
  const wordsWidth = pen.textWidth(words, false);
  const start = width - GAP - arrowLength - GAP - wordsWidth;
  if (start < pen.textWidth(TEXT.MOVING, false) + 3 * GAP) {
    return;
  }
  pen.ink('muted');
  pen.text(words, start, baseline, false);
  const y = baseline - pen.ascent() / 3;
  const from = start + wordsWidth + GAP;
  const to = from + arrowLength;
  pen.line(from, y, to, y, 1.5, false);
  pen.polygon([to, to - 6, to - 6], [y, y - 4, y + 4], true);
}

export function rocket(pen: Pen, x: number, y: number, length: number, height: number): void {
  const bodyEnd = x + length * 0.78;
  const nose = x + length;
  const middle = y + height / 2;
  const finLength = length * 0.16;
  const outlineX = [x, bodyEnd, nose, bodyEnd, x];
  const outlineY = [y + height * 0.2, y + height * 0.2, middle, y + height * 0.8, y + height * 0.8];
  const topFinX = [x, x + finLength, x];
  const topFinY = [y, y + height * 0.2, y + height * 0.2];
  const bottomFinY = [y + height, y + height * 0.8, y + height * 0.8];
  for (const fill of [true, false]) {
    pen.ink(fill ? 'accentFill' : 'accent');
    pen.polygon(outlineX, outlineY, fill);
    pen.polygon(topFinX, topFinY, fill);
    pen.polygon(topFinX, bottomFinY, fill);
  }
  const window = height * 0.3;
  const windowLength = Math.max(1, Math.min(window, length * 0.08));
  pen.oval(x + length * 0.6 - windowLength / 2, middle - window / 2, windowLength, window, false);
}

// ------------------------------------------------------------------ time

export function drawClocks(pen: Pen, width: number, height: number, at: Relativity, restSeconds: number): void {
  const top = heading(pen, TEXT.TIME_HEADING, width);
  const bottom = caption(pen, timeText(at), width, height);
  const line = pen.lineHeight();
  const half = width / 2;
  const radius = Math.max(6, Math.min((half - 2 * GAP) / 2, (bottom - top - 2 * line - 3 * GAP) / 2));
  const centreY = top + GAP + radius;
  const movingSeconds = restSeconds * timeRatio(at);
  clock(pen, half / 2, centreY, radius, restSeconds);
  clock(pen, half + half / 2, centreY, radius, movingSeconds);
  const labelY = centreY + radius + GAP + pen.ascent();
  pen.ink('muted');
  centred(pen, TEXT.CLOCK_AT_REST, half / 2, labelY, 0, half);
  centred(pen, TEXT.MOVING_CLOCK, half + half / 2, labelY, half, width);
  pen.ink('text');
  centred(pen, secondsText(restSeconds), half / 2, labelY + line, 0, half);
  centred(pen, secondsText(movingSeconds), half + half / 2, labelY + line, half, width);
}

function clock(pen: Pen, cx: number, cy: number, r: number, seconds: number): void {
  pen.ink('accentFill');
  pen.oval(cx - r, cy - r, 2 * r, 2 * r, true);
  pen.ink('accent');
  pen.oval(cx - r, cy - r, 2 * r, 2 * r, false);
  pen.ink('muted');
  for (let i = 0; i < 12; i++) {
    const a = (i * 30 * Math.PI) / 180;
    const inner = i % 3 === 0 ? 0.78 : 0.86;
    pen.line(cx + Math.sin(a) * r * inner, cy - Math.cos(a) * r * inner, cx + Math.sin(a) * r * 0.95,
      cy - Math.cos(a) * r * 0.95, 1, false);
  }
  const a = (((seconds % 60) * 6) * Math.PI) / 180;
  pen.ink('text');
  pen.line(cx, cy, cx + Math.sin(a) * r * 0.8, cy - Math.cos(a) * r * 0.8, 2, false);
  pen.oval(cx - 2.5, cy - 2.5, 5, 5, true);
}

// ------------------------------------------------------------------ graphs

export const drawLengthGraph = (pen: Pen, width: number, height: number, at: Relativity) =>
  graph(pen, width, height, TEXT.LENGTH_GRAPH, at);
export const drawTimeGraph = (pen: Pen, width: number, height: number, at: Relativity) =>
  graph(pen, width, height, TEXT.TIME_GRAPH, at);

function graph(pen: Pen, width: number, height: number, title: string, at: Relativity): void {
  const top = heading(pen, title, width);
  const line = pen.lineHeight();
  const left = pen.textWidth('100%', false) + GAP;
  const right = width - pen.textWidth('1.0', false) / 2 - 2;
  const plotTop = top + GAP + pen.ascent() / 2;
  const plotBottom = height - 2 * line - 2;
  if (plotBottom - plotTop < 20 || right - left < 40) {
    return;
  }
  const plotWidth = right - left;
  const plotHeight = plotBottom - plotTop;

  for (let i = 0; i <= 4; i++) {
    const y = plotBottom - (plotHeight * i) / 4;
    pen.ink('grid');
    pen.line(left, y, right, y, 1, false);
    pen.ink('muted');
    const label = `${i * 25}%`;
    pen.text(label, left - GAP - pen.textWidth(label, false), y + pen.ascent() / 2 - 1, false);
  }
  for (let i = 0; i <= 5; i++) {
    const x = left + (plotWidth * i) / 5;
    pen.ink('grid');
    pen.line(x, plotTop, x, plotBottom, 1, false);
    pen.ink('muted');
    centred(pen, fraction(i / 5), x, plotBottom + pen.ascent() + 2, 0, width);
  }
  pen.ink('muted');
  centred(pen, TEXT.GRAPH_SPEED_AXIS, left + plotWidth / 2, plotBottom + line + pen.ascent() + 2, 0, width);

  const points = curve(160);
  pen.ink('accent');
  pen.polyline(points.map(([s]) => left + s * plotWidth), points.map(([, r]) => plotBottom - r * plotHeight), 2);

  const markX = left + at.speed * plotWidth;
  const markY = plotBottom - lengthRatio(at) * plotHeight;
  pen.ink('text');
  pen.line(markX, plotTop, markX, plotBottom, 1, true);
  pen.oval(markX - 4, markY - 4, 8, 8, true);
  const mark = markText(at);
  const markWidth = pen.textWidth(mark, true);
  // The curve falls from left to right, so the words go above and to the right of the dot, or below and to the left.
  const toTheRight = markX + 8 + markWidth <= right;
  const textX = toTheRight ? markX + 8 : markX - 8 - markWidth;
  let textY = toTheRight ? markY - 8 : markY + 8 + pen.ascent();
  textY = Math.max(plotTop + pen.ascent(), Math.min(textY, plotBottom - 4));
  pen.text(mark, Math.max(0, textX), textY, true);
}

// ------------------------------------------------------------------ words

function heading(pen: Pen, words: string, width: number): number {
  pen.ink('text');
  const lines = wrap(pen, words, width, true);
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

function centred(pen: Pen, words: string, centre: number, baseline: number, from: number, to: number): void {
  const w = pen.textWidth(words, false);
  pen.text(words, Math.max(from, Math.min(centre - w / 2, to - w)), baseline, false);
}

/** Text broken into lines no wider than width, at spaces; a word wider than that has a line of its own. */
export function wrap(pen: Pen, words: string, width: number, bold = false): string[] {
  const lines: string[] = [];
  let line = '';
  for (const word of words.split(' ')) {
    const tried = line === '' ? word : `${line} ${word}`;
    if (pen.textWidth(tried, bold) <= width || line === '') {
      line = tried;
    } else {
      lines.push(line);
      line = word;
    }
  }
  if (line !== '') {
    lines.push(line);
  }
  return lines;
}

// ------------------------------------------------------------------ a canvas

/** The colours a picture uses, from the page's theme. */
export interface Colours { text: string; muted: string; grid: string; accent: string; accentFill: string }

/** A Pen over a canvas's 2D context, in the page's font and the theme's colours. */
export function canvasPen(g: CanvasRenderingContext2D, font: string, size: number, colours: Colours): Pen {
  const fontFor = (bold: boolean) => `${bold ? '600 ' : ''}${size}px ${font}`;
  let fill = colours.text;
  return {
    ink(ink) {
      fill = colours[ink];
      g.fillStyle = fill;
      g.strokeStyle = fill;
    },
    line(x1, y1, x2, y2, width, dashed) {
      g.lineWidth = width;
      g.setLineDash(dashed ? [4, 4] : []);
      g.beginPath();
      g.moveTo(x1, y1);
      g.lineTo(x2, y2);
      g.stroke();
      g.setLineDash([]);
    },
    polyline(xs, ys, width) {
      g.lineWidth = width;
      g.beginPath();
      xs.forEach((x, i) => (i === 0 ? g.moveTo(x, ys[i]) : g.lineTo(x, ys[i])));
      g.stroke();
    },
    polygon(xs, ys, filled) {
      g.lineWidth = 1.5;
      g.beginPath();
      xs.forEach((x, i) => (i === 0 ? g.moveTo(x, ys[i]) : g.lineTo(x, ys[i])));
      g.closePath();
      if (filled) {
        g.fill();
      } else {
        g.stroke();
      }
    },
    oval(x, y, w, h, filled) {
      g.lineWidth = 1.5;
      g.beginPath();
      g.ellipse(x + w / 2, y + h / 2, Math.max(0, w / 2), Math.max(0, h / 2), 0, 0, 2 * Math.PI);
      if (filled) {
        g.fill();
      } else {
        g.stroke();
      }
    },
    text(words, x, y, bold) {
      g.font = fontFor(bold);
      g.fillText(words, x, y);
    },
    textWidth(words, bold) {
      g.font = fontFor(bold);
      return g.measureText(words).width;
    },
    lineHeight: () => Math.ceil(size * 1.35),
    ascent: () => Math.ceil(size * 0.95),
  };
}
