// An App Deck's online help, as its server sends it (DeckHelp.java), and when it's open. Every App Deck's page uses it.

import { useCallback, useEffect, useRef, useState } from 'react';

/** A piece of the help's text. */
export type Inline =
  | { kind: 'text' | 'code'; text: string }
  | { kind: 'strong' | 'emphasis'; children: Inline[] }
  | { kind: 'link'; to: string; children: Inline[] }
  | { kind: 'break' };

/** A block of the help. See DeckHelp.java. */
export type Block =
  | { kind: 'heading'; level: number; anchor: string; text: Inline[] }
  | { kind: 'paragraph'; text: Inline[] }
  | { kind: 'list'; ordered: boolean; items: { text: Inline[]; lists: Block[] }[] }
  | { kind: 'code'; text: string }
  | { kind: 'table'; header: Inline[][]; rows: Inline[][][] }
  | { kind: 'rule' };

/** The help, and the User Guide's chapter on the App Deck. */
export interface HelpPages { title: string; guideTitle: string; topics: Block[]; guide: Block[] }

/**
 * Whether the help is open. F1 opens it, wherever the keyboard is. Closing it puts the keyboard back where it was, so that
 * typing goes on.
 *
 * @param listening whether F1 is for this one: not while the App Deck is behind its login, which has its own
 */
export function useHelp(listening = true) {
  const [open, setOpen] = useState(false);
  const before = useRef<Element | null>(null);

  const show = useCallback(() => {
    setOpen((was) => {
      if (!was) {
        before.current = document.activeElement;
      }
      return true;
    });
  }, []);
  const close = useCallback(() => {
    setOpen(false);
    if (before.current instanceof HTMLElement && before.current.isConnected) {
      before.current.focus();
    }
  }, []);

  // Caught on its way down, so that it works in the App Deck's own windows too, and the browser's help stays shut.
  useEffect(() => {
    const pressed = (e: KeyboardEvent) => {
      if (listening && e.key === 'F1' && !e.ctrlKey && !e.altKey && !e.metaKey && !e.shiftKey) {
        e.preventDefault();
        show();
      }
    };
    window.addEventListener('keydown', pressed, true);
    return () => window.removeEventListener('keydown', pressed, true);
  }, [show, listening]);

  return { open, show, close };
}

/** What the help's button says it does. */
export const HELP_HINT = 'What each thing does, and how to use it (F1)';
