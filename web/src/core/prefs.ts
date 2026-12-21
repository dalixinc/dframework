// The choices people make, kept in the browser's local storage, as the desktop keeps them in Preferences.

import type { IconSet } from './icons';

export type Theme = 'light' | 'dark';

export interface Prefs {
  theme: Theme;
  iconSet: IconSet;
  breadcrumbs: boolean;
}

const KEY = 'dframework-web.prefs';

/** The browser's own light or dark setting, for someone who hasn't chosen. */
export function browserTheme(): Theme {
  return typeof window.matchMedia === 'function' && window.matchMedia('(prefers-color-scheme: dark)').matches
    ? 'dark' : 'light';
}

/**
 * What was chosen last time, or the usual: the browser's theme, Spectrum Jewels, and breadcrumbs shown.
 *
 * @param key   where they're kept; an exported App Deck keeps its own, under its id
 * @param start the usual, where it differs: an App Deck says whether it has breadcrumbs, and its icons
 */
export function loadPrefs(storage: Storage | undefined = safeStorage(), key = KEY, start: Partial<Prefs> = {}): Prefs {
  const usual: Prefs = { theme: browserTheme(), iconSet: 'jewels', breadcrumbs: true, ...start };
  try {
    const saved = JSON.parse(storage?.getItem(key) ?? '{}') as Partial<Prefs>;
    return {
      theme: saved.theme === 'light' || saved.theme === 'dark' ? saved.theme : usual.theme,
      iconSet: saved.iconSet === 'jewels' || saved.iconSet === 'spectrum' ? saved.iconSet : usual.iconSet,
      breadcrumbs: typeof saved.breadcrumbs === 'boolean' ? saved.breadcrumbs : usual.breadcrumbs,
    };
  } catch {
    return usual;   // something else wrote there; start afresh
  }
}

export function savePrefs(prefs: Prefs, storage: Storage | undefined = safeStorage(), key = KEY): void {
  try {
    storage?.setItem(key, JSON.stringify(prefs));
  } catch {
    // Storage can be full or turned off (some private windows). The choice then lasts until the page closes.
  }
}

/** Local storage, or nothing where the browser refuses it. */
function safeStorage(): Storage | undefined {
  try {
    return window.localStorage;
  } catch {
    return undefined;
  }
}
