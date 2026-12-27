// The page's text with its pictures in it. The browser edits it, so its undo works; this turns it into the page file's
// text, with a marker for each picture, and back. It keeps out formatting, which a page of plain text can't hold.

import { useEffect, useImperativeHandle, useRef, useState, type ClipboardEvent, type Ref } from 'react';
import { marker, pasteText, pieces, removeQuestion } from './pictures';

/** Text with markers, copied from a page: only DScribbler reads it. */
const NOTES = 'application/x-dscribbler-notes';

export interface EditorHandle { focus(): void }

export interface PageEditorProps {
  ref?: Ref<EditorHandle>;
  pageId: string;
  /** The text to start with. A new pageId, or a new `load`, starts again. */
  text: string;
  load: number;
  disabled?: boolean;
  pictureUrl: (name: string) => string;
  onText: (text: string) => void;
  /** Keeps a picture and gives its name. */
  addPicture: (picture: Blob) => Promise<string>;
  adopt: (text: string) => Promise<string>;
  ask: (question: string, yes: string) => Promise<boolean>;
  onProblem: (message: string) => void;
}

/** The element's text, with a marker for each picture. */
export function readText(root: Node): string {
  let text = '';
  const walk = (node: Node) => {
    for (const child of node.childNodes) {
      if (child.nodeType === Node.TEXT_NODE) {
        text += child.nodeValue ?? '';
      } else if (child instanceof HTMLImageElement && child.dataset.picture) {
        text += marker(child.dataset.picture);
      } else if (child.nodeName === 'BR') {
        text += '\n';
      } else {
        if (/^(DIV|P)$/.test(child.nodeName) && text !== '' && !text.endsWith('\n')) {
          text += '\n';
        }
        walk(child);
      }
    }
  };
  walk(root);
  let last: Node | null = root.lastChild;
  while (last?.lastChild) {
    last = last.lastChild;
  }
  return last?.nodeName === 'BR' ? text.slice(0, -1) : text;   // the last <br> only holds the last line open
}

function image(name: string, url: string): HTMLImageElement {
  const img = document.createElement('img');
  img.dataset.picture = name;
  img.src = url;
  img.alt = `Picture ${name}`;
  img.draggable = false;
  return img;
}

function content(pageId: string, text: string, pictureUrl: (name: string) => string): HTMLElement {
  const box = document.createElement('div');
  for (const piece of pieces(pageId, text)) {
    if ('picture' in piece) {
      box.append(image(piece.picture, pictureUrl(piece.picture)));
    } else {
      piece.text.split('\n').forEach((line, i) => {
        if (i > 0) {
          box.append(document.createElement('br'));
        }
        if (line !== '') {
          box.append(line);
        }
      });
    }
  }
  return box;
}

const picturesIn = (range: AbstractRange) => {
  const live = document.createRange();
  live.setStart(range.startContainer, range.startOffset);
  live.setEnd(range.endContainer, range.endOffset);
  return live.cloneContents().querySelectorAll('img[data-picture]').length;
};

export function PageEditor(props: PageEditorProps) {
  const { pageId, load, disabled = false, ask } = props;
  const box = useRef<HTMLDivElement>(null);
  const quiet = useRef(false);
  const now = useRef(props);
  const [chosen, setChosen] = useState<HTMLImageElement | null>(null);
  useEffect(() => {
    now.current = props;
  });

  useImperativeHandle(props.ref, () => ({ focus: () => box.current?.focus() }), []);

  useEffect(() => {
    const made = content(pageId, now.current.text, now.current.pictureUrl);
    made.append(document.createElement('br'));
    box.current!.replaceChildren(...made.childNodes);
    setChosen(null);
  }, [pageId, load]);

  const told = () => now.current.onText(readText(box.current!));

  /** Runs one of the browser's own editing commands, so that its undo knows about it. */
  const command = (name: string, value?: string) => {
    quiet.current = true;
    try {
      document.execCommand(name, false, value);
    } finally {
      quiet.current = false;
    }
  };

  /** The selection, if it's in the page. */
  const selected = (): Range | null => {
    const selection = window.getSelection();
    const range = selection?.rangeCount ? selection.getRangeAt(0) : null;
    return range && box.current!.contains(range.commonAncestorContainer) ? range : null;
  };

  const select = (range: Range) => {
    box.current!.focus();
    const selection = window.getSelection()!;
    selection.removeAllRanges();
    selection.addRange(range);
  };

  /** Asks if that would take a picture with it. The range is selected again after the question. */
  const allowed = async (range: Range): Promise<boolean> => {
    const count = picturesIn(range);
    const kept = range.cloneRange();
    if (count > 0 && !await ask(removeQuestion(count), 'Remove')) {
      select(kept);
      return false;
    }
    if (count > 0) {
      select(kept);
    }
    return true;
  };

  useEffect(() => {
    const el = box.current!;
    const before = (e: InputEvent) => {
      if (quiet.current || e.inputType.startsWith('history') || e.isComposing) {
        return;
      }
      if (e.inputType.startsWith('format') || e.inputType === 'insertFromDrop' || e.inputType === 'deleteByDrag'
        || e.inputType === 'insertFromPaste') {
        e.preventDefault();
        return;
      }
      if (e.inputType === 'insertParagraph' || e.inputType === 'insertLineBreak') {
        e.preventDefault();
        const at = selected();
        if (at) {
          void allowed(at).then((yes) => yes && command('insertLineBreak'));
        }
        return;
      }
      const target = e.getTargetRanges()[0];
      if (!target || picturesIn(target) === 0) {
        return;
      }
      e.preventDefault();
      const range = document.createRange();
      range.setStart(target.startContainer, target.startOffset);
      range.setEnd(target.endContainer, target.endOffset);
      const typed = e.inputType.startsWith('insert') ? e.data : null;
      void allowed(range).then((yes) => {
        if (yes) {
          command(typed ? 'insertText' : 'delete', typed ?? undefined);
        }
      });
    };
    el.addEventListener('beforeinput', before);
    return () => el.removeEventListener('beforeinput', before);
  });

  useEffect(() => {
    const changed = () => {
      const range = selected();
      const only = range && !range.collapsed && range.startContainer === range.endContainer
        && range.endOffset === range.startOffset + 1 ? range.startContainer.childNodes[range.startOffset] : null;
      setChosen(only instanceof HTMLImageElement ? only : null);
    };
    document.addEventListener('selectionchange', changed);
    return () => document.removeEventListener('selectionchange', changed);
  });

  const insert = (text: string) => {
    const made = content(now.current.pageId, text, now.current.pictureUrl);
    command('insertHTML', made.innerHTML);
    told();
  };

  const copy = (e: ClipboardEvent, range: Range) => {
    const part = document.createElement('div');
    part.append(range.cloneContents());
    part.append(document.createElement('br'));
    const text = readText(part);
    const words = pieces(now.current.pageId, text).map((p) => 'text' in p ? p.text : '').join('');
    e.clipboardData.setData('text/plain', words);
    if (words !== text) {
      e.clipboardData.setData(NOTES, text);
    }
    e.preventDefault();
  };

  const paste = async (data: DataTransfer) => {
    const range = selected();
    if (!range) {
      return;
    }
    // All read now: the clipboard's data is gone once this waits for anything.
    const notes = data.getData(NOTES);
    const text = data.getData('text/plain').replace(/\r\n?/g, '\n');
    const files = [...data.files];
    const good = files.filter((f) => f.type === 'image/png' || f.type === 'image/gif');
    const page = now.current.pageId;
    const kept = range.cloneRange();
    try {
      let made: string;
      if (notes) {
        made = await now.current.adopt(notes);
      } else if (pasteText(text, files.length > 0)) {
        made = '';
      } else if (good.length > 0) {
        const names: string[] = [];
        for (const file of good) {
          names.push(await now.current.addPicture(file));
        }
        made = names.map(marker).join('\n');
      } else if (files.length > 0) {
        throw new Error('Only PNG and GIF files can be pasted.');
      } else {
        return;
      }
      if (now.current.pageId !== page) {
        return;   // another page was opened meanwhile
      }
      select(kept);
      if (await allowed(kept)) {
        if (made) {
          insert(made);
        } else if (text) {
          const plain = document.createElement('div');
          text.split('\n').forEach((line, i) => plain.append(...(i > 0 ? [document.createElement('br')] : []), line));
          command('insertHTML', plain.innerHTML);
          told();
        }
      }
    } catch (e) {
      now.current.onProblem(`Couldn't paste: ${(e as Error).message}`);
    }
  };

  const remove = () => {
    if (chosen) {
      const range = document.createRange();
      range.selectNode(chosen);
      void allowed(range).then((yes) => {
        if (yes) {
          command('delete');
        }
      });
    }
  };

  return (
    <div className="notes-paper">
      <div ref={box} className="notes-text" contentEditable={!disabled} suppressContentEditableWarning role="textbox"
        aria-multiline="true" aria-label="Text" aria-disabled={disabled} spellCheck onInput={told}
        onClick={(e) => {
          if (e.target instanceof HTMLImageElement) {
            const range = document.createRange();
            range.selectNode(e.target);
            select(range);
          }
        }}
        onCopy={(e) => {
          const range = selected();
          if (range && !range.collapsed) {
            copy(e, range);
          }
        }}
        onCut={(e) => {
          const range = selected();
          if (range && !range.collapsed) {
            copy(e, range);
            void allowed(range).then((yes) => yes && command('delete'));
          }
        }}
        onPaste={(e) => {
          e.preventDefault();
          void paste(e.clipboardData);
        }}
        onDragOver={(e) => e.preventDefault()} onDrop={(e) => e.preventDefault()} />
      {chosen && !disabled && (
        <button type="button" className="notes-remove" onMouseDown={(e) => e.preventDefault()} onClick={remove}>
          Remove picture…
        </button>
      )}
    </div>
  );
}
