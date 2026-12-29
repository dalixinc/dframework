// DPaint's API, served by the Java server in dframework-dpaint-web (PaintApi.java), which does the painting with the
// desktop's own engine. The picture is in that program's memory, on this computer, and goes nowhere else. The addresses
// are relative to dpaint/index.html.

export interface Area { x: number; y: number; width: number; height: number }

export interface Layer { name: string; visible: boolean; opacity: number; animated: boolean }

/** What the server says about the picture after each request. */
export interface State {
  id: string;
  width: number;
  height: number;
  /** The part to show again, whose pixels come with this. */
  area: Area;
  /** The part that's marked, to keep or to move. */
  marked: Area;
  /** Whether it can be moved. Otherwise it's for a crop. */
  selection: boolean;
  /** Closed lines round what's marked, or along the lasso so far: x, y, x, y, in the picture's pixels. */
  outlines: number[][];
  /** The bottom layer is first. */
  layers: Layer[];
  /** The layer that's drawn on. */
  layer: number;
  /** Whether it has frames. It can have only one so far. */
  animation: boolean;
  frames: number;
  frame: number;
  /** How long this frame is shown for. */
  milliseconds: number;
  /** How often it's played again after the first time: 0 for ever, and less than 0 never. */
  repeats: number;
  /** Anything to know about the layer, such as that it's hidden. */
  hint: string;
  undo: boolean;
  redo: boolean;
  changed: boolean;
  notice: string;
  /** The answer to pick: a colour, or -1 if nothing is there, and what to say. */
  picked?: { colour: number; words: string };
}

/** The state, and the area's pixels: red, green, blue and alpha, row by row. */
export interface Shown { state: State; pixels: Uint8ClampedArray<ArrayBuffer> }

export interface Tool { id: string; label: string; hint: string; glyph: string; thickness: boolean; strength: boolean; tolerance: boolean; fills: boolean; matches: boolean; moves: boolean; picks: boolean }

export interface Filter { id: string; label: string; least: number; most: number; first: number }

/** A choice on a menu. */
export interface Choice { id: string; label: string }

export interface Info {
  name: string;
  version: string;
  about: string;
  tools: Tool[];
  gradient: { glyph: string; hint: string; wheres: Choice[] };
  /** The most see-through paint, as a percentage. */
  faintest: number;
  colours: string[];
  filters: Filter[];
  /** What can be chosen about a shadow, as well as its colour. */
  shadow: Filter[];
  thickestOutline: number;
  /** Ways to turn something. */
  turns: Choice[];
  /** What can be turned: the picture, a layer or the selected part. */
  turned: Choice[];
  thickest: number;
  zooms: number[];
}

export interface Brush { tool: string; colour: number; thickness: number; filled: boolean; matching: boolean; strength: number; tolerance: number }

/** A blend of two colours. Where is one of the info's wheres. See Gradient.java. */
export interface Gradient { from: number; to: number; down: boolean; where: string }

export interface Words { words: string; font: string; size: number; bold: boolean; italic: boolean; outline: number; outlineColour: number }

/** Its colour, and an amount for each of the info's. See Shadow.java. */
export type Shadow = Record<string, number>;

/** How fast an animation is to be, and how often it's played. See Timing.java. */
export interface Timing { seconds: number; every: boolean; percent: number; forever: boolean; times: number }

export type Kind = 'PNG' | 'JPEG' | 'GIF' | 'ORA';

/** Something the server refused, with its status. */
export class PaintError extends Error {
  constructor(why: string, readonly status: number) {
    super(why);
  }
}

/** A piece of the help's text. */
export type Inline =
  | { kind: 'text' | 'code'; text: string }
  | { kind: 'strong' | 'emphasis'; children: Inline[] }
  | { kind: 'link'; to: string; children: Inline[] }
  | { kind: 'break' };

/** A block of the help. See HelpPages.java. */
export type Block =
  | { kind: 'heading'; level: number; anchor: string; text: Inline[] }
  | { kind: 'paragraph'; text: Inline[] }
  | { kind: 'list'; ordered: boolean; items: { text: Inline[]; lists: Block[] }[] }
  | { kind: 'code'; text: string }
  | { kind: 'table'; header: Inline[][]; rows: Inline[][][] }
  | { kind: 'rule' };

/** The help, and the User Guide's chapter on DPaint. */
export interface HelpPages { title: string; guideTitle: string; topics: Block[]; guide: Block[] }

/** A kind of export. If it can't be made here, cannot says why. */
export interface ExportKind { id: string; label: string; sentence: string; cannot: string; warning: string; file: string }

export interface Exports { title: string; intro: string; kinds: ExportKind[] }

export interface PaintApi {
  logoUrl: string;
  info(): Promise<Info>;
  /** The help, which comes with DPaint. */
  help(): Promise<HelpPages>;
  /** The kinds of export. */
  exports(): Promise<Exports>;
  /** DPaint itself, as a zip of this kind. The picture isn't in it. */
  export(kind: string): Promise<Blob>;
  /** The fonts on this computer. */
  fonts(): Promise<string[]>;
  /** A new blank picture, for this page. */
  start(): Promise<Shown>;
  /** One of the things PaintApi.java lists, such as press, undo, crop, write, filter, add or frame. */
  act(id: string, route: string, asked?: object): Promise<Shown>;
  /** Puts a file's picture in place of this one. */
  open(id: string, file: Blob): Promise<Shown>;
  /**
   * Pastes a file's picture as a new layer, with its middle as near here as it can be. If it's larger than the picture and
   * grow isn't given, it's refused with status 409, and what to ask.
   */
  paste(id: string, file: Blob, at: { x: number; y: number }, grow?: boolean): Promise<Shown>;
  /** The selected part, or else the layer, as a PNG. */
  copied(id: string): Promise<Blob>;
  /** The picture as a file's contents. */
  file(id: string, kind: Kind): Promise<Blob>;
  /** Forgets the picture. It works while the page is closing. */
  close(id: string): void;
}

export function read(data: ArrayBuffer): Shown {
  const length = new DataView(data).getUint32(0);
  const state = JSON.parse(new TextDecoder().decode(new Uint8Array(data, 4, length))) as State;
  return { state, pixels: new Uint8ClampedArray(data.slice(4 + length)) };
}

export function serverApi(base = '../dpaint-api/'): PaintApi {
  async function ask(route: string, init: RequestInit = {}): Promise<Response> {
    let response: Response;
    try {
      response = await fetch(base + route, init);
    } catch {
      throw new Error("DPaint's server isn't answering. Is it still running?");
    }
    if (!response.ok) {
      const why = await response.json().catch(() => ({})) as { error?: string };
      throw new PaintError(why.error ?? `The server said ${response.status}.`, response.status);
    }
    return response;
  }
  const post = (route: string, body: BodyInit, more: RequestInit = {}) =>
    ask(route, { method: 'POST', headers: { 'X-DPaint': '1' }, body, ...more });
  const shown = async (response: Promise<Response>) => read(await (await response).arrayBuffer());
  return {
    logoUrl: `${base}logo.png`,
    info: async () => await (await ask('info')).json() as Info,
    help: async () => await (await ask('help')).json() as HelpPages,
    exports: async () => await (await ask('export')).json() as Exports,
    export: async (kind) => (await post(`export?kind=${kind}`, '{}')).blob(),
    fonts: async () => (await (await ask('fonts')).json() as { fonts: string[] }).fonts,
    start: () => shown(post('start', '{}')),
    act: (id, route, asked = {}) => shown(post(`${route}?id=${id}`, JSON.stringify(asked))),
    open: (id, file) => shown(post(`open?id=${id}`, file)),
    paste: (id, file, { x, y }, grow) => shown(post(
      `paste?id=${id}&x=${x.toFixed(2)}&y=${y.toFixed(2)}${grow === undefined ? '' : `&grow=${grow ? 'yes' : 'no'}`}`, file)),
    copied: async (id) => (await post(`copied?id=${id}`, '{}')).blob(),
    file: async (id, kind) => (await post(`file?id=${id}&kind=${kind}`, '{}')).blob(),
    close: (id) => {
      post(`close?id=${id}`, '{}', { keepalive: true }).catch(() => { /* the server has stopped */ });
    },
  };
}
