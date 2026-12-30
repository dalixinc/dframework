// A stand-in for DNumeri's part of Office's server, for tests. It keeps what's selected and typed, and says what it was asked.

import { vi } from 'vitest';
import type { Action, Button } from './api';
import type { Asking, BookApi, BookInfo, BookState, InSight, Looked } from './books';
import { areaName, between, letters } from './sight';

const button = (label: string, keys = ''): Button => ({ label, keys, glyph: 'M1 1', hint: '' });
const question = (id: string, title: string, ...choices: string[]): Asking => ({ id, title, words: 'Words.', choices });

export const BOOKS: BookInfo = {
  shapes: ['General', 'Percent'], colours: [0, 0xc00000], fills: [0xffff00], zooms: [75, 100, 150], glyphs: { colour: 'M1 1', fill: 'M1 1', borders: 'M1 1' },
  effects: [button('Bold', 'Shortcut+B'), button('Italic', 'Shortcut+I')], aligns: [button('Left', 'Shortcut+L'), button('Centre', 'Shortcut+E'), button('Right', 'Shortcut+R')],
  decimals: [button('Fewer Decimal Places'), button('More Decimal Places')], borders: ['All Lines', 'Round the Outside'].map((each) => button(each)),
  cells: [button('Insert Rows Above'), button('Insert Columns Before'), button('Delete Rows'), button('Delete Columns'), button('Fill Down', 'Shortcut+D'), button('Fill Right', 'Shortcut+Shift+D'), button('Fit Columns')],
  sheets: [button('Add a Sheet', 'Shift+F11'), button('Rename Sheet…'), button('Move Sheet Left'), button('Move Sheet Right'), button('Delete Sheet')],
  freeze: 'Keep rows in sight', encodings: ['UTF-8', 'windows-1252'], changed: question('changed', 'Replace %s?', 'Replace It', 'Cancel'),
  deleteSheet: question('delete', 'Delete %s?', 'Delete It', 'Cancel'), whichSheets: question('sheets', 'Which Sheets?', 'Only %s', 'All of Them', 'Cancel'),
};

export function sampleBooks() {
  const states = new Map<string, BookState>();
  const cells = new Map<string, string>();
  const asked: Action[] = [];
  const sights: InSight[] = [];
  /** Once each, for the next answer. */
  const next: Partial<BookState>[] = [];
  let hold: Promise<void> | null = null;
  let made = 0;
  let copied = '';
  const quoted = (name: string) => ({ name, quoted: name });
  const make = (name: string, more: Partial<BookState> = {}): BookState => {
    const state: BookState = {
      id: `b${++made}`, name, named: false, kind: 'ODS', unsaved: false, touched: false, sheet: 0, sheets: [quoted('Sheet1'), quoted('Sheet2')], empty: true, manySheets: false,
      row: 0, column: 0, toRow: 0, toColumn: 0, area: [0, 0, 0, 0], place: 'A1', editing: '', cell: '', status: 'OpenDocument Spreadsheet',
      now: { shape: 0, bold: false, italic: false, align: '', undo: false, redo: false }, page: { paper: 'A4', sideways: false, margins: [1.5, 1.5, 1.5, 1.5], fit: true, lines: false },
      used: [0, 0], frozen: [0, 0], version: 1, heights: [], widths: [], parts: [{ name: '0,0,39,19', key: 'k', ops: [] }], fonts: [], note: '', reveal: false, problem: '', asked: [], ...more,
    };
    states.set(state.id, state);
    return state;
  };
  const go = (state: BookState, row: number, column: number, extend = false) => {
    state.toRow = Math.max(0, row);
    state.toColumn = Math.max(0, column);
    if (!extend) {
      state.row = state.toRow;
      state.column = state.toColumn;
    }
  };
  const act = (id: string, actions: Action[]): BookState => {
    const { heights: _high, widths: _wide, ...was } = states.get(id)!;
    const now: BookState = { ...was, parts: [{ name: '0,0,39,19', key: 'k' }], note: '', problem: '', refused: undefined, asked: [], reveal: actions.length > 0, ...next.shift() };
    for (const each of now.refused === undefined ? actions : []) {
      if (each.do === 'begin') {
        now.home = { sheet: now.sheet, row: now.row, column: now.column };
      } else if (each.do === 'type') {
        const home = now.home ?? { sheet: now.sheet, row: now.row, column: now.column };
        now.sheet = home.sheet;
        go(now, home.row, home.column);
        cells.set(`${letters(now.column)}${now.row + 1}`, each.text as string);
        now.unsaved = true;
        now.home = undefined;
      } else if (each.do === 'cancel') {
        now.home = undefined;
      } else if (each.do === 'select') {
        go(now, each.row as number, each.column as number, each.extend as boolean);
      } else if (each.do === 'next') {
        go(now, now.row + (each.across ? 0 : each.back ? -1 : 1), now.column + (each.across ? each.back ? -1 : 1 : 0));
      } else if (each.do === 'sheet') {
        now.sheet = each.sheet as number;
      }
    }
    now.area = between(now.row, now.column, now.toRow, now.toColumn);
    now.place = areaName(now.area);
    now.editing = cells.get(`${letters(now.column)}${now.row + 1}`) ?? '';
    now.cell = now.editing;
    states.set(id, now);
    return now;
  };
  const api = {
    start: vi.fn((name: string) => Promise.resolve(make(name))),
    look: vi.fn((name: string): Promise<Looked> => name.endsWith('.xlsx') ? Promise.reject(new Error("DNumeri can't open Excel files yet."))
      : Promise.resolve(name.endsWith('.csv') ? { kind: 'CSV', separator: 'SEMICOLON', encoding: 1, rows: [['Item', 'Price'], ['Tea', '1,5']], damaged: false } : { kind: 'ODS' })),
    open: vi.fn((name: string) => Promise.resolve(make(name, { named: true, kind: name.endsWith('.csv') ? 'CSV' : 'ODS', about: `Some of ${name} Can't Be Kept`, message: name.startsWith('chart') ? 'Its chart.' : '' }))),
    act: vi.fn(async (id: string, actions: Action[], sight: InSight) => {
      await hold;
      asked.push(...actions);
      sights.push(sight);
      return act(id, actions);
    }),
    copied: vi.fn(() => {
      copied = 'A\tB\n';
      return Promise.resolve(copied);
    }),
    paste: vi.fn((id: string) => Promise.resolve({ ...act(id, []), unsaved: true })),
    sortable: vi.fn(() => Promise.resolve({ name: 'B1:C9', area: between(0, 1, 8, 2), headings: ['Item', 'Price'] })),
    questions: vi.fn((): Promise<Asking[]> => Promise.resolve([])),
    file: vi.fn(() => Promise.resolve(new Blob(['data']))),
    pdf: vi.fn(() => Promise.resolve({ file: new Blob(['%PDF']), notes: '' })),
    saved: vi.fn((id: string, name: string) => {
      const now = { ...act(id, []), name, named: true, unsaved: false };
      states.set(id, now);
      return Promise.resolve(now);
    }),
    here: (id: string) => Promise.resolve(states.get(id)!),
    close: vi.fn(),
  } satisfies BookApi;
  return { api, asked, sights, cells, next, states, wait: (until: Promise<void> | null) => { hold = until; } };
}
