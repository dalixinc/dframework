// Opening and saving through the browser's own file choice. Chrome, Edge and Brave can save back to the file that was
// opened. In the others, a document is saved to the downloads folder.

import type { Kind } from './api';

export interface Handle {
  name: string;
  getFile(): Promise<File>;
  createWritable(): Promise<{ write(data: Blob): Promise<void>; close(): Promise<void> }>;
}

interface Pickers {
  showOpenFilePicker?(options: object): Promise<Handle[]>;
  showSaveFilePicker?(options: object): Promise<Handle>;
}

const pickers = () => window as unknown as Pickers;
const KINDS: Record<Kind, { description: string; accept: Record<string, string[]> }> = {
  RICH: { description: 'Rich Text', accept: { 'application/rtf': ['.rtf'] } },
  TEXT: { description: 'Plain Text', accept: { 'text/plain': ['.txt'] } },
};
export const ENDINGS: Record<Kind, string> = { RICH: '.rtf', TEXT: '.txt' };

/** Whether a file can be saved where the person chooses. */
export const canChoose = () => pickers().showSaveFilePicker !== undefined;

/** The kind that a file's name says, by the server's own rule. */
export const kindOf = (name: string): Kind => name.toLowerCase().endsWith('.rtf') ? 'RICH' : 'TEXT';

/** The name without its ending. */
export const bare = (name: string) => name.replace(/\.(rtf|txt)$/i, '');

export const named = (name: string, kind: Kind) => bare(name) + ENDINGS[kind];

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

/** A file to open: a document, or a picture to insert. */
export async function chooseToOpen(pictures: boolean): Promise<{ file: File; handle: Handle | null } | null> {
  const picker = pickers().showOpenFilePicker;
  const accept = pictures ? { 'image/*': ['.png', '.jpg', '.jpeg', '.jfif', '.gif', '.bmp'] } : { ...KINDS.RICH.accept, ...KINDS.TEXT.accept };
  if (picker) {
    const handles = await chosen(picker.call(window, { types: [{ description: pictures ? 'Pictures' : 'Documents', accept }] }));
    return handles && { file: await handles[0].getFile(), handle: handles[0] };
  }
  return new Promise((done) => {
    const input = document.createElement('input');
    input.type = 'file';
    input.accept = pictures ? 'image/png,image/jpeg,image/gif,image/bmp' : Object.values(accept).flat().join();
    input.addEventListener('change', () => done(input.files?.[0] ? { file: input.files[0], handle: null } : null));
    input.addEventListener('cancel', () => done(null));
    input.click();
  });
}

export function chooseWhereToSave(name: string, kind: Kind): Promise<Handle | null> {
  const other: Kind = kind === 'RICH' ? 'TEXT' : 'RICH';
  return chosen(pickers().showSaveFilePicker!.call(window, { suggestedName: named(name, kind), types: [KINDS[kind], KINDS[other]] }));
}

export async function write(handle: Handle, data: Blob): Promise<void> {
  const out = await handle.createWritable();
  await out.write(data);
  await out.close();
}
