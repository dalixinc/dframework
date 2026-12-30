// Opening and saving through the browser's own file choice. Chrome and Edge can save back to the file that was
// opened. In the others, a picture is saved to the downloads folder.

import { chooseWhere, chosen, type Handle } from '../core/saving';
import type { Kind } from './api';

interface Pickers {
  showOpenFilePicker?(options: object): Promise<Handle[]>;
}

const pickers = () => window as unknown as Pickers;
export const KINDS: Record<Kind, { description: string; accept: Record<string, string[]> }> = {
  PNG: { description: 'PNG picture', accept: { 'image/png': ['.png'] } },
  JPEG: { description: 'JPEG picture', accept: { 'image/jpeg': ['.jpg', '.jpeg', '.jfif'] } },
  GIF: { description: 'GIF, which can be animated', accept: { 'image/gif': ['.gif'] } },
  ORA: { description: 'ORA, which keeps the layers', accept: { 'image/openraster': ['.ora'] } },
};
export const ENDINGS: Record<Kind, string> = { PNG: '.png', JPEG: '.jpg', GIF: '.gif', ORA: '.ora' };
const EVERY = Object.values(KINDS).flatMap((kind) => Object.values(kind.accept).flat());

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
export function best(picture: { animation: boolean; layers: unknown[] } | null, name: string): Kind {
  return picture?.animation ? 'GIF' : picture && picture.layers.length > 1 ? 'ORA' : kindOf(name) ?? 'PNG';
}

export function kindOf(name: string): Kind | null {
  const ending = /\.[^.]*$/.exec(name.toLowerCase())?.[0] ?? '';
  return (Object.keys(KINDS) as Kind[]).find((kind) => Object.values(KINDS[kind].accept).flat().includes(ending)) ?? null;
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

/** Where to save it, or null: see {@link chooseWhere}. */
export const chooseWhereToSave = (name: string, kind: Kind, again: () => Promise<boolean>) =>
  chooseWhere({ suggestedName: named(name, kind), types: [KINDS[kind]] }, again);
