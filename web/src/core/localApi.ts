// The local bridge: what a desktop demo answers beside DFramework Web when it serves the page (Web › DFramework
// Web), at ./dframework-api/. One request, ./dframework-api/status, says whether it's there and what it offers.
// The answer is asked for once and shared by every screen. No React here.
//
// A web page can't look for programs on the computer, or start them, and mustn't be able to: if it could, so could
// any website. So the page never tries. It only asks its own server this one fixed address. On a plain static
// server (the D Server Cartridge, Nginx, GitHub Pages, python3 -m http.server) nothing answers there: a 404, an
// answer that isn't JSON, or no answer at all quietly means "no local bridge", and only In-browser mode is offered.

export const API = './dframework-api/';

/** What the bridge offers. Everything is false when there's no bridge. */
export interface Bridge {
  /** Whether the bridge answered at all. */
  here: boolean;
  /** Local dig: the bridge offers it, and whether dig is installed. */
  localDig: boolean;
  digFound: boolean;
  /** Certificate Inspector: inspecting a server from this computer. */
  certs: boolean;
  /** Signature Manager: this computer's GPG keyring, and whether gpg is installed. */
  sigKeys: boolean;
  gpgFound: boolean;
  /** What to do about a missing gpg, in the desktop's words. */
  missingGpg?: string;
}

export const NO_BRIDGE: Bridge = { here: false, localDig: false, digFound: false, certs: false, sigKeys: false, gpgFound: false };

/** The reason Local can't be chosen, when there's no bridge. */
export const NO_LOCAL = 'Local is available when DFramework Web is opened from a desktop demo (Web › DFramework Web).';

/** Asks the bridge what it offers. Never throws. */
export async function askBridge(fetcher: typeof fetch = fetch): Promise<Bridge> {
  try {
    const response = await fetcher(API + 'status', { cache: 'no-store' });
    if (!response.ok || !(response.headers.get('content-type') ?? '').includes('application/json')) {
      return NO_BRIDGE;
    }
    const body = (await response.json()) as Record<string, unknown>;
    if (body.localDig !== true) {
      return NO_BRIDGE;
    }
    return {
      here: true,
      localDig: true,
      digFound: body.digFound === true,
      certs: body.certs === true,
      sigKeys: body.sigKeys === true,
      gpgFound: body.gpgFound === true,
      missingGpg: typeof body.missingGpg === 'string' ? body.missingGpg : undefined,
    };
  } catch {
    return NO_BRIDGE;
  }
}

let shared: Promise<Bridge> | null = null;

/** The bridge's answer, asked for once per page. */
export function bridge(): Promise<Bridge> {
  shared ??= askBridge();
  return shared;
}

/** For tests: forget the answer, so the next screen asks again. */
export function forgetBridge(): void {
  shared = null;
}

/** Asks the bridge for JSON at {@code path}, such as "certs?address=example.com". Never throws. */
export async function askLocal<T>(path: string, signal?: AbortSignal, fetcher: typeof fetch = fetch): Promise<T | { ok: false; error: string }> {
  try {
    const response = await fetcher(API + path, { cache: 'no-store', signal });
    if (!(response.headers.get('content-type') ?? '').includes('application/json')) {
      return { ok: false, error: `The local bridge answered ${response.status} without JSON.` };
    }
    return (await response.json()) as T;
  } catch (e) {
    if (e instanceof DOMException && e.name === 'AbortError') {
      return { ok: false, error: 'Stopped.' };
    }
    return { ok: false, error: `The local bridge didn't answer: ${e instanceof Error ? e.message : String(e)}` };
  }
}

// ---- Local or In-browser, remembered for each Cartridge -------------------------------------------------------

export type Mode = 'local' | 'online';

const MODE_KEY = 'dframework-web.mode.';

/** The mode chosen last for {@code cartridge}, or null if none has been. */
export function savedMode(cartridge: string, storage: Storage | undefined = safeStorage()): Mode | null {
  try {
    const saved = storage?.getItem(MODE_KEY + cartridge);
    return saved === 'local' || saved === 'online' ? saved : null;
  } catch {
    return null;
  }
}

export function saveMode(cartridge: string, mode: Mode, storage: Storage | undefined = safeStorage()): void {
  try {
    storage?.setItem(MODE_KEY + cartridge, mode);
  } catch {
    // Private browsing: it just isn't remembered.
  }
}

/** The mode in use: the one chosen, if it can be used here; otherwise Local when it's there, else In-browser. */
export function effectiveMode(chosen: Mode | null, localAvailable: boolean): Mode {
  if (chosen === 'online') {
    return 'online';
  }
  return localAvailable ? 'local' : 'online';
}

function safeStorage(): Storage | undefined {
  try {
    return typeof localStorage === 'undefined' ? undefined : localStorage;
  } catch {
    return undefined;
  }
}
