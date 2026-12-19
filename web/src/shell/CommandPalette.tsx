// The command palette, like DCommandPalette: a box to type in, over a list of commands ranked as the desktop
// ranks them (CommandSearch). Up and Down choose, Enter runs, Escape closes. Recent commands come first.

import { useEffect, useMemo, useRef, useState, type KeyboardEvent } from 'react';
import { CommandSearch, type Hit } from '../core/commandSearch';

export interface Command {
  /** Shown before the name, such as "Go to › Showcase" or "Theme". */
  category: string;
  name: string;
  run: () => void;
}

/** What a command is matched by: "Theme › Dark". */
export function searchText(command: Command): string {
  return command.category ? `${command.category} › ${command.name}` : command.name;
}

/** One search per page, so the palette remembers recent commands between openings. */
export function newCommandSearch(): CommandSearch<Command> {
  return new CommandSearch<Command>(searchText);
}

/**
 * Whether a key opens the palette: Ctrl+Shift+P or F1, as on the desktop, and Ctrl+K or Cmd+K, as in many web
 * apps. A page only hears keys while it has focus, so taking F1 from the browser's help happens only then.
 */
export function opensPalette(e: { key: string; ctrlKey: boolean; metaKey: boolean; shiftKey: boolean; altKey: boolean }): boolean {
  const key = e.key.toLowerCase();
  return e.key === 'F1'
    || (e.ctrlKey && e.shiftKey && !e.altKey && key === 'p')
    || ((e.ctrlKey || e.metaKey) && !e.shiftKey && !e.altKey && key === 'k');
}

export interface CommandPaletteProps {
  commands: Command[];
  search: CommandSearch<Command>;
  onClose: () => void;
}

export function CommandPalette({ commands, search, onClose }: CommandPaletteProps) {
  const [query, setQuery] = useState('');
  const [chosen, setChosen] = useState(0);
  const input = useRef<HTMLInputElement>(null);
  const list = useRef<HTMLUListElement>(null);
  // Focus goes back where it was when the palette closes.
  const before = useRef<Element | null>(document.activeElement);

  const hits = useMemo(() => search.search(query, commands), [search, query, commands]);

  useEffect(() => {
    input.current?.focus();
    const previous = before.current;
    return () => (previous as HTMLElement | null)?.focus?.();
  }, []);

  useEffect(() => {
    list.current?.querySelector('[aria-selected="true"]')?.scrollIntoView?.({ block: 'nearest' });
  }, [chosen]);

  const run = (hit: Hit<Command> | undefined) => {
    if (!hit) {
      return;
    }
    search.remember(hit.command);
    onClose();
    hit.command.run();
  };

  const onKey = (e: KeyboardEvent) => {
    if (e.key === 'ArrowDown') {
      setChosen((c) => Math.min(c + 1, hits.length - 1));
    } else if (e.key === 'ArrowUp') {
      setChosen((c) => Math.max(c - 1, 0));
    } else if (e.key === 'Enter') {
      run(hits[chosen]);
    } else if (e.key === 'Escape') {
      onClose();
    } else {
      return;
    }
    e.preventDefault();
  };

  return (
    <div className="palette-backdrop" onMouseDown={onClose}>
      <div className="palette" role="dialog" aria-label="Command palette" onMouseDown={(e) => e.stopPropagation()}>
        <input
          ref={input}
          className="palette-input"
          placeholder="Type a command or a screen"
          value={query}
          onChange={(e) => {
            setQuery(e.target.value);
            setChosen(0);
          }}
          onKeyDown={onKey}
          role="combobox"
          aria-label="Command"
          aria-expanded="true"
          aria-controls="palette-list"
          aria-activedescendant={hits.length > 0 ? `palette-${chosen}` : undefined}
        />
        <ul className="palette-list" id="palette-list" role="listbox" ref={list}>
          {hits.length === 0 && <li className="palette-empty">No commands match.</li>}
          {hits.map((hit, i) => (
            <li
              key={searchText(hit.command)}
              id={`palette-${i}`}
              role="option"
              aria-selected={i === chosen}
              className={i === chosen ? 'palette-row chosen' : 'palette-row'}
              onMouseMove={() => setChosen(i)}
              onClick={() => run(hit)}
            >
              <Highlighted text={searchText(hit.command)} positions={hit.positions} split={hit.command.category.length} />
              {hit.recent && <span className="palette-recent">recent</span>}
            </li>
          ))}
        </ul>
      </div>
    </div>
  );
}

/** The command's text with the matched letters in bold, its category muted. */
function Highlighted({ text, positions, split }: { text: string; positions: number[]; split: number }) {
  const matched = new Set(positions);
  return (
    <span className="palette-text">
      {text.split('').map((c, i) => {
        const muted = split > 0 && i < split + 3;   // "Go to › Showcase › " is the category
        const className = [muted ? 'palette-category' : '', matched.has(i) ? 'palette-match' : ''].join(' ').trim();
        return className ? <span key={i} className={className}>{c}</span> : c;
      })}
    </span>
  );
}
