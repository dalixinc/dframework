// The shapes that lessons draw, as on the desktop (Shapes in dframework-learning-core).

import type { Pen } from '../relativity/drawings';
import { wrap as wrapPlain } from '../relativity/drawings';

export const THICK = 3;
export const GAP = 8;

export interface Box {
  x: number;
  y: number;
  width: number;
  height: number;
}

export const has = (box: Box, x: number, y: number) => x >= box.x && x <= box.x + box.width && y >= box.y && y <= box.y + box.height;

export const meets = (a: Box, b: Box, gap: number) => a.x < b.x + b.width + gap && b.x < a.x + a.width + gap
  && a.y < b.y + b.height + gap && b.y < a.y + a.height + gap;

/** Where something being dragged goes: under the pointer, but never past the edge. */
export function under(x: number, y: number, width: number, height: number, within: number, high: number): Box {
  return { x: Math.max(2, Math.min(within - width - 2, x - width / 2)), y: Math.max(2, Math.min(high - height - 2, y - height / 2)), width, height };
}

/** A ring: solid, or with this many steps of line and then of gap. It stops at the boxes it would run through. */
export function ring(pen: Pen, cx: number, cy: number, radius: number, on: number, off: number, clear: Box[]): void {
  const steps = 360;
  let xs: number[] = [];
  let ys: number[] = [];
  for (let i = 0; i <= steps; i++) {
    const angle = (2 * Math.PI * i) / steps;
    const x = cx + radius * Math.cos(angle);
    const y = cy + radius * Math.sin(angle);
    const hidden = clear.some((box) => has(box, x, y));
    if (!hidden) {
      xs.push(x);
      ys.push(y);
    }
    if (hidden || i === steps || (off > 0 && i % (on + off) === on)) {
      if (xs.length > 1) {
        pen.polyline(xs, ys, THICK);
      }
      xs = [];
      ys = [];
    }
    if (off > 0 && i % (on + off) >= on && (i + 1) % (on + off) !== 0) {
      xs = [];
      ys = [];
    }
  }
}

/** A thing with its name on it. The chosen one has a thick outline. */
export function token(pen: Pen, box: Box, name: string, chosen: boolean): void {
  const r = box.height / 2;
  const steps = 12;
  const right: [number, number][] = [];
  const left: [number, number][] = [];
  for (let i = 0; i <= steps; i++) {
    const angle = (Math.PI * i) / steps;
    right.push([box.x + box.width - r + r * Math.sin(angle), box.y + r - r * Math.cos(angle)]);
    left.push([box.x + r - r * Math.sin(angle), box.y + r + r * Math.cos(angle)]);
  }
  const outline = [...right, ...left, right[0]];
  const xs = outline.map(([x]) => x);
  const ys = outline.map(([, y]) => y);
  pen.ink('accentFill');
  pen.polygon(xs, ys, true);
  pen.ink(chosen ? 'accent' : 'muted');
  pen.polyline(xs, ys, chosen ? THICK : 1.5);
  pen.ink('text');
  pen.text(name, box.x + (box.width - pen.textWidth(name, true)) / 2, box.y + (box.height - pen.lineHeight()) / 2 + pen.ascent(), true);
}

/** A name with its middle at `x`, but never past the edge. */
export function label(pen: Pen, name: string, x: number, baseline: number, within: number, bold: boolean): void {
  const wide = pen.textWidth(name, bold);
  pen.text(name, Math.max(2, Math.min(within - wide - 2, x - wide / 2)), baseline, bold);
}

/** An arrowhead at the end of a line: pointing right if `way` is 1, and left if it's −1. */
export function arrow(pen: Pen, x: number, y: number, way: number): void {
  pen.polygon([x, x - way * 9, x - way * 9], [y, y - 6, y + 6], true);
}

/** A hop along a line, from one place to another, which rises this high above it. It's solid, or broken. */
export function hop(pen: Pen, from: number, to: number, y: number, high: number, broken: boolean): void {
  const xs: number[] = [];
  const ys: number[] = [];
  for (let i = 0; i <= 12; i++) {
    const angle = (Math.PI * i) / 12;
    xs.push((from + to) / 2 - ((to - from) / 2) * Math.cos(angle));
    ys.push(y - high * Math.sin(angle));
  }
  if (!broken) {
    pen.polyline(xs, ys, 2.5);
    return;
  }
  for (let i = 0; i < 12; i += 2) {
    pen.line(xs[i], ys[i], xs[i + 1], ys[i + 1], 2.5, false);
  }
}

export function wrap(pen: Pen, text: string, width: number, bold: boolean): string[] {
  // Bold is wider, so it wraps as though there were less room.
  const narrower = bold ? width * Math.min(1, pen.textWidth(text, false) / Math.max(1, pen.textWidth(text, true))) - 2 : width;
  return wrapPlain(pen, text, Math.max(40, narrower));
}

export interface Line {
  text: string;
  strong: boolean;
}

/** Words down the side, wrapped to fit. If they won't all fit, the last lines, which matter least, are left out. */
export function column(pen: Pen, width: number, height: number, lines: Line[]): number {
  let y = 0;
  for (const [i, line] of lines.entries()) {
    const wrapped = line.text.split('\n').flatMap((each) => wrap(pen, each, width, line.strong));
    if (y + wrapped.length * pen.lineHeight() > height && i > 0) {
      break;
    }
    pen.ink('text');
    for (const each of wrapped) {
      pen.text(each, 0, y + pen.ascent(), line.strong);
      y += pen.lineHeight();
    }
    y += GAP;
  }
  return y - GAP;
}
