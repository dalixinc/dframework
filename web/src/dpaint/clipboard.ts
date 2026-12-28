// The browser's clipboard. Ctrl+V gives a page the picture straight away. A button has to ask the browser, which can ask the
// person, or refuse.

export const NO_PICTURE = "There's no picture on the clipboard. Copy one first, or open or drop a file instead.";
const CANT_READ = "The browser didn't let the page read the clipboard. Press Ctrl+V instead, or Cmd+V on a Mac, or open the "
  + 'picture as a file, or drop the file on the page.';
const CANT_WRITE = "The browser didn't let the page use the clipboard. Save the picture as a file instead.";

/** The pictures on the clipboard. It fails if there are none, or the browser refuses. */
export async function readPictures(): Promise<Blob[]> {
  let items: ClipboardItem[];
  try {
    items = await navigator.clipboard.read();
  } catch {
    throw new Error(CANT_READ);
  }
  const found: Blob[] = [];
  for (const item of items) {
    const type = item.types.find((each) => each.startsWith('image/'));
    if (type) {
      found.push(await item.getType(type));
    }
  }
  if (!found.length) {
    throw new Error(NO_PICTURE);
  }
  return found;
}

/** Puts a PNG there. It's still on its way, as Safari only allows this straight after a click or a key. */
export async function writePicture(png: Promise<Blob>): Promise<void> {
  png.catch(() => { /* said below */ });
  try {
    await navigator.clipboard.write([new ClipboardItem({ 'image/png': png })]);
  } catch {
    await png;   // if it's the server that refused, its own words are better
    throw new Error(CANT_WRITE);
  }
}

/** Whether this is a box whose own words are copied, cut and pasted. */
export const hasWords = (target: EventTarget | null) => target instanceof HTMLElement
  && target.matches('input[type=text], input[type=number], input:not([type]), textarea');
