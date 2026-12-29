// DVisualiser's API, served by the Java server in dframework-dvisualiser-web (GraphApi.java), which reads the equations
// and works everything out with the desktop's own engine. The addresses are relative to dvisualiser/index.html.

import { fetchZip, type ExportApi, type Exports } from '../export/export';
import type { HelpPages } from '../help/help';
import { loginApi, loginEnded, type LoginApi } from '../login/login';

/** What's typed for the two ends of an axis. Both empty means the server chooses. */
export interface Ends { from: string; to: string }

/** What's on the screen. An equation without a colour is new, and the server gives it one. */
export interface Asked {
  equations: { text: string; shown: boolean; colour?: number }[];
  letters: Record<string, string>;
  x: Ends;
  y: Ends;
}

/** An axis as it's to be drawn, how far an arrow moves an end, and what's wrong with what's typed. */
export interface Axis { from: number; to: number; step: number; problem: string }
export interface Shades { light: string; dark: string }
/** A curve without words isn't in the legend. */
export interface Curve extends Shades { text: string; width: number; pieces: { xs: number[]; ys: number[] }[] }

/** What a graph is drawn from. */
export interface Drawing { x: Axis; y: Axis; curves: Curve[] }

export interface Answer extends Drawing {
  equations: (Shades & { problem: string; colour: number })[];
  letters: { name: string; value: string; problem: string }[];
}

/** Which sine waves to add on the Fourier screen, and whether to draw each one, and the shape they come close to. */
export interface AskedWaves { shape?: string; count?: number; each: boolean; target: boolean }

export interface WavesAnswer extends Drawing {
  shapes: { id: string; label: string }[];
  /** The most sine waves there can be. */
  most: number;
  formula: string;
  note: string;
}

export interface Info { name: string; version: string; about: string; mayExport?: boolean }

export interface GraphApi extends ExportApi, LoginApi {
  logoUrl: string;
  info(): Promise<Info>;
  /** The help, which comes with DVisualiser. */
  help(): Promise<HelpPages>;
  graph(asked: Asked, signal: AbortSignal): Promise<Answer>;
  waves(asked: AskedWaves, signal: AbortSignal): Promise<WavesAnswer>;
}

export function serverApi(base = '../dvisualiser-api/'): GraphApi {
  async function ask<T>(route: string, init: RequestInit = {}): Promise<T> {
    let response: Response;
    try {
      response = await fetch(base + route, init);
    } catch (e) {
      if (init.signal?.aborted) {
        throw e;
      }
      throw new Error("DVisualiser's server isn't answering. Is it still running?");
    }
    const answer = await response.json() as T & { error?: string };
    loginEnded(response.status);
    if (!response.ok) {
      throw new Error(answer.error ?? `The server said ${response.status}.`);
    }
    return answer;
  }
  const post = <T,>(route: string, asked: object, signal: AbortSignal) =>
    ask<T>(route, { method: 'POST', headers: { 'X-DVisualiser': '1' }, body: JSON.stringify(asked), signal });
  return {
    logoUrl: `${base}logo.png`,
    ...loginApi('DVisualiser', base, { 'X-DVisualiser': '1' }),
    info: () => ask('info'),
    help: () => ask('help'),
    exports: () => ask<Exports>('export'),
    export: (kind) => fetchZip('DVisualiser', base, { 'X-DVisualiser': '1' }, kind),
    graph: (asked, signal) => post('graph', asked, signal),
    waves: (asked, signal) => post('waves', asked, signal),
  };
}
