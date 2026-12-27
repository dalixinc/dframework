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
export const KINDS: Record<Kind, { description: string; accept: Record<string, string[]> }> = {
  PNG: { description: 'PNG picture', accept: { 'image/png': ['.png'] } },
  JPEG: { description: 'JPEG picture', accept: { 'image/jpeg': ['.jpg', '.jpeg', '.jfif'] } },
  GIF: { description: 'GIF, which can be animated', accept: { 'image/gif': ['.gif'] } },
  ORA: { description: 'ORA, which keeps the layers', accept: { 'image/openraster': ['.ora'] } },
};
const ENDINGS: Record<Kind, string> = { PNG: '.png', JPEG: '.jpg', GIF: '.gif', ORA: '.ora' };
const EVERY = Object.values(KINDS).flatMap((kind) => Object.values(kind.accept).flat());

/** Whether a file can be saved where the person chooses. */
export const canChoose = () => pickers().showSaveFilePicker !== undefined;

/** The file's name when it's saved as this kind. */
export function named(name: string, kind: Kind): string {
  if (kindOf(name) === kind) {
    return name;
  }
  return bare(name) + ENDINGS[kind];
}

/** The name without its ending. */
export const bare = (name: string) => name.replace(/\.(png|jpe?g|jfif|gif|ora)$/i, '');

/** What keeps all of the picture, or else the kind it has now. The same rule as the desktop's. */
export function best(picture: { frames: number; layers: unknown[] } | null, name: string): Kind {
  return picture && picture.frames > 1 ? 'GIF' : picture && picture.layers.length > 1 ? 'ORA' : kindOf(name) ?? 'PNG';
}

export function kindOf(name: string): Kind | null {
  const ending = /\.[^.]*$/.exec(name.toLowerCase())?.[0] ?? '';
  return (Object.keys(KINDS) as Kind[]).find((kind) => Object.values(KINDS[kind].accept).flat().includes(ending)) ?? null;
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
      types: [{ description: 'Pictures', accept: { 'image/*': EVERY } }],
    }));
    return handles && { file: await handles[0].getFile(), handle: handles[0] };
  }
  return new Promise((done) => {
    const input = document.createElement('input');
    input.type = 'file';
    input.accept = [...EVERY, 'image/png', 'image/jpeg', 'image/gif'].join();
    input.addEventListener('change', () => done(input.files?.[0] ? { file: input.files[0], handle: null } : null));
    input.addEventListener('cancel', () => done(null));
    input.click();
  });
}

export function chooseWhereToSave(name: string, kind: Kind): Promise<Handle | null> {
  const others = (Object.keys(KINDS) as Kind[]).filter((each) => each !== kind);
  return chosen(pickers().showSaveFilePicker!.call(window, {
    suggestedName: named(name, kind), types: [kind, ...others].map((each) => KINDS[each]),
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
