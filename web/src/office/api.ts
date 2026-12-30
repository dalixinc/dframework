// Office's API, served by the Java server in dframework-office-web (VerbaApi.java), which has the documents and sets out
// their pages with the desktop's own engine. They're in that program's memory and go nowhere else. The addresses are
// relative to office/index.html.

import { fetchZip, type ExportApi, type Exports } from '../export/export';
import type { HelpPages } from '../help/help';
import { bookApi, type BookApi, type BookInfo } from './books';
import { loginApi, loginEnded, type LoginApi } from '../login/login';

/** Something to draw, in points from the paper's top left corner. See Drawn.java. */
export type Op =
  | ['w', number, number, number, number, ...(number | string)[]]
  | ['b', number, number, number, number, number]
  | ['p', string, number, number, number, number];

export interface PageDrawn { n: number; key: string; ops: Op[] }

/** A font that a page is drawn with. */
export interface Face { n: number; family: string; thicken: boolean; lean: boolean; index: number }

export type Box = [number, number, number, number];

/** The margins are the top, bottom, left and right ones, in centimetres. The rest is in points. */
export interface PageSetup { width: number; height: number; paper: string; sideways: boolean; margins: number[] }

export type Kind = 'RICH' | 'TEXT';

/** How the text at the cursor is. */
export interface Now {
  style: string; font: string; size: number; colour: number; effects: string[]; align: string; spacing: number;
  list: '' | 'BULLET' | 'NUMBER'; undo: boolean; redo: boolean; link: string;
}

/** What the server says about the document after each request. */
export interface State {
  id: string;
  name: string;
  /** Whether it has a file yet. */
  named: boolean;
  kind: Kind;
  unsaved: boolean;
  page: PageSetup;
  pages: number;
  caret: { page: number; x: number; y: number; height: number };
  selected: boolean;
  now: Now;
  status: string;
  counted: string;
  /** Only the pages asked for that this page hasn't drawn already. */
  drawn: PageDrawn[];
  fonts: Face[];
  /** What's selected, on the pages asked for. */
  marked: { page: number; boxes: Box[] }[];
  /** The selected picture. */
  picture?: { page: number; box: Box };
  note: string;
  /** Why something couldn't be typed. */
  full: string;
  /** What its file has that can't be kept. Only when it's opened. */
  cantKeep?: string;
}

export interface Choice { id: string; label: string }

export interface Button { label: string; keys: string; glyph: string; hint?: string }

export interface Info {
  name: string;
  version: string;
  about: string;
  /** Not on a cloud host. */
  mayExport?: boolean;
  sizes: number[];
  spacings: number[];
  colours: number[];
  highlights: number[];
  effects: Button[];
  aligns: Button[];
  lists: Button[];
  glyphs: { colour: string; highlight: string; spacing: string };
  styles: Choice[];
  papers: Choice[];
  numeri: BookInfo;
}

/** One thing to do to a document, such as { do: 'type', text: 'a' }. See act in VerbaApi.java. */
export type Action = { do: string } & Record<string, unknown>;

/** Which pages show, and the keys of those that are drawn already. */
export interface Showing { first: number; last: number; have: Record<number, string> }

/** Something to ask before it's saved. */
export interface Question { id: 'lost' | 'words' | 'unicode'; title: string; words: string; yes: string; other: string }

export interface Copied { own?: string; text?: string; html?: string }

export interface OfficeApi extends ExportApi, LoginApi {
  logoUrl: string;
  info(): Promise<Info>;
  help(): Promise<HelpPages>;
  fonts(): Promise<string[]>;
  fontUrl(n: number): string;
  pictureUrl(id: string, n: string): string;
  /** DNumeri's. The rest from here is DVerba's. */
  books: BookApi;
  start(name: string): Promise<State>;
  open(name: string, file: Blob): Promise<State>;
  act(id: string, actions: Action[], showing: Showing): Promise<State>;
  picture(id: string, file: Blob): Promise<State>;
  copied(id: string): Promise<Copied>;
  paste(id: string, what: Copied & { rtf?: string }): Promise<State>;
  questions(id: string, as: Kind, over: boolean): Promise<Question[]>;
  file(id: string, as: Kind): Promise<Blob>;
  /** The PDF, and anything to say about it. */
  pdf(id: string): Promise<{ file: Blob; notes: string }>;
  saved(id: string, name: string): Promise<State>;
  here(id: string): Promise<State>;
  /** Forgets it. It works while the page is closing. */
  close(id: string): void;
}

export function serverApi(base = '../office-api/'): OfficeApi {
  const HEADERS = { 'X-Office': '1' };
  async function ask(route: string, init: RequestInit = {}): Promise<Response> {
    let response: Response;
    try {
      response = await fetch(base + route, init);
    } catch {
      throw new Error("Office's server isn't answering. Is it still running?");
    }
    loginEnded(response.status);
    if (!response.ok) {
      const why = await response.json().catch(() => ({})) as { error?: string };
      throw new Error(why.error ?? `The server said ${response.status}.`);
    }
    return response;
  }
  const post = (route: string, body: BodyInit, more: RequestInit = {}) => ask(route, { method: 'POST', headers: HEADERS, body, ...more });
  const json = async <T>(response: Promise<Response>) => await (await response).json() as T;
  return {
    logoUrl: `${base}logo.png`,
    ...loginApi('Office', base, HEADERS),
    info: () => json<Info>(ask('info')),
    help: () => json<HelpPages>(ask('help')),
    exports: () => json<Exports>(ask('export')),
    export: (kind) => fetchZip('Office', base, HEADERS, kind),
    fonts: async () => (await json<{ fonts: string[] }>(ask('fonts'))).fonts,
    fontUrl: (n) => `${base}font?n=${n}`,
    pictureUrl: (id, n) => `${base}picture?id=${id}&n=${n}`,
    books: bookApi(post),
    start: (name) => json(post(`start?name=${encodeURIComponent(name)}`, '{}')),
    open: (name, file) => json(post(`open?name=${encodeURIComponent(name)}`, file)),
    act: (id, actions, showing) => json(post(`do?id=${id}`, JSON.stringify({ actions, ...showing }))),
    picture: (id, file) => json(post(`picture?id=${id}`, file)),
    copied: (id) => json(post(`copied?id=${id}`, '{}')),
    paste: (id, what) => json(post(`paste?id=${id}`, JSON.stringify(what))),
    questions: async (id, as, over) => (await json<{ questions: Question[] }>(post(`questions?id=${id}&as=${as}${over ? '&over=yes' : ''}`, '{}'))).questions,
    file: async (id, as) => (await post(`file?id=${id}&as=${as}`, '{}')).blob(),
    pdf: async (id) => {
      const response = await post(`pdf?id=${id}`, '{}');
      return { file: await response.blob(), notes: decodeURIComponent(response.headers.get('X-Notes') ?? '') };
    },
    saved: (id, name) => json(post(`saved?id=${id}`, JSON.stringify({ name }))),
    here: (id) => json(post(`here?id=${id}`, '{}')),
    close: (id) => {
      post(`close?id=${id}`, '{}', { keepalive: true }).catch(() => { /* the server has stopped */ });
    },
  };
}
