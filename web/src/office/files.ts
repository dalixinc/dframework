// Opening and saving through the browser's own file choice. Chrome and Edge can save back to the file that was
// opened. In the others, a document is saved to the downloads folder.

import { chooseWhere, chosen, type Handle } from '../core/saving';
import type { Kind } from './api';
import type { BookKind } from './books';

/** Every kind of file that Office saves. */
export type AnyKind = Kind | BookKind;

interface Pickers {
  showOpenFilePicker?(options: object): Promise<Handle[]>;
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

/** The kind that a file's name says, by the server's own rule. */
export const kindOf = (name: string): Kind => name.toLowerCase().endsWith('.rtf') ? 'RICH' : 'TEXT';

/** The kind of workbook that a name says, or null if it's neither. */
export const bookKindOf = (name: string): BookKind | null => /\.ods$/i.test(name) ? 'ODS' : /\.(csv|tsv|txt)$/i.test(name) ? 'CSV' : null;

/** The name without its ending: a document's, or a workbook's if it's to be that kind. */
export const bare = (name: string, kind?: AnyKind) => name.replace(kind === 'ODS' || kind === 'CSV' ? /\.(ods|csv|tsv|txt)$/i : /\.(rtf|txt)$/i, '');

export const named = (name: string, kind: AnyKind) => bare(name, kind) + ENDINGS[kind];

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

/** Where to save it, or null: see {@link chooseWhere}. */
export const chooseWhereToSave = (name: string, kind: AnyKind, again: () => Promise<boolean>) =>
  chooseWhere({ suggestedName: named(name, kind), types: [KINDS[kind]] }, again);
