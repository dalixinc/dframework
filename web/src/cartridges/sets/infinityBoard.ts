// Part 8: sets with no end, which of them can be put in a list, and which are too big for one, as on the desktop (InfinityBoard
// in dframework-sets-core).

import { Fraction } from '../learning/fraction';
import type { Verdict } from '../learning/learning';
import type { Pen } from '../relativity/drawings';
import type { Command, Key } from './board';
import { WORDS } from './board';
import type { Kind } from './numberMap';
import { KINDS, NumberMap } from './numberMap';
import type { Line } from '../learning/shapes';
import { THICK, label, token } from '../learning/shapes';
import { ViewBoard, button, comma, plain, strong, verdict } from './viewBoard';

/** What the counting numbers are paired with. */
type With = 'cups' | 'evens' | 'integers';

const COLUMNS = 7;
const FURTHEST = 1_000_000;
export const ROWS = 6;
export const TOPS = 8;
export const DIGITS = 6;
export const MEMBERS = 5;
const PEOPLE = WORDS.say('people').split(', ');
const upTo = (many: number) => Array.from({ length: many }, (_, i) => i);
const within = (number: number, least: number, most: number) => Math.max(least, Math.min(most, number));

/** The even number, or the integer, that a counting number is paired with. */
export const partner = (number: number, evens: boolean) => (evens ? 2 * number : number % 2 === 0 ? number / 2 : -(number - 1) / 2 + 0);

export const lowest = (top: number, bottom: number) => new Fraction(top, bottom).top === BigInt(top);

/** Where a fraction comes in the list that goes diagonal by diagonal, missing out any that have come already. */
export function place(top: number, bottom: number): number {
  let count = 0;
  for (let sum = 2; sum <= top + bottom; sum++) {
    for (let i = 1; i < sum && (sum < top + bottom || i <= top); i++) {
      count += lowest(i, sum - i) ? 1 : 0;
    }
  }
  return count;
}

const braces = (members: number[]) => (members.length ? `{${members.join(', ')}}` : '∅');

export class InfinityBoard extends ViewBoard {
  private with: With = 'evens';
  private first = 1;
  private chosen = 1;
  top = 1;
  bottom = 1;
  digits: number[][] = [];
  sets: boolean[][] = [];
  private lists = 0;
  private atRow = 0;
  private atColumn = 0;
  private kind: Kind | null = null;
  private readonly map = new NumberMap();
  private wide = 0;
  private high = 0;
  private left = 0;

  constructor() {
    super(8, ['pairs', 'grid', 'diagonal', 'subsets', 'map'], null);
    this.reset();
  }

  protected start() {
    this.with = 'evens';
    this.first = 1;
    this.chosen = 1;
    this.top = 1;
    this.bottom = 1;
    this.atRow = 0;
    this.atColumn = 0;
    this.kind = null;
    this.lists = 0;
    this.fill();
  }

  /** A list to begin with. It's the same every time, so that a talk can count on it. */
  private fill() {
    const { lists } = this;
    this.digits = upTo(DIGITS).map((i) => upTo(DIGITS).map((j) => (1 + 7 * i + 4 * j + i * j * (3 + lists) + lists * (2 * i + 1)) % 10));
    this.sets = upTo(MEMBERS).map((i) => upTo(MEMBERS).map((j) => (2 * i * i + 3 * j + i * j + 1 + lists * (i + j + 1)) % 5 < 2));
  }

  protected setOwn(what: string, given: string[]) {
    switch (what) {
      case 'with': this.with = given[0] as With; break;
      case 'fraction': [this.top, this.bottom] = given.map(Number); break;
      case 'row': this.atRow = Number(given[0]) - 1; break;
      case 'sign': this.kind = given[0] as Kind; break;
      default: throw new Error(what);
    }
  }

  /** The next fraction along the diagonals, whether or not it's come already. */
  private walk(way: number) {
    const { top, bottom } = this;
    if (way > 0) {
      if (bottom === 1) {
        this.cell(1, top + 1);
      } else {
        this.cell(top + 1, bottom - 1);
      }
    } else if (top > 1) {
      this.cell(top - 1, bottom + 1);
    } else if (bottom > 1) {
      this.cell(bottom - 1, 1);
    }
  }

  private cell(top: number, bottom: number) {
    if (top >= 1 && top <= TOPS && bottom >= 1 && bottom <= ROWS) {
      this.top = top;
      this.bottom = bottom;
      this.changed();
    }
  }

  /** The digit that the new number has in this place: never the one on the diagonal. */
  fresh(where: number) {
    return this.digits[where][where] === 5 ? 6 : 5;
  }

  private fromDiagonal() {
    return upTo(DIGITS).map((i) => this.fresh(i)).join('');
  }

  /** Everyone who isn't in their own set. */
  leftOut(): number[] {
    return upTo(MEMBERS).filter((i) => !this.sets[i][i]).map((i) => i + 1);
  }

  private get subsets() {
    return this.view === 'subsets';
  }

  private get size() {
    return this.subsets ? MEMBERS : DIGITS;
  }

  /** The chosen place, which may have been chosen in the bigger of the two tables. */
  private get row() {
    return Math.min(this.atRow, this.size - 1);
  }

  private get column() {
    return Math.min(this.atColumn, this.size - 1);
  }

  /** Changes a digit, or puts a member in a set or takes it out. */
  change(which: number, where: number) {
    this.atRow = which;
    this.atColumn = where;
    if (this.subsets) {
      this.sets[which][where] = !this.sets[which][where];
    } else {
      this.digits[which][where] = (this.digits[which][where] + 1) % 10;
    }
    this.changed();
  }

  protected judgeView(kind: string, wanted: string): Verdict {
    if (kind === 'new') {
      return verdict(this.fromDiagonal().startsWith(wanted), WORDS.say('your new', this.fromDiagonal()));
    }
    if (kind === 'leftout') {
      return verdict(this.leftOut().join(' ') === wanted, WORDS.say('your left out', braces(this.leftOut())));
    }
    throw new Error(kind);
  }

  protected moreOwn(): Command[] {
    const pairs = (which: With): Command => ({ ...button(`with ${which}`, () => { this.with = which; this.changed(); }), on: this.with === which });
    switch (this.view) {
      case 'pairs': return [pairs('evens'), pairs('integers'), button('further', () => this.further())];
      case 'grid': return [button('path back', () => this.walk(-1)), button('path on', () => this.walk(1))];
      case 'map': return [];
      default: return [button('another list', () => {
        this.lists = (this.lists + 1) % 7;
        this.fill();
        this.changed();
      })];
    }
  }

  /** Ten times as far, or back to the start. */
  private further() {
    this.choose(this.chosen * 10 > FURTHEST ? 1 : this.chosen * 10);
  }

  private choose(number: number) {
    this.chosen = within(number, 1, this.with === 'cups' ? PEOPLE.length : FURTHEST);
    if (this.chosen < this.first) {
      this.first = this.chosen;
    } else if (this.chosen >= this.first + COLUMNS) {
      this.first = this.chosen - COLUMNS + 1;
    }
    this.changed();
  }

  protected say(): Line[] {
    const { chosen, top, bottom, row, kind } = this;
    if (this.view === 'pairs') {
      if (this.with === 'cups') {
        return [strong(WORDS.say('cups title')), plain('cups')];
      }
      const evens = this.with === 'evens';
      const other = comma(partner(chosen, evens));
      return [strong(`${comma(chosen)} ↔ ${other}`),
        plain(evens ? 'pair evens' : chosen === 1 ? 'pair zero' : chosen % 2 === 0 ? 'pair positive' : 'pair negative', comma(chosen), other),
        plain(evens ? 'all evens' : 'all integers')];
    }
    if (this.view === 'grid') {
      const name = `${top}/${bottom}`;
      const value = new Fraction(top, bottom);
      return [...(lowest(top, bottom) ? [strong(WORDS.say('listed title', name, place(top, bottom)))]
        : [strong(WORDS.say('repeat title', name)), plain('repeat', name, value.isWhole() ? `${value}/1` : String(value))]),
      plain('listed'), plain('listed negatives')];
    }
    if (this.view === 'diagonal') {
      return [strong(WORDS.say('new title', this.fromDiagonal())), plain('new row', row + 1, this.digits[row][row], this.fresh(row)), plain('new rule')];
    }
    if (this.subsets) {
      const members = upTo(MEMBERS).filter((i) => this.sets[row][i]).map((i) => i + 1);
      return [strong(WORDS.say('left out title', braces(this.leftOut()))),
        plain(this.sets[row][row] ? 'left out in' : 'left out not', row + 1, braces(members)), plain('left out rule')];
    }
    if (!kind) {
      return [strong(WORDS.say('sizes title')), plain('sizes')];
    }
    const name = WORDS.say(`the ${kind}`);
    return [strong(WORDS.say(KINDS.indexOf(kind) < KINDS.indexOf('reals') ? 'size list' : 'size more', name[0].toUpperCase() + name.slice(1))),
      plain(`size ${kind}`)];
  }

  protected draw(pen: Pen, width: number, height: number) {
    switch (this.view) {
      case 'pairs': this.drawPairs(pen, width, height); break;
      case 'grid': this.drawGrid(pen, width, height); break;
      case 'map': this.map.drawSets(pen, { x: 1, y: 1, width: width - 2, height: height - 2 }, KINDS, null, '', this.kind); break;
      default: this.drawTable(pen, width, height);
    }
  }

  private get columns() {
    return this.with === 'cups' ? PEOPLE.length : COLUMNS;
  }

  private drawPairs(pen: Pen, width: number, height: number) {
    this.wide = width / this.columns;
    const { wide } = this;
    const cups = this.with === 'cups';
    const tall = pen.lineHeight() * 1.3;
    const upper = height * 0.5 - tall * 1.9;
    const lower = height * 0.5 + tall * 0.9;
    for (let i = 0; i < this.columns; i++) {
      const number = this.first + i;
      const x = wide * (i + 0.5);
      const now = number === this.chosen && !cups;
      const names = cups ? [PEOPLE[i], WORDS.say('cup')] : [comma(number), comma(partner(number, this.with === 'evens'))];
      pen.ink(now ? 'accent' : 'muted');
      pen.line(x, upper + tall + 4, x, lower - 4, now ? 4 : 2, false);
      pen.polygon([x, x - 6, x + 6], [upper + tall + 2, upper + tall + 11, upper + tall + 11], true);
      pen.polygon([x, x - 6, x + 6], [lower - 2, lower - 11, lower - 11], true);
      names.forEach((name, j) => {
        const y = j === 0 ? upper : lower;
        const across = Math.min(wide - 3, Math.max(tall, pen.textWidth(name, true) + tall * 0.6));
        if (pen.textWidth(name, true) <= wide - 3) {
          token(pen, { x: x - across / 2, y, width: across, height: tall }, name, now);
        } else if (now) {
          pen.ink('text');
          label(pen, name, x, y + pen.ascent() + 3, width, true);
        }
      });
    }
  }

  private drawGrid(pen: Pen, width: number, height: number) {
    this.wide = width / TOPS;
    this.high = height / ROWS;
    const { wide, high, top, bottom } = this;
    // The way through, up one diagonal after another, as far as the one that's chosen. It stops short of the names.
    pen.ink('accent');
    for (let sum = 3; sum <= top + bottom; sum++) {
      for (let i = 2; i < sum && (sum < top + bottom || i <= top); i++) {
        if (i <= TOPS && sum - i + 1 <= ROWS) {
          const x = wide * (i - 1);
          const y = high * (sum - i);
          pen.line(x - wide * 0.18, y + high * 0.18, x + wide * 0.18, y - high * 0.18, 2.5, false);
        }
      }
    }
    for (let j = 1; j <= ROWS; j++) {
      for (let i = 1; i <= TOPS; i++) {
        const now = i === top && j === bottom;
        const passed = i + j < top + bottom || (i + j === top + bottom && i <= top);
        const name = `${i}/${j}`;
        const tall = Math.min(high - 2, pen.lineHeight() * 1.15);
        const across = Math.min(wide - 2, pen.textWidth(name, true) + tall * 0.7);
        const box = { x: wide * (i - 0.5) - across / 2, y: high * (j - 0.5) - tall / 2, width: across, height: tall };
        const fresh = lowest(i, j);
        if (now || (fresh && passed)) {
          token(pen, box, name, now);
        } else {
          pen.ink('muted');
          pen.text(name, wide * (i - 0.5) - pen.textWidth(name, false) / 2, high * (j - 0.5) - pen.lineHeight() / 2 + pen.ascent(), false);
        }
        if (!fresh) {
          // One that's come already is crossed out.
          pen.ink('muted');
          pen.line(box.x + 2, box.y + tall - 2, box.x + across - 2, box.y + 2, 1.5, false);
        }
      }
    }
  }

  /** The list, with its diagonal marked, and what the diagonal makes underneath. */
  private drawTable(pen: Pen, width: number, height: number) {
    const { subsets, size, row, column } = this;
    this.high = (height - 6) / (size + (subsets ? 2 : 1));
    this.left = Math.max(pen.textWidth(WORDS.say('new'), true), pen.textWidth(WORDS.say('left out'), true), pen.textWidth('6: 0.', false)) + 10;
    this.wide = Math.min(this.high * 1.6, (width - this.left - 24) / size);
    const { high, left, wide } = this;
    const down = subsets ? high : 0;
    const middle = (y: number) => y + high * 0.5 - pen.lineHeight() / 2 + pen.ascent();
    for (let i = 0; i < size; i++) {
      const base = down + high * (i + 0.5) - pen.lineHeight() / 2 + pen.ascent();
      pen.ink('text');
      const name = subsets ? `${i + 1} ↔` : `${i + 1}: 0.`;
      pen.text(name, left - pen.textWidth(name, i === row) - 6, base, i === row);
      if (subsets) {
        const head = String(i + 1);
        pen.text(head, left + wide * (i + 0.5) - pen.textWidth(head, true) / 2, middle(0), true);
      }
      for (let j = 0; j < size; j++) {
        const x = left + wide * j;
        const y = down + high * i;
        if (i === j) {
          pen.ink('accentFill');
          pen.polygon([x + 1, x + wide - 1, x + wide - 1, x + 1], [y + 1, y + 1, y + high - 1, y + high - 1], true);
          pen.ink('accent');
          frame(pen, x + 1, y + 1, wide - 2, high - 2, 2.5);
        }
        if (subsets) {
          mark(pen, x + wide / 2, y + high / 2, this.sets[i][j]);
        } else {
          pen.ink('text');
          const digit = String(this.digits[i][j]);
          pen.text(digit, x + (wide - pen.textWidth(digit, i === j)) / 2, base, i === j);
        }
        if (this.focused && i === row && j === column) {
          pen.ink('text');
          frame(pen, x + 4, y + 4, wide - 8, high - 8, 1.5);
        }
      }
      if (!subsets) {
        pen.ink('text');
        pen.text('…', left + wide * size + 4, base, false);
      }
    }
    const y = down + high * size + 4;
    pen.ink('text');
    pen.line(2, y, left + wide * size + 20, y, THICK, false);
    const base = middle(y);
    const name = WORDS.say(subsets ? 'left out' : 'new');
    pen.text(name, left - pen.textWidth(name, true) - 6, base, true);
    for (let i = 0; i < size; i++) {
      if (subsets) {
        mark(pen, left + wide * (i + 0.5), y + high / 2, !this.sets[i][i]);
      } else {
        const digit = String(this.fresh(i));
        pen.ink('text');
        pen.text(digit, left + wide * (i + 0.5) - pen.textWidth(digit, true) / 2, base, true);
      }
    }
  }

  cellAt(which: number, where: number): [number, number] {
    return [this.left + this.wide * (where + 0.5), (this.subsets ? this.high : 0) + this.high * (which + 0.5)];
  }

  protected down(x: number, y: number) {
    if (this.view === 'map') {
      const at = this.map.at(x, y);
      this.kind = at === this.kind ? null : at;
      return;
    }
    if (!this.wide) {
      return;
    }
    if (this.view === 'pairs') {
      this.choose(this.first + within(Math.trunc(x / this.wide), 0, this.columns - 1));
    } else if (this.view === 'grid') {
      this.cell(Math.trunc(x / this.wide) + 1, Math.trunc(y / this.high) + 1);
    } else {
      const i = Math.floor((y - (this.subsets ? this.high : 0)) / this.high);
      const j = Math.floor((x - this.left) / this.wide);
      if (i >= 0 && i < this.size) {
        if (j >= 0 && j < this.size) {
          this.change(i, j);
        } else {
          this.atRow = i;
        }
      }
    }
  }

  protected move() {
    // Everything here is pressed, not dragged.
  }

  protected up() {
    // Nothing is held.
  }

  protected tap(key: Key) {
    const across = key === 'left' ? -1 : key === 'right' ? 1 : 0;
    const up = key === 'up' ? -1 : key === 'down' ? 1 : 0;
    const enter = key === 'colour';
    if (this.view === 'pairs') {
      if (enter) {
        this.further();
      } else {
        this.choose(this.chosen + across + up * COLUMNS);
      }
    } else if (this.view === 'grid') {
      if (enter) {
        this.walk(1);
      } else {
        this.cell(this.top + across, this.bottom + up);
      }
    } else if (this.view === 'map') {
      const back = across < 0 || up > 0;
      this.kind = KINDS[this.kind ? (KINDS.indexOf(this.kind) + (back ? KINDS.length - 1 : 1)) % KINDS.length : 0];
    } else if (enter) {
      this.change(this.row, this.column);
    } else {
      this.atRow = within(this.row + up, 0, this.size - 1);
      this.atColumn = within(this.column + across, 0, this.size - 1);
    }
  }
}

function frame(pen: Pen, x: number, y: number, wide: number, high: number, thick: number) {
  pen.polyline([x, x + wide, x + wide, x, x], [y, y, y + high, y + high, y], thick);
}

/** A filled dot for in, and a small dash for not in, so they can be told apart without colour. */
function mark(pen: Pen, x: number, y: number, yes: boolean) {
  pen.ink(yes ? 'accent' : 'muted');
  if (yes) {
    pen.oval(x - 7, y - 7, 14, 14, true);
  } else {
    pen.line(x - 5, y, x + 5, y, 2, false);
  }
}
