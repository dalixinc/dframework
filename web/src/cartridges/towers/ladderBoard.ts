// Part 6: every operation so far as the steps of a ladder, in Donald Knuth's arrows, and how each one unfolds into the one below, as on
// the desktop (LadderBoard in dframework-towers-core).

import type { Command, Key } from '../learning/board';
import type { Verdict } from '../learning/learning';
import type { Line } from '../learning/shapes';
import { strong, verdict } from '../learning/viewsBoard';
import type { Pen } from '../relativity/drawings';
import { Rows } from './rows';
import { TowersBoard, WORDS, commas, count, within } from './towersBoard';

/** The top step that's shown, and the biggest first and second numbers. */
export const STEPS = 5;
export const FIRST = 3;
export const SECOND = 4;
const SIGNS = ['', ' + ', ' × ', ' ↑ ', ' ↑↑ ', ' ↑↑↑ '];

/** What a step makes of two numbers, or null if that's too big to write. */
export function stepValue(step: number, one: number, two: bigint): bigint | null {
  const of = BigInt(one);
  if (step === 1) {
    return of + two;
  }
  if (step === 2) {
    return of * two;
  }
  if (one === 1) {
    return 1n;
  }
  if (two > (step === 3 ? 64n : 6n)) {
    return null;
  }
  if (step === 3) {
    return of ** two;
  }
  let value: bigint | null = of;
  for (let i = 1n; i < two && value !== null; i++) {
    value = stepValue(step - 1, one, value);
  }
  return value;
}

export class LadderBoard extends TowersBoard {
  private first = 0;
  private second = 0;
  private rung = 0;
  /** How many lines of the unfolding are showing. */
  private open = 0;
  private readonly rows = new Rows();

  constructor() {
    super(6, ['ladder', 'unfold']);
    this.reset();
  }

  protected start() {
    [this.first, this.second, this.rung, this.open] = [2, 3, 1, 1];
  }

  protected set(what: string, given: string[]) {
    if (what === 'numbers') {
      [this.first, this.second] = given.map(Number);
    } else if (what === 'step') {
      this.rung = Number(given[0]);
    } else {
      throw new Error(what);
    }
  }

  // ---- what there is

  climb(one: number, two: number, to: number) {
    this.first = within(1, one, FIRST);
    this.second = within(1, two, SECOND);
    this.rung = within(1, to, STEPS);
    this.open = 1;
    this.changed();
  }

  private value(which: number): bigint | null {
    return stepValue(which, this.first, BigInt(this.second));
  }

  /** Every line of the unfolding: the sum, then the step below again and again, then that worked out from the right. */
  unfolding(): string[] {
    const { first, second, rung } = this;
    if (rung === 1) {
      return [this.sum(1), `= ${first} + ${Array(second).fill(1).join(' + ')}`, `= ${this.value(1)}`];
    }
    const lines = [this.sum(rung)];
    let right: bigint | null = BigInt(first);
    for (let left = second - 1; left >= 0 && right !== null; left--) {
      lines.push(`= ${this.nest(left, commas(right))}`);
      right = left === 0 ? right : stepValue(rung - 1, first, right);
    }
    if (right === null) {
      lines.push(`= ${WORDS.say('too big')}`);
    }
    return lines;
  }

  /** The step below, with this many of the first number before what's been worked out so far. */
  private nest(many: number, right: string): string {
    let text = right;
    for (let i = 0; i < many; i++) {
      text = this.first + SIGNS[this.rung - 1] + (i === 0 ? text : `(${text})`);
    }
    return text;
  }

  private unfold() {
    this.open = this.open >= this.unfolding().length ? 1 : this.open + 1;
    this.changed();
  }

  protected judgeView(kind: string, wanted: string): Verdict {
    const want = wanted.split(' ').map(Number);
    const shown = WORDS.say('your step', this.equation(this.rung));
    return kind === 'climb' ? verdict(this.first === want[0] && this.second === want[1] && this.rung === want[2], shown)
      : verdict(this.rung === want[1] && this.value(this.rung) === BigInt(want[0]), shown);
  }

  // ---- in words

  private sum(which: number): string {
    return this.first + SIGNS[which] + this.second;
  }

  private equation(which: number): string {
    const value = this.value(which);
    return `${this.sum(which)} = ${value === null ? WORDS.say('too big') : commas(value)}`;
  }

  protected say(): Line[] {
    const { first, second, rung } = this;
    const lines = [strong(this.view === 'unfold' && this.open < this.unfolding().length ? this.sum(rung) : this.equation(rung)),
      this.plain('step is', rung, WORDS.say(`step name ${rung}`)),
      rung === 1 ? this.plain('count on', first, count('further', second)) : second === 1 ? this.plain('only one', first)
        : this.plain('step below', second, first, SIGNS[rung - 1].trim())];
    if (this.value(rung) === null) {
      const height = stepValue(rung, first, BigInt(second - 1));
      lines.push(height === null ? this.plain('big beyond', first, `${first}${SIGNS[rung]}${second - 1}`)
        : this.plain(rung === 4 ? 'big power' : 'big tower', first, commas(height)));
    } else if (first === 2 && second === 2) {
      lines.push(this.plain('always four'));
    }
    return lines;
  }

  protected more(): Command[] {
    const { first, second, rung } = this;
    return [...(this.view === 'unfold' ? [this.button('unfold', () => this.unfold())] : []),
      this.button('step up', () => this.climb(first, second, rung === STEPS ? 1 : rung + 1)),
      this.button('less times', () => this.climb(first - 1, second, rung)), this.button('more times', () => this.climb(first + 1, second, rung)),
      this.button('less number', () => this.climb(first, second - 1, rung)), this.button('more number', () => this.climb(first, second + 1, rung))];
  }

  // ---- the picture

  protected draw(pen: Pen, width: number, height: number) {
    if (this.view === 'ladder') {
      // The top line says that there are always more.
      const all = STEPS + 1;
      this.rows.draw(pen, width, height, all, all - this.rung, 14, 30 + pen.textWidth('3 ↑↑ 3 = 7,625,597,484,987', true),
        (row) => (row === 0 ? WORDS.say('for ever') : this.equation(all - row)), (row) => (row === 0 ? '' : WORDS.say(`step name ${all - row}`)));
      return;
    }
    // Always room for the longest, so a line never moves once it's there.
    const high = Math.min(pen.lineHeight() * 1.8, height / (SECOND + 1));
    const lines = this.unfolding().slice(0, this.open);
    pen.ink('text');
    lines.forEach((line, i) => pen.text(line, i === 0 ? 12 + pen.textWidth('= ', true) : 12,
      i * high + (high - pen.lineHeight()) / 2 + pen.ascent(), i === lines.length - 1));
  }

  // ---- the mouse and the keys

  protected down(_x: number, y: number) {
    if (this.view === 'unfold') {
      this.unfold();
    } else if (this.rows.drawn) {
      this.climb(this.first, this.second, STEPS + 1 - this.rows.at(y));
    }
  }

  protected move() {}

  protected up() {}

  protected tap(key: Key) {
    const { first, second, rung } = this;
    switch (key) {
      case 'left': this.climb(first, second - 1, rung); break;
      case 'right': this.climb(first, second + 1, rung); break;
      case 'up': this.climb(first, second, rung + 1); break;
      case 'down': this.climb(first, second, rung - 1); break;
      default:
        if (this.view === 'unfold') {
          this.unfold();
        } else {
          this.climb(first === FIRST ? 1 : first + 1, second, rung);
        }
    }
  }
}
