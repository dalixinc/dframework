// Saving through a browser's own file window, without losing the file that was there. Only Chrome and Edge have that window.

export interface Handle {
  name: string;
  getFile(): Promise<File>;
  createWritable(): Promise<{ write(data: Blob): Promise<void>; close(): Promise<void>; abort?(): Promise<void> }>;
}

type Picker = (options: object) => Promise<Handle>;
const picker = () => (window as unknown as { showSaveFilePicker?: Picker }).showSaveFilePicker;

/** Whether a file can be saved where the person chooses. */
export const canChoose = () => picker() !== undefined;

/** Null is for when the person cancels. */
export async function chosen<T>(choice: Promise<T>): Promise<T | null> {
  try {
    return await choice;
  } catch (e) {
    if ((e as Error).name === 'AbortError') {
      return null;
    }
    throw e;
  }
}

/**
 * Where to save it, or null. A browser empties a file that's already there as soon as it's chosen, so by now everything has been
 * asked, and what's to go in the file is ready.
 *
 * @param again a browser only shows its window soon after a click, so if it's been too long, this asks for another
 */
export async function chooseWhere(options: object, again: () => Promise<boolean>): Promise<Handle | null> {
  const choose = () => chosen(picker()!.call(window, { ...options, excludeAcceptAllOption: true }));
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
