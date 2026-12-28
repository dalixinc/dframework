// A button that opens a menu below it.

import { useEffect, useLayoutEffect, useRef, useState, type KeyboardEvent } from 'react';

export interface Item { label: string; run: () => void; off?: boolean; keys?: string }

export function Menu({ words, icon, hint, off, groups }: {
  words: string;
  icon: string;
  hint: string;
  off: boolean;
  /** Each with a heading, unless there's only one. */
  groups: { title: string; items: Item[] }[];
}) {
  const [open, setOpen] = useState(false);
  const whole = useRef<HTMLDivElement>(null);
  const button = useRef<HTMLButtonElement>(null);
  const list = useRef<HTMLDivElement>(null);
  const [shift, setShift] = useState(0);
  const buttons = () => Array.from(whole.current?.querySelectorAll<HTMLButtonElement>('[role=menuitem]:not(:disabled)') ?? []);

  useEffect(() => {
    if (!open) {
      return undefined;
    }
    buttons()[0]?.focus();
    const elsewhere = (e: Event) => e.target instanceof Node && !whole.current?.contains(e.target) && setOpen(false);
    window.addEventListener('pointerdown', elsewhere, true);
    return () => window.removeEventListener('pointerdown', elsewhere, true);
  }, [open]);

  // A wide menu near the edge moves back into the window.
  useLayoutEffect(() => {
    if (open && list.current) {
      setShift(Math.min(0, document.documentElement.clientWidth - 6 - list.current.getBoundingClientRect().right));
    }
    return () => setShift(0);
  }, [open]);

  const close = () => {
    setOpen(false);
    button.current?.focus();
  };
  const keys = (e: KeyboardEvent) => {
    if (!open) {
      return;
    }
    if (e.key === 'Escape') {
      close();
    } else if (e.key === 'ArrowDown' || e.key === 'ArrowUp') {
      const all = buttons();
      const now = all.indexOf(document.activeElement as HTMLButtonElement);
      all[(now + (e.key === 'ArrowDown' ? 1 : -1) + all.length) % all.length]?.focus();
      e.preventDefault();
    }
  };

  return (
    <div className="paint-menu" ref={whole} onKeyDown={keys}>
      <button ref={button} type="button" title={hint} disabled={off} aria-haspopup="menu" aria-expanded={open}
        onClick={() => setOpen(!open)}>
        <img src={icon} width={16} height={16} alt="" />{words} ▾
      </button>
      {open && (
        <div ref={list} className="paint-items" role="menu" aria-label={words} style={{ marginLeft: shift }}>
          {groups.map(({ title, items }) => (
            <div key={title} role="group" aria-label={title}>
              {groups.length > 1 && <span className="paint-heading">{title}</span>}
              {items.map((item) => (
                <button key={item.label} type="button" role="menuitem" disabled={item.off} onClick={() => {
                  close();
                  item.run();
                }}>
                  <span>{item.label}</span>{item.keys && <kbd>{item.keys}</kbd>}
                </button>
              ))}
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
