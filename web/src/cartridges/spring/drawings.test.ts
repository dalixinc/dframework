// Spring and Spring Boot's picture in DFramework Web: it keeps inside its box for every step at any size, and at
// the screen's size nothing is cut short, as the desktop's SpringDrawingsTest checks.

import { describe, expect, it } from 'vitest';
import type { Ink, Pen } from '../relativity/drawings';
import { drawPicture, wrap } from './drawings';
import { parts } from './spring';

function recording(width: number, height: number) {
  const words: string[] = [];
  const outside: string[] = [];
  let dots = 0;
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
    oval: (x, y, w, h) => { dots++; inside('oval', x, y); inside('oval', x + w, y + h); },
    text: (text, x, y, bold) => {
      words.push(text);
      inside(`"${text}"`, x, y - 12);
      inside(`"${text}"`, x + pen.textWidth(text, bold), y);
    },
    textWidth: (text, bold) => text.length * (bold ? 7 : 6.5),
    lineHeight: () => 16,
    ascent: () => 12,
  };
  return { pen, words, outside, dots: () => dots };
}

describe("Spring and Spring Boot's picture", () => {
  it('keeps inside its box', () => {
    for (const part of parts()) {
      for (const step of part.steps) {
        for (const [w, h] of [[240, 140], [420, 200], [700, 260], [1200, 480]]) {
          const r = recording(w, h);
          drawPicture(r.pen, w, h, part, step);
          expect(r.outside, `${part.id}, ${step.title} at ${w} × ${h}`).toEqual([]);
        }
      }
    }
  });

  it("cuts nothing short at the screen's size", () => {
    for (const part of parts()) {
      for (const step of part.steps) {
        const r = recording(700, 250);
        expect(drawPicture(r.pen, 700, 250, part, step), `${part.id}, ${step.title}`).toBe(0);
        const all = r.words.join(' ').replaceAll('- ', '-');
        for (const box of part.boxes) {
          expect(all).toContain(box.name.split(' ')[0]);
        }
      }
    }
  });

  it('draws the dot and says what it carries', () => {
    const spring = parts()[0];
    const moving = recording(700, 260);
    drawPicture(moving.pen, 700, 260, spring, spring.steps[3]);
    expect(moving.dots()).toBe(2);
    expect(moving.words).toContain('Moving now: GET /orders/42');
    const still = recording(700, 260);
    drawPicture(still.pen, 700, 260, spring, spring.steps[1]);
    expect(still.dots()).toBe(0);
  });

  it('breaks a long name after its hyphen', () => {
    const r = recording(100, 100);
    const cuts = { count: 0 };
    expect(wrap(r.pen, 'Auto-configuration', 100, true, cuts)).toEqual(['Auto-', 'configuration']);
    expect(cuts.count).toBe(0);
    expect(wrap(r.pen, 'Unbreakablewordthatisfartoolong', 70, true, cuts)[0]).toMatch(/…$/);
    expect(cuts.count).toBe(1);
  });
});
