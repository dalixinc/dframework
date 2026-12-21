// Signature Manager in DFramework Web. It mirrors the desktop screen (SigView in dframework-sig): the file to check,
// the Hash check, GPG signature and Keys tabs, and "Under the hood" with the command that does the same.
//
// The hash check is live: the browser reads the chosen file in 1 MB pieces and works the hash out itself, so nothing
// is uploaded and any static server can serve the page. The GPG signature tab checks in the browser too, with
// OpenPGP.js, against a public key file the person chooses. The Keys tab needs gpg, so it lists the keyring only in
// Local mode, when a desktop demo opened the page (SigTabs.tsx).

import type { DragEvent } from 'react';
import { useEffect, useMemo, useRef, useState } from 'react';
import type { AlgorithmId } from '../cartridges/sig/hashAlgorithms';
import { ALGORITHMS, MD5_WARNING, caution, fromName } from '../cartridges/sig/hashAlgorithms';
import type { ChecksumLine } from '../cartridges/sig/checksums';
import {
  MAX_CHECKSUM_BYTES, fileName, findLine, nameWarning, names, parseChecksumFile, problemWith, readExpected, suggestedAlgorithm,
} from '../cartridges/sig/checksums';
import { Stopped, hashBlob } from '../cartridges/sig/hashFile';
import type { Status } from '../cartridges/sig/hashReport';
import { CAPTION, IDLE, command, display, hostSystem, progress, size, status } from '../cartridges/sig/hashReport';
import { GPG_CAPTION } from '../cartridges/sig/gpgVerify';
import { GpgKeyring } from '../cartridges/sig/keysCaption';
import { ModeSwitch, useMode } from '../shell/ModeSwitch';
import { useToast } from '../shell/Toasts';
import { GpgTab, KeysTab } from './SigTabs';
import type { ScreenProps } from './screen';

const ALGORITHM_KEY = 'dframework.sig.algorithm';

function savedAlgorithm(): AlgorithmId {
  try {
    return fromName(localStorage.getItem(ALGORITHM_KEY)) ?? 'SHA-256';
  } catch {
    return 'SHA-256';
  }
}

type Tab = 'hash' | 'gpg' | 'keys';

export function SigScreen({ icons }: ScreenProps) {
  const toast = useToast();
  const [file, setFile] = useState<File | null>(null);
  const [tab, setTab] = useState<Tab>('hash');
  const [algorithm, setAlgorithmState] = useState<AlgorithmId>(savedAlgorithm);
  const [expected, setExpected] = useState('');
  const [entries, setEntries] = useState<ChecksumLine[]>([]);
  const [sumsNote, setSumsNote] = useState('');
  const [running, setRunning] = useState(false);
  const [shownProgress, setShownProgress] = useState<{ read: number; size: number } | null>(null);
  const [result, setResult] = useState<Status>({ tone: 'neutral', headline: '', text: IDLE });
  const [computed, setComputed] = useState('');
  const stopper = useRef<AbortController | null>(null);
  const fileInput = useRef<HTMLInputElement>(null);
  const sumsInput = useRef<HTMLInputElement>(null);
  const system = useMemo(() => hostSystem(), []);
  const { bridge, mode, setMode, localReason } = useMode('com.dframework.sig', (b) => b.sigKeys);
  const [gpgShown, setGpgShown] = useState('');
  const [keysShown, setKeysShown] = useState('');

  useEffect(() => () => stopper.current?.abort(), []);

  const setAlgorithm = (id: AlgorithmId, byPerson = false) => {
    setAlgorithmState(id);
    try {
      localStorage.setItem(ALGORITHM_KEY, id);
    } catch {
      // Private browsing: it just isn't remembered.
    }
    if (byPerson && id === 'MD5') {
      toast.warning(MD5_WARNING);
    }
  };

  // What's wrong with the pasted hash, as it's typed. A line naming its algorithm chooses it, as people would.
  const reading = useMemo(() => readExpected(expected, file?.name), [expected, file]);
  useEffect(() => {
    if (reading.kind === 'found' && reading.hash.algorithm !== undefined && reading.hash.algorithm !== algorithm) {
      setAlgorithm(reading.hash.algorithm);
    }
  }, [reading]);   // eslint would want setAlgorithm too; it only stores and sets state
  let note = sumsNote;
  let noteTone = 'bad';
  if (note === '' && reading.kind === 'problem') {
    note = reading.message;
  } else if (note === '' && reading.kind === 'found') {
    const problem = problemWith(reading.hash, algorithm);
    const warning = file ? nameWarning(reading.hash, file.name) : undefined;
    note = problem ?? warning ?? '';
    noteTone = problem ? 'bad' : 'warning';
  }

  const chooseFile = (chosen: File | undefined) => {
    if (chosen) {
      setFile(chosen);
      setComputed('');
      setShownProgress(null);
      setResult({ tone: 'neutral', headline: '', text: IDLE });
    }
  };

  const onDrop = (e: DragEvent) => {
    e.preventDefault();
    chooseFile(e.dataTransfer.files[0]);
  };

  /** Loads a checksum file, chooses its algorithm, and picks the chosen file's line. */
  const loadChecksums = async (sums: File | undefined) => {
    if (!sums) {
      return;
    }
    setSumsNote('');
    if (sums.size > MAX_CHECKSUM_BYTES) {
      setSumsNote(`${sums.name} is bigger than 1 MB, so it isn't a checksum file.`);
      return;
    }
    try {
      const parsed = parseChecksumFile(await sums.text(), sums.name);
      setEntries(parsed.entries);
      const suggested = suggestedAlgorithm(parsed);
      if (suggested) {
        setAlgorithm(suggested);
      }
      const mine = file ? findLine(parsed, file.name) : undefined;
      if (mine) {
        setExpected(mine.hex);
      } else {
        setSumsNote(file ? `${sums.name} has no line for ${file.name}. It has: ${names(parsed).join(', ')}.`
          : 'Choose the file to check, then pick its line below.');
      }
    } catch (e) {
      setEntries([]);
      setSumsNote(e instanceof Error ? e.message : String(e));
    }
  };

  const check = async () => {
    if (running) {
      return;
    }
    if (!file) {
      setResult({ tone: 'bad', headline: "Couldn't read", text: 'Choose the file to check first.' });
      return;
    }
    let want: string | undefined;
    if (reading.kind === 'problem') {
      setResult({ tone: 'bad', headline: 'Check the expected hash', text: reading.message });
      return;
    }
    if (reading.kind === 'found') {
      const wrong = problemWith(reading.hash, algorithm);
      if (wrong) {
        setResult({ tone: 'bad', headline: 'Check the expected hash', text: wrong });
        return;
      }
      want = reading.hash.hex;
    }
    if (algorithm === 'MD5') {
      toast.warning(MD5_WARNING);
    }
    const controller = new AbortController();
    stopper.current = controller;
    setRunning(true);
    setComputed('');
    setResult({ tone: 'neutral', headline: 'Checking…', text: `Reading ${file.name}…` });
    try {
      const hex = await hashBlob(file, algorithm, (read, size) => setShownProgress({ read, size }), controller.signal);
      setComputed(hex);
      const outcome = want === undefined ? 'computed' : hex === want ? 'pass' : 'mismatch';
      setResult(status(outcome, file.name, algorithm));
      if (outcome === 'pass') {
        toast.success('Pass: the hash matches');
      } else if (outcome === 'mismatch') {
        toast.error("Mismatch: the hash doesn't match");
      }
    } catch (e) {
      setResult(e instanceof Stopped ? status('cancelled', file.name, algorithm, e.bytesRead)
        : status('unreadable', file.name, algorithm, 0, `Couldn't read ${file.name}: ${e instanceof Error ? e.message : String(e)}`));
    } finally {
      stopper.current = null;
      setRunning(false);
    }
  };

  const copy = (text: string, said: string) => {
    // Browsers offer the clipboard only to pages served over https or from this computer.
    if (!navigator.clipboard) {
      toast.info(text);
      return;
    }
    navigator.clipboard.writeText(text).then(() => toast.success(said), () => toast.warning("The browser wouldn't copy it."));
  };

  const shown = display(command(algorithm, file?.name ?? 'FILE', system));
  const cautionText = caution(algorithm);

  return (
    <section className="screen sig-screen" onDragOver={(e) => e.preventDefault()} onDrop={onDrop}>
      <div className="dig-heading">
        <img src={icons.large('shield')} width={32} height={32} alt="" />
        <div>
          <h2>Signature Manager</h2>
          <p className="muted">Check a download's hash or its GPG signature, and see the keys on this computer's GPG keyring.</p>
        </div>
      </div>

      <ModeSwitch cartridge="com.dframework.sig" mode={mode} onChange={setMode} localReason={localReason}
        notes={{
          online: 'Everything is checked in this browser. Nothing is uploaded.',
          local: 'Hashes and signatures are checked in this browser; the Keys tab lists this computer\'s GPG keyring.',
        }} />

      <div className="form-row">
        <span className="sig-label">File to check</span>
        <span className={file ? 'sig-file' : 'sig-file muted'} aria-label="File to check">
          {file ? `${file.name} (${size(file.size)})` : 'The download: an installer, an ISO, a zip… or drop it here'}
        </span>
        <input ref={fileInput} type="file" hidden aria-label="Choose the file to check"
          onChange={(e) => chooseFile(e.target.files?.[0])} />
        <button type="button" onClick={() => fileInput.current?.click()} disabled={running}>Browse…</button>
      </div>

      <div className="dig-tabs" role="tablist">
        <button type="button" role="tab" aria-selected={tab === 'hash'} onClick={() => setTab('hash')}>Hash check</button>
        <button type="button" role="tab" aria-selected={tab === 'gpg'} onClick={() => setTab('gpg')}>GPG signature</button>
        <button type="button" role="tab" aria-selected={tab === 'keys'} onClick={() => setTab('keys')}>Keys</button>
      </div>
      <div className="panel sig-panel" role="tabpanel">
        {tab === 'hash' ? (
          <>
            <div className="form-row">
              <label className="sig-label" htmlFor="sig-algorithm">Algorithm</label>
              <select id="sig-algorithm" value={algorithm} disabled={running}
                onChange={(e) => setAlgorithm(e.target.value as AlgorithmId, true)}>
                {ALGORITHMS.map((a) => <option key={a.id}>{a.id}</option>)}
              </select>
            </div>
            {cautionText !== '' && (
              <p className={`sig-indent ${algorithm === 'MD5' ? 'tone-bad' : 'tone-warning'}`} role="note">{cautionText}</p>
            )}
            <div className="form-row sig-top">
              <label className="sig-label" htmlFor="sig-expected">Expected hash</label>
              <textarea id="sig-expected" className="sig-expected" rows={2} value={expected}
                placeholder='The hash alone, a line from SHA256SUMS, or "SHA256 (file) = hash"'
                onChange={(e) => {
                  setSumsNote('');
                  setExpected(e.target.value);
                }} />
            </div>
            {note !== '' && <p className={`sig-indent tone-${noteTone}`} role="alert">{note}</p>}
            <div className="form-row sig-indent">
              <input ref={sumsInput} type="file" hidden aria-label="Choose the checksum file"
                onChange={(e) => void loadChecksums(e.target.files?.[0])} />
              <button type="button" onClick={() => sumsInput.current?.click()}>Load checksum file…</button>
              <button type="button" onClick={() => {
                setExpected('');
                setEntries([]);
                setSumsNote('');
              }}>Clear</button>
            </div>
            {entries.length > 0 && (
              <ul className="sig-entries sig-indent" aria-label="Checksum file lines">
                {entries.map((entry, i) => (
                  <li key={i}>
                    <button type="button" aria-pressed={entry.hex === expected} title={entry.name || undefined}
                      ref={(b) => {
                        if (b && entry.hex === expected) {
                          b.scrollIntoView?.({ block: 'nearest' });
                        }
                      }}
                      onClick={() => {
                      setSumsNote('');
                      setExpected(entry.hex);
                    }}><span>{fileName(entry) || '(no name)'}</span><code>{entry.hex}</code></button>
                  </li>
                ))}
              </ul>
            )}
            <div className="form-row sig-indent">
              <button type="button" className="default" onClick={() => void check()} disabled={running}>Check</button>
              <button type="button" onClick={() => stopper.current?.abort()} disabled={!running}>Stop</button>
              <progress className="sig-progress" max={shownProgress?.size || 1} value={shownProgress?.read ?? 0} />
              <span className="muted">{shownProgress ? progress(shownProgress.read, shownProgress.size) : ''}</span>
            </div>
            {result.headline !== '' && <h3 className={`sig-headline tone-${result.tone}`}>{result.headline}</h3>}
            <p role="status">{result.text}</p>
            <div className="form-row">
              <span className="sig-label">Computed hash</span>
              <code className="sig-computed" aria-label="Computed hash">{computed}</code>
              <button type="button" disabled={computed === ''} onClick={() => copy(computed, `Copied the ${algorithm} hash.`)}>Copy</button>
            </div>
          </>
        ) : tab === 'gpg' ? (
          <GpgTab file={file} mode={mode} copy={copy} icons={icons} onCommand={setGpgShown} />
        ) : (
          <KeysTab mode={mode} gpgFound={bridge.gpgFound} missingGpg={bridge.missingGpg} copy={copy} icons={icons}
            onCommand={setKeysShown} />
        )}
      </div>

      <details className="dig-hood" open>
        <summary>Under the hood</summary>
        <p className="muted">{tab === 'hash' ? CAPTION : tab === 'gpg' ? GPG_CAPTION : GpgKeyring(mode)}</p>
        {(tab !== 'keys' || (mode === 'local' && keysShown !== '')) && (
          <div className="dig-command">
            <code aria-label="Command">{tab === 'hash' ? shown : tab === 'gpg' ? gpgShown : keysShown}</code>
            <button type="button" onClick={() => copy(tab === 'hash' ? shown : tab === 'gpg' ? gpgShown : keysShown,
              'Copied the command.')}>Copy</button>
          </div>
        )}
      </details>
    </section>
  );
}
