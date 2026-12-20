// Local dig: runs this computer's dig through the small API the desktop demos serve beside DFramework Web
// (dframework-web-api, under ./dframework-api/). The server checks every request again with the desktop's own
// rules, runs dig without a shell, and answers with DNS Dig's own reading of the output. No React here.
//
// The address is relative, so it works when the app is served in a folder. Anywhere else (GitHub Pages,
// python3 -m http.server, the D Server plugin) there's nothing there: a 404, a page that isn't JSON or a
// network error all mean "no local endpoint", quietly.

import type { DigOptions } from './digOptions';
import type { DnsRecord, Tone } from './dnsJson';

export const API = './dframework-api/';

/** Whether Local dig can be used here, and if not, why not. */
export type LocalStatus =
  | { kind: 'checking' }
  | { kind: 'none' }
  | { kind: 'no-dig'; missingDig: string }
  | { kind: 'ready' };

/** The page's reason when there's no endpoint, as the brief words it. */
export const NO_ENDPOINT =
  'Local dig is available when DFramework Web is opened from a desktop demo (Web › DFramework Web).';

/** Asks whether the API is here and dig is installed. Never throws. */
export async function probe(fetcher: typeof fetch = fetch): Promise<LocalStatus> {
  try {
    const response = await fetcher(API + 'status', { cache: 'no-store' });
    if (!response.ok || !(response.headers.get('content-type') ?? '').includes('application/json')) {
      return { kind: 'none' };
    }
    const body = (await response.json()) as { localDig?: unknown; digFound?: unknown; missingDig?: unknown };
    if (body.localDig !== true) {
      return { kind: 'none' };
    }
    return body.digFound === true
      ? { kind: 'ready' }
      : { kind: 'no-dig', missingDig: typeof body.missingDig === 'string' ? body.missingDig : "dig was not found on this computer's PATH." };
  } catch {
    return { kind: 'none' };
  }
}

/** What the API answers for a lookup. */
export interface LocalAnswer {
  ok: boolean;
  command?: string;
  exitCode?: number;
  cancelled?: boolean;
  tooLong?: boolean;
  truncated?: boolean;
  durationMs?: number;
  lines?: string[];
  records?: DnsRecord[];
  statusTone?: Tone;
  statusText?: string;
  /** Why it didn't run: refused, dig missing, or couldn't start. */
  error?: string;
  digFound?: boolean;
}

/** The address of a lookup: the form's options, and a run id so that Stop can name it. */
export function lookupUrl(options: DigOptions, run: string): string {
  const params = new URLSearchParams({ name: options.name.trim(), type: options.type, timeout: String(options.timeout), run });
  if (options.server.trim() !== '') {
    params.set('server', options.server.trim());
  }
  if (options.flags.length > 0) {
    params.set('flags', options.flags.join(','));
  }
  return `${API}dig?${params.toString()}`;
}

/** A fresh run id: letters, digits and hyphens, as the API wants. */
export function newRunId(): string {
  return `run-${Date.now().toString(36)}-${Math.random().toString(36).slice(2, 8)}`;
}

/** Runs the lookup on this computer and waits for dig to finish, be stopped, or time out on the server. */
export async function localLookup(options: DigOptions, run: string, fetcher: typeof fetch = fetch): Promise<LocalAnswer> {
  try {
    const response = await fetcher(lookupUrl(options, run), { cache: 'no-store' });
    const body = (await response.json()) as LocalAnswer;
    return body;
  } catch (error) {
    return { ok: false, error: `Couldn't reach Local dig: ${(error as Error).message}` };
  }
}

/** Stops the lookup on this computer: dig itself, not only the wait. The lookup then answers "Cancelled". */
export async function stopLocal(run: string, fetcher: typeof fetch = fetch): Promise<void> {
  try {
    await fetcher(`${API}dig/stop?run=${encodeURIComponent(run)}`, { cache: 'no-store' });
  } catch {
    // If the demo has gone, so has dig.
  }
}
