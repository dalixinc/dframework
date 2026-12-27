// The markers for pictures in a page's text, as Pictures.java has them: [picture: <page>-picture-1.png].

export type Piece = { text: string } | { picture: string };

const MARKER = /\[picture: ([^[\]/\\\r\n]+)-picture-\d{1,9}\.(?:png|gif|jpg)]/g;

export const marker = (picture: string) => `[picture: ${picture}]`;

/** The text cut at its pictures. A marker counts only on the page its file is named after. */
export function pieces(pageId: string, text: string): Piece[] {
  const stem = pageId.slice(pageId.lastIndexOf('/') + 1).replace(/\.txt$/, '');
  const found: Piece[] = [];
  let from = 0;
  for (const match of text.matchAll(MARKER)) {
    if (match[1] !== stem) {
      continue;
    }
    if (match.index > from) {
      found.push({ text: text.slice(from, match.index) });
    }
    found.push({ picture: match[0].slice('[picture: '.length, -1) });
    from = match.index + match[0].length;
  }
  if (from < text.length) {
    found.push({ text: text.slice(from) });
  }
  return found;
}

/** Whether to paste the clipboard's text when it may hold a picture too, as Pictures.pasteText decides. */
export function pasteText(text: string, pictureToo: boolean): boolean {
  return text !== '' && !(pictureToo && (text.trim() === '' || /^(https?|file|data):\S+$/i.test(text.trim())));
}

export const removeQuestion = (count: number) => count === 1 ? 'Remove this picture from the page?'
  : `Remove these ${count} pictures from the page?`;
