// The same answers as the engine's own Sight, Places and Pointing give (SightTest, PlacesTest).

import { describe, expect, it } from 'vitest';
import { gridKey } from './Grid';
import { areaName, COLUMNS, letters, Places, Pointing, ROWS, Sight, type Laid } from './sight';

const laid = (more: Partial<Laid> = {}): Laid => ({ rows: Places.rows([]), columns: Places.columns([]), frozen: [0, 0], used: [0, 0], ...more });

describe("where a sheet's cells are", () => {
  it('names columns and cells', () => {
    expect([0, 25, 26, 701, 702, COLUMNS - 1].map(letters)).toEqual(['A', 'Z', 'AA', 'ZZ', 'AAA', 'XFD']);
    expect(areaName([1, 1, 8, 2])).toBe('B2:C9');
    expect(areaName([1, 1, 1, 1])).toBe('B2');
  });

  it('adds up sizes that are not the usual one, and finds what is at a place', () => {
    const rows = Places.rows([[2, 3, 30], [10, 1, 0]]);
    let start = 0;
    for (let row = 0; row < 20; row++) {
      const size = row >= 2 && row < 5 ? 30 : row === 10 ? 0 : 15;
      expect(rows.start(row), `row ${row}`).toBeCloseTo(start);
      expect(rows.size(row)).toBeCloseTo(size);
      if (size) {
        expect(rows.at(start + size / 2)).toBe(row);
      }
      start += size;
    }
    expect(rows.at(-5)).toBe(0);
    expect(rows.at(1e12)).toBe(ROWS - 1);
  });

  it('knows a heading, an edge and a cell from each other', () => {
    const sight = new Sight(laid(), 1, 500, 300, 0, 0);
    expect(sight.at(5, 5).on).toBe('CORNER');
    expect(sight.at(38 + 32, 5)).toEqual({ on: 'COLUMN', row: 0, column: 0 });
    expect(sight.at(38 + 63, 5)).toEqual({ on: 'COLUMN_EDGE', row: 0, column: 0 });
    expect(sight.at(38 + 65, 5)).toEqual({ on: 'COLUMN_EDGE', row: 0, column: 0 });
    expect(sight.at(5, 16 + 7)).toEqual({ on: 'ROW', row: 0, column: 0 });
    expect(sight.at(5, 16 + 14)).toEqual({ on: 'ROW_EDGE', row: 0, column: 0 });
    expect(sight.at(38 + 70, 16 + 20)).toEqual({ on: 'CELL', row: 1, column: 1 });
  });

  it('keeps what is frozen where it is while the rest scrolls', () => {
    const sight = new Sight(laid({ frozen: [1, 1] }), 1, 500, 300, 64 * 5, 15 * 100).scrolled(64 * 5, 15 * 100);
    expect(sight.panes()).toHaveLength(4);
    expect(sight.at(40, 20)).toEqual({ on: 'CELL', row: 0, column: 0 });
    expect(sight.at(38 + 64 + 10, 16 + 15 + 5)).toEqual({ on: 'CELL', row: 101, column: 6 });
    expect(sight.cell(0, 0)).toEqual({ x: 38, y: 16, wide: 64, high: 15 });
    expect(sight.cell(50, 3)).toBeNull();
  });

  it('scrolls no further than it must, and to the very last cell', () => {
    const sight = new Sight(laid(), 1, 500, 300, 0, 0);
    expect(sight.showing(2, 2)).toMatchObject({ left: 0, top: 0 });
    const last = sight.showing(ROWS - 1, COLUMNS - 1);
    const box = last.cell(ROWS - 1, COLUMNS - 1)!;
    expect(box.x + box.wide).toBeCloseTo(500);
    expect(box.y + box.high).toBeCloseTo(300);
    expect(last.scrolled(1e12, 1e12)).toMatchObject({ left: last.left, top: last.top });
    expect(last.showing(0, 0)).toMatchObject({ left: 0, top: 0 });
  });
});

describe('pointing at cells for a formula', () => {
  const at = (text: string, caret = text.length) => ({ text, caret });

  it('puts in a cell, then another in its place, then a range', () => {
    const pointing = new Pointing();
    const first = pointing.start(at('=1+', 3), '', 1, 1)!;
    expect(first).toEqual(at('=1+B2'));
    expect(pointing.start(first, '', 2, 1)).toEqual(at('=1+B3'));
    expect(pointing.drag(4, 2)).toEqual(at('=1+B3:C5'));
  });

  it('goes in the middle, and names another sheet', () => {
    expect(new Pointing().start(at('=SUM()', 5), "'My sheet'", 0, 0)).toEqual({ text: "=SUM('My sheet'!A1)", caret: 18 });
  });

  it('leaves a click alone where a name cannot go', () => {
    for (const text of ['hello', '=B2', '="a+', '']) {
      expect(new Pointing().start(at(text), '', 0, 0), text).toBeNull();
    }
  });
});

it("takes the desktop's keys", () => {
  const key = (name: string, more = {}) => gridKey({ key: name, ctrlKey: false, altKey: false, metaKey: false, shiftKey: false, ...more }, 20, false);
  expect(key('ArrowDown')).toEqual({ do: 'move', to: 'DOWN', extend: false });
  expect(key('ArrowDown', { ctrlKey: true, shiftKey: true })).toEqual({ do: 'move', to: 'FAR_DOWN', extend: true });
  expect(key('PageUp')).toEqual({ do: 'screen', rows: -20, extend: false });
  expect(key('Home', { ctrlKey: true })).toEqual({ do: 'home', all: true, extend: false });
  expect(key('End')).toBeNull();
  expect(key('Tab', { shiftKey: true })).toEqual({ do: 'next', across: true, back: true });
  expect(key('a')).toBeNull();
  expect(key('Enter', { altKey: true })).toBeNull();
});
