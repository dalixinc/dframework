// Part 5: towers of powers, worked out from the top down, and every digit of what they come to, as on the desktop (TowerBoard in
// dframework-towers-core).

import type { Command, Key } from '../learning/board';
import type { Verdict } from '../learning/learning';
import type { Line } from '../learning/shapes';
import { THICK, wrap } from '../learning/shapes';
import { strong, verdict } from '../learning/viewsBoard';
import type { Pen } from '../relativity/drawings';
import { handle } from './multiplyBoard';
import { TowersBoard, WORDS, commas, raised, within } from './towersBoard';

/** The highest tower of each number, from 1. The highest of 2s and up is too big to write. */
export const HIGHEST = [0, 6, 6, 4, 4, 4];
/** Nothing bigger than this is used as a power, since what it makes would be too big to write. */
const LIMIT = 65536n;
/** A number with more digits than this is described, and not written. */
const SHORT = 20;
const GROUP = 10;

const digitsIn = (value: bigint) => String(value).length;
/** The number itself if it's short enough, or how long it is. */
const named = (value: bigint | null) => (value === null ? WORDS.say('too big')
  : digitsIn(value) > SHORT ? WORDS.say('has digits', commas(digitsIn(value))) : commas(value));

export class TowerBoard extends TowersBoard {
  private number = 0;
  private height = 0;
  /** How many times the top two have been worked out. */
  private worked = 0;
  /** The first digit that's showing, from 0. */
  private from = 0;
  /** What each tower of this number comes to, from 1 high: null if it's too big. */
  private values: (bigint | null)[] = [];
  private valuesOf = 0;
  digits = '';
  private topX = 0;
  private topY = 0;
  /** How many digits there's room for. */
  private room = 0;
  private barX = 0;
  private barHeight = 0;
  private held = false;

  constructor() {
    super(5, ['tower', 'digits']);
    this.reset();
  }

  protected start() {
    [this.number, this.height, this.worked, this.from] = [2, 3, 0, 0];
    this.held = false;
    this.workOut();
  }

  protected set(what: string, given: string[]) {
    if (what === 'tower') {
      [this.number, this.height] = given.map(Number);
      this.workOut();
    } else if (what === 'worked') {
      this.worked = this.height - 1;
    } else {
      throw new Error(what);
    }
  }

  // ---- what there is

  build(of: number, high: number) {
    this.number = within(1, of, HIGHEST.length - 1);
    this.height = within(1, high, HIGHEST[this.number]);
    this.worked = 0;
    this.from = 0;
    this.workOut();
    this.changed();
  }

  private workOut() {
    if (this.valuesOf !== this.number) {
      this.valuesOf = this.number;
      this.values = [];
      let value: bigint | null = BigInt(this.number);
      for (let i = 0; i < HIGHEST[this.number]; i++) {
        this.values.push(value);
        value = value === null || value > LIMIT ? null : BigInt(this.number) ** value;
      }
    }
    const all = this.values[this.height - 1];
    this.digits = all === null ? '' : String(all);
  }

  private get finished(): boolean {
    return this.worked === this.height - 1;
  }

  /** Works out the top two, or if there's only one left, starts again. */
  private work() {
    this.worked = this.finished ? 0 : this.worked + 1;
    this.changed();
  }

  private turnTo(digit: number) {
    this.from = within(0, digit, Math.max(0, this.digits.length - this.page));
  }

  private get page(): number {
    return this.room > 0 ? this.room : 100;
  }

  protected judgeView(_kind: string, wanted: string): Verdict {
    const want = wanted.split(' ').map(Number);
    return verdict(this.number === want[0] && this.height === want[1], WORDS.say('your tower', WORDS.say('tower', this.number, this.height)));
  }

  // ---- in words

  /** Such as "2⁴", or in words if the power is too long to write small. */
  private power(by: bigint): string {
    return by > LIMIT ? WORDS.say('to the power', this.number, named(by)) : `${this.number}${raised(by)}`;
  }

  /** What it would be if it were worked out from the bottom up. */
  private fromBottom(): bigint {
    let value = BigInt(this.number);
    for (let i = 1; i < this.height; i++) {
      value **= BigInt(this.number);
    }
    return value;
  }

  protected say(): Line[] {
    const { number, height, worked, values, digits, finished } = this;
    const tower = WORDS.say('tower', number, height);
    const all = values[height - 1];
    if (this.view === 'digits') {
      return [strong(tower), ...(all === null ? [this.plain('too big why', this.power(values[height - 2]!))]
        : [digits.length === 1 ? this.plain('digits one') : this.plain('digits all', commas(digits.length)), this.plain('digits from', commas(this.from + 1))])];
    }
    const lines = [strong(tower + (finished && all !== null && digits.length <= SHORT ? ` = ${commas(all)}` : ''))];
    const done = Array.from({ length: worked }, (_, i) => {
      const value = values[i + 1];
      const power = this.power(values[i]!);
      return value === null ? WORDS.say('is too big', power) : digitsIn(value) > SHORT ? WORDS.say('is long', power, named(value)) : `${power} = ${commas(value)}`;
    });
    if (done.length > 0) {
      lines.push(this.plain('from the top', done.join(', ')));
    }
    if (!finished) {
      lines.push(this.plain('work next', this.power(values[worked]!)));
    } else if (height === 1) {
      lines.push(this.plain('one high'));
    } else if (number === 1) {
      lines.push(this.plain('all ones'));
    } else if (height > 2) {
      const wrong = this.fromBottom();
      lines.push(wrong === all ? this.plain('bottom same', commas(wrong)) : this.plain('bottom other', named(wrong)));
    }
    return lines;
  }

  protected more(): Command[] {
    const { number, height } = this;
    if (this.view === 'digits') {
      return [this.button('first digits', () => this.turnTo(0)), this.button('page back', () => this.turnTo(this.from - this.page)),
        this.button('page on', () => this.turnTo(this.from + this.page)), this.button('last digits', () => this.turnTo(this.digits.length))];
    }
    return [this.button('work out', () => this.work()),
      this.button('less of', () => this.build(number - 1, height)), this.button('more of', () => this.build(number + 1, height)),
      this.button('less high', () => this.build(number, height - 1)), this.button('more high', () => this.build(number, height + 1))];
  }

  // ---- the picture

  protected draw(pen: Pen, width: number, high: number) {
    if (this.view === 'digits') {
      this.drawDigits(pen, width, high);
    } else {
      this.drawTower(pen, high);
    }
  }

  /** Each number is higher than the one before it, and to the right, as powers are written. The two at the top are ready to work out. */
  private drawTower(pen: Pen, high: number) {
    const { number, height, worked } = this;
    const box = Math.max(pen.lineHeight() + 4, Math.min(38, (high - 6) / height - 4));
    // Always room for this tower before anything in it was worked out, so it comes down as it's worked out.
    const rise = height === 1 ? 0 : Math.min(box + 4, (high - box - 6) / (height - 1));
    const left = height - worked;
    let x = 4;
    const wide = 42;
    for (let i = 0; i < left; i++) {
      const top = i === left - 1;
      const name = top ? named(this.values[worked]) : String(number);
      const size = top ? Math.max(wide, pen.textWidth(name, true) + 14) : wide;
      const y = high - box - 3 - i * rise;
      if (i >= left - 2) {
        pen.ink('accentFill');
        pen.polygon([x, x + size, x + size, x], [y, y, y + box, y + box], true);
        pen.ink('accent');
      } else {
        pen.ink('muted');
      }
      pen.polyline([x, x + size, x + size, x, x], [y, y, y + box, y + box, y], i >= left - 2 ? THICK : 1.5);
      pen.ink('text');
      pen.text(name, x + (size - pen.textWidth(name, true)) / 2, y + (box - pen.lineHeight()) / 2 + pen.ascent(), true);
      this.topX = x - (i > 0 ? wide : 0);
      this.topY = y;
      x += size + 3;
    }
  }

  private drawDigits(pen: Pen, width: number, high: number) {
    const { digits, from } = this;
    pen.ink('text');
    if (!digits) {
      wrap(pen, WORDS.say('too big picture'), width - 8, false).forEach((line, i) => pen.text(line, 4, i * pen.lineHeight() + pen.ascent(), false));
      this.room = 0;
      return;
    }
    this.barX = width - 22;
    this.barHeight = high;
    const groups = Math.max(1, Math.floor(this.barX / pen.textWidth(`${'0'.repeat(GROUP)} `, false)));
    const lines = Math.max(1, Math.floor(high / pen.lineHeight()));
    this.room = groups * GROUP * lines;
    for (let i = 0; i < lines; i++) {
      const starts = Array.from({ length: groups }, (_, j) => from + (i * groups + j) * GROUP).filter((start) => start < digits.length);
      if (starts.length > 0) {
        pen.text(starts.map((start) => digits.slice(start, start + GROUP)).join(' '), 4, i * pen.lineHeight() + pen.ascent(), false);
      }
    }
    if (digits.length > this.room) {
      pen.ink('muted');
      pen.line(width - 10, 8, width - 10, high - 8, 2, false);
      handle(pen, width - 10, 8 + (high - 16) * Math.min(1, from / (digits.length - this.room)));
    }
  }

  // ---- the mouse and the keys

  protected down(x: number, y: number) {
    if (this.view === 'digits') {
      this.held = x >= this.barX && this.room > 0;
      this.move(x, y);
    } else if (x >= this.topX && y <= this.topY + 60) {
      this.work();
    }
  }

  protected move(_x: number, y: number) {
    if (this.held && this.view === 'digits') {
      this.turnTo(Math.round(((y - 8) / Math.max(1, this.barHeight - 16)) * (this.digits.length - this.page)));
    }
  }

  protected up() {
    this.held = false;
  }

  protected tap(key: Key) {
    const { number, height, from, page, digits } = this;
    if (this.view === 'digits') {
      switch (key) {
        case 'left': this.turnTo(0); break;
        case 'right': this.turnTo(digits.length); break;
        case 'up': this.turnTo(from - page); break;
        case 'down': this.turnTo(from + page); break;
        default: this.turnTo(from + page >= digits.length ? 0 : from + page);
      }
      return;
    }
    switch (key) {
      case 'left': this.build(number - 1, height); break;
      case 'right': this.build(number + 1, height); break;
      case 'up': this.build(number, height + 1); break;
      case 'down': this.build(number, height - 1); break;
      default: this.work();
    }
  }
}
