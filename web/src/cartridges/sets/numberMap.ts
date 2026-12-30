// The map of the number sets, each inside the next, as on the desktop (NumberMap in dframework-sets-core).

import type { Fraction } from '../learning/fraction';
import type { Pen } from '../relativity/drawings';
import { WORDS } from './board';
import type { Box } from './shapes';
import { has, token } from './shapes';

export type Kind = 'naturals' | 'integers' | 'rationals';
/** The sets, from the smallest. */
export const KINDS: Kind[] = ['naturals', 'integers', 'rationals'];
export const SIGNS: Record<Kind, string> = { naturals: 'ℕ', integers: 'ℤ', rationals: 'ℚ' };

export const smallest = (number: Fraction): Kind => (!number.isWhole() ? 'rationals' : number.top > 0n ? 'naturals' : 'integers');

/** Where each set's box starts, as a part of the width, by how many sets are shown. */
const STARTS = [[0], [0.5, 0], [0.67, 0.34, 0]];

export class NumberMap {
  private boxes: Box[] = [];

  /** Draws the sets up to `widest`, and the number in its own, if it's in any of them. */
  draw(pen: Pen, area: Box, widest: Kind, number: Fraction | null, chosen: Kind | null) {
    const many = KINDS.indexOf(widest) + 1;
    const line = pen.lineHeight();
    this.boxes = STARTS[many - 1].map((start, i) => {
      const depth = many - 1 - i;
      const x = area.x + area.width * start;
      return { x: x + 1, y: area.y + depth * 5 + 1, width: area.x + area.width - depth * 6 - x - 2, height: area.height - depth * 10 - 2 };
    });
    const home = number && KINDS.indexOf(smallest(number)) < many ? smallest(number) : null;
    for (let i = many - 1; i >= 0; i--) {
      const kind = KINDS[i];
      const box = this.boxes[i];
      pen.ink(kind === chosen ? 'accent' : 'text');
      outline(pen, box, i, kind === chosen);
      const x = box.x + 8;
      const y = area.y + (many - 1) * 5 + 4;
      pen.ink('text');
      pen.text(WORDS.say(`map ${kind}`, SIGNS[kind]), x, y + pen.ascent(), true);
      const room = (i === 0 ? box.x + box.width : this.boxes[i - 1].x) - box.x - 14;
      pen.ink('muted');
      const examples = WORDS.say(`some ${kind}`);
      // Not where the number has to go, if there isn't room for both.
      const under = kind === home ? 2 * line + 10 + line * 1.15 : 2 * line;
      if (y + under < box.y + box.height && pen.textWidth(examples, false) <= room) {
        pen.text(examples, x, y + line + pen.ascent(), false);
      }
      if (number && kind === home) {
        const name = String(number);
        const width = Math.min(room, pen.textWidth(name, true) + line);
        const height = line * 1.15;
        token(pen, { x, y: Math.min(y + 2 * line + 6, box.y + box.height - height - 4), width, height }, name, true);
      }
    }
  }

  /** The set at a place, the smallest if there are several, or null. */
  at(x: number, y: number): Kind | null {
    const i = this.boxes.findIndex((box) => has(box, x, y));
    return i < 0 ? null : KINDS[i];
  }
}

/** Each set has its own kind of line, as the rings do. */
function outline(pen: Pen, box: Box, which: number, chosen: boolean) {
  const thick = chosen ? 4 : 2.5;
  const right = box.x + box.width;
  const low = box.y + box.height;
  const sides = [[box.x, box.y, right, box.y], [right, box.y, right, low], [right, low, box.x, low], [box.x, low, box.x, box.y]];
  const on = [0, 14, 3][which];
  const step = which === 1 ? 21 : 9;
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
