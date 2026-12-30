// Where a sheet's cells are on the screen, and pointing at cells while a formula is typed. These are Places, Sight and Pointing
// of the desktop's engine (com.dframework.office.numeri), as the page has to answer the pointer and the scroll bar at once.

import type { Run } from './books';

export const ROWS = 1 << 20;
export const COLUMNS = 1 << 14;
const USUAL_HIGH = 15;
const USUAL_WIDE = 64;
/** The headings, in points. */
const HEAD_HIGH = 16;
const HEAD_WIDE = 38;
/** How near an edge has to be, to be dragged. */
const NEAR = 4;

/** The top, left, bottom and right, counted from 0. The last ones are part of it. */
export type Area = [number, number, number, number];

export const between = (row: number, column: number, toRow: number, toColumn: number): Area =>
  [Math.min(row, toRow), Math.min(column, toColumn), Math.max(row, toRow), Math.max(column, toColumn)];
export const has = ([top, left, bottom, right]: Area, row: number, column: number) => row >= top && row <= bottom && column >= left && column <= right;
export const meets = (a: Area, b: Area) => b[0] <= a[2] && b[2] >= a[0] && b[1] <= a[3] && b[3] >= a[1];
export const wholeRows = (a: Area) => a[1] === 0 && a[3] === COLUMNS - 1;
export const wholeColumns = (a: Area) => a[0] === 0 && a[2] === ROWS - 1;

/** A column's letters: A, and after Z comes AA. */
export function letters(column: number): string {
  let all = '';
  for (let left = column + 1; left > 0; left = Math.floor((left - 1) / 26)) {
    all = String.fromCharCode(65 + (left - 1) % 26) + all;
  }
  return all;
}

const cellName = (row: number, column: number) => letters(column) + (row + 1);
export const areaName = ([top, left, bottom, right]: Area) =>
  top === bottom && left === right ? cellName(top, left) : `${cellName(top, left)}:${cellName(bottom, right)}`;

/** Where the rows or the columns are, in points. Only runs that aren't the usual size are kept. */
export class Places {
  /** Each run's first and last, its size, and how far its start is from where it would have been. */
  private readonly runs: { first: number; end: number; size: number; moved: number }[] = [];
  private readonly total: number;

  constructor(private readonly count: number, private readonly usual: number, runs: Run[]) {
    let moved = 0;
    for (const [first, many, size] of runs) {
      this.runs.push({ first, end: first + many, size, moved });
      moved += many * (size - usual);
    }
    this.total = moved;
  }

  static rows = (runs: Run[]) => new Places(ROWS, USUAL_HIGH, runs);
  static columns = (runs: Run[]) => new Places(COLUMNS, USUAL_WIDE, runs);

  start(which: number): number {
    let low = 0;
    let high = this.runs.length;
    while (low < high) {   // the first run that ends after it
      const middle = (low + high) >> 1;
      if (this.runs[middle].end > which) {
        high = middle;
      } else {
        low = middle + 1;
      }
    }
    const run = this.runs[low];
    return which * this.usual + (run ? run.moved + Math.max(0, which - run.first) * (run.size - this.usual) : this.total);
  }

  end = (which: number) => this.start(which + 1);
  size = (which: number) => this.end(which) - this.start(which);

  /** The one that's here, or the nearest. */
  at(where: number): number {
    let low = 0;
    let high = this.count - 1;
    while (low < high) {
      const middle = Math.floor((low + high + 1) / 2);
      if (this.start(middle) <= where) {
        low = middle;
      } else {
        high = middle - 1;
      }
    }
    return low;
  }
}

export interface Box { x: number; y: number; wide: number; high: number }

/** One part of the sheet, of up to four. x and y are where the sheet's first column and row would start. */
export interface Pane { area: Area; box: Box; x: number; y: number }

export type On = 'CELL' | 'COLUMN' | 'ROW' | 'CORNER' | 'COLUMN_EDGE' | 'ROW_EDGE';
export interface Hit { on: On; row: number; column: number }

export interface Laid { rows: Places; columns: Places; frozen: [number, number]; used: [number, number] }

const clamp = (value: number, least: number, most: number) => Math.min(Math.max(value, least), Math.max(least, most));

/** What a screen shows of a sheet. How far it's scrolled is in points, past what stays. */
export class Sight {
  readonly headWide: number;
  readonly headHigh: number;
  private readonly right: number;
  private readonly bottom: number;
  private readonly x: number;
  private readonly y: number;

  constructor(readonly sheet: Laid, readonly scale: number, readonly wide: number, readonly high: number, readonly left: number, readonly top: number) {
    const { rows, columns, frozen: [down, across] } = sheet;
    this.headWide = HEAD_WIDE * scale;
    this.headHigh = HEAD_HIGH * scale;
    // What stays never takes the whole screen, or nothing else could be seen.
    this.right = this.headWide + Math.min(columns.start(across) * scale, Math.max(0, wide - this.headWide) * 0.8);
    this.bottom = this.headHigh + Math.min(rows.start(down) * scale, Math.max(0, high - this.headHigh) * 0.8);
    this.x = this.right - (columns.start(across) + left) * scale;
    this.y = this.bottom - (rows.start(down) + top) * scale;
  }

  /** The parts to draw. The one that scrolls is last. */
  panes(): Pane[] {
    const { rows, columns, frozen: [down, across] } = this.sheet;
    const { headWide, headHigh, right, bottom, wide, high, scale } = this;
    const all: Pane[] = [];
    const add = (box: Box, x: number, y: number) => {
      if (box.wide > 0 && box.high > 0) {
        all.push({
          box, x, y, area: [rows.at((box.y - y) / scale), columns.at((box.x - x) / scale),
            rows.at((box.y + box.high - y) / scale - 0.001), columns.at((box.x + box.wide - x) / scale - 0.001)],
        });
      }
    };
    if (across && down) {
      add({ x: headWide, y: headHigh, wide: right - headWide, high: bottom - headHigh }, headWide, headHigh);
    }
    if (down) {
      add({ x: right, y: headHigh, wide: wide - right, high: bottom - headHigh }, this.x, headHigh);
    }
    if (across) {
      add({ x: headWide, y: bottom, wide: right - headWide, high: high - bottom }, headWide, this.y);
    }
    add({ x: right, y: bottom, wide: wide - right, high: high - bottom }, this.x, this.y);
    return all;
  }

  /** Where some cells are in a pane, whether or not they're seen. */
  box(pane: Pane, [top, left, bottom, right]: Area): Box {
    const { rows, columns } = this.sheet;
    const x = pane.x + columns.start(left) * this.scale;
    const y = pane.y + rows.start(top) * this.scale;
    return { x, y, wide: pane.x + columns.end(right) * this.scale - x, high: pane.y + rows.end(bottom) * this.scale - y };
  }

  /** Where a cell is on the screen, or null if it's out of sight. */
  cell(row: number, column: number): Box | null {
    const pane = this.panes().find(({ area }) => has(area, row, column));
    return pane ? this.box(pane, [row, column, row, column]) : null;
  }

  private columnFrom = (x: number) => x < this.right ? this.headWide : this.x;
  private rowFrom = (y: number) => y < this.bottom ? this.headHigh : this.y;
  private columnAt = (x: number) => this.sheet.columns.at((x - this.columnFrom(x)) / this.scale);
  private rowAt = (y: number) => this.sheet.rows.at((y - this.rowFrom(y)) / this.scale);

  /** What's here. Outside the cells it's the nearest one. */
  at(x: number, y: number): Hit {
    const { rows, columns } = this.sheet;
    const head = y < this.headHigh;
    const side = x < this.headWide;
    if (head && side) {
      return { on: 'CORNER', row: 0, column: 0 };
    }
    const column = this.columnAt(Math.max(x, this.headWide));
    const row = this.rowAt(Math.max(y, this.headHigh));
    if (head) {
      const from = this.columnFrom(x);
      if (from + columns.end(column) * this.scale - x < NEAR) {
        return { on: 'COLUMN_EDGE', row: 0, column };
      }
      return column > 0 && x - from - columns.start(column) * this.scale < NEAR ? { on: 'COLUMN_EDGE', row: 0, column: column - 1 } : { on: 'COLUMN', row: 0, column };
    }
    if (side) {
      const from = this.rowFrom(y);
      if (from + rows.end(row) * this.scale - y < NEAR) {
        return { on: 'ROW_EDGE', row, column: 0 };
      }
      return row > 0 && y - from - rows.start(row) * this.scale < NEAR / 2 ? { on: 'ROW_EDGE', row: row - 1, column: 0 } : { on: 'ROW', row, column: 0 };
    }
    return { on: 'CELL', row, column };
  }

  /** The cell that's nearest, for a drag that has gone past the edge. */
  nearest(x: number, y: number): Hit {
    return { on: 'CELL', row: this.rowAt(clamp(y, this.headHigh, this.high + 20)), column: this.columnAt(clamp(x, this.headWide, this.wide + 20)) };
  }

  scrolled(left: number, top: number): Sight {
    const { rows, columns, frozen: [down, across] } = this.sheet;
    const mostLeft = columns.start(COLUMNS) - columns.start(across) - this.seenAcross();
    const mostTop = rows.start(ROWS) - rows.start(down) - this.seenDown();
    return new Sight(this.sheet, this.scale, this.wide, this.high, clamp(left, 0, mostLeft), clamp(top, 0, mostTop));
  }

  /** Scrolled no further than it takes to show this cell. */
  showing(row: number, column: number): Sight {
    const { rows, columns, frozen: [down, across] } = this.sheet;
    let { left, top } = this;
    if (column >= across) {
      const from = columns.start(column) - columns.start(across);
      const room = this.seenAcross();
      left = Math.min(from, Math.max(left, from + Math.min(columns.size(column), room) - room));
    }
    if (row >= down) {
      const from = rows.start(row) - rows.start(down);
      const room = this.seenDown();
      top = Math.min(from, Math.max(top, from + Math.min(rows.size(row), room) - room));
    }
    return this.scrolled(left, top);
  }

  /** How much of what scrolls is seen, in points. */
  seenAcross = () => Math.max(1, (this.wide - this.right) / this.scale);
  seenDown = () => Math.max(1, (this.high - this.bottom) / this.scale);

  /** How many rows a screen is, to go up or down by. */
  screen = () => Math.max(1, Math.floor(this.seenDown() / USUAL_HIGH) - 1);

  /** How much there is to scroll, in points: what's used and a little more, or as far as it's been scrolled. */
  longest(): { across: number; down: number } {
    const { rows, columns, frozen: [down, across], used } = this.sheet;
    const wide = this.seenAcross();
    const high = this.seenDown();
    return {
      across: Math.min(columns.start(COLUMNS) - columns.start(across), Math.max(columns.end(used[1]) - columns.start(across), this.left + wide) + wide / 2),
      down: Math.min(rows.start(ROWS) - rows.start(down), Math.max(rows.end(used[0]) - rows.start(down), this.top + high) + high),
    };
  }
}

/** A formula, and where the cursor is in it. */
export interface Words { text: string; caret: number }

const odd = (text: string) => (text.split('"').length - 1) % 2 === 1;

/** After = or + or an open bracket, a click on a cell puts its name in, and a drag puts in a range. */
export class Pointing {
  private before: string | null = null;
  private after = '';
  private row = 0;
  private column = 0;
  private on = '';
  private last = '';

  /** Null if a name can't go here, so that the click means what it usually does. The sheet is empty if it's the formula's own. */
  start({ text, caret }: Words, sheet: string, row: number, column: number): Words | null {
    const first = text.slice(0, caret);
    const plain = first.trimEnd();
    const fits = text.startsWith('=') && '=+-*/^&<>(,;:'.includes(plain.slice(-1) || ' ') && !odd(plain);
    // Clicking again puts another in its place.
    const again = this.before !== null && first.length > this.before.length && first === this.before + this.last && text === first + this.after;
    if (!fits && !again) {
      this.before = null;
      return null;
    }
    if (!again) {
      this.before = first;
      this.after = text.slice(caret);
    }
    this.on = sheet && `${sheet}!`;
    this.row = row;
    this.column = column;
    return this.put([row, column, row, column]);
  }

  drag = (row: number, column: number) => this.put(between(this.row, this.column, row, column));

  private put(area: Area): Words {
    this.last = this.on + areaName(area);
    const upTo = (this.before ?? '') + this.last;
    return { text: upTo + this.after, caret: upTo.length };
  }

  stop() {
    this.before = null;
  }
}
