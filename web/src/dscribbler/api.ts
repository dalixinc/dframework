// DScribbler's API, served by the Java server in dframework-dscribbler-web (NotesApi.java). The addresses are relative
// to dscribbler/index.html.

import { fetchZip, type ExportApi, type Exports } from '../export/export';
import type { HelpPages } from '../help/help';
import { loginApi, loginEnded, type LoginApi } from '../login/login';

export interface PageName { id: string; name: string }
export interface SectionInfo { id: string; name: string; pages: PageName[] }
export interface NotebookInfo { id: string; name: string; sections: SectionInfo[] }
export interface Tree { notebooks: NotebookInfo[]; page?: string }
export interface PageText { id: string; title: string; text: string; version: string }
export interface Hit { id: string; title: string; where: string; extract: string }
export interface Info { name: string; version: string; about: string; mayExport?: boolean }

export interface NotesApi extends ExportApi, LoginApi {
  logoUrl: string;
  info(): Promise<Info>;
  /** The help, which comes with DScribbler. */
  help(): Promise<HelpPages>;
  notes(): Promise<Tree>;
  page(id: string): Promise<PageText>;
  save(page: PageText): Promise<{ version: string; title: string }>;
  add(kind: 'notebook' | 'section' | 'page', name: string, into?: string): Promise<Tree>;
  rename(id: string, name: string): Promise<Tree>;
  remove(id: string): Promise<Tree>;
  question(id: string): Promise<string>;
  search(words: string): Promise<Hit[]>;
  addPicture(id: string, picture: Blob): Promise<string>;
  pictureUrl(id: string, name: string): string;
  adopt(id: string, text: string): Promise<string>;
  /** Says this tab is still open, so the server keeps the notes. */
  here(): Promise<unknown>;
  /** Says this tab is closing, with the page if it isn't saved yet. The browser sends it even as the tab goes. */
  bye(page: PageText | null): void;
}

export function serverApi(base = '../dscribbler-api/'): NotesApi {
  // Made up for this tab: the server lets go of the notes when the last tab has closed.
  const headers = { 'X-DScribbler': Array.from(crypto.getRandomValues(new Uint32Array(4)), (n) => n.toString(16)).join('') };

  async function ask<T>(route: string, init: RequestInit = {}): Promise<T> {
    let response: Response;
    try {
      response = await fetch(base + route, { ...init, headers });
    } catch {
      throw new Error("DScribbler's server isn't answering. Is it still running?");
    }
    const answer = await response.json() as T & { error?: string };
    loginEnded(response.status);
    if (!response.ok) {
      throw new Error(answer.error ?? `The server said ${response.status}.`);
    }
    return answer;
  }
  const post = <T,>(route: string, body: unknown) => ask<T>(route, { method: 'POST', body: JSON.stringify(body) });
  const q = encodeURIComponent;

  return {
    logoUrl: `${base}logo.png`,
    ...loginApi('DScribbler', base, headers),
    info: () => ask('info'),
    help: () => ask('help'),
    exports: () => ask<Exports>('export'),
    export: (kind) => fetchZip('DScribbler', base, headers, kind),
    notes: () => ask('notes'),
    page: (id) => ask(`page?id=${q(id)}`),
    save: (page) => post('page', page),
    add: (kind, name, into) => post('add', { kind, name, in: into }),
    rename: (id, name) => post('rename', { id, name }),
    remove: (id) => post('delete', { id }),
    question: async (id) => (await ask<{ question: string }>(`question?id=${q(id)}`)).question,
    search: async (words) => (await ask<{ hits: Hit[] }>(`search?q=${q(words)}`)).hits,
    addPicture: async (id, picture) =>
      (await ask<{ name: string }>(`picture?id=${q(id)}`, { method: 'POST', body: picture })).name,
    pictureUrl: (id, name) => `${base}picture?id=${q(id)}&name=${q(name)}`,
    adopt: async (id, text) => (await post<{ text: string }>('adopt', { id, text })).text,
    here: () => post('here', {}),
    bye: (page) => {
      void fetch(`${base}bye`, { method: 'POST', headers, body: JSON.stringify(page ? { page } : {}), keepalive: true })
        .catch(() => { /* the server has stopped */ });
    },
  };
}
