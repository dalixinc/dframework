// Opening and saving through the browser's own file choice. Chrome and Edge can save back to the file that was
// opened. In the others, a document is saved to the downloads folder.

import type { Kind } from './api';
import type { BookKind } from './books';

/** Every kind of file that Office saves. */
export type AnyKind = Kind | BookKind;

export interface Handle {
  name: string;
  getFile(): Promise<File>;
  createWritable(): Promise<{ write(data: Blob): Promise<void>; close(): Promise<void>; abort?(): Promise<void> }>;
}

interface Pickers {
  showOpenFilePicker?(options: object): Promise<Handle[]>;
  showSaveFilePicker?(options: object): Promise<Handle>;
}

const pickers = () => window as unknown as Pickers;
const KINDS: Record<AnyKind, { description: string; accept: Record<string, string[]> }> = {
  RICH: { description: 'Rich Text', accept: { 'application/rtf': ['.rtf'] } },
  TEXT: { description: 'Plain Text', accept: { 'text/plain': ['.txt'] } },
  ODS: { description: 'OpenDocument spreadsheet', accept: { 'application/vnd.oasis.opendocument.spreadsheet': ['.ods'] } },
  CSV: { description: "CSV, one sheet's values", accept: { 'text/csv': ['.csv'] } },
};
export const ENDINGS: Record<AnyKind, string> = { RICH: '.rtf', TEXT: '.txt', ODS: '.ods', CSV: '.csv' };
/** What each is called where there's a list to choose from. */
export const LABELS: Record<AnyKind, string> = {
  RICH: 'Rich Text (.rtf)', TEXT: 'Plain Text (.txt)', ODS: 'OpenDocument spreadsheet (.ods)', CSV: "CSV, one sheet's values (.csv)",
};

/** Whether a file can be saved where the person chooses. */
export const canChoose = () => pickers().showSaveFilePicker !== undefined;

/** The kind that a file's name says, by the server's own rule. */
export const kindOf = (name: string): Kind => name.toLowerCase().endsWith('.rtf') ? 'RICH' : 'TEXT';

/** The kind of workbook that a name says, or null if it's neither. */
export const bookKindOf = (name: string): BookKind | null => /\.ods$/i.test(name) ? 'ODS' : /\.(csv|tsv|txt)$/i.test(name) ? 'CSV' : null;

/** The name without its ending: a document's, or a workbook's if it's to be that kind. */
export const bare = (name: string, kind?: AnyKind) => name.replace(kind === 'ODS' || kind === 'CSV' ? /\.(ods|csv|tsv|txt)$/i : /\.(rtf|txt)$/i, '');

export const named = (name: string, kind: AnyKind) => bare(name, kind) + ENDINGS[kind];

/** Null is for when the person cancels. */
async function chosen<T>(choice: Promise<T>): Promise<T | null> {
  try {
    return await choice;
  } catch (e) {
    if ((e as Error).name === 'AbortError') {
      return null;
    }
    throw e;
  }
}

const OPENS = {
  documents: { description: 'Documents', accept: { ...KINDS.RICH.accept, ...KINDS.TEXT.accept } },
  pictures: { description: 'Pictures', accept: { 'image/*': ['.png', '.jpg', '.jpeg', '.jfif', '.gif', '.bmp'] } },
  workbooks: { description: 'Spreadsheets', accept: { ...KINDS.ODS.accept, 'text/csv': ['.csv', '.tsv', '.txt'] } },
};

/** A file to open: a document, a picture to insert, or a workbook. */
export async function chooseToOpen(what: keyof typeof OPENS): Promise<{ file: File; handle: Handle | null } | null> {
  const picker = pickers().showOpenFilePicker;
  const { description, accept } = OPENS[what];
  if (picker) {
    const handles = await chosen(picker.call(window, { types: [{ description, accept }] }));
    return handles && { file: await handles[0].getFile(), handle: handles[0] };
  }
  return new Promise((done) => {
    const input = document.createElement('input');
    input.type = 'file';
    input.accept = what === 'pictures' ? 'image/png,image/jpeg,image/gif,image/bmp' : Object.values(accept).flat().join();
    input.addEventListener('change', () => done(input.files?.[0] ? { file: input.files[0], handle: null } : null));
    input.addEventListener('cancel', () => done(null));
    input.click();
  });
}

/**
 * Where to save it. A browser empties a file that's already there as soon as it's chosen, so by now everything has been asked, and
 * what's to go in the file is ready.
 *
 * @param again a browser only shows its window soon after a click, so if it's been too long, this asks for another
 */
export async function chooseWhereToSave(name: string, kind: AnyKind, again: () => Promise<boolean>): Promise<Handle | null> {
  const choose = () => chosen(pickers().showSaveFilePicker!.call(window, { suggestedName: named(name, kind), types: [KINDS[kind]], excludeAcceptAllOption: true }));
  try {
    return await choose();
  } catch (e) {
    if ((e as Error).name !== 'SecurityError') {
      throw e;
    }
    return await again() ? choose() : null;
  }
}

/** Writes it all, or leaves the file as it was. */
export async function write(handle: Handle, data: Blob): Promise<void> {
  const out = await handle.createWritable();
  try {
    await out.write(data);
    await out.close();
  } catch (e) {
    await out.abort?.().catch(() => { /* it's given up already */ });
    throw e;
  }
}
