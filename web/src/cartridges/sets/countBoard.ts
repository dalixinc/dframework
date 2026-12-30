// Part 3: walks along a line of numbers, which run out until zero and the negative numbers are there, as on the desktop
// (CountBoard in dframework-sets-core).

import { Fraction, NumberLine } from '../learning/fraction';
import type { Exercise, Verdict } from '../learning/learning';
import { RIGHT, wrong } from '../learning/learning';
import type { Pen } from '../relativity/drawings';
import type { Command, Key } from './board';
import { Board, WORDS } from './board';
import type { Kind } from './numberMap';
import { NumberMap, SIGNS, arrow } from './numberMap';
import type { Line } from './shapes';
import { THICK, ring } from './shapes';

export const LEAST = -6;
export const MOST = 10;
const ONE = new Fraction(1);
const signed = (number: number) => String(new Fraction(number));

export class CountBoard extends Board {
  /** How many of the numbers there are: 1 for the counting numbers, 2 with zero, and 3 for the integers. */
  private numbers = 3;
  start = 1;
  end = 1;
  private chosen: Kind | null = null;
  private readonly map = new NumberMap();
  private line: NumberLine | null = null;
  private split = 0;
  private held: 'start' | 'end' | null = null;

  constructor() {
    super(3);
    this.reset();
  }

  arrange(setup: string) {
    this.numbers = 3;
    this.start = 1;
    this.end = 1;
    this.chosen = null;
    this.held = null;
    for (const each of setup.split('|')) {
      const [what, a, b] = each.trim().split(' ');
      if (what === 'numbers') {
        this.numbers = Number(a);
      } else if (what === 'walk') {
        this.start = Number(a);
        this.end = this.start + Number(b);
      } else if (what === 'map') {
        this.chosen = a as Kind;
      } else {
        throw new Error(setup);
      }
    }
  }

  private least() {
    return [1, 0, LEAST][this.numbers - 1];
  }

  /** Whether there's such a number yet. */
  exists(number: number) {
    return number >= this.least();
  }

  walk(from: number, to: number) {
    this.start = Math.max(this.least(), Math.min(MOST, from));
    this.end = Math.max(LEAST, Math.min(MOST, to));
    this.changed();
  }

  private use(which: number) {
    this.numbers = which;
    if (which < 3 && this.chosen === 'integers') {
      this.chosen = null;
    }
    this.walk(this.start, this.end);
  }

  protected judge(exercise: Exercise): Verdict {
    const [from, by] = exercise.wanted.split(' ').map(Number);
    let right: boolean;
    switch (exercise.kind) {
      case 'walk': right = this.start === from && this.end - this.start === by; break;
      // An answer that only zero gives: it starts at a counting number, and lands on 0.
      case 'zero': right = this.start >= 1 && this.end === 0; break;
      default: throw new Error(exercise.kind);
    }
    return right ? RIGHT : wrong(WORDS.say('your walk', this.sum()));
  }

  commands(): Command[] {
    return [
      ...[1, 2, 3].map((which) => ({ label: WORDS.say(`numbers ${which}`), help: WORDS.say('numbers help'), on: this.numbers === which, run: () => this.use(which) })),
      { label: WORDS.say('step left'), help: WORDS.say('step help'), run: () => this.walk(this.start, this.end - 1) },
      { label: WORDS.say('step right'), help: WORDS.say('step help'), run: () => this.walk(this.start, this.end + 1) },
    ];
  }

  /** Such as "3 − 5". */
  private sum() {
    const { start, end } = this;
    return signed(start) + (end < start ? ` − ${start - end}` : ` + ${end - start}`);
  }

  lines(): Line[] {
    const { start, end } = this;
    const steps = Math.abs(end - start);
    const there = this.exists(end);
    const lines = [
      { text: `${this.sum()} = ${there ? signed(end) : '?'}`, strong: true },
      { text: steps === 0 ? WORDS.say('walk none', signed(start))
        : WORDS.say((steps === 1 ? 'walk one ' : 'walk ') + (end < start ? 'left' : 'right'), signed(start), steps), strong: false },
      { text: there ? WORDS.say(end > 0 ? 'lands natural' : end === 0 ? 'lands zero' : 'lands negative', signed(end))
        : WORDS.say(`lands nowhere ${this.numbers}`), strong: false },
    ];
    if (this.chosen) {
      lines.push({ text: WORDS.say(`about ${this.chosen}`, SIGNS[this.chosen]), strong: false });
    }
    return lines;
  }

  x(number: number) {
    return this.line!.x(new Fraction(number));
  }

  paint(pen: Pen, width: number, height: number) {
    const { numbers, start, end } = this;
    const high = pen.lineHeight();
    this.split = Math.max(high * 3.4, height * 0.5);
    const { split } = this;
    const axis = split - high - 10;
    this.line = new NumberLine(new Fraction(LEAST), new Fraction(MOST), 16, width - 16);
    const step = (width - 32) / (MOST - LEAST);

    // The line itself, which stops where the numbers do, and goes on past the last one.
    pen.ink('text');
    pen.line(numbers === 3 ? 4 : this.x(this.least()), axis, width - 4, axis, THICK, false);
    arrow(pen, width - 2, axis, 1);
    if (numbers === 3) {
      arrow(pen, 2, axis, -1);
    }
    const every = pen.textWidth(signed(LEAST), true) + 4 < step;
    for (let i = this.least(); i <= MOST; i++) {
      pen.ink('text');
      pen.line(this.x(i), axis - 6, this.x(i), axis + 6, 2.5, false);
      const marked = i === start || i === end;
      if (every || marked || i % 2 === 0) {
        pen.text(signed(i), this.x(i) - pen.textWidth(signed(i), marked) / 2, axis + 9 + pen.ascent(), marked);
      }
    }
    this.hops(pen, axis, Math.min(axis - 8, Math.max(step * 1.3, 16)));
    // The start is filled in, and the end is a ring, so they can be told apart without colour.
    pen.ink('accent');
    pen.oval(this.x(start) - 7, axis - 7, 14, 14, true);
    const there = this.exists(end);
    ring(pen, this.x(end), axis, 9, there ? 1 : 20, there ? 0 : 20, []);
    if (!there) {
      pen.ink('text');
      pen.text('?', this.x(end) - pen.textWidth('?', true) / 2, axis + 9 + pen.ascent(), true);
    }

    this.map.draw(pen, { x: 1, y: split + 4, width: width - 2, height: height - split - 6 }, numbers === 3 ? 'integers' : 'naturals',
      there ? new Fraction(end) : null, this.chosen);
  }

  /** One hop for each step. A hop to where there's no number is broken. */
  private hops(pen: Pen, axis: number, high: number) {
    const way = this.end < this.start ? -1 : 1;
    pen.ink('accent');
    for (let at = this.start; at !== this.end; at += way) {
      const from = this.x(at);
      const to = this.x(at + way);
      const xs: number[] = [];
      const ys: number[] = [];
      for (let i = 0; i <= 12; i++) {
        const angle = (Math.PI * i) / 12;
        xs.push((from + to) / 2 - ((to - from) / 2) * Math.cos(angle));
        ys.push(axis - 8 - (high - 8) * Math.sin(angle));
      }
      if (this.exists(at + way)) {
        pen.polyline(xs, ys, 2.5);
      } else {
        for (let i = 0; i < 12; i += 2) {
          pen.line(xs[i], ys[i], xs[i + 1], ys[i + 1], 2.5, false);
        }
      }
    }
  }

  private nearest(x: number) {
    return Number(this.line!.nearest(x, ONE).top);
  }

  press(x: number, y: number) {
    this.held = null;
    if (!this.line) {
      return;
    }
    if (y > this.split) {
      const kind = this.map.at(x, y);
      this.chosen = kind === this.chosen ? null : kind;
    } else if (this.start !== this.end && Math.abs(x - this.x(this.start)) < 11) {
      this.held = 'start';
    } else {
      this.held = 'end';
      this.walk(this.start, this.nearest(x));
    }
  }

  drag(x: number, _y: number) {
    if (this.held === 'start') {
      this.walk(this.nearest(x), this.end);
    } else if (this.held === 'end') {
      this.walk(this.start, this.nearest(x));
    }
  }

  release(_x: number, _y: number) {
    this.held = null;
  }

  key(key: Key) {
    switch (key) {
      case 'left': this.walk(this.start, this.end - 1); break;
      case 'right': this.walk(this.start, this.end + 1); break;
      case 'up': this.walk(this.start + 1, this.end); break;
      case 'down': this.walk(this.start - 1, this.end); break;
      case 'move': this.use((this.numbers % 3) + 1); break;
      default: this.chosen = !this.chosen ? 'naturals' : this.chosen === 'naturals' && this.numbers === 3 ? 'integers' : null;
    }
  }
}
