// Escape Velocity's pictures in DFramework Web: each keeps inside its box at any speed, planet and size, as the
// desktop's EscapeDrawingsTest checks.

import { describe, expect, it } from 'vitest';
import type { Ink, Pen } from '../relativity/drawings';
import { drawHeightGraph, drawPath } from './drawings';
import { PLANETS, TEXT, escapeVelocity, launch, planet } from './escape';

function recording(width: number, height: number) {
  const words: string[] = [];
  const outside: string[] = [];
  const inside = (what: string, x: number, y: number) => {
    if (x < -0.5 || x > width + 0.5 || y < -0.5 || y > height + 0.5) {
      outside.push(`${what} at ${Math.round(x)}, ${Math.round(y)}`);
    }
  };
  const pen: Pen = {
    ink: (_ink: Ink) => {},
    line: (x1, y1, x2, y2) => { inside('line', x1, y1); inside('line', x2, y2); },
    polyline: (xs, ys) => xs.forEach((x, i) => inside('polyline', x, ys[i])),
    polygon: (xs, ys) => xs.forEach((x, i) => inside('polygon', x, ys[i])),
    oval: (x, y, w, h) => { inside('oval', x, y); inside('oval', x + w, y + h); },
    text: (text, x, y, bold) => {
      words.push(text);
      inside(`"${text}"`, x, y - 12);
      inside(`"${text}"`, x + pen.textWidth(text, bold), y);
    },
    textWidth: (text) => text.length * 6.5,
    lineHeight: () => 16,
    ascent: () => 12,
  };
  return { pen, words, outside };
}

describe("Escape Velocity's pictures", () => {
  it('keep inside their boxes', () => {
    for (const p of PLANETS) {
      for (const fraction of [0, 0.1, 0.5, 0.8, 0.95, 1, 1.3, 3]) {
        const at = launch(p, Math.min(100_000, escapeVelocity(p) * fraction));
        for (const [w, h] of [[200, 150], [360, 190], [480, 300], [900, 400]]) {
          const path = recording(w, h);
          drawPath(path.pen, w, h, at);
          expect(path.outside, `path, ${p.id} at ${fraction}, ${w}`).toEqual([]);
          const graph = recording(w, h);
          drawHeightGraph(graph.pen, w, h, at);
          expect(graph.outside, `graph, ${p.id} at ${fraction}, ${w}`).toEqual([]);
        }
      }
    }
  });

  it('say what happens, and mark escape velocity', () => {
    const below = recording(480, 300);
    drawPath(below.pen, 480, 300, launch(planet('EARTH'), 8_000));
    expect(below.words).toContain('Earth');
    expect(below.words.some((w) => w.startsWith('Highest: '))).toBe(true);
    const above = recording(480, 300);
    drawPath(above.pen, 480, 300, launch(planet('EARTH'), 12_000));
    expect(above.words).toContain(TEXT.KEEPS_GOING);
    const graph = recording(480, 300);
    drawHeightGraph(graph.pen, 480, 300, launch(planet('MARS'), 4_000));
    expect(graph.words).toContain('At escape velocity: 5.03 kilometres a second');
    expect(graph.words).toContain('Your speed: 4.00 kilometres a second');
    expect(graph.words).toContain(TEXT.HEIGHT_AXIS);
  });
});
