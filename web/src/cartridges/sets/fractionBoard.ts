// Part 4: fractions as points on the line, another one between any two, and why their decimals stop or repeat, as on the desktop
// (FractionBoard in dframework-sets-core).

import { Fraction, NumberLine } from '../learning/fraction';
import type { Exercise, Verdict } from '../learning/learning';
import { RIGHT, wrong } from '../learning/learning';
import type { Pen } from '../relativity/drawings';
import type { Command, Key } from './board';
import { Board, WORDS } from './board';
import { divide } from './division';
import type { Kind } from './numberMap';
import { KINDS, NumberMap, SIGNS, smallest } from './numberMap';
import type { Box, Line } from '../learning/shapes';
import { THICK, arrow, ring, token } from '../learning/shapes';

export type View = 'map' | 'between' | 'decimal';
const VIEWS: View[] = ['map', 'between', 'decimal'];
const LEAST = -2;
const MOST = 3;
/** Few enough that a whole division fits in the picture. */
const BIGGEST = 12;
/** Far enough to make the point. The numbers don't stop there. */
export const FURTHEST = 40;
const ZERO = new Fraction(0);
const ONE = new Fraction(1);
const THIRD = new Fraction(1, 3);
const HALF = new Fraction(1, 2);

export class FractionBoard extends Board {
  view: View = 'map';
  private top = 1;
  private bottom = 2;
  private chosen: Kind | null = null;
  /** The two ends, and the one found between them, if it has been. */
  left = THIRD;
  right = HALF;
  middle: Fraction | null = null;
  /** What the line shows, and what it showed before it was last zoomed. */
  private from = ZERO;
  private to = ONE;
  private was: [Fraction, Fraction] | null = null;
  private zooms = 0;
  private leftChosen = true;
  private readonly map = new NumberMap();
  line: NumberLine | null = null;
  private split = 0;
  private held = false;

  constructor() {
    super(4);
    this.reset();
  }

  arrange(setup: string) {
    this.view = 'map';
    this.top = 1;
    this.bottom = 2;
    this.chosen = null;
    this.held = false;
    this.startBetween();
    for (const each of setup.split('|')) {
      const [what, a] = each.trim().split(' ');
      if (what === 'fraction') {
        [this.top, this.bottom] = a.split('/').map(Number);
      } else if (what === 'view') {
        this.view = a as View;
      } else if (what === 'map') {
        this.chosen = a as Kind;
      } else {
        throw new Error(setup);
      }
    }
  }

  private startBetween() {
    this.left = THIRD;
    this.right = HALF;
    this.middle = null;
    this.from = ZERO;
    this.to = ONE;
    this.was = null;
    this.zooms = 0;
    this.leftChosen = true;
  }

  value() {
    return new Fraction(this.top, this.bottom);
  }

  /** Puts the point here, if it's on the line. */
  set(top: number, bottom: number) {
    this.bottom = Math.max(1, Math.min(BIGGEST, bottom));
    this.top = Math.max(LEAST * this.bottom, Math.min(MOST * this.bottom, top));
    this.changed();
  }

  /** Finds the number halfway between the ends. If there's one already, it becomes an end, and the line zooms in. */
  find() {
    if (this.zooms >= FURTHEST) {
      return;
    }
    if (this.middle) {
      // First from one side and then from the other, so they close in on something in the middle.
      if (this.zooms % 2 === 0) {
        this.right = this.middle;
      } else {
        this.left = this.middle;
      }
      this.was = [this.from, this.to];
      const edge = this.right.minus(this.left).times(new Fraction(1, 4));
      this.from = this.left.minus(edge);
      this.to = this.right.plus(edge);
      this.zooms += 1;
    }
    this.middle = this.left.plus(this.right).times(HALF);
    this.changed();
  }

  /** Moves an end to another place on the line, but never past the other end. */
  private moveEnd(first: boolean, where: Fraction) {
    this.leftChosen = first;
    const fits = where.compare(this.from) >= 0 && where.compare(this.to) <= 0
      && (first ? where.compare(this.right) < 0 : where.compare(this.left) > 0);
    if (fits && !where.equals(first ? this.left : this.right)) {
      if (first) {
        this.left = where;
      } else {
        this.right = where;
      }
      this.middle = null;
      this.changed();
    }
  }

  private notch() {
    return this.to.minus(this.from).times(new Fraction(1, 12));
  }

  protected judge(exercise: Exercise): Verdict {
    if (exercise.kind !== 'point') {
      throw new Error(exercise.kind);
    }
    return this.value().equals(Fraction.read(exercise.wanted)!) ? RIGHT : wrong(WORDS.say('your point', this.written()));
  }

  keys(): string {
    return WORDS.say(`keys 4 ${this.view}`);
  }

  everyKeys(): string[] {
    return VIEWS.map((each) => WORDS.say(`keys 4 ${each}`));
  }

  everyCommands(): string[][] {
    const now = this.view;
    const every = VIEWS.map((each) => {
      this.view = each;
      return this.commands().map(({ label }) => label);
    });
    this.view = now;
    return every;
  }

  commands(): Command[] {
    const views: Command[] = VIEWS.map((each) => ({
      label: WORDS.say(`view ${each}`), help: WORDS.say(`view ${each} help`), on: this.view === each, run: () => { this.view = each; this.changed(); },
    }));
    const button = (name: string, help: string, run: () => void): Command => ({ label: WORDS.say(name), help: WORDS.say(help), run });
    return this.view === 'between' ? [...views,
      button('find', 'find help', () => this.find()),
      button('again', 'again help', () => { this.startBetween(); this.changed(); }),
    ] : [...views,
      button('top less', 'top help', () => this.set(this.top - 1, this.bottom)),
      button('top more', 'top help', () => this.set(this.top + 1, this.bottom)),
      button('bottom less', 'bottom help', () => this.set(this.top, this.bottom - 1)),
      button('bottom more', 'bottom help', () => this.set(this.top, this.bottom + 1)),
    ];
  }

  /** As it is, and not in its lowest terms. */
  private written() {
    return `${this.top}/${this.bottom}`.replace('-', '−');
  }

  lines(): Line[] {
    const lines: Line[] = [];
    const strong = (text: string) => lines.push({ text, strong: true });
    const plain = (text: string) => lines.push({ text, strong: false });
    const { top, bottom, left, right, middle } = this;
    if (this.view === 'between') {
      if (middle) {
        strong(`${left} < ${middle} < ${right}`);
        plain(WORDS.say('between found', String(middle)));
      } else {
        strong(`${left} < ? < ${right}`);
        plain(WORDS.say('between ask'));
      }
      if (this.zooms > 0) {
        plain(WORDS.say('between zoomed', String(ONE.over(this.to.minus(this.from)).floor()).replace(/\B(?=(\d{3})+$)/g, ',')));
      }
      if (this.zooms >= FURTHEST) {
        plain(WORDS.say('between enough'));
      }
      return lines;
    }
    if (this.view === 'decimal') {
      const division = divide(top, bottom);
      strong(`${this.written()} = ${division.decimal}`);
      plain(division.block ? WORDS.say('decimal repeats', division.block) : WORDS.say('decimal stops'));
      plain(bottom === 1 ? WORDS.say('decimal whole') : bottom === 2 ? WORDS.say('decimal two') : WORDS.say('decimal why', bottom, bottom - 1));
      if (division.negative) {
        plain(WORDS.say('decimal negative'));
      }
      return lines;
    }
    const value = this.value();
    const simplest = String(value);
    strong(this.written() === simplest ? simplest : `${this.written()} = ${simplest}`);
    plain(bottom === 1 ? WORDS.say('parts whole') : WORDS.say(Math.abs(top) === 1 ? 'parts one' : 'parts', Math.abs(top), bottom));
    plain(WORDS.say('names', [1n, 2n, 3n].map((i) => `${value.top * i}/${value.bottom * i}`.replace('-', '−')).join(', ')));
    plain(WORDS.say(`home ${smallest(value)}`, simplest));
    if (this.chosen) {
      plain(WORDS.say(`about ${this.chosen}`, SIGNS[this.chosen]));
    }
    return lines;
  }

  paint(pen: Pen, width: number, height: number) {
    if (this.view === 'map') {
      this.paintMap(pen, width, height);
    } else if (this.view === 'between') {
      this.paintBetween(pen, width, height);
    } else {
      this.paintDecimal(pen, width, height);
    }
  }

  private paintMap(pen: Pen, width: number, height: number) {
    const high = pen.lineHeight();
    this.split = Math.max(high * 3.4, height * 0.5);
    const { split } = this;
    const axis = split - high - 10;
    const line = new NumberLine(new Fraction(LEAST), new Fraction(MOST), 16, width - 16);
    this.line = line;
    pen.ink('text');
    pen.line(4, axis, width - 4, axis, THICK, false);
    arrow(pen, width - 2, axis, 1);
    arrow(pen, 2, axis, -1);
    for (const tick of line.ticks(new Fraction(1, this.bottom))) {
      const tall = tick.isWhole() ? 9 : 5;
      pen.line(line.x(tick), axis - tall, line.x(tick), axis + tall, tick.isWhole() ? 2.5 : 1.5, false);
      if (tick.isWhole()) {
        pen.text(String(tick), line.x(tick) - pen.textWidth(String(tick), false) / 2, axis + 9 + pen.ascent(), false);
      }
    }
    const tall = Math.min(high * 1.5, axis - high - 12);
    this.parts(pen, line, axis - 12, tall);
    this.point(pen, this.value(), this.written(), axis, axis - 12 - tall - 6, width, true, true);
    this.map.draw(pen, { x: 1, y: split + 4, width: width - 2, height: height - split - 6 }, 'rationals', this.value(), this.chosen);
  }

  /** Every whole that the fraction reaches into, cut into its parts, with the ones it has filled in. */
  private parts(pen: Pen, line: NumberLine, low: number, tall: number) {
    const { top, bottom } = this;
    const way = top < 0 ? -1 : 1;
    const many = Math.abs(top);
    const wholes = Math.max(1, Math.ceil(many / bottom));
    for (let i = 0; i < wholes * bottom; i++) {
      const a = line.x(new Fraction(way * i, bottom));
      const b = line.x(new Fraction(way * (i + 1), bottom));
      const xs = [a, b, b, a, a];
      const ys = [low - tall, low - tall, low, low, low - tall];
      if (i < many) {
        pen.ink('accentFill');
        pen.polygon(xs, ys, true);
        pen.ink('accent');
        pen.line(a, low, b, low, 4, false);
      }
      pen.ink('text');
      pen.polyline(xs, ys, 1.5);
    }
  }

  /** A point, and its name with the bottom of the letters at `baseline`. */
  private point(pen: Pen, where: Fraction, name: string, axis: number, baseline: number, width: number, solid: boolean, strong: boolean) {
    const x = this.line!.x(where);
    pen.ink('accent');
    if (solid) {
      pen.oval(x - 7, axis - 7, 14, 14, true);
    } else {
      ring(pen, x, axis, 8, 1, 0, []);
    }
    const wide = pen.textWidth(name, strong);
    pen.ink('text');
    pen.text(name, Math.max(2, Math.min(width - wide - 2, x - wide / 2)), baseline, strong);
  }

  private paintBetween(pen: Pen, width: number, height: number) {
    const high = pen.lineHeight();
    this.split = height;
    const axis = this.was ? height - high * 2 - 18 : height * 0.5;
    const line = new NumberLine(this.from, this.to, 16, width - 16);
    this.line = line;
    if (this.was) {
      // Where this line came from: the one before, with the part of it that has been made bigger.
      const before = new NumberLine(this.was[0], this.was[1], 16, width - 16);
      const above = high + 12;
      const a = Math.max(16, before.x(this.from));
      const b = Math.min(width - 16, before.x(this.to));
      const below = axis - high - 20;
      pen.ink('muted');
      pen.text(WORDS.say('line before'), 2, pen.ascent(), false);
      pen.line(16, above, width - 16, above, 2, false);
      pen.ink('accentFill');
      pen.polygon([a, b, width - 16, 16], [above, above, below, below], true);
      pen.ink('accent');
      pen.line(a, above, b, above, 6, false);
      pen.line(a, above, 16, below, 1.5, true);
      pen.line(b, above, width - 16, below, 1.5, true);
    }
    pen.ink('text');
    pen.line(4, axis, width - 4, axis, THICK, false);
    for (const tick of line.ticks(this.notch())) {
      pen.line(line.x(tick), axis - 4, line.x(tick), axis + 4, 1.5, false);
    }
    for (const whole of line.ticks(ONE)) {
      if (!whole.equals(this.left) && !whole.equals(this.right)) {
        pen.text(String(whole), line.x(whole) - pen.textWidth(String(whole), false) / 2, axis + 12 + pen.ascent(), false);
      }
    }
    // The two ends' names are on lines of their own, so long ones don't run into each other.
    this.point(pen, this.left, String(this.left), axis, axis + 12 + pen.ascent(), width, false, this.focused && this.leftChosen);
    this.point(pen, this.right, String(this.right), axis, axis + 12 + high + pen.ascent(), width, false, this.focused && !this.leftChosen);
    if (this.middle) {
      this.point(pen, this.middle, String(this.middle), axis, axis - 13, width, true, true);
    }
  }

  private paintDecimal(pen: Pen, width: number, height: number) {
    this.split = 0;
    const { bottom, top, digits, remainders, loop } = divide(this.top, this.bottom);
    const line = pen.lineHeight();
    const high = Math.min(line * 1.2, height / 9);
    let widest = 0;
    digits.forEach((digit, i) => {
      const into = i === 0 ? top : remainders[i - 1] * 10;
      const last = i === digits.length - 1;
      const row = WORDS.say(last && loop.length ? 'row again' : 'row', into, bottom, digit, remainders[i]);
      pen.ink('text');
      pen.text(row, 2, i * high + pen.ascent(), last);
      widest = Math.max(widest, pen.textWidth(row, last));
    });
    const room = width - widest - 16;
    const wide = Math.max(pen.textWidth('10', true) + 12, line * 1.2);
    if (!loop.length || room < wide * 2.6) {
      return;
    }
    // The remainders that come round again, in a ring.
    const radius = Math.min(room - wide, height - wide - 4) / 2;
    const cx = width - radius - wide / 2 - 2;
    const cy = height / 2;
    const angle = (i: number) => (2 * Math.PI * i) / loop.length - Math.PI / 2;
    const boxes: Box[] = loop.map((_, i) => ({
      x: cx + radius * Math.cos(angle(i)) - wide / 2, y: cy + radius * Math.sin(angle(i)) - line * 0.6, width: wide, height: line * 1.2,
    }));
    pen.ink('text');
    ring(pen, cx, cy, radius, 1, 0, boxes);
    loop.forEach((remainder, i) => {
      // An arrowhead halfway to the next, pointing the way they go.
      const half = angle(i + 0.5);
      const x = cx + radius * Math.cos(half);
      const y = cy + radius * Math.sin(half);
      const dx = -Math.sin(half);
      const dy = Math.cos(half);
      pen.ink('text');
      pen.polygon([x + dx * 7, x - dx * 5 - dy * 7, x - dx * 5 + dy * 7], [y + dy * 7, y - dy * 5 + dx * 7, y - dy * 5 - dx * 7], true);
      token(pen, boxes[i], String(remainder), i === 0);
    });
    const name = WORDS.say('loop');
    if (pen.textWidth(name, false) < 2 * radius - wide) {
      pen.ink('muted');
      pen.text(name, cx - pen.textWidth(name, false) / 2, cy + pen.ascent() / 2, false);
    }
  }

  press(x: number, y: number) {
    this.held = false;
    if (!this.line || this.view === 'decimal') {
      return;
    }
    if (this.view === 'map' && y > this.split) {
      const kind = this.map.at(x, y);
      this.chosen = kind === this.chosen ? null : kind;
      return;
    }
    this.held = true;
    if (this.view === 'between') {
      this.leftChosen = Math.abs(x - this.line.x(this.left)) <= Math.abs(x - this.line.x(this.right));
    }
    this.drag(x, y);
  }

  drag(x: number, _y: number) {
    if (!this.held || !this.line) {
      return;
    }
    if (this.view === 'between') {
      // Pressing an end where it is leaves it, even if it isn't on one of the marks.
      if (Math.abs(x - this.line.x(this.leftChosen ? this.left : this.right)) > 6) {
        this.moveEnd(this.leftChosen, this.line.nearest(x, this.notch()));
      }
    } else {
      const near = Number(this.line.nearest(x, new Fraction(1, this.bottom)).times(new Fraction(this.bottom)).top);
      if (near !== this.top) {
        this.set(near, this.bottom);
      }
    }
  }

  release(_x: number, _y: number) {
    this.held = false;
  }

  key(key: Key) {
    if (key === 'move') {
      this.view = VIEWS[(VIEWS.indexOf(this.view) + 1) % VIEWS.length];
      this.changed();
    } else if (this.view === 'between') {
      const end = this.leftChosen ? this.left : this.right;
      switch (key) {
        case 'left': this.moveEnd(this.leftChosen, end.minus(this.notch())); break;
        case 'right': this.moveEnd(this.leftChosen, end.plus(this.notch())); break;
        case 'colour': this.find(); break;
        default: this.leftChosen = !this.leftChosen;
      }
    } else {
      switch (key) {
        case 'left': this.set(this.top - 1, this.bottom); break;
        case 'right': this.set(this.top + 1, this.bottom); break;
        case 'up': this.set(this.top, this.bottom + 1); break;
        case 'down': this.set(this.top, this.bottom - 1); break;
        default: this.chosen = this.view === 'decimal' || this.chosen === 'rationals' ? null : !this.chosen ? 'naturals' : KINDS[KINDS.indexOf(this.chosen) + 1];
      }
    }
  }
}
