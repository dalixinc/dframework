// Tracker Three's API, served by the Java server in dframework-tracker-web (TrackerApi.java), and the shape of what
// it sends: each screen is the desktop's own page, described as JSON, as the Swing PageView draws it.
//
// The addresses are relative (./tracker-api/... from tracker/index.html is ../tracker-api/...), so the site works at
// the top of a server or in a folder under it, behind a proxy.

import { fetchZip, type ExportApi, type Exports } from '../export/export';
import type { HelpPages } from '../help/help';

export type Kind = 'text' | 'long-text' | 'password' | 'choice' | 'date' | 'time' | 'date-time' | 'check' | 'number'
  | 'shown';

export interface Choice { id: number; text: string }

export interface FieldInfo {
  key: string;
  label: string;
  kind: Kind;
  mandatory: boolean;
  hint: string;
  choices?: Choice[];
}

export interface SectionInfo { title: string; columns: number; fields: FieldInfo[] }

export interface RowInfo {
  id: number;
  cells: Record<string, string>;
  /** What each cell sorts by: a number, text in time order, lower-case text, or null for blank (last). */
  order: Record<string, number | string | null>;
  colour: string;
  bold: boolean;
}

export interface TableInfo {
  key: string;
  title: string;
  columns: { key: string; title: string; width: number }[];
  rows: RowInfo[];
  chosen: number;
  empty: string;
  /** The button a double-click or Enter presses, or empty. */
  opens: string;
}

export interface ActionInfo {
  key: string;
  label: string;
  style: 'primary' | 'normal' | 'danger';
  confirm: string;
  disabled: boolean;
}

export type Tone = 'info' | 'success' | 'warning' | 'error';

export interface PageInfo {
  title: string;
  intro: string;
  header: SectionInfo[];
  tabs: { title: string; sections: SectionInfo[]; tables: TableInfo[] }[];
  values: Record<string, string | number | boolean>;
  wrong: Record<string, string>;
  locked: string[];
  actions: ActionInfo[];
  message?: { text: string; tone: Tone };
  /** Another screen to go to, with what to ask it, as the desktop's PluginContext.open. */
  open?: { screen: string; request: Record<string, unknown> };
  report?: { id: number; title: string; pages: number };
  /** On the login page: whether this browser is logged in now. */
  loggedIn?: boolean;
}

export interface Info {
  name: string;
  version: string;
  builtBy: string;
  rebuilds: string;
  about: string;
  database: string;
  /** What to tell someone before they log in, on a cloud host. */
  notice?: string;
  loggedIn: boolean;
  who?: string;
  loginName?: string;
  title?: string;
}

export interface BarInfo {
  groups: { title: string; items: { id: string; title: string; iconId: string; description: string }[] }[];
  /** Whether this person may export Tracker Three. */
  mayExport?: boolean;
  /** Cartridges in the App Deck that only the desktop can show. */
  elsewhere?: number;
  error?: string;
}

export type Verb = 'open' | 'change' | 'action' | 'request';

/** What the screens need from the server; the tests give their own. */
export interface TrackerApi extends ExportApi {
  info(): Promise<Info>;
  /** The help, which comes with Tracker Three. It needs no login. */
  help(): Promise<HelpPages>;
  bar(): Promise<BarInfo>;
  page(key: string, verb: Verb, body: Record<string, unknown>): Promise<PageInfo>;
  logOut(): Promise<void>;
  logoUrl: string;
  reportPageUrl(id: number, page: number): string;
  reportHtmlUrl(id: number): string;
}

/** The header every change must carry; see TrackerApi.java. */
export const HEADER = 'X-Tracker-Three';

/** The API on the server this page came from. */
export function serverApi(base = '../tracker-api/'): TrackerApi {
  const ask = async <T,>(path: string, init?: RequestInit): Promise<T> => {
    const response = await fetch(base + path, { credentials: 'same-origin', ...init });
    const text = await response.text();
    let body: unknown;
    try {
      body = JSON.parse(text);
    } catch {
      throw new Error(response.ok ? `The server's answer can't be read.`
        : `The server answered ${response.status}. Is Tracker Three's server running?`);
    }
    if (!response.ok) {
      throw new Error((body as { error?: string }).error ?? `The server answered ${response.status}.`);
    }
    return body as T;
  };
  const post = <T,>(path: string, body: unknown) => ask<T>(path, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', [HEADER]: '1' },
    body: JSON.stringify(body),
  });
  return {
    info: () => ask<Info>('info'),
    help: () => ask<HelpPages>('help'),
    exports: () => ask<Exports>('export'),
    export: (kind) => fetchZip('Tracker Three', base, { [HEADER]: '1' }, kind),
    bar: () => ask<BarInfo>('bar'),
    page: (key, verb, body) => post<PageInfo>(`page/${key}/${verb}`, body),
    logOut: async () => { await post('logout', {}); },
    logoUrl: `${base}logo.png`,
    reportPageUrl: (id, page) => `${base}report/${id}/${page}.png`,
    reportHtmlUrl: (id) => `${base}report/${id}/report.html`,
  };
}

/** Where the name this browser last logged in with is kept, to start the login with, as the desktop does. */
export const LAST_NAME_KEY = 'tracker-three.lastName';
