// The right-click menu, like DContextMenu on the desktop: Copy, Cut and Paste for the place under the pointer, the
// items a screen adds for that place, then Command palette and About.
//
// It takes the place of the browser's own menu, which has more in it: spelling suggestions, Inspect, translating,
// opening a link in a new tab, saving an image. Shift+right-click still opens the browser's menu, and the menu
// says so at the bottom. Ctrl+C, Ctrl+X and Ctrl+V never pass through this menu, so they work as always.
//
// Paste reads the clipboard through the browser, which may ask first, or refuse on a page that isn't https or
// localhost. When it refuses, a toast says to press Ctrl+V instead.

import { useCallback, useEffect, useLayoutEffect, useRef, useState, type KeyboardEvent as ReactKeyboardEvent, type RefObject } from 'react';
import { useToast } from './Toasts';

export interface ContextItem {
  label: string;
  run: () => void;
  disabled?: boolean;
}

/** Items for the place under the pointer: `target` is the element there. Return [] for none. */
export type ContextContributor = (target: Element) => ContextItem[];

const contributors = new WeakMap<Element, ContextContributor[]>();

/**
 * Adds items to the menu whenever it opens over `owner` or anything inside it. An inner element's items come
 * before an outer one's, each as a group. Returns a function that takes them back.
 */
export function addContextItems(owner: Element, contributor: ContextContributor): () => void {
  const list = contributors.get(owner) ?? [];
  list.push(contributor);
  contributors.set(owner, list);
  return () => {
    const now = contributors.get(owner) ?? [];
    contributors.set(owner, now.filter((each) => each !== contributor));
  };
}

/** The hook form of addContextItems, for a screen's own element. */
export function useContextItems(owner: RefObject<Element | null>, contributor: ContextContributor) {
  useEffect(() => {
    const element = owner.current;
    return element ? addContextItems(element, contributor) : undefined;
  }, [owner, contributor]);
}

/** Each contributor's items for `target`, nearest element first; empty groups left out. */
export function contributedItems(target: Element): ContextItem[][] {
  const groups: ContextItem[][] = [];
  for (let at: Element | null = target; at; at = at.parentElement) {
    for (const contributor of contributors.get(at) ?? []) {
      const items = contributor(target);
      if (items.length > 0) {
        groups.push(items);
      }
    }
  }
  return groups;
}

type TextBox = HTMLInputElement | HTMLTextAreaElement;

const TEXT_INPUTS = new Set(['text', 'search', 'url', 'tel', 'email', 'password', 'number', '']);

/** The text box at or around `target`, if any: an input that takes text, or a textarea. */
export function textBoxAt(target: Element): TextBox | null {
  const box = target.closest('input, textarea');
  if (box instanceof HTMLTextAreaElement) {
    return box;
  }
  return box instanceof HTMLInputElement && TEXT_INPUTS.has(box.type) ? box : null;
}

/** What's under the pointer when the menu opens, kept so the items act on it after the menu takes the focus. */
export interface Place {
  target: Element;
  box: TextBox | null;
  /** The text selected there: in the box, or on the page. */
  selected: string;
  start: number;
  end: number;
}

export function placeOf(target: Element): Place {
  const box = textBoxAt(target);
  if (box) {
    // A number box has no selection the page can read.
    const start = safe(() => box.selectionStart) ?? 0;
    const end = safe(() => box.selectionEnd) ?? start;
    const secret = box instanceof HTMLInputElement && box.type === 'password';
    return { target, box, selected: secret ? '' : box.value.slice(start, end), start, end };
  }
  return { target, box: null, selected: window.getSelection()?.toString() ?? '', start: 0, end: 0 };
}

function safe<T>(read: () => T): T | null {
  try {
    return read();
  } catch {
    return null;
  }
}

export function canEdit(box: TextBox | null): box is TextBox {
  return !!box && !box.readOnly && !box.disabled;
}

/** Puts `text` in place of the box's selection, as typing would, so the page hears it and Undo can take it back. */
function replaceSelection(place: Place, text: string) {
  const box = place.box;
  if (!box) {
    return;
  }
  box.focus();
  safe(() => box.setSelectionRange(place.start, place.end));
  const typed = safe(() => document.execCommand(text ? 'insertText' : 'delete', false, text));
  if (!typed) {
    box.setRangeText(text, place.start, place.end, 'end');
    box.dispatchEvent(new Event('input', { bubbles: true }));
  }
}

async function writeClipboard(place: Place): Promise<boolean> {
  try {
    await navigator.clipboard.writeText(place.selected);
    return true;
  } catch {
    // Not https or localhost, or not allowed: the browser's own copy, with the selection put back.
    if (place.box) {
      place.box.focus();
      safe(() => place.box!.setSelectionRange(place.start, place.end));
    }
    return !!safe(() => document.execCommand('copy'));
  }
}

export interface ContextMenuProps {
  onPalette: () => void;
  /** Opens the About box, or is missing where there is none. */
  onAbout?: () => void;
  aboutLabel?: string;
}

interface Open {
  place: Place;
  x: number;
  y: number;
}

/** Put once in the page. It listens for right-clicks everywhere. */
export function ContextMenu({ onPalette, onAbout, aboutLabel = 'About DFramework' }: ContextMenuProps) {
  const toast = useToast();
  const [open, setOpen] = useState<Open | null>(null);
  const menu = useRef<HTMLDivElement>(null);
  const [at, setAt] = useState({ left: 0, top: 0 });

  useEffect(() => {
    const onContextMenu = (e: MouseEvent) => {
      if (e.shiftKey || !(e.target instanceof Element)) {
        return;   // Shift+right-click: the browser's own menu
      }
      e.preventDefault();
      if (menu.current?.contains(e.target)) {
        return;
      }
      let { clientX: x, clientY: y } = e;
      if (x === 0 && y === 0) {   // from the keyboard: below the focused element
        const r = e.target.getBoundingClientRect();
        x = r.left + Math.min(16, r.width / 2);
        y = r.bottom;
      }
      const box = textBoxAt(e.target);
      box?.focus();
      setOpen({ place: placeOf(e.target), x, y });
    };
    document.addEventListener('contextmenu', onContextMenu);
    return () => document.removeEventListener('contextmenu', onContextMenu);
  }, []);

  const close = useCallback(() => {
    setOpen((was) => {
      if (was?.place.box) {
        was.place.box.focus();
      } else if (was && was.place.target instanceof HTMLElement && was.place.target.tabIndex >= 0) {
        was.place.target.focus();
      }
      return null;
    });
  }, []);

  // Closes on a click elsewhere, Escape, scrolling, resizing, or leaving the page.
  useEffect(() => {
    if (!open) {
      return undefined;
    }
    const onDown = (e: MouseEvent) => {
      if (!(e.target instanceof Node && menu.current?.contains(e.target))) {
        close();
      }
    };
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') {
        e.preventDefault();
        close();
      }
    };
    window.addEventListener('mousedown', onDown, true);
    window.addEventListener('keydown', onKey, true);
    window.addEventListener('resize', close);
    window.addEventListener('blur', close);
    document.addEventListener('scroll', close, true);
    return () => {
      window.removeEventListener('mousedown', onDown, true);
      window.removeEventListener('keydown', onKey, true);
      window.removeEventListener('resize', close);
      window.removeEventListener('blur', close);
      document.removeEventListener('scroll', close, true);
    };
  }, [open, close]);

  // Inside the window, and the first item ready for the keyboard.
  useLayoutEffect(() => {
    if (!open || !menu.current) {
      return;
    }
    const r = menu.current.getBoundingClientRect();
    setAt({
      left: Math.max(4, Math.min(open.x, window.innerWidth - r.width - 4)),
      top: Math.max(4, Math.min(open.y, window.innerHeight - r.height - 4)),
    });
    menu.current.querySelector<HTMLButtonElement>('button:not(:disabled)')?.focus();
  }, [open]);

  if (!open) {
    return null;
  }
  const { place } = open;
  const editable = canEdit(place.box);
  const hasText = place.selected.length > 0;

  /** Closes the menu, gives the focus back, then runs the item: what it opens gets the focus. */
  const pick = (run: () => void | Promise<void>) => () => {
    close();
    setTimeout(() => void run(), 0);
  };

  const copy = async () => {
    if (!(await writeClipboard(place))) {
      toast.warning("The browser didn't let the menu copy. Press Ctrl+C instead.");
    }
  };
  const cut = async () => {
    if (await writeClipboard(place)) {
      replaceSelection(place, '');
    } else {
      toast.warning("The browser didn't let the menu cut. Press Ctrl+X instead.");
    }
  };
  const paste = async () => {
    try {
      const text = await navigator.clipboard.readText();
      replaceSelection(place, text);
    } catch {
      place.box?.focus();
      toast.warning("The browser didn't let the menu paste. Press Ctrl+V instead.");
    }
  };
  const selectAll = () => {
    place.box?.focus();
    place.box?.select();
  };

  const groups: ContextItem[][] = [
    [
      { label: 'Copy', run: copy, disabled: !hasText },
      { label: 'Cut', run: cut, disabled: !(editable && hasText) },
      { label: 'Paste', run: paste, disabled: !editable },
      { label: 'Select all', run: selectAll, disabled: !place.box || place.box.value.length === 0 || place.box.disabled },
    ],
    ...contributedItems(place.target),
    [
      { label: 'Command palette', run: onPalette },
      { label: aboutLabel, run: () => onAbout?.(), disabled: !onAbout },
    ],
  ];

  const onKeyDown = (e: ReactKeyboardEvent) => {
    if (e.key !== 'ArrowDown' && e.key !== 'ArrowUp' && e.key !== 'Home' && e.key !== 'End') {
      return;
    }
    e.preventDefault();
    const buttons = Array.from(menu.current?.querySelectorAll<HTMLButtonElement>('button:not(:disabled)') ?? []);
    const now = buttons.indexOf(document.activeElement as HTMLButtonElement);
    const next = e.key === 'Home' ? 0 : e.key === 'End' ? buttons.length - 1
      : (now + (e.key === 'ArrowDown' ? 1 : -1) + buttons.length) % buttons.length;
    buttons[next]?.focus();
  };

  return (
    <div ref={menu} className="context-menu" role="menu" aria-label="Right-click menu"
      style={{ left: at.left, top: at.top }} onKeyDown={onKeyDown}
      onMouseDown={(e) => e.preventDefault() /* keeps the page's selection */}>
      {groups.map((group, g) => (
        <div key={g} className="context-group" role="group">
          {group.map((item) => (
            <button key={item.label} type="button" role="menuitem" className="context-item"
              disabled={item.disabled} onClick={pick(item.run)}>
              {item.label}
            </button>
          ))}
        </div>
      ))}
      <div className="context-hint">Shift+right-click for the browser's menu</div>
    </div>
  );
}
