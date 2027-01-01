// Part 2: people in rings that cross, and a name for whatever is coloured, as on the desktop (VennBoard in
// dframework-sets-core).

import type { Exercise, Verdict } from '../learning/learning';
import { Rings } from '../learning/rings';
import { RIGHT, wrong } from '../learning/learning';
import type { Pen } from '../relativity/drawings';
import type { Command, Key } from './board';
import { Board, WORDS } from './board';
import type { Term } from './region';
import { all, nameOf, parts, read, terms } from './region';
import type { Box, Line } from '../learning/shapes';
import { has, token } from '../learning/shapes';

const PEOPLE = WORDS.say('people').split(', ');
/** Where everyone starts: 1 for tea, 2 for coffee and 4 for cake, added up. */
const START = [1, 2, 7, 3, 0, 5];
/** Other ways to write some of them, which are worth knowing. */
const ALSO = ['A′ ∩ B′', 'A′ ∪ B′', 'A ∩ B′', 'B ∩ A′', '(A ∪ B) ∖ (A ∩ B)', 'A′ ∩ B′ ∩ C′', 'A′ ∪ B′ ∪ C′',
  '(A ∩ B) ∪ (A ∩ C)', '(A ∪ B) ∩ (A ∪ C)'];

const ringLabel = (i: number) => WORDS.say('ring', 'ABC'[i], WORDS.say(`thing ${i}`));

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
  shape: Rings | null = null;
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
    // An exercise only makes sense with the rings it starts with, so they can't be changed until it's closed.
    return this.commandsWith(!this.practice.now);
  }

  everyCommands(): string[][] {
    return [this.commandsWith(true).map(({ label }) => label)];
  }

  private commandsWith(rings: boolean): Command[] {
    const choose = (many: number): Command => ({
      label: WORDS.say(many === 2 ? 'two' : 'three'), help: WORDS.say('rings help'), on: this.circles === many,
      run: () => {
        this.circles = many;
        this.colours = 0;
        this.at = -1;
        this.settle();
        this.changed();
      },
    });
    return [...(rings ? [choose(2), choose(3)] : []),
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
    const names = Array.from({ length: circles }, (_, i) => ringLabel(i));
    if (!this.shape?.suits(pen, width, height, circles)) {
      this.shape = new Rings(pen, width, height, names, WORDS.say('everyone'), PEOPLE);
    }
    const shape = this.shape!;
    this.boxes = shape.places(this.where);

    pen.ink('accent');
    this.hatch(pen, shape);
    shape.draw(pen, this.boxes, names, WORDS.say('everyone'));
    if (this.focused && this.at >= 0) {
      shape.mark(pen, this.at);
    }
    const dragging = this.held >= 0 && this.moved;
    this.boxes.forEach((box, i) => {
      if (!(dragging && i === this.held)) {
        token(pen, box, PEOPLE[i], i === this.chosen);
      }
    });
    if (dragging) {
      token(pen, shape.held(this.pointer.x, this.pointer.y), PEOPLE[this.held], true);
    }
  }

  /** Slanting lines across whatever is coloured, which stop at the rings and go round the names. */
  private hatch(pen: Pen, shape: Rings) {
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
