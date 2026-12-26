// Orbits' pictures in DFramework Web: each keeps inside its box at any height, speed, planet and size, as the
// desktop's OrbitDrawingsTest checks.

import { describe, expect, it } from 'vitest';
import type { Ink, Pen } from '../relativity/drawings';
import { drawHeightGraph, drawPath } from './drawings';
import { PLANETS, planet } from '../escape/escape';
import { MAX_HEIGHT, TEXT, circularSpeed, orbit, withSpeed } from './orbits';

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

describe("Orbits' pictures", () => {
  it('keep inside their boxes', () => {
    for (const p of PLANETS) {
      for (const height of [0, 400_000, 5_000_000, 35_786_000, MAX_HEIGHT]) {
        const at = orbit(p, height, 0);
        for (const fraction of [0, 0.3, 0.8, 0.97, 1, 1.2, 1.4, Math.SQRT2, 1.5, 3]) {
          const o = withSpeed(at, Math.min(100_000, circularSpeed(at) * fraction));
          for (const [w, h] of [[200, 150], [360, 190], [480, 300], [900, 400]]) {
            const path = recording(w, h);
            drawPath(path.pen, w, h, o);
            expect(path.outside, `path, ${p.id} at ${height / 1000} km, ${fraction}, ${w}`).toEqual([]);
            const graph = recording(w, h);
            drawHeightGraph(graph.pen, w, h, o);
            expect(graph.outside, `graph, ${p.id} at ${height / 1000} km, ${fraction}, ${w}`).toEqual([]);
          }
        }
      }
    }
  });

  it('say what happens, and mark both speeds', () => {
    const at400 = orbit(planet('EARTH'), 400_000, 0);
    const falls = recording(480, 300);
    drawPath(falls.pen, 480, 300, withSpeed(at400, 7_000));
    expect(falls.words).toEqual(expect.arrayContaining([TEXT.PATH_HEADING, 'Earth', TEXT.ENGINES_STOP, TEXT.LANDS]));
    const leaves = recording(480, 300);
    drawPath(leaves.pen, 480, 300, withSpeed(at400, 12_000));
    expect(leaves.words).toContain(TEXT.LEAVES);
    const graph = recording(480, 300);
    drawHeightGraph(graph.pen, 480, 300, orbit(planet('MARS'), 400_000, 3_800));
    expect(graph.words).toEqual(expect.arrayContaining([TEXT.GRAPH_HEADING, TEXT.HEIGHT_AXIS]));
    expect(graph.words.some((w) => w.startsWith('At circular orbital speed: '))).toBe(true);
    expect(graph.words.some((w) => w.startsWith('At escape velocity: '))).toBe(true);
    expect(graph.words.some((w) => w.startsWith('Highest: '))).toBe(true);
  });
});
