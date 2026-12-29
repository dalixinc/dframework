// Exporting an App Deck from its own page: what its server says about each kind (OwnExport.describe), and the download.

import { loginEnded } from '../login/login';
import type { BarGroup } from '../shell/bar';

/** A kind of export. If it can't be made here, cannot says why. */
export interface ExportKind { id: string; label: string; sentence: string; cannot: string; warning: string; file: string }

export interface Exports { title: string; intro: string; kinds: ExportKind[] }

/** What the export's window needs from the App Deck's server. */
export interface ExportApi {
  /** The kinds of export. */
  exports(): Promise<Exports>;
  /** The App Deck itself, as a zip of this kind. Nothing anyone did in it is in the zip. */
  export(kind: string): Promise<Blob>;
}

/** An Outlook bar without its export, when the server says it isn't offered, as on a cloud host. */
export function barFor(groups: BarGroup[], mayExport = true): BarGroup[] {
  return mayExport ? groups : groups.map((group) => ({ ...group, items: group.items.filter((item) => item.id !== 'export') }));
}

/** Asks a server for the zip. The header is the one its changes need. */
export async function fetchZip(name: string, base: string, header: Record<string, string>, kind: string): Promise<Blob> {
  let response: Response;
  try {
    response = await fetch(`${base}export?kind=${kind}`, { method: 'POST', credentials: 'same-origin', headers: header, body: '{}' });
  } catch {
    throw new Error(`${name}'s server isn't answering. Is it still running?`);
  }
  loginEnded(response.status);
  if (!response.ok) {
    const why = await response.json().catch(() => ({})) as { error?: string };
    throw new Error(why.error ?? `The server said ${response.status}.`);
  }
  return response.blob();
}

/** Has the browser save this with its other downloads. */
export function download(name: string, data: Blob): void {
  const link = document.createElement('a');
  link.href = URL.createObjectURL(data);
  link.download = name;
  link.click();
  setTimeout(() => URL.revokeObjectURL(link.href), 60_000);
}
