// DNS Dig's remembered choices: the last options, the source and the online service, kept in the browser's
// local storage, as the desktop keeps its options in Preferences. Anything odd that's found is ignored.

import type { DigOptions, FlagKey, RecordType } from './digOptions';
import { DEFAULT_OPTIONS, FLAGS, MAX_TIMEOUT, MIN_TIMEOUT, TYPES } from './digOptions';

export type Source = 'online' | 'local';

export interface DigPrefs {
  options: DigOptions;
  /** The source chosen last, or null if none has been chosen yet. */
  source: Source | null;
  provider: 'cloudflare' | 'google';
}

const KEY = 'dframework-web.dig';

export function loadDigPrefs(storage: Storage | undefined = safeStorage()): DigPrefs {
  const usual: DigPrefs = { options: DEFAULT_OPTIONS, source: null, provider: 'cloudflare' };
  try {
    const saved = JSON.parse(storage?.getItem(KEY) ?? '{}') as { options?: Partial<DigOptions>; source?: unknown; provider?: unknown };
    const o: Partial<DigOptions> = saved.options ?? {};
    const keys: string[] = FLAGS.map((f) => f.key);
    const t = o.timeout;
    return {
      options: {
        name: typeof o.name === 'string' ? o.name : '',
        type: TYPES.includes(o.type as RecordType) ? (o.type as RecordType) : 'A',
        server: typeof o.server === 'string' ? o.server : '',
        flags: Array.isArray(o.flags) ? o.flags.filter((f: unknown): f is FlagKey => keys.includes(f as string)) : [],
        timeout: typeof t === 'number' && Number.isInteger(t) && t >= MIN_TIMEOUT && t <= MAX_TIMEOUT
          ? t : DEFAULT_OPTIONS.timeout,
      },
      source: saved.source === 'online' || saved.source === 'local' ? saved.source : null,
      provider: saved.provider === 'google' ? 'google' : 'cloudflare',
    };
  } catch {
    return usual;
  }
}

export function saveDigPrefs(prefs: DigPrefs, storage: Storage | undefined = safeStorage()): void {
  try {
    storage?.setItem(KEY, JSON.stringify(prefs));
  } catch {
    // Full or turned off: the choices last until the page closes.
  }
}

function safeStorage(): Storage | undefined {
  try {
    return window.localStorage;
  } catch {
    return undefined;
  }
}
