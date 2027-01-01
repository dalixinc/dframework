// Part 4: powers, as dots copied again and again, as two powers put together, and as a list that goes down to the power 0, as on the
// desktop (PowerBoard in dframework-towers-core).

import type { Command, Key } from '../learning/board';
import type { Verdict } from '../learning/learning';
import type { Line } from '../learning/shapes';
import { arrow, token } from '../learning/shapes';
import { strong, verdict } from '../learning/viewsBoard';
import type { Pen } from '../relativity/drawings';
import { Rows } from './rows';
import { TowersBoard, WORDS, commas, raised, within } from './towersBoard';

/** The highest power there's room for, for each number from 0. Any of them can be swapped round. */
export const HIGHEST = [6, 6, 6, 4, 3, 2, 2];
/** The biggest number, and the highest power in the list. */
export const BIGGEST = 6;
export const LISTED = 5;
/** The highest of two powers to be put together. */
export const JOINED = 4;
const GAPS = [0.3, 0.3, 0.9, 0.9, 1.8, 1.8];

const written = (number: number, power: number) => `${number}${raised(power)}`;

/** Each time it's multiplied, everything so far is copied: first across, then down, then across again. */
function drawDots(pen: Pen, of: number, to: number, width: number, height: number) {
  const many = of ** to;
  if (many === 0) {
    return;
  }
  const size = [1, 1];
  const strides: number[] = [];
  let piece = [1, 1];
  for (let i = 0; i < to; i++) {
    piece = [...size];
    strides[i] = size[i % 2] + GAPS[i];
    size[i % 2] += (of - 1) * strides[i];
  }
  const unit = Math.min(36, width / (size[0] + 0.6), height / (size[1] + 0.6));
  const left = 4 + unit * 0.3;
  const top = 2 + unit * 0.3;
  // A line round each of the last copies.
  if (to > 1) {
    pen.ink('muted');
    for (let i = 0; i < of; i++) {
      const x = left + unit * (to % 2 === 1 ? i * strides[to - 1] : 0) - unit * 0.14;
      const y = top + unit * (to % 2 === 0 ? i * strides[to - 1] : 0) - unit * 0.14;
      const right = x + unit * (piece[0] + 0.28);
      const low = y + unit * (piece[1] + 0.28);
      pen.polyline([x, right, right, x, x], [y, y, low, low, y], 1.5);
    }
  }
  pen.ink('accent');
  for (let i = 0; i < many; i++) {
    const at = [0, 0];
    let rest = i;
    for (let j = 0; j < to; j++) {
      at[j % 2] += (rest % of) * strides[j];
      rest = Math.floor(rest / of);
    }
    pen.oval(left + at[0] * unit, top + at[1] * unit, unit, unit, true);
  }
}

export class PowerBoard extends TowersBoard {
  private bigNumber = 0;
  private smallNumber = 0;
  private base = 0;
  private first = 0;
  private second = 0;
  private readonly rows = new Rows();
  private stop = 0;
  private stopsTop = 0;
  private slot = 0;
  private secondLeft = 0;
  /** What's being dragged: 1 for the stops or the first power, 2 for the second, or 0. */
  private held = 0;

  constructor() {
    super(4, ['grow', 'join', 'list']);
    this.reset();
  }

  protected start() {
    [this.bigNumber, this.smallNumber] = [2, 3];
    [this.base, this.first, this.second] = [2, 3, 2];
    this.held = 0;
  }

  protected set(what: string, given: string[]) {
    if (what === 'power') {
      [this.bigNumber, this.smallNumber] = given.map(Number);
    } else if (what === 'join') {
      [this.base, this.first, this.second] = given.map(Number);
    } else {
      throw new Error(what);
    }
  }

  // ---- what there is

  raise(to: number, by: number) {
    const list = this.view === 'list';
    const next = within(list ? 1 : 0, to, BIGGEST);
    const up = within(0, by, list ? LISTED : HIGHEST[next]);
    // 0 to the power 0 is left to How it works.
    if (next > 0 || up > 0) {
      [this.bigNumber, this.smallNumber] = [next, up];
    }
    this.changed();
  }

  /** The list goes further than there's room for in dots, and the dots have 0, which the list hasn't. */
  get number(): number {
    return this.view === 'list' ? Math.max(1, this.bigNumber) : this.bigNumber;
  }

  get power(): number {
    return this.view === 'list' ? Math.min(LISTED, this.smallNumber) : Math.min(HIGHEST[this.bigNumber], this.smallNumber);
  }

  join(of: number, one: number, two: number) {
    this.base = within(2, of, BIGGEST);
    this.first = within(0, one, JOINED);
    this.second = within(0, two, JOINED);
    this.changed();
  }

  private nextBase() {
    this.join(this.base === BIGGEST ? 2 : this.base + 1, this.first, this.second);
  }

  protected judgeView(kind: string, wanted: string): Verdict {
    const want = wanted.split(' ').map(Number);
    const { number, power, base, first, second } = this;
    const shown = WORDS.say('your power', `${written(number, power)} = ${number ** power}`);
    if (kind === 'power') {
      return verdict(number === want[0] && power === want[1], shown);
    }
    if (kind === 'another') {
      // This many, but not as a power of this number.
      return verdict(number ** power === want[0] && number !== want[1], shown);
    }
    const all = base ** (first + second);
    return verdict(base === want[1] && first > 0 && second > 0 && all === want[0], WORDS.say('your power', `${this.both()} = ${commas(all)}`));
  }

  // ---- in words

  private both(): string {
    return `${written(this.base, this.first)} × ${written(this.base, this.second)}`;
  }

  protected say(): Line[] {
    const { base, first, second } = this;
    if (this.view === 'join') {
      const all = first + second;
      return [strong(`${this.both()} = ${written(base, all)}`),
        this.plain('join count', WORDS.say(`lots ${first}`, base), WORDS.say(`lots ${second}`, base), WORDS.say(`lots ${all}`, base)),
        this.plain('join is', base ** first, commas(base ** second), commas(base ** all)),
        ...(first === 0 || second === 0 ? [this.plain('join nothing', written(base, 0))] : [])];
    }
    const { number: of, power: to } = this;
    const value = of ** to;
    const lines = [strong(`${written(of, to)}${to > 1 ? ` = ${Array(to).fill(of).join(' × ')}` : ''} = ${commas(value)}`),
      to === 0 ? this.plain('power none', of)
        : this.plain('power start', of, WORDS.say(`power times ${to}`), Array.from({ length: to + 1 }, (_, i) => commas(of ** i)).join(', '))];
    if (this.view === 'list') {
      lines.push(this.plain('list up', of));
    } else if (of !== to) {
      lines.push(this.plain(value === to ** of ? 'swap same' : 'swap other', `${written(to, of)} = ${to ** of}`));
    }
    return lines;
  }

  protected more(): Command[] {
    const { number, power, base, first, second } = this;
    if (this.view === 'join') {
      return [this.button('next base', () => this.nextBase()),
        this.button('less power one', () => this.join(base, first - 1, second)), this.button('more power one', () => this.join(base, first + 1, second)),
        this.button('less power two', () => this.join(base, first, second - 1)), this.button('more power two', () => this.join(base, first, second + 1))];
    }
    return [...(this.view === 'grow' ? [this.button('swap', () => this.raise(power, number))] : []),
      this.button('less big', () => this.raise(number - 1, power)), this.button('more big', () => this.raise(number + 1, power)),
      this.button('less small', () => this.raise(number, power - 1)), this.button('more small', () => this.raise(number, power + 1))];
  }

  // ---- the picture

  protected draw(pen: Pen, width: number, height: number) {
    const { number, power } = this;
    if (this.view === 'grow') {
      this.drawGrow(pen, width, height);
    } else if (this.view === 'join') {
      this.drawJoin(pen, width, height);
    } else {
      const text = width * 0.12;
      this.rows.draw(pen, width, height, LISTED + 1, LISTED - power, text, text + pen.textWidth('6⁵ = 7,776', true) + 30,
        (row) => `${written(number, LISTED - row)} = ${commas(number ** (LISTED - row))}`,
        (row) => (row === LISTED ? WORDS.say('list start') : `${number} × ${commas(number ** (LISTED - row - 1))}`));
    }
  }

  private drawGrow(pen: Pen, width: number, height: number) {
    const { number: of, power: to } = this;
    const tall = pen.lineHeight() + 6;
    this.stopsTop = height - tall - 3;
    const { stopsTop } = this;
    drawDots(pen, of, to, width - 8, stopsTop - 10);

    // Every stop on the way from 1, to press or drag along.
    const stops = HIGHEST[of] + 1;
    this.stop = Math.min(72, (width - 8) / stops);
    for (let i = of === 0 ? 1 : 0; i < stops; i++) {
      const x = 4 + i * this.stop;
      if (i > 0) {
        pen.ink('muted');
        arrow(pen, x - 1, stopsTop + tall / 2, 1);
      }
      token(pen, { x: x + 2, y: stopsTop, width: this.stop - 16, height: tall }, String(of ** i), i === to);
    }
  }

  private drawJoin(pen: Pen, width: number, height: number) {
    const { base, first, second } = this;
    const text = pen.lineHeight();
    const sign = pen.textWidth(' × ', true);
    this.slot = Math.min(50, (width - 12 - sign) / (2 * JOINED));
    const { slot } = this;
    this.secondLeft = 4 + JOINED * slot + sign;
    const { secondLeft } = this;
    const high = Math.max(text + 2, Math.min(36, (height - 2 * text - 16) / 2));
    const top = text + 4;
    const all = first + second;
    pen.ink('text');
    pen.text(written(base, first), 6, pen.ascent(), true);
    pen.text(written(base, second), secondLeft + 2, pen.ascent(), true);
    pen.text(' × ', 4 + JOINED * slot, top + (high - text) / 2 + pen.ascent(), true);
    for (let i = 0; i < JOINED; i++) {
      this.chip(pen, 4 + i * slot, top, high, i < first ? 1 : 0);
      this.chip(pen, secondLeft + i * slot, top, high, i < second ? 2 : 0);
    }
    for (let i = 0; i < all; i++) {
      this.chip(pen, 4 + i * slot, top + high + 8, high, i < first ? 1 : 2);
    }
    pen.ink('text');
    pen.text(`${written(base, all)} = ${commas(base ** all)}`, 6, top + 2 * high + 12 + pen.ascent(), true);
  }

  /** One of the numbers being multiplied: round for the first power, square for the second, and a line where there could be another. */
  private chip(pen: Pen, x: number, y: number, high: number, which: number) {
    const { slot } = this;
    const right = x + slot - 3;
    const name = String(this.base);
    if (which === 0) {
      pen.ink('muted');
      pen.line(x + 8, y + high - 2, right - 8, y + high - 2, 2, false);
    } else if (which === 1) {
      token(pen, { x: x + 2, y, width: slot - 5, height: high }, name, true);
    } else {
      pen.ink('text');
      pen.polyline([x + 2, right, right, x + 2, x + 2], [y, y, y + high, y + high, y], 2.5);
      pen.text(name, x + 2 + (slot - 5 - pen.textWidth(name, true)) / 2, y + (high - pen.lineHeight()) / 2 + pen.ascent(), true);
    }
  }

  // ---- the mouse and the keys

  protected down(x: number, y: number) {
    this.held = 0;
    if (this.view === 'grow') {
      this.held = this.stop > 0 && y > this.stopsTop - 4 ? 1 : 0;
    } else if (this.view === 'join') {
      this.held = x < this.secondLeft - 4 ? 1 : 2;
    } else if (this.rows.drawn) {
      this.raise(this.number, LISTED - this.rows.at(y));
    }
    this.move(x, y);
  }

  protected move(x: number, _y: number) {
    if (this.held === 0 || (this.view === 'join' && this.slot <= 0)) {
      return;
    }
    if (this.view === 'grow') {
      this.raise(this.number, Math.floor((x - 4) / this.stop));
    } else if (this.held === 1) {
      this.join(this.base, Math.round((x - 4) / this.slot), this.second);
    } else {
      this.join(this.base, this.first, Math.round((x - this.secondLeft) / this.slot));
    }
  }

  protected up() {
    this.held = 0;
  }

  protected tap(key: Key) {
    const { number, power, base, first, second } = this;
    if (this.view === 'grow') {
      switch (key) {
        case 'left': this.raise(number, power - 1); break;
        case 'right': this.raise(number, power + 1); break;
        case 'up': this.raise(number + 1, power); break;
        case 'down': this.raise(number - 1, power); break;
        default: this.raise(power, number);
      }
    } else if (this.view === 'join') {
      switch (key) {
        case 'left': this.join(base, first - 1, second); break;
        case 'right': this.join(base, first + 1, second); break;
        case 'up': this.join(base, first, second + 1); break;
        case 'down': this.join(base, first, second - 1); break;
        default: this.nextBase();
      }
    } else {
      switch (key) {
        case 'left': this.raise(number - 1, power); break;
        case 'right': this.raise(number + 1, power); break;
        case 'up': this.raise(number, power + 1); break;
        case 'down': this.raise(number, power - 1); break;
        default:
      }
    }
  }

  stopAt(which: number): [number, number] {
    return [4 + (which + 0.4) * this.stop, this.stopsTop + 8];
  }
}
