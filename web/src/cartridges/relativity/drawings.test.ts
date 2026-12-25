// Special Relativity's pictures in DFramework Web: drawn with a pen that records, so each is checked to keep
// inside its box at any speed and size, as the desktop's DrawingsTest does.

import { describe, expect, it } from 'vitest';
import type { Pen } from './drawings';
import { drawClocks, drawLength, drawLengthGraph, drawTimeGraph, rocket, wrap } from './drawings';
import { relativity } from './relativity';

/** A pen that measures 7 pixels a letter, 8 bold, and remembers the furthest point anything reached. */
function recording() {
  const seen = { minX: Infinity, minY: Infinity, maxX: -Infinity, maxY: -Infinity, texts: [] as string[], xs: [] as number[] };
  const point = (x: number, y: number) => {
    seen.minX = Math.min(seen.minX, x);
    seen.minY = Math.min(seen.minY, y);
    seen.maxX = Math.max(seen.maxX, x);
    seen.maxY = Math.max(seen.maxY, y);
  };
  const width = (t: string, bold: boolean) => t.length * (bold ? 8 : 7);
  const pen: Pen = {
    ink: () => {},
    line: (x1, y1, x2, y2) => { point(x1, y1); point(x2, y2); },
    polyline: (xs, ys) => xs.forEach((x, i) => point(x, ys[i])),
    polygon: (xs, ys) => { xs.forEach((x, i) => point(x, ys[i])); seen.xs.push(...xs); },
    oval: (x, y, w, h) => { point(x, y); point(x + w, y + h); },
    text: (t, x, y, bold) => { seen.texts.push(t); point(x, y - 12); point(x + width(t, bold), y + 4); },
    textWidth: width,
    lineHeight: () => 17,
    ascent: () => 12,
  };
  return { pen, seen };
}

describe('the pictures', () => {
  it('keep inside their box at every speed and size', () => {
    for (const speed of [0, 0.5, 0.8, 0.99, 0.999999]) {
      for (const [w, h] of [[410, 200], [600, 320], [300, 180]]) {
        for (const draw of [
          (p: Pen) => drawLength(p, w, h, relativity(speed)),
          (p: Pen) => drawClocks(p, w, h, relativity(speed), 12.3),
          (p: Pen) => drawLengthGraph(p, w, h, relativity(speed)),
          (p: Pen) => drawTimeGraph(p, w, h, relativity(speed)),
        ]) {
          const { pen, seen } = recording();
          draw(pen);
          expect(seen.minX, `${speed} at ${w}×${h}`).toBeGreaterThanOrEqual(-0.5);
          expect(seen.minY).toBeGreaterThanOrEqual(-0.5);
          expect(seen.maxX).toBeLessThanOrEqual(w + 0.5);
          expect(seen.maxY).toBeLessThanOrEqual(h + 0.5);
        }
      }
    }
  });

  it('shorten the moving rocket by the factor', () => {
    const { pen, seen } = recording();
    rocket(pen, 0, 0, 60, 20);
    expect(Math.max(...seen.xs)).toBe(60);
    const { pen: shorter, seen: moving } = recording();
    rocket(shorter, 0, 0, 36, 20);
    expect(Math.max(...moving.xs)).toBe(36);
  });

  it('name the clocks and what they show, and mark the graphs', () => {
    const { pen, seen } = recording();
    drawClocks(pen, 410, 200, relativity(0.8), 10);
    expect(seen.texts).toEqual(expect.arrayContaining(['Clock at rest', 'Moving clock', '10.0 seconds', '6.0 seconds']));
    const graph = recording();
    drawLengthGraph(graph.pen, 410, 200, relativity(0.95));
    expect(graph.seen.texts).toEqual(expect.arrayContaining(['0.95: 31.2%', '100%', '0.0', '1.0']));
  });

  it('wrap words at spaces', () => {
    const { pen } = recording();
    expect(wrap(pen, 'one two three', 69)).toEqual(['one two', 'three']);
    expect(wrap(pen, 'unbreakable', 10)).toEqual(['unbreakable']);
  });
});
