// Opening and saving through the browser's own file choice. Chrome, Edge and Brave can save back to the file that was
// opened. In the others, a picture is saved to the downloads folder.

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
const PNG = { description: 'PNG picture', accept: { 'image/png': ['.png'] } };
const JPEG = { description: 'JPEG picture', accept: { 'image/jpeg': ['.jpg', '.jpeg', '.jfif'] } };

/** Whether a file can be saved where the person chooses. */
export const canChoose = () => pickers().showSaveFilePicker !== undefined;

/** The file's name when it's saved as this kind. */
export function named(name: string, kind: Kind): string {
  if (kindOf(name) === kind) {
    return name;
  }
  return name.replace(/\.(png|jpe?g|jfif|gif)$/i, '') + (kind === 'PNG' ? '.png' : '.jpg');
}

export function kindOf(name: string): Kind | null {
  return /\.png$/i.test(name) ? 'PNG' : /\.(jpe?g|jfif)$/i.test(name) ? 'JPEG' : null;
}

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

export async function chooseToOpen(): Promise<{ file: File; handle: Handle | null } | null> {
  const picker = pickers().showOpenFilePicker;
  if (picker) {
    const handles = await chosen(picker.call(window, {
      types: [{ description: 'Pictures', accept: { 'image/*': ['.png', '.jpg', '.jpeg', '.jfif', '.gif'] } }],
    }));
    return handles && { file: await handles[0].getFile(), handle: handles[0] };
  }
  return new Promise((done) => {
    const input = document.createElement('input');
    input.type = 'file';
    input.accept = '.png,.jpg,.jpeg,.jfif,.gif,image/png,image/jpeg,image/gif';
    input.addEventListener('change', () => done(input.files?.[0] ? { file: input.files[0], handle: null } : null));
    input.addEventListener('cancel', () => done(null));
    input.click();
  });
}

export function chooseWhereToSave(name: string): Promise<Handle | null> {
  const jpeg = kindOf(name) === 'JPEG';
  return chosen(pickers().showSaveFilePicker!.call(window, {
    suggestedName: named(name, jpeg ? 'JPEG' : 'PNG'), types: jpeg ? [JPEG, PNG] : [PNG, JPEG],
  }));
}

export async function write(handle: Handle, data: Blob): Promise<void> {
  const out = await handle.createWritable();
  await out.write(data);
  await out.close();
}

export function download(name: string, data: Blob): void {
  const link = document.createElement('a');
  link.href = URL.createObjectURL(data);
  link.download = name;
  link.click();
  setTimeout(() => URL.revokeObjectURL(link.href), 60_000);
}
