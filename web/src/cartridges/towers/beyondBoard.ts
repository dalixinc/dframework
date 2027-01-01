// Part 3: multiplying fractions, as part of a part of one whole, and negative numbers, as turning round on the number line, as on the
// desktop (BeyondBoard in dframework-towers-core).

import type { Command, Key } from '../learning/board';
import { Fraction, NumberLine } from '../learning/fraction';
import type { Verdict } from '../learning/learning';
import type { Box, Line } from '../learning/shapes';
import { THICK, arrow, has, hop, label, ring } from '../learning/shapes';
import { strong, verdict } from '../learning/viewsBoard';
import type { Pen } from '../relativity/drawings';
import { handle } from './multiplyBoard';
import { TowersBoard, WORDS, count, signed, within } from './towersBoard';

/** The biggest bottom of a fraction. */
export const PIECES = 6;
/** How many wholes there's room for, each way. */
const WHOLES = 2;
/** How far the first number goes from 0, and how far the second does. */
export const TIMES = 3;
export const NUMBER = 4;
const ONE = new Fraction(1);

/** As it's shown: 2/4 stays 2/4, but a bottom of 1 needn't be said. */
const written = (top: number, bottom: number) => (bottom === 1 ? String(top) : `${top}/${bottom}`);

const between = (pen: Pen, sign: string, x: number, y: number) => pen.text(sign, x, y - pen.lineHeight() / 2 + pen.ascent(), true);

/** Turning round, as a big curve from one side of 0 to the other, with an arrowhead where it ends. */
function swing(pen: Pen, from: number, to: number, y: number, high: number) {
  const angles = Array.from({ length: 25 }, (_, i) => (Math.PI * i) / 24);
  pen.ink('text');
  pen.polyline(angles.map((angle) => (from + to) / 2 - ((to - from) / 2) * Math.cos(angle)), angles.map((angle) => y - high * Math.sin(angle)), 2);
  const way = to > from ? 1 : -1;
  const middle = (from + to) / 2;
  pen.polygon([to, to - 6, to + 6], [y + 2, y - 9, y - 9], true);
  pen.polygon([middle + way * 7, middle - way * 4, middle - way * 4], [y - high, y - high - 1.5, y - high + 6], true);
}

export class BeyondBoard extends TowersBoard {
  /** The first number's top and bottom, then the second's. */
  sides: number[] = [];
  private chosen = 0;
  private times = 0;
  private number = 0;
  private left = 0;
  private top = 0;
  private across = 0;
  private tall = 0;
  private readonly numbers: Box[] = [];
  private line: NumberLine | null = null;
  private firstRow = 0;
  private rowHeight = 0;
  private held = false;

  constructor() {
    super(3, ['part', 'turn', 'pattern']);
    this.reset();
  }

  protected start() {
    this.sides = [1, 2, 1, 3];
    this.times = -3;
    this.number = -2;
    this.chosen = 0;
    this.held = false;
  }

  protected set(what: string, given: string[]) {
    if (what === 'sides') {
      this.sides = given.map(Number);
    } else if (what === 'times') {
      [this.times, this.number] = given.map(Number);
    } else {
      throw new Error(what);
    }
  }

  // ---- what there is

  private get one(): Fraction {
    return new Fraction(this.sides[0], this.sides[1]);
  }

  private get two(): Fraction {
    return new Fraction(this.sides[2], this.sides[3]);
  }

  private tops(one: number, two: number) {
    this.sides[0] = within(0, one, WHOLES * this.sides[1]);
    this.sides[2] = within(0, two, WHOLES * this.sides[3]);
    this.changed();
  }

  /** Changes the chosen number. A new bottom keeps the top, unless there isn't room for that many. */
  private change(by: number) {
    const { chosen, sides } = this;
    if (chosen % 2 === 1) {
      sides[chosen] = within(1, sides[chosen] + by, PIECES);
    }
    this.tops(sides[0] + (chosen === 0 ? by : 0), sides[2] + (chosen === 2 ? by : 0));
  }

  private turnPicture() {
    const [a, b, c, d] = this.sides;
    this.sides = [c, d, a, b];
    this.changed();
  }

  multiply(one: number, two: number) {
    this.times = within(-TIMES, one, TIMES);
    this.number = within(-NUMBER, two, NUMBER);
    this.changed();
  }

  protected judgeView(kind: string, wanted: string): Verdict {
    const { one, two, times, number } = this;
    if (kind === 'negatives') {
      return verdict(times < 0 && number < 0 && times * number === Number(wanted), WORDS.say('your turn', this.product(times)));
    }
    const want = wanted.split(' ').map((each) => Fraction.read(each)!);
    if (kind === 'sides') {
      // 2/4 is as good as 1/2.
      return verdict(one.equals(want[0]) && two.equals(want[1]), WORDS.say('your sides', this.both()));
    }
    const made = one.times(two);
    const right = made.equals(want[0]);
    return verdict(right && one.compare(ONE) < 0 && two.compare(ONE) < 0, right ? WORDS.say('your product size') : WORDS.say('your product', String(made)));
  }

  // ---- in words

  private both(): string {
    const [a, b, c, d] = this.sides;
    return `${written(a, b)} × ${written(c, d)}`;
  }

  /** Such as "−3 × −2 = 6". */
  private product(by: number): string {
    return `${signed(by)} × ${signed(this.number)} = ${signed(by * this.number)}`;
  }

  protected say(): Line[] {
    const { times, number } = this;
    if (this.view === 'part') {
      return this.sayPart();
    }
    if (this.view === 'turn') {
      return this.sayTurn();
    }
    return [strong(this.product(times)),
      number === 0 ? this.plain('pattern same') : this.plain(number < 0 ? 'pattern more' : 'pattern less', signed(number), Math.abs(number)),
      this.signs()];
  }

  private sayPart(): Line[] {
    const [a, b, c, d] = this.sides;
    const pieces = b * d;
    const coloured = a * c;
    const raw = written(coloured, pieces);
    const least = String(new Fraction(coloured, pieces));
    const other = written(c, d);
    const size = this.one.compare(ONE);
    return [strong(`${this.both()} = ${raw}${least === raw ? '' : ` = ${least}`}`),
      this.plain('pieces', pieces, count('pieces is', coloured)),
      ...(b === 1 && a > 1 && c > 0 ? [this.plain('again', this.both(), Array(a).fill(other).join(' + '))] : []),
      coloured === 0 ? this.plain('part none') : size === 0 ? this.plain('part same', other)
        : this.plain(size < 0 ? 'part smaller' : 'part bigger', other, written(a, b)),
      this.plain('changing', WORDS.say(`number ${this.chosen + 1}`))];
  }

  private sayTurn(): Line[] {
    const { times, number } = this;
    const many = Math.abs(times);
    return [strong(this.product(times)),
      ...(many === 0 ? [this.plain('turn none')] : number === 0 ? [this.plain('turn nowhere')]
        : [this.plain('turn steps', count('steps', many), signed(number), signed(many * number)),
          ...(times < 0 ? [this.plain('turn then', signed(times * number))] : [])]),
      this.signs()];
  }

  private signs(): Line {
    const { times, number } = this;
    return this.plain(`signs ${times * number === 0 ? 0 : 1 + Number(times < 0) + Number(number < 0)}`);
  }

  protected more(): Command[] {
    const { times, number } = this;
    const second = [this.button('less number', () => this.multiply(times, number - 1)), this.button('more number', () => this.multiply(times, number + 1))];
    switch (this.view) {
      case 'part': return [
        this.button('turn round', () => this.turnPicture()), this.button('next number', () => { this.chosen = (this.chosen + 1) % 4; }),
        this.button('fewer', () => this.change(-1)), this.button('more', () => this.change(1))];
      case 'turn': return [
        this.button('turn sign', () => this.multiply(-times, number)),
        this.button('less times', () => this.multiply(times - 1, number)), this.button('more times', () => this.multiply(times + 1, number)), ...second];
      default: return second;
    }
  }

  // ---- the picture

  protected draw(pen: Pen, width: number, height: number) {
    if (this.view === 'part') {
      this.drawPart(pen, width, height);
    } else if (this.view === 'turn') {
      this.drawTurn(pen, width, height);
    } else {
      this.drawPattern(pen, width, height);
    }
  }

  private drawPart(pen: Pen, width: number, height: number) {
    const [a, b, c, d] = this.sides;
    const text = pen.lineHeight();
    const digits = pen.textWidth('36', true) + 10;
    const signs = pen.textWidth(' × ', true);
    const sum = 3 * digits + 2 * signs;
    this.left = pen.textWidth('12/6', true) + 10;
    this.top = text + 6;
    this.across = (width - this.left - sum - 24) / WHOLES;
    this.tall = (height - this.top - 9) / WHOLES;
    const { left, top, across, tall } = this;
    const wide = (across * c) / d;
    const high = (tall * a) / b;

    pen.ink('accentFill');
    pen.polygon([left, left + wide, left + wide, left], [top, top, top + high, top + high], true);
    // The pieces of one whole, and of anything coloured beyond it.
    pen.ink('muted');
    const farAcross = Math.max(across, wide);
    const farDown = Math.max(tall, high);
    for (let i = 1; i < WHOLES * b; i++) {
      const y = top + (tall * i) / b;
      if (y < top + farDown - 0.5) {
        pen.line(left, y, left + farAcross, y, 1, false);
      }
    }
    for (let i = 1; i < WHOLES * d; i++) {
      const x = left + (across * i) / d;
      if (x < left + farAcross - 0.5) {
        pen.line(x, top, x, top + farDown, 1, false);
      }
    }
    pen.ink('text');
    pen.polyline([left, left + across, left + across, left, left], [top, top, top + tall, top + tall, top], 4);
    if (high <= tall && text + 6 < tall) {
      pen.text(WORDS.say('whole'), left, top + tall + 6 + pen.ascent(), false);
    }
    pen.ink('accent');
    pen.polyline([left, left + wide, left + wide, left, left], [top, top, top + high, top + high, top], THICK);
    pen.ink('text');
    label(pen, written(c, d), left + wide / 2, 2 + pen.ascent(), width, true);
    const beside = written(a, b);
    pen.text(beside, left - 6 - pen.textWidth(beside, true), top + Math.max(0, (high - text) / 2) + pen.ascent(), true);
    handle(pen, left + wide, top + high);

    // The same thing in numbers, where each can be chosen.
    const x = width - sum - 2;
    const y = Math.max(text + 2, height / 2 - 1);
    this.fraction(pen, x, y, digits, a, b, 0);
    between(pen, ' × ', x + digits, y);
    this.fraction(pen, x + digits + signs, y, digits, c, d, 2);
    between(pen, ' = ', x + 2 * digits + signs, y);
    this.fraction(pen, x + 2 * (digits + signs), y, digits, a * c, b * d, -1);
  }

  /** A fraction with its line at `y`. The chosen number has a box round it. */
  private fraction(pen: Pen, x: number, y: number, wide: number, over: number, under: number, which: number) {
    const text = pen.lineHeight();
    pen.ink('text');
    pen.line(x + 2, y, x + wide - 2, y, 2, false);
    [over, under].forEach((number, i) => {
      const box = { x, y: i === 0 ? y - text - 2 : y + 2, width: wide, height: text };
      const name = String(number);
      pen.text(name, x + (wide - pen.textWidth(name, true)) / 2, box.y + pen.ascent(), true);
      if (which >= 0) {
        this.numbers[which + i] = box;
        if (which + i === this.chosen) {
          const right = x + wide - 1;
          const low = box.y + text;
          pen.ink('accent');
          pen.polyline([x + 1, right, right, x + 1, x + 1], [box.y, box.y, low, low, box.y], 2.5);
          pen.ink('text');
        }
      }
    });
  }

  private drawTurn(pen: Pen, width: number, height: number) {
    const { times, number } = this;
    const most = TIMES * NUMBER;
    const text = pen.lineHeight();
    const axis = height - text - 12;
    this.line = new NumberLine(new Fraction(-most), new Fraction(most), 20, width - 20);
    const x = (at: number) => this.x(at);
    const step = x(1) - x(0);
    pen.ink('text');
    pen.line(4, axis, width - 4, axis, THICK, false);
    arrow(pen, width - 2, axis, 1);
    arrow(pen, 2, axis, -1);
    const end = times * number;
    const many = Math.abs(times);
    const before = many * number;
    for (let i = -most; i <= most; i++) {
      pen.line(x(i), axis - 5, x(i), axis + 5, i === 0 ? 4 : 2, false);
      // Every fourth has its number if there's room, and the ones that matter always do.
      const marked = i === end || i === before;
      const wide = pen.textWidth('−12', true);
      if (marked || (Math.abs(i - end) * step > wide && Math.abs(i - before) * step > wide && i % 4 === 0)) {
        pen.text(signed(i), x(i) - pen.textWidth(signed(i), marked) / 2, axis + 9 + pen.ascent(), marked);
      }
    }
    const room = axis - 12;
    const rise = Math.min(room * 0.4, Math.max(12, Math.abs(number) * step * 0.5));
    for (let i = 0; i < many && number !== 0; i++) {
      if (times < 0) {
        pen.ink('text');
        hop(pen, x(i * number), x((i + 1) * number), axis - 8, rise, true);
      }
      pen.ink('accent');
      const way = times < 0 ? -number : number;
      hop(pen, x(i * way), x((i + 1) * way), axis - 8, rise, false);
    }
    if (times < 0 && number !== 0) {
      swing(pen, x(before), x(end), axis - 10, room * 0.96);
    }
    pen.ink('text');
    pen.oval(x(0) - 5, axis - 5, 10, 10, true);
    pen.ink('accent');
    pen.oval(x(number) - 6, axis - 6, 12, 12, true);
    ring(pen, x(end), axis, 9, 1, 0, []);
  }

  x(at: number): number {
    return this.line!.x(new Fraction(at));
  }

  private drawPattern(pen: Pen, width: number, height: number) {
    const { times, number } = this;
    const all = 2 * TIMES + 1;
    this.rowHeight = Math.max(pen.lineHeight() + 3, height / all);
    const { rowHeight } = this;
    const fit = Math.max(1, Math.min(all, Math.floor(height / rowHeight + 0.01)));
    // Rows go from 3 down to -3. If they don't all fit, the chosen one is kept in the middle.
    this.firstRow = within(0, TIMES - times - Math.floor(fit / 2), all - fit);
    const sums = width * 0.12;
    const more = sums + pen.textWidth('−3 × −4 = −12', true) + 30;
    for (let i = 0; i < fit; i++) {
      const by = TIMES - this.firstRow - i;
      const y = i * rowHeight;
      if (by === times) {
        pen.ink('accentFill');
        pen.polygon([4, width - 4, width - 4, 4], [y + 1, y + 1, y + rowHeight - 1, y + rowHeight - 1], true);
        pen.ink('accent');
        pen.polyline([4, width - 4, width - 4, 4, 4], [y + 1, y + 1, y + rowHeight - 1, y + rowHeight - 1, y + 1], 2.5);
      }
      const baseline = y + (rowHeight - pen.lineHeight()) / 2 + pen.ascent();
      pen.ink('text');
      pen.text(this.product(by), sums, baseline, by === times);
      if (by < TIMES) {
        pen.ink('muted');
        pen.text(number === 0 ? WORDS.say('no change') : WORDS.say(number < 0 ? 'more than' : 'less than', Math.abs(number)), more, baseline, false);
      }
    }
  }

  // ---- the mouse and the keys

  protected down(x: number, y: number) {
    this.held = false;
    if (this.view === 'part') {
      const pressed = this.numbers.findIndex((box) => has(box, x, y));
      if (pressed >= 0) {
        this.chosen = pressed;
        return;
      }
      this.held = this.across > 0 && x < this.left + WHOLES * this.across + 12;
      this.move(x, y);
    } else if (this.view === 'turn') {
      this.held = this.line !== null;
      this.move(x, y);
    } else if (this.rowHeight > 0) {
      this.multiply(TIMES - this.firstRow - Math.floor(y / this.rowHeight), this.number);
    }
  }

  protected move(x: number, y: number) {
    if (!this.held) {
      return;
    }
    if (this.view === 'part') {
      this.tops(Math.round(((y - this.top) / this.tall) * this.sides[1]), Math.round(((x - this.left) / this.across) * this.sides[3]));
    } else if (this.view === 'turn') {
      this.multiply(this.times, Number(this.line!.nearest(x, ONE).top));
    }
  }

  protected up() {
    this.held = false;
  }

  protected tap(key: Key) {
    const { times, number } = this;
    if (this.view === 'part') {
      switch (key) {
        case 'left': this.chosen = (this.chosen + 3) % 4; break;
        case 'right': this.chosen = (this.chosen + 1) % 4; break;
        case 'up': this.change(1); break;
        case 'down': this.change(-1); break;
        default: this.turnPicture();
      }
      return;
    }
    switch (key) {
      case 'left': this.multiply(times, number - 1); break;
      case 'right': this.multiply(times, number + 1); break;
      case 'up': this.multiply(times + 1, number); break;
      case 'down': this.multiply(times - 1, number); break;
      default:
        if (this.view === 'turn') {
          this.multiply(-times, number);
        }
    }
  }

  corner(tall: Fraction, wide: Fraction): [number, number] {
    return [this.left + this.across * wide.roughly(), this.top + this.tall * tall.roughly()];
  }
}
