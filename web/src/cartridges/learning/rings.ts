// Two or three rings that cross, in a box, and where names go in each part, as on the desktop (Rings in dframework-learning-core). A
// part is the rings that a place is in: 1 for the first, 2 for the second and 4 for the third, added up.

import type { Pen } from '../relativity/drawings';
import type { Box } from './shapes';
import { meets, ring, under } from './shapes';

/** The rings and the box, at one size, and where names go in each part. */
export class Rings {
  readonly line: number;
  readonly tokenWidth: number;
  readonly tokenHeight: number;
  readonly cx: number[];
  readonly cy: number[];
  readonly radius: number;
  readonly labels: Box[];
  private readonly found = new Map<string, Box[]>();

  /** `names` are the rings', `outside` is what everything is called, or empty, and `people` are the names to leave room for. */
  constructor(pen: Pen, readonly width: number, readonly height: number, names: string[], outside: string, people: string[]) {
    const circles = names.length;
    const line = pen.lineHeight();
    this.line = line;
    this.tokenWidth = Math.max(...people.map((each) => pen.textWidth(each, true))) + line * 0.6;
    this.tokenHeight = line * 1.15;
    const top = line + 4;
    if (circles === 2) {
      this.radius = Math.min((height - top - 8) / 2, width * 0.27);
      const middle = top + (height - top) / 2;
      this.cx = [width / 2 - this.radius * 0.56, width / 2 + this.radius * 0.56];
      this.cy = [middle, middle];
    } else {
      this.radius = Math.min((height - 8) / 3, width * 0.23);
      const above = 4 + this.radius;
      this.cx = [width / 2 - this.radius * 0.58, width / 2 + this.radius * 0.58, width / 2];
      this.cy = [above, above, above + this.radius];
    }
    this.labels = [];
    for (let i = 0; i < circles; i++) {
      const wide = pen.textWidth(names[i], true) + 8;
      this.labels.push({ x: i === 0 ? 6 : width - wide - 6, y: i === 2 ? height - line - 6 : 5, width: wide, height: line });
    }
    this.labels.push({ x: 6, y: height - line - 6, width: pen.textWidth(outside, false) + 8, height: line });
  }

  /** Which part a point is in. */
  part(x: number, y: number): number {
    return this.cx.reduce((part, cx, i) => (Math.hypot(x - cx, y - this.cy[i]) < this.radius ? part | (1 << i) : part), 0);
  }

  private fits(box: Box, part: number, inset: number): boolean {
    if (box.x < 9 || box.y < 9 || box.x + box.width > this.width - 9 || box.y + box.height > this.height - 9
      || this.labels.some((each) => meets(each, box, 2))) {
      return false;
    }
    for (let i = 0; i <= 4; i++) {
      const x = box.x + inset + ((box.width - 2 * inset) * i) / 4;
      if (this.part(x, box.y + inset / 2) !== part || this.part(x, box.y + box.height - inset / 2) !== part) {
        return false;
      }
    }
    return true;
  }

  /** Places for this many people in a part: inside it and apart if there's room, and closer together if there isn't. */
  slots(part: number, many: number): Box[] {
    const key = `${part} ${many}`;
    let slots = this.found.get(key);
    if (!slots) {
      slots = this.findSlots(part, many);
      this.found.set(key, slots);
    }
    return slots;
  }

  private findSlots(part: number, many: number): Box[] {
    const { tokenWidth: width, tokenHeight: height } = this;
    let best: Box[] = [];
    for (const gap of [5, 1, -height * 0.3, -height * 0.6]) {
      for (const inset of [-3, height * 0.3, height * 0.7]) {
        const usable: Box[] = [];
        for (let y = 4; y + height < this.height; y += 3) {
          for (let x = 4; x + width < this.width; x += 3) {
            const box = { x, y, width, height };
            if (this.fits(box, part, inset)) {
              usable.push(box);
            }
          }
        }
        if (!usable.length) {
          continue;
        }
        // From the middle of the part, except outside the rings, where the sides have the most room.
        const mean = (of: (box: Box) => number) => usable.reduce((sum, box) => sum + of(box), 0) / usable.length;
        const mx = part === 0 ? 0 : mean((box) => box.x);
        const my = part === 0 ? this.height / 2 : mean((box) => box.y);
        const far = (box: Box) => Math.hypot(box.x - mx, box.y - my);
        for (const order of [[...usable].sort((a, b) => far(a) - far(b)), usable]) {
          const found: Box[] = [];
          for (const box of order) {
            if (found.length < many && !found.some((each) => meets(each, box, gap))) {
              found.push(box);
            }
          }
          if (found.length > best.length) {
            best = found;
          }
          if (best.length === many) {
            return best;
          }
        }
      }
    }
    return best;
  }

  /** Where each person goes, given the part that each is in. */
  places(where: number[]): Box[] {
    const used: number[] = Array(1 << this.cx.length).fill(0);
    return where.map((part) => {
      const slots = this.slots(part, where.filter((each) => each === part).length);
      return slots.length ? slots[Math.min(used[part]++, slots.length - 1)] : { x: 0, y: 0, width: this.tokenWidth, height: this.tokenHeight };
    });
  }

  /** Where somebody being dragged goes. */
  held(x: number, y: number): Box {
    return under(x, y, this.tokenWidth, this.tokenHeight, this.width, this.height);
  }

  /** Draws the box, the rings, which go round these places, and their names. */
  draw(pen: Pen, clear: Box[], names: string[], outside: string) {
    const { width, height } = this;
    pen.ink('text');
    pen.polyline([2, width - 2, width - 2, 2, 2], [2, 2, height - 2, height - 2, 2], 2);
    // Each ring has its own kind of line, so they can be told apart without colour.
    const dashes = [[1, 0], [12, 6], [2, 4]];
    this.cx.forEach((cx, i) => ring(pen, cx, this.cy[i], this.radius, dashes[i][0], dashes[i][1], clear));
    this.labels.forEach((label, i) => pen.text(names[i] ?? outside, label.x + 4, label.y + pen.ascent(), i < this.cx.length));
  }

  /** A box round the first place in a part, to show that the keys are there. */
  mark(pen: Pen, part: number) {
    const [here] = this.slots(part, 1);
    if (here) {
      const [left, top, right, bottom] = [here.x - 4, here.y - 4, here.x + here.width + 4, here.y + here.height + 4];
      pen.ink('text');
      pen.polyline([left, right, right, left, left], [top, top, bottom, bottom, top], 2);
    }
  }

  /** Whether these still fit: they're for one size of picture, one font, and one number of rings. */
  suits(pen: Pen, width: number, height: number, circles: number): boolean {
    return this.width === width && this.height === height && this.cx.length === circles && this.line === pen.lineHeight();
  }
}
