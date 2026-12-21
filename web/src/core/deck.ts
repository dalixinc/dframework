// An exported App Deck: a Condensed Web Zip is a copy of this built app with the App Deck's file beside index.html,
// as app-deck.json, and the export's choices in export.json. When app-deck.json is there, the page opens straight
// into that App Deck; when it isn't (404), it's the usual DFramework Web.

import { readApplet, type Applet } from './applet';

/** The file a Condensed Web Zip adds beside index.html. */
export const APP_DECK = './app-deck.json';
/** What the export chose: which Admin screens there are. Written by AppDeckExporter, beside app-deck.json. */
export const EXPORT_SETTINGS = './export.json';

/** The Admin group's screens, as AdminItem in Java names them. */
export type AdminId = 'settings' | 'backups' | 'about' | 'plugins';
export const ADMIN_IDS: AdminId[] = ['settings', 'backups', 'about', 'plugins'];
/** Always there, whatever export.json says. */
export const ADMIN_MINIMUM: AdminId[] = ['settings', 'about', 'plugins'];

export interface ExportSettings {
  admin: AdminId[];
  /** The DFramework version it was exported from, and when, if export.json says. */
  madeWith: string | null;
  exported: string | null;
}

export type DeckLoad =
  | { kind: 'none' }
  | { kind: 'deck'; applet: Applet; settings: ExportSettings }
  | { kind: 'problem'; message: string };

/** Fetches a file beside the page: its status, and its text if it's there. Tests pass their own. */
export type FetchFile = (path: string) => Promise<{ status: number; text: string }>;

export const fetchFromServer: FetchFile = async (path) => {
  const response = await fetch(path, { cache: 'no-cache' });
  return { status: response.status, text: response.ok ? await response.text() : '' };
};

/** Looks for an exported App Deck beside the page. */
export async function loadDeck(fetchFile: FetchFile = fetchFromServer): Promise<DeckLoad> {
  let file;
  try {
    file = await fetchFile(APP_DECK);
  } catch {
    return { kind: 'none' };   // nothing answering at all (a file: page, say): the usual app
  }
  // Not there. A server that answers every address with index.html (as some do for apps) means the same.
  if (file.status === 404 || (file.status === 200 && file.text.trimStart().startsWith('<'))) {
    return { kind: 'none' };
  }
  if (file.status < 200 || file.status > 299) {
    return { kind: 'problem', message: `The App Deck, app-deck.json, couldn't be loaded: the server said ${file.status}.` };
  }
  let applet: Applet;
  try {
    applet = readApplet(file.text);
  } catch (e) {
    return { kind: 'problem', message: `app-deck.json can't be read. ${(e as Error).message}` };
  }
  return { kind: 'deck', applet, settings: await loadSettings(fetchFile) };
}

/** export.json, or the usual (all four Admin screens) if it's missing or odd. The minimum is always there. */
async function loadSettings(fetchFile: FetchFile): Promise<ExportSettings> {
  let saved: Record<string, unknown> = {};
  try {
    const file = await fetchFile(EXPORT_SETTINGS);
    if (file.status >= 200 && file.status <= 299) {
      const parsed: unknown = JSON.parse(file.text);
      if (typeof parsed === 'object' && parsed !== null && !Array.isArray(parsed)) {
        saved = parsed as Record<string, unknown>;
      }
    }
  } catch {
    // The usual, then.
  }
  const chosen = Array.isArray(saved.admin) ? saved.admin.filter((id): id is AdminId => ADMIN_IDS.includes(id as AdminId))
    : ADMIN_IDS;
  return {
    admin: ADMIN_IDS.filter((id) => chosen.includes(id) || ADMIN_MINIMUM.includes(id)),
    madeWith: typeof saved.madeWith === 'string' ? saved.madeWith : null,
    exported: typeof saved.exported === 'string' ? saved.exported : null,
  };
}

/** The Cartridges an App Deck uses, each once, in the order of its bar. */
export function cartridgesOf(applet: Applet): string[] {
  return [...new Set(applet.bar.flatMap((group) => group.items.map((item) => item.plugin)))];
}

// ---- What's kept in this browser for an exported App Deck

/** Where an App Deck's own choices are kept, under its id, so two App Decks on one server keep theirs apart. */
export function prefsKey(applet: Applet): string {
  return `dframework-web.deck.${applet.id}.prefs`;
}

function offKey(applet: Applet): string {
  return `dframework-web.deck.${applet.id}.off`;
}

/** The Cartridges the Plugin Manager has turned off. */
export function loadOff(applet: Applet, storage: Storage | undefined = safeStorage()): string[] {
  try {
    const saved: unknown = JSON.parse(storage?.getItem(offKey(applet)) ?? '[]');
    const known = cartridgesOf(applet);
    return Array.isArray(saved) ? saved.filter((id): id is string => typeof id === 'string' && known.includes(id)) : [];
  } catch {
    return [];
  }
}

export function saveOff(applet: Applet, off: string[], storage: Storage | undefined = safeStorage()): void {
  try {
    storage?.setItem(offKey(applet), JSON.stringify(off));
  } catch {
    // Full or turned off: it lasts until the page closes.
  }
}

/** Everything this page keeps in the browser for the App Deck, and DNS Dig's choices, which Backups saves. */
export function backupKeys(applet: Applet): string[] {
  return [prefsKey(applet), offKey(applet),
    // The live Cartridges' own choices: DNS Dig's, Signature Manager's algorithm, Certificate Inspector's
    // address, and each Cartridge's Local or In-browser choice.
    'dframework-web.dig', 'dframework.sig.algorithm', 'dframework-web.certs.address',
    'dframework-web.mode.com.dframework.sig', 'dframework-web.mode.com.dframework.certs'];
}

export function safeStorage(): Storage | undefined {
  try {
    return window.localStorage;
  } catch {
    return undefined;
  }
}
