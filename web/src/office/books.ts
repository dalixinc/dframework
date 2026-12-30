// DNumeri's part of Office's API, under ../office-api/book/ (NumeriApi.java). The server has the workbooks, works them out with
// the desktop's own engine, and says what to draw. Rows and columns are counted from 0.

import type { Action, Button, Face, Op } from './api';
import type { Area } from './sight';

export type BookKind = 'ODS' | 'CSV';

/** The first, how many are the same, and their size in points. */
export type Run = [number, number, number];

/** Some cells, drawn from their own top left corner. Its name is their area. Without ops, it's as the page has it. */
export interface Part { name: string; key: string; ops?: Op[] }

/** Something to ask. The last choice leaves things as they are. */
export interface Asking { id: string; title: string; words: string; choices: string[] }

/** Something typed that could be read in two ways, and its cell. */
export interface Meant extends Asking { ask: string; text: string; sheet: number; row: number; column: number }

export interface BookPage { paper: string; sideways: boolean; margins: number[]; fit: boolean; lines: boolean }

/** What the server says about a workbook after each request. */
export interface BookState {
  id: string;
  name: string;
  /** Whether it has a file yet. */
  named: boolean;
  kind: BookKind;
  unsaved: boolean;
  /** Whether anything has been done to it. */
  touched: boolean;
  sheet: number;
  sheets: { name: string; quoted: string }[];
  /** Whether this sheet has nothing in it. */
  empty: boolean;
  manySheets: boolean;
  row: number;
  column: number;
  /** The other corner of what's selected, which is the one that moves. */
  toRow: number;
  toColumn: number;
  area: Area;
  /** What's been copied or cut. */
  holding?: Area;
  /** The cell that's being typed in. */
  home?: { sheet: number; row: number; column: number };
  place: string;
  /** What's in the cell, to be changed, and as it's shown. */
  editing: string;
  cell: string;
  status: string;
  now: { shape: number; bold: boolean; italic: boolean; align: string; undo: boolean; redo: boolean };
  page: BookPage;
  used: [number, number];
  frozen: [number, number];
  /** A new one whenever what's drawn could have changed. The sizes only come with a new one. */
  version: number;
  heights?: Run[];
  widths?: Run[];
  parts: Part[];
  fonts: Face[];
  note: string;
  reveal: boolean;
  problem: string;
  /** What was typed, if it couldn't be put in the cell. */
  refused?: string;
  asked: Meant[];
  /** What to say about a file that's just been opened. */
  about?: string;
  message?: string;
}

/** Which cells show, and what the page has drawn already. */
export interface InSight { rows: [number, number]; columns: [number, number]; have: Record<string, string>; version?: number }

export interface BookInfo {
  shapes: string[];
  colours: number[];
  fills: number[];
  zooms: number[];
  glyphs: { colour: string; fill: string; borders: string };
  effects: Button[];
  aligns: Button[];
  decimals: Button[];
  borders: Button[];
  cells: Button[];
  sheets: Button[];
  freeze: string;
  encodings: string[];
  /** These have %s for a name. */
  changed: Asking;
  deleteSheet: Asking;
  whichSheets: Asking;
}

/** How to read a CSV file. */
export interface CsvForm { separator: string; encoding: number; numbers: boolean; decimal: string; dates: string }

export interface Looked { kind: BookKind; separator?: string; encoding?: number; rows?: string[][]; damaged?: boolean }

export interface Sortable { note?: string; name?: string; area?: Area; headings?: string[] }

export interface BookApi {
  start(name: string): Promise<BookState>;
  /** What a file is, from its start. */
  look(name: string, start: Blob, more: boolean, form?: CsvForm): Promise<Looked>;
  open(name: string, file: Blob, form?: CsvForm): Promise<BookState>;
  act(id: string, actions: Action[], sight: InSight): Promise<BookState>;
  copied(id: string, cut: boolean): Promise<string>;
  paste(id: string, text: string, values: boolean, sight: InSight): Promise<BookState>;
  sortable(id: string): Promise<Sortable>;
  questions(id: string, as: BookKind, over: boolean): Promise<Asking[]>;
  file(id: string, as: BookKind, guard: string): Promise<Blob>;
  pdf(id: string, all: boolean): Promise<{ file: Blob; notes: string }>;
  saved(id: string, name: string, sight: InSight): Promise<BookState>;
  here(id: string): Promise<BookState>;
  /** Forgets it. It works while the page is closing. */
  close(id: string): void;
}

type Post = (route: string, body: BodyInit, more?: RequestInit) => Promise<Response>;

export function bookApi(send: Post): BookApi {
  const post: Post = (route, body, more) => send(`book/${route}`, body, more);
  const json = async <T>(response: Promise<Response>) => await (await response).json() as T;
  const read = (form?: CsvForm) => form
    ? `&separator=${form.separator}&encoding=${form.encoding}&numbers=${form.numbers ? 'yes' : 'no'}&decimal=${form.decimal}&dates=${form.dates}` : '';
  return {
    start: (name) => json(post(`start?name=${encodeURIComponent(name)}`, '{}')),
    look: (name, start, more, form) => json(post(`look?name=${encodeURIComponent(name)}${more ? '&more=yes' : ''}${read(form)}`, start)),
    open: (name, file, form) => json(post(`open?name=${encodeURIComponent(name)}${read(form)}`, file)),
    act: (id, actions, sight) => json(post(`do?id=${id}`, JSON.stringify({ actions, ...sight }))),
    copied: async (id, cut) => (await json<{ text: string }>(post(`copied?id=${id}${cut ? '&cut=yes' : ''}`, '{}'))).text,
    paste: (id, text, values, sight) => json(post(`paste?id=${id}`, JSON.stringify({ text, values, ...sight }))),
    sortable: (id) => json(post(`sortable?id=${id}`, '{}')),
    questions: async (id, as, over) => (await json<{ questions: Asking[] }>(post(`questions?id=${id}&as=${as}${over ? '&over=yes' : ''}`, '{}'))).questions,
    file: async (id, as, guard) => (await post(`file?id=${id}&as=${as}${guard && `&guard=${guard}`}`, '{}')).blob(),
    pdf: async (id, all) => {
      const response = await post(`pdf?id=${id}${all ? '&all=yes' : ''}`, '{}');
      return { file: await response.blob(), notes: decodeURIComponent(response.headers.get('X-Notes') ?? '') };
    },
    saved: (id, name, sight) => json(post(`saved?id=${id}`, JSON.stringify({ name, ...sight }))),
    here: (id) => json(post(`here?id=${id}`, '{}')),
    close: (id) => {
      post(`close?id=${id}`, '{}', { keepalive: true }).catch(() => { /* the server has stopped */ });
    },
  };
}
