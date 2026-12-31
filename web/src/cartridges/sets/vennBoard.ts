// Part 2: people in rings that cross, and a name for whatever is coloured, as on the desktop (VennBoard in
// dframework-sets-core).

import type { Exercise, Verdict } from '../learning/learning';
import { RIGHT, wrong } from '../learning/learning';
import type { Pen } from '../relativity/drawings';
import type { Command, Key } from './board';
import { Board, WORDS } from './board';
import type { Term } from './region';
import { all, nameOf, parts, read, terms } from './region';
import type { Box, Line } from './shapes';
import { has, meets, ring, token, under } from './shapes';

const PEOPLE = WORDS.say('people').split(', ');
/** Where everyone starts: 1 for tea, 2 for coffee and 4 for cake, added up. */
const START = [1, 2, 7, 3, 0, 5];
/** Other ways to write some of them, which are worth knowing. */
const ALSO = ['A′ ∩ B′', 'A′ ∪ B′', 'A ∩ B′', 'B ∩ A′', '(A ∪ B) ∖ (A ∩ B)', 'A′ ∩ B′ ∩ C′', 'A′ ∪ B′ ∪ C′',
  '(A ∩ B) ∪ (A ∩ C)', '(A ∪ B) ∩ (A ∪ C)'];

const ringLabel = (i: number) => WORDS.say('ring', 'ABC'[i], WORDS.say(`thing ${i}`));

/** The rings and the box, at one size, and where names go in each part. */
export class Shape {
  readonly line: number;
  readonly tokenWidth: number;
  readonly tokenHeight: number;
  readonly cx: number[];
  readonly cy: number[];
  readonly radius: number;
  readonly labels: Box[];
  private readonly found = new Map<string, Box[]>();

  constructor(pen: Pen, readonly width: number, readonly height: number, circles: number) {
    const line = pen.lineHeight();
    this.line = line;
    this.tokenWidth = Math.max(...PEOPLE.map((each) => pen.textWidth(each, true))) + line * 0.6;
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
      const wide = pen.textWidth(ringLabel(i), true) + 8;
      this.labels.push({ x: i === 0 ? 6 : width - wide - 6, y: i === 2 ? height - line - 6 : 5, width: wide, height: line });
    }
    this.labels.push({ x: 6, y: height - line - 6, width: pen.textWidth(WORDS.say('everyone'), false) + 8, height: line });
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
}

export class VennBoard extends Board {
  circles = 2;
  colours = 0;
  where = [...START];
  private chosen = 0;
  /** The part that the keys are at, or -1 until they're used. */
  private at = -1;
  private held = -1;
  private moved = false;
  private pointer = { x: 0, y: 0 };
  private pressed = { x: 0, y: 0 };
  shape: Shape | null = null;
  boxes: Box[] = [];

  constructor() {
    super(2);
    this.reset();
  }

  arrange(setup: string) {
    this.circles = 2;
    this.colours = 0;
    this.chosen = 0;
    this.at = -1;
    this.held = -1;
    for (const each of setup.split('|')) {
      const [what, ...rest] = each.trim().split(' ');
      if (what === 'circles') {
        this.circles = Number(rest[0]);
      } else if (what === 'colour') {
        this.colours = read(rest.join(' '), this.circles);
      } else {
        throw new Error(setup);
      }
    }
    this.settle();
  }

  private settle() {
    this.where = START.map((each) => each & (parts(this.circles) - 1));
  }

  colour(part: number) {
    this.colours ^= 1 << part;
    this.changed();
  }

  put(person: number, part: number) {
    this.chosen = person;
    if (this.where[person] !== part) {
      this.where[person] = part;
      this.changed();
    }
  }

  protected judge(exercise: Exercise): Verdict {
    let given = this.colours;
    let { wanted } = exercise;
    if (exercise.kind === 'put') {
      const [who, ...rest] = wanted.split(' ');
      given = 1 << this.where[PEOPLE.indexOf(who)];
      wanted = rest.join(' ');
    }
    if (given === read(wanted, this.circles)) {
      return RIGHT;
    }
    // The names of wrong answers are for what was coloured, whatever the person would have called it.
    return wrong(Object.entries(exercise.wrong).find(([name]) => read(name, this.circles) === given)?.[1] ?? '');
  }

  commands(): Command[] {
    const rings = (many: number): Command => ({
      label: WORDS.say(many === 2 ? 'two' : 'three'), help: WORDS.say('rings help'), on: this.circles === many,
      run: () => {
        this.circles = many;
        this.colours = 0;
        this.at = -1;
        this.settle();
        this.changed();
      },
    });
    // An exercise only makes sense with the rings it starts with, so they can't be changed until it's closed.
    return [...(this.practice.now ? [] : [rings(2), rings(3)]),
      ...['A ∩ B', 'A ∪ B', 'A ∖ B', 'A′'].map((name) => ({
        label: name, help: WORDS.say('colour help', name), on: this.colours === read(name, this.circles),
        run: () => { this.colours = read(name, this.circles); this.changed(); },
      })),
      { label: WORDS.say('clear'), help: WORDS.say('clear help'), run: () => { this.colours = 0; this.changed(); } }];
  }

  /** Such as "likes tea, but not coffee". */
  say(term: Term): string {
    const likes = this.things(term.in, ' and ');
    const not = this.things(term.about & ~term.in, ' or ');
    return !not ? WORDS.say('likes', likes) : !likes ? WORDS.say('likes not', not) : WORDS.say('likes but', likes, not);
  }

  private things(which: number, last: string): string {
    const things = [0, 1, 2].filter((i) => (which >> i) & 1).map((i) => WORDS.say(`thing ${i}`));
    return things.length < 2 ? things.join('') : things.slice(0, -1).join(', ') + last + things[things.length - 1];
  }

  lines(): Line[] {
    const { colours, circles } = this;
    const plain = (text: string): Line => ({ text, strong: false });
    const lines: Line[] = [];
    if (colours === 0) {
      lines.push({ text: WORDS.say('nothing coloured'), strong: true });
    } else {
      const name = nameOf(colours, circles);
      const said = terms(colours, circles);
      lines.push({ text: name, strong: true });
      if (colours === all(circles)) {
        lines.push(plain(WORDS.say('everything coloured')));
      } else if (said.length === 1) {
        lines.push(plain(WORDS.say('coloured one', this.say(said[0]))));
      } else {
        lines.push(plain([WORDS.say('coloured many'), ...said.map((each) => `• ${this.say(each)}`)].join('\n')));
      }
      const also = ALSO.find((each) => (circles === 3 || !each.includes('C')) && each !== name && read(each, circles) === colours);
      if (also) {
        lines.push(plain(WORDS.say('same as', also)));
      }
      const inside = PEOPLE.filter((_, i) => (colours >> this.where[i]) & 1);
      lines.push(plain(WORDS.say('in it', inside.length ? inside.join(', ') : WORDS.say('no one'))));
    }
    lines.push(plain(WORDS.say('person', PEOPLE[this.chosen], this.say({ in: this.where[this.chosen], about: parts(circles) - 1 }))));
    return lines;
  }

  paint(pen: Pen, width: number, height: number) {
    const { circles } = this;
    if (!this.shape || this.shape.width !== width || this.shape.height !== height || this.shape.cx.length !== circles
      || this.shape.line !== pen.lineHeight()) {
      this.shape = new Shape(pen, width, height, circles);
    }
    const { shape } = this;
    const used: number[] = Array(parts(circles)).fill(0);
    this.boxes = this.where.map((part) => {
      const slots = shape.slots(part, this.where.filter((each) => each === part).length);
      return slots.length ? slots[Math.min(used[part]++, slots.length - 1)] : { x: 0, y: 0, width: shape.tokenWidth, height: shape.tokenHeight };
    });

    pen.ink('accent');
    this.hatch(pen, shape);
    pen.ink('text');
    pen.polyline([2, width - 2, width - 2, 2, 2], [2, 2, height - 2, height - 2, 2], 2);
    // Each ring has its own kind of line, so they can be told apart without colour.
    const dashes = [[1, 0], [12, 6], [2, 4]];
    shape.cx.forEach((cx, i) => ring(pen, cx, shape.cy[i], shape.radius, dashes[i][0], dashes[i][1], this.boxes));
    shape.labels.forEach((label, i) => pen.text(i < circles ? ringLabel(i) : WORDS.say('everyone'), label.x + 4, label.y + pen.ascent(), i < circles));

    const here = this.focused && this.at >= 0 ? shape.slots(this.at, 1)[0] : undefined;
    if (here) {
      const [left, top, right, bottom] = [here.x - 4, here.y - 4, here.x + here.width + 4, here.y + here.height + 4];
      pen.ink('text');
      pen.polyline([left, right, right, left, left], [top, top, bottom, bottom, top], 2);
    }
    const dragging = this.held >= 0 && this.moved;
    this.boxes.forEach((box, i) => {
      if (!(dragging && i === this.held)) {
        token(pen, box, PEOPLE[i], i === this.chosen);
      }
    });
    if (dragging) {
      token(pen, under(this.pointer.x, this.pointer.y, shape.tokenWidth, shape.tokenHeight, width, height), PEOPLE[this.held], true);
    }
  }

  /** Slanting lines across whatever is coloured, which stop at the rings and go round the names. */
  private hatch(pen: Pen, shape: Shape) {
    if (this.colours === 0) {
      return;
    }
    const clear = [...shape.labels, ...this.boxes].map((box) => ({ x: box.x - 2, y: box.y - 2, width: box.width + 4, height: box.height + 4 }));
    const low = 3;
    for (let sum = 9; sum < shape.width + shape.height; sum += 9) {
      const from = Math.max(low, sum - shape.height + low);
      const to = Math.min(shape.width - low, sum - low);
      if (from >= to) {
        continue;
      }
      const cuts = [from, to];
      shape.cx.forEach((cx, i) => {
        // Where x + y = sum meets the ring.
        const u = (sum + cx - shape.cy[i]) / 2;
        const half = (shape.radius * shape.radius) / 2 - (u - cx) ** 2;
        if (half > 0) {
          cuts.push(u - Math.sqrt(half), u + Math.sqrt(half));
        }
      });
      clear.forEach((box) => cuts.push(box.x, box.x + box.width, sum - box.y, sum - box.y - box.height));
      const inside = cuts.filter((x) => x >= from && x <= to).sort((a, b) => a - b);
      let start: number | null = null;
      for (let i = 0; i + 1 < inside.length; i++) {
        const x = (inside[i] + inside[i + 1]) / 2;
        const y = sum - x;
        const on = ((this.colours >> shape.part(x, y)) & 1) === 1 && !clear.some((box) => has(box, x, y));
        if (on && start === null) {
          start = inside[i];
        }
        if (start !== null && (!on || i + 2 === inside.length)) {
          const end = on ? inside[i + 1] : inside[i];
          if (end - start > 0.5) {
            pen.line(start, sum - start, end, sum - end, 2.5, false);
          }
          start = null;
        }
      }
    }
  }

  press(x: number, y: number) {
    this.moved = false;
    this.pressed = { x, y };
    // The last one drawn is on top.
    this.held = this.boxes.map((box) => has(box, x, y)).lastIndexOf(true);
    if (this.held >= 0) {
      this.chosen = this.held;
    }
  }

  drag(x: number, y: number) {
    this.moved ||= Math.hypot(x - this.pressed.x, y - this.pressed.y) > 5;
    this.pointer = { x, y };
  }

  release(x: number, y: number) {
    if (this.shape) {
      if (this.held >= 0 && this.moved) {
        this.put(this.held, this.shape.part(x, y));
      } else if (this.held < 0 && this.shape.part(x, y) === this.shape.part(this.pressed.x, this.pressed.y)) {
        this.colour(this.shape.part(x, y));
      }
    }
    this.held = -1;
    this.moved = false;
  }

  key(key: Key) {
    const many = parts(this.circles);
    switch (key) {
      case 'left': this.chosen = (this.chosen + PEOPLE.length - 1) % PEOPLE.length; break;
      case 'right': this.chosen = (this.chosen + 1) % PEOPLE.length; break;
      case 'down': this.at = (this.at + 1) % many; break;
      case 'up': this.at = this.at <= 0 ? many - 1 : this.at - 1; break;
      case 'move':
        this.at = this.at < 0 ? (this.where[this.chosen] + 1) % many : this.at;
        this.put(this.chosen, this.at);
        break;
      case 'colour':
        this.at = Math.max(this.at, 0);
        this.colour(this.at);
        break;
    }
  }
}
