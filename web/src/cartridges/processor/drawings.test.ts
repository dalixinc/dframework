// How a Processor Works' picture in DFramework Web: it keeps inside its box for every step, nothing is cut short at
// the screen's sizes, and arrows only cross the space between parts, as the desktop's ProcessorDrawingsTest checks.

import { describe, expect, it } from 'vitest';
import type { Ink, Pen } from '../relativity/drawings';
import type { Box } from './drawings';
import { drawPicture, layout, path } from './drawings';
import { choices, program } from './processor';

const SIZES: [number, number][] = [[806, 270], [736, 250], [876, 300], [1076, 330], [806, 236]];

function recording(width: number, height: number) {
  const words: string[] = [];
  const outside: string[] = [];
  const fills: Ink[] = [];
  let current: Ink = 'text';
  const inside = (what: string, x: number, y: number) => {
    if (x < -0.5 || x > width + 0.5 || y < -0.5 || y > height + 0.5) {
      outside.push(`${what} at ${Math.round(x)}, ${Math.round(y)}`);
    }
  };
  const pen: Pen = {
    ink: (ink: Ink) => { current = ink; },
    line: (x1, y1, x2, y2) => { inside('line', x1, y1); inside('line', x2, y2); },
    polyline: (xs, ys) => xs.forEach((x, i) => inside('polyline', x, ys[i])),
    polygon: (xs, ys, fill) => {
      if (fill) {
        fills.push(current);
      }
      xs.forEach((x, i) => inside('polygon', x, ys[i]));
    },
    oval: (x, y, w, h) => { inside('oval', x, y); inside('oval', x + w, y + h); },
    text: (text, x, y, bold) => {
      words.push(text);
      inside(`"${text}"`, x, y - 12);
      inside(`"${text}"`, x + pen.textWidth(text, bold), y);
    },
    textWidth: (text, bold) => text.length * (bold ? 7 : 6.5),
    lineHeight: () => 16,
    ascent: () => 12,
  };
  return { pen, words, outside, fills };
}

/** Whether the segment passes through the inside of the box, more than a pixel in from its edges. */
function crosses(x1: number, y1: number, x2: number, y2: number, box: Box): boolean {
  for (let i = 0; i <= 200; i++) {
    const t = i / 200;
    const x = x1 + (x2 - x1) * t;
    const y = y1 + (y2 - y1) * t;
    if (x > box.x + 1 && x < box.x + box.width - 1 && y > box.y + 1 && y < box.y + box.height - 1) {
      return true;
    }
  }
  return false;
}

describe("How a Processor Works' picture", () => {
  it('fits every step with nothing cut short at every size', () => {
    for (const [w, h] of SIZES) {
      for (const choice of choices()) {
        choice.steps.forEach((step, i) => {
          const r = recording(w, h);
          const cut = drawPicture(r.pen, w, h, step);
          expect(cut, `${choice.name} step ${i + 1} at ${w} × ${h}`).toBe(0);
          expect(r.outside, `${choice.name} step ${i + 1} at ${w} × ${h}`).toEqual([]);
        });
      }
    }
  });

  it("shows memory, the processor's parts and their values", () => {
    const r = recording(806, 270);
    drawPicture(r.pen, 806, 270, choices()[2].steps[3]);
    for (const word of ['Subtract address 11 from register B', 'Stop', 'Fetch', 'Move on', 'Processor',
      'Memory, 0 to 7', 'Memory, 8 to 15', 'Program counter', 'Register A', '10', '6 + 4 = 10']) {
      expect(r.words).toContain(word);
    }
  });

  it('lights the parts at work', () => {
    const fetch = recording(806, 270);
    drawPicture(fetch.pen, 806, 270, choices()[0].steps[1]);
    expect(fetch.fills.filter((ink) => ink === 'accentFill')).toHaveLength(4);
    const ready = recording(806, 270);
    drawPicture(ready.pen, 806, 270, choices()[0].steps[0]);
    expect(ready.fills.filter((ink) => ink === 'accentFill')).toHaveLength(0);
  });

  it('draws arrows only across the space between parts', () => {
    for (const [w, h] of SIZES) {
      const at = layout(recording(w, h).pen, w, h, program());
      const boxes = [...at.units.values(), ...at.cells];
      for (const choice of choices()) {
        for (const step of choice.steps) {
          for (const arrow of step.arrows) {
            const points = path(at, arrow, step.address);
            expect(points).not.toBeNull();
            for (let i = 0; i + 3 < points!.length; i += 2) {
              for (const box of boxes) {
                expect(crosses(points![i], points![i + 1], points![i + 2], points![i + 3], box)).toBe(false);
              }
            }
          }
        }
      }
    }
  });
});
