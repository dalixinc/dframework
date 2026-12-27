// DVisualiser's API, served by the Java server in dframework-dvisualiser-web (GraphApi.java), which reads the equations
// and works everything out with the desktop's own engine. The addresses are relative to dvisualiser/index.html.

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
export interface Curve extends Shades { text: string; pieces: { xs: number[]; ys: number[] }[] }

export interface Answer {
  equations: (Shades & { problem: string; colour: number })[];
  letters: { name: string; value: string; problem: string }[];
  x: Axis;
  y: Axis;
  curves: Curve[];
}

export interface Info { name: string; version: string; about: string }

export interface GraphApi {
  logoUrl: string;
  info(): Promise<Info>;
  graph(asked: Asked, signal: AbortSignal): Promise<Answer>;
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
    if (!response.ok) {
      throw new Error(answer.error ?? `The server said ${response.status}.`);
    }
    return answer;
  }
  return {
    logoUrl: `${base}logo.png`,
    info: () => ask('info'),
    graph: (asked, signal) =>
      ask('graph', { method: 'POST', headers: { 'X-DVisualiser': '1' }, body: JSON.stringify(asked), signal }),
  };
}
