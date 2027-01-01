// Part 2: multiplying, as rows of dots that are all the same length, which can be turned round and cut in two, as on the desktop
// (MultiplyBoard in dframework-towers-core).

import type { Command, Key } from '../learning/board';
import type { Verdict } from '../learning/learning';
import type { Line } from '../learning/shapes';
import { THICK } from '../learning/shapes';
import { strong, verdict } from '../learning/viewsBoard';
import type { Pen } from '../relativity/drawings';
import { TowersBoard, WORDS, count, within } from './towersBoard';

/** The most rows, and the most in each. */
export const MOST = 7;
const LEFT = 14;

/** Something to take hold of. */
export function handle(pen: Pen, x: number, y: number) {
  pen.ink('accent');
  pen.oval(x - 7, y - 7, 14, 14, true);
}

export class MultiplyBoard extends TowersBoard {
  private rows = 0;
  private columns = 0;
  /** How many of each row are before the cut. */
  private cutAt = 0;
  /** Whether the rectangle has just been turned on its side. */
  private turned = false;
  private cell = 0;
  private top = 0;
  /** What's being dragged: 1 for the corner, 2 for the cut, or 0. */
  private held = 0;

  constructor() {
    super(2, ['rows', 'cut']);
    this.reset();
  }

  protected start() {
    this.rows = 3;
    this.columns = 4;
    this.cutAt = 2;
    this.turned = false;
    this.held = 0;
  }

  protected set(what: string, given: string[]) {
    switch (what) {
      case 'size': [this.rows, this.columns] = given.map(Number); break;
      case 'cut': this.cutAt = Number(given[0]); break;
      case 'turned': this.turned = true; break;
      default: throw new Error(what);
    }
  }

  private get cutting(): boolean {
    return this.view === 'cut';
  }

  /** A cut needs a dot on each side of it, so there are at least two in a row to cut. */
  private get length(): number {
    return this.cutting ? Math.max(2, this.columns) : this.columns;
  }

  private get cut(): number {
    return within(1, this.cutAt, this.length - 1);
  }

  size(down: number, across: number) {
    this.rows = within(0, down, MOST);
    this.columns = within(this.cutting ? 2 : 0, across, MOST);
    this.turned = false;
    this.changed();
  }

  cutAfter(many: number) {
    this.cutAt = within(1, many, this.length - 1);
    this.changed();
  }

  private turn() {
    [this.rows, this.columns] = [this.columns, this.rows];
    this.turned = true;
    this.changed();
  }

  private moveCut() {
    this.cutAfter((this.cut % (this.length - 1)) + 1);
  }

  protected judgeView(kind: string, wanted: string): Verdict {
    const want = wanted.split(' ').map(Number);
    const { rows, columns, length, cut } = this;
    const shown = `${rows} × ${length}`;
    if (kind === 'size') {
      return verdict(rows === want[0] && columns === want[1], WORDS.say('your size', shown));
    }
    if (kind === 'cut') {
      return verdict(rows === want[0] && cut === want[1] && length - cut === want[2], WORDS.say('your cut', this.split()));
    }
    // This many dots, but not in this rectangle, either way round.
    return verdict(rows * columns === want[0] && rows !== want[1] && rows !== want[2], WORDS.say('your size', `${shown} = ${rows * columns}`));
  }

  // ---- in words

  /** Such as "3 × (4 + 2)". */
  private split(): string {
    return `${this.rows} × (${this.cut} + ${this.length - this.cut})`;
  }

  protected say(): Line[] {
    const { rows, length: across, cut: before } = this;
    const total = rows * across;
    if (this.cutting) {
      const after = across - before;
      return [strong(`${this.split()} = ${total}`),
        this.plain('cut is', `${rows} × ${before}`, `${rows} × ${after}`, rows * before, rows * after, total),
        rows === 0 ? this.plain('no rows') : this.plain('cut rows', count('rows', rows, across), before, after)];
    }
    const lines = [strong(`${rows} × ${across} = ${total}`),
      rows === 0 ? this.plain('no rows') : across === 0 ? this.plain('empty rows') : rows === 1 ? this.plain('one row', across)
        : this.plain('adds', count('rows', rows, across), `${Array(rows).fill(across).join(' + ')} = ${total}`)];
    if (this.turned) {
      lines.push(this.plain('turned', count('rows', across, rows), `${across} × ${rows}`, total));
    } else if (total > 0 && (rows === 1 || across === 1)) {
      lines.push(this.plain('changes nothing'));
    }
    return lines;
  }

  protected more(): Command[] {
    const { rows, length } = this;
    return [this.cutting ? this.button('move cut', () => this.moveCut()) : this.button('turn round', () => this.turn()),
      this.button('less rows', () => this.size(rows - 1, length)), this.button('more rows', () => this.size(rows + 1, length)),
      this.button('less columns', () => this.size(rows, length - 1)), this.button('more columns', () => this.size(rows, length + 1))];
  }

  // ---- the picture

  protected draw(pen: Pen, width: number, height: number) {
    const { rows, length: across, cutting } = this;
    const text = pen.lineHeight();
    this.top = 20;
    const { top } = this;
    // Always room for the most rows, so the dots never change size.
    this.cell = Math.min((height - top - text - 6) / MOST, (width - LEFT - pen.textWidth('+ 7 = 49', true) - 30) / MOST);
    const { cell } = this;
    const right = LEFT + across * cell;
    const low = top + rows * cell;
    const before = cutting ? this.cut : across;

    pen.ink('accentFill');
    pen.polygon([LEFT, right, right, LEFT], [top, top, low, low], true);
    pen.ink('text');
    pen.polyline([LEFT, right, right, LEFT, LEFT], [top, top, low, low, top], 2);
    const size = cell * 0.66;
    const edge = (cell - size) / 2;
    pen.ink('accent');
    for (let i = 0; i < rows; i++) {
      for (let j = 0; j < across; j++) {
        const x = LEFT + j * cell + edge;
        const y = top + i * cell + edge;
        if (j < before) {
          pen.oval(x, y, size, size, true);
        } else {
          pen.polyline([x, x + size, x + size, x, x], [y, y, y + size, y + size, y], 2.5);
        }
      }
    }
    pen.ink('text');
    if (cutting) {
      const x = LEFT + before * cell;
      pen.line(x, top - 6, x, low + 4, THICK, true);
      handle(pen, x, 9);
      pen.ink('text');
      // Under each piece. In a small window they're pushed along, so they never touch.
      const first = `${rows} × ${before}`;
      const second = `${rows} × ${across - before}`;
      const firstWide = pen.textWidth(first, true);
      const from = Math.max(2, LEFT + (before * cell - firstWide) / 2);
      const baseline = low + 5 + pen.ascent();
      pen.text(first, from, baseline, true);
      pen.text(second, Math.max(from + firstWide + 12, (x + right - pen.textWidth(second, true)) / 2), baseline, true);
    } else if (across > 0) {
      this.totals(pen, right, across);
    }
    handle(pen, right, low);
  }

  /** What the rows come to, so far, beside each one. If they're too close together for that, only the last. */
  private totals(pen: Pen, right: number, across: number) {
    const { rows, cell, top } = this;
    const every = cell >= pen.lineHeight() * 0.95;
    for (let i = every ? 0 : rows - 1; i >= 0 && i < rows; i++) {
      const last = i === rows - 1;
      const total = across * (i + 1);
      // The last one goes up a little, to leave room for the corner.
      pen.text(i === 0 ? String(total) : every ? `+ ${across} = ${total}` : `= ${total}`, right + 14,
        Math.max(1, top + i * cell + (cell - pen.lineHeight()) / 2 - (last ? 2 : 0)) + pen.ascent(), last);
    }
  }

  protected down(x: number, y: number) {
    const { top, cell, rows } = this;
    this.held = this.cutting && (y < top - 2 || (Math.abs(x - LEFT - this.cut * cell) < 9 && y < top + rows * cell - 9)) ? 2 : 1;
    this.move(x, y);
  }

  protected move(x: number, y: number) {
    if (this.cell <= 0) {
      return;
    }
    const across = Math.round((x - LEFT) / this.cell);
    if (this.held === 2) {
      this.cutAfter(across);
    } else if (this.held === 1) {
      const down = Math.round((y - this.top) / this.cell);
      if (down !== this.rows || across !== this.columns) {
        this.size(down, across);
      }
    }
  }

  protected up() {
    this.held = 0;
  }

  protected tap(key: Key) {
    switch (key) {
      case 'left': this.size(this.rows, this.length - 1); break;
      case 'right': this.size(this.rows, this.length + 1); break;
      case 'up': this.size(this.rows - 1, this.length); break;
      case 'down': this.size(this.rows + 1, this.length); break;
      default:
        if (this.cutting) {
          this.moveCut();
        } else {
          this.turn();
        }
    }
  }

  corner(down: number, across: number): [number, number] {
    return [LEFT + across * this.cell, this.top + down * this.cell];
  }
}
