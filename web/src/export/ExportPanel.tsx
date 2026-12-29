// Export, in a browser: the App Deck itself as one zip, made by its server, for the browser to download. The desktop kinds are
// made by the desktop versions, and are here to say so. Every App Deck's page uses it.

import { useEffect, useRef, useState } from 'react';
import { download, type ExportApi, type Exports } from './export';
import './export.css';

export function ExportPanel({ name, api, onClose }: { name: string; api: ExportApi; onClose: () => void }) {
  const [exports, setExports] = useState<Exports | null>(null);
  const [chosen, setChosen] = useState('');
  const [busy, setBusy] = useState(false);
  const [words, setWords] = useState('');
  const closing = useRef<HTMLButtonElement>(null);

  // The keyboard goes back where it was.
  useEffect(() => {
    const before = document.activeElement;
    return () => {
      if (before instanceof HTMLElement && before.isConnected) {
        before.focus();
      }
    };
  }, []);

  useEffect(() => {
    api.exports().then((now) => {
      setExports(now);
      setChosen(now.kinds.find((kind) => !kind.cannot)?.id ?? '');
    }, (e: Error) => setWords(e.message));
  }, [api]);

  const kind = exports?.kinds.find((each) => each.id === chosen);
  const make = async () => {
    if (!kind || busy) {
      return;
    }
    setBusy(true);
    setWords('Making the zip…');
    try {
      download(kind.file, await api.export(kind.id));
      setWords(`${kind.file} is ready. Your browser saves it with your other downloads. README.txt, inside it, says how to start it.`);
    } catch (e) {
      setWords((e as Error).message);
    }
    setBusy(false);
  };
  // The button that was pressed was turned off meanwhile, which lost it the keyboard.
  useEffect(() => {
    if (!busy) {
      closing.current?.focus();
    }
  }, [busy]);

  const title = exports?.title ?? `Export ${name}`;
  return (
    <div className="deck-export-veil" onKeyDown={(e) => {
      e.stopPropagation();
      if (e.key === 'Escape' && !busy) {
        onClose();
      }
    }}>
      <form className="deck-export" role="dialog" aria-modal="true" aria-label={title} onSubmit={(e) => {
        e.preventDefault();
        void make();
      }}>
        <h2>{title}</h2>
        <p>{exports?.intro}</p>
        <div className="deck-export-kinds">
          {exports?.kinds.map((each) => (
            <label key={each.id}>
              <input type="radio" name="kind" checked={chosen === each.id} disabled={busy || each.cannot !== ''}
                onChange={() => setChosen(each.id)} />
              <span>
                <strong>{each.label}</strong><br />
                {each.sentence}
                {each.cannot && <><br />Not here: {each.cannot}</>}
              </span>
            </label>
          ))}
        </div>
        {kind?.warning && <p>{kind.warning}</p>}
        <p role="status">{words}</p>
        {busy && <progress aria-label="Making the zip" />}
        <div className="deck-export-buttons">
          <button type="submit" disabled={busy || !kind}>Export</button>
          <button ref={closing} type="button" disabled={busy} onClick={onClose}>Close</button>
        </div>
      </form>
    </div>
  );
}
