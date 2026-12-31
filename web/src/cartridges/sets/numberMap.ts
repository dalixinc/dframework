// The map of the number sets, each inside the next, as on the desktop (NumberMap in dframework-sets-core).

import type { Fraction } from '../learning/fraction';
import type { Pen } from '../relativity/drawings';
import { WORDS } from './board';
import type { Box } from './shapes';
import { has, token } from './shapes';

export type Kind = 'naturals' | 'integers' | 'rationals' | 'algebraic' | 'reals' | 'complex';
/** The sets, from the smallest. The algebraic numbers are those on the line. */
export const KINDS: Kind[] = ['naturals', 'integers', 'rationals', 'algebraic', 'reals', 'complex'];
/** The algebraic numbers have no sign, because books don't agree on one. */
export const SIGNS: Record<Kind, string> = { naturals: 'ℕ', integers: 'ℤ', rationals: 'ℚ', algebraic: '', reals: 'ℝ', complex: 'ℂ' };

export const smallest = (number: Fraction): Kind => (!number.isWhole() ? 'rationals' : number.top > 0n ? 'naturals' : 'integers');

/** Where each set's box starts, as a part of the width, by how many sets are shown. */
const STARTS = [[0], [0.5, 0], [0.67, 0.34, 0], [0.8, 0.6, 0.33, 0], [0.87, 0.74, 0.56, 0.3, 0], [0.87, 0.75, 0.63, 0.43, 0.21, 0]];
/** How each set's line is drawn: how much of it, and then how far to the next piece. 0 is a whole line. */
const PIECES = [[0, 1], [14, 21], [3, 9], [7, 12], [26, 32], [0, 1]];

export class NumberMap {
  private boxes: Box[] = [];
  private kinds: Kind[] = [];

  /** Draws the sets up to `widest`, and the number in its own, if it's in any of them. */
  draw(pen: Pen, area: Box, widest: Kind, number: Fraction | null, chosen: Kind | null) {
    const kinds = KINDS.slice(0, KINDS.indexOf(widest) + 1);
    const home = number && kinds.includes(smallest(number)) ? smallest(number) : null;
    this.drawSets(pen, area, kinds, home, String(number), chosen);
  }

  /** Draws these sets, from the smallest, and a number in its home, unless that's null. */
  drawSets(pen: Pen, area: Box, kinds: Kind[], home: Kind | null, name: string, chosen: Kind | null) {
    this.kinds = kinds;
    const many = kinds.length;
    const line = pen.lineHeight();
    this.boxes = STARTS[many - 1].map((start, i) => {
      const depth = many - 1 - i;
      const x = area.x + area.width * start;
      return { x: x + 1, y: area.y + depth * 5 + 1, width: area.x + area.width - depth * 6 - x - 2, height: area.height - depth * 10 - 2 };
    });
    for (let i = many - 1; i >= 0; i--) {
      const kind = kinds[i];
      const box = this.boxes[i];
      pen.ink(kind === chosen ? 'accent' : 'text');
      outline(pen, box, KINDS.indexOf(kind), kind === chosen);
      const x = box.x + 8;
      const y = area.y + (many - 1) * 5 + 4;
      pen.ink('text');
      const room = (i === 0 ? box.x + box.width : this.boxes[i - 1].x) - box.x - 14;
      const heading = WORDS.say(`map ${kind}`, SIGNS[kind]);
      pen.text(!SIGNS[kind] || pen.textWidth(heading, true) <= room ? heading : SIGNS[kind], x, y + pen.ascent(), true);
      pen.ink('muted');
      // What's outside the box inside this one has a name too, such as irrational.
      const examples = WORDS.say(kind === 'reals' ? `some reals ${kinds[i - 1]}` : `some ${kind}`);
      // Not where the number has to go, if there isn't room for both.
      const under = kind === home ? 2 * line + 10 + line * 1.15 : 2 * line;
      if (y + under < box.y + box.height && pen.textWidth(examples, false) <= room) {
        pen.text(examples, x, y + line + pen.ascent(), false);
      }
      if (kind === home) {
        const width = Math.min(room, pen.textWidth(name, true) + line);
        const height = line * 1.15;
        token(pen, { x, y: Math.min(y + 2 * line + 6, box.y + box.height - height - 4), width, height }, name, true);
      }
    }
  }

  /** The set at a place, the smallest if there are several, or null. */
  at(x: number, y: number): Kind | null {
    const i = this.boxes.findIndex((box) => has(box, x, y));
    return i < 0 ? null : this.kinds[i];
  }
}

/** Each set has its own kind of line, as the rings do. */
function outline(pen: Pen, box: Box, which: number, chosen: boolean) {
  const thick = chosen ? 4 : 2.5;
  const right = box.x + box.width;
  const low = box.y + box.height;
  const sides = [[box.x, box.y, right, box.y], [right, box.y, right, low], [right, low, box.x, low], [box.x, low, box.x, box.y]];
  const [on, step] = PIECES[which];
  for (const [x1, y1, x2, y2] of sides) {
    if (!on) {
      pen.line(x1, y1, x2, y2, thick, false);
      continue;
    }
    const length = Math.abs(x2 - x1) + Math.abs(y2 - y1);
    for (let at = 0; at < length; at += step) {
      const a = at / length;
      const b = Math.min(1, (at + on) / length);
      pen.line(x1 + (x2 - x1) * a, y1 + (y2 - y1) * a, x1 + (x2 - x1) * b, y1 + (y2 - y1) * b, thick, false);
    }
  }
}

export function arrow(pen: Pen, x: number, y: number, way: number) {
  pen.polygon([x, x - way * 9, x - way * 9], [y, y - 6, y + 6], true);
}
