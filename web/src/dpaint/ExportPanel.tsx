// Export DPaint: DPaint itself as one zip, made by its server, for the browser to download. The desktop kinds are made by
// the desktop versions, and are here to say so.

import { useEffect, useState } from 'react';
import type { Exports, PaintApi } from './api';
import { Dialog } from './Dialogs';
import { download } from './files';

export function ExportPanel({ api, onClose }: { api: PaintApi; onClose: () => void }) {
  const [exports, setExports] = useState<Exports | null>(null);
  const [chosen, setChosen] = useState('');
  const [busy, setBusy] = useState(false);
  const [words, setWords] = useState('');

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

  return (
    <Dialog title={exports?.title ?? 'Export DPaint'} onCancel={() => busy || onClose()} onSubmit={make}>
      <p>{exports?.intro}</p>
      <div className="paint-exports">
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
      <div className="paint-buttons">
        <button type="submit" disabled={busy || !kind}>Export</button>
        <button type="button" disabled={busy} onClick={onClose}>Close</button>
      </div>
    </Dialog>
  );
}
