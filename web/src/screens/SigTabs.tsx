// Signature Manager's GPG signature and Keys tabs in DFramework Web.
//
// GPG signature: checked in this browser with OpenPGP.js, against the public key file the person chooses, whichever
// mode is chosen. (Checking against this computer's keyring would need the file uploaded to the desktop demo; that
// isn't offered yet.) Keys: in Local mode, the desktop demo lists the keyring with Signature Manager's own engine,
// read-only; In-browser, the tab says plainly that a browser can't read it.

import { useEffect, useRef, useState } from 'react';
import type { GpgResult } from '../cartridges/sig/gpgVerify';
import { GPG_IDLE, KEYS_IN_BROWSER, canCheckSignatures, gpgCommand, insecurePage, verifyDetached } from '../cartridges/sig/gpgVerify';
import { progress, size } from '../cartridges/sig/hashReport';
import type { Mode } from '../core/localApi';
import { askLocal } from '../core/localApi';
import type { ScreenProps } from './screen';

/** A file is "large" past this: it's read in pieces, but the check takes a while, so the person is told. */
export const LARGE_FILE = 2 * 1024 * 1024 * 1024;

type Copy = (text: string, said: string) => void;

export function GpgTab({ file, mode, copy, icons, onCommand }: {
  file: File | null; mode: Mode; copy: Copy; icons: ScreenProps['icons']; onCommand: (command: string) => void;
}) {
  const [signature, setSignature] = useState<File | null>(null);
  const [key, setKey] = useState<File | null>(null);
  const [running, setRunning] = useState(false);
  const [shownProgress, setShownProgress] = useState<{ read: number; size: number } | null>(null);
  const [result, setResult] = useState<GpgResult | null>(null);
  const stopper = useRef<AbortController | null>(null);
  const sigInput = useRef<HTMLInputElement>(null);
  const keyInput = useRef<HTMLInputElement>(null);

  useEffect(() => () => stopper.current?.abort(), []);
  useEffect(() => setResult(null), [file, signature, key]);
  useEffect(() => onCommand(gpgCommand(file?.name ?? 'FILE', signature?.name ?? 'FILE.asc', key?.name ?? 'publisher-key.asc')),
    [file, signature, key]);

  const verify = async () => {
    if (running) {
      return;
    }
    if (!file || !signature || !key) {
      setResult({ outcome: 'unreadable', tone: 'bad', headline: "Couldn't check",
        text: !file ? 'Choose the file to check first.' : !signature ? 'Choose its signature file (.asc, .sig or .gpg).'
          : "Choose the publisher's public key file (.asc or .gpg).", details: [], fingerprint: '' });
      return;
    }
    const controller = new AbortController();
    stopper.current = controller;
    setRunning(true);
    setShownProgress(null);
    setResult({ outcome: 'unreadable', tone: 'neutral', headline: 'Checking…', text: `Reading ${file.name}…`, details: [], fingerprint: '' });
    try {
      setResult(await verifyDetached({ file, fileName: file.name, signature, key, signal: controller.signal,
        onProgress: (read, total) => setShownProgress({ read, size: total }) }));
    } finally {
      stopper.current = null;
      setRunning(false);
    }
  };

  const picker = (label: string, chosen: File | null, placeholder: string, input: React.RefObject<HTMLInputElement | null>,
    set: (f: File | null) => void, icon: string) => (
    <div className="form-row">
      <span className="sig-label">{label}</span>
      <span className={chosen ? 'sig-file' : 'sig-file muted'} aria-label={label}>{chosen ? `${chosen.name} (${size(chosen.size)})` : placeholder}</span>
      <input ref={input} type="file" hidden aria-label={`Choose the ${label.toLowerCase()}`}
        onChange={(e) => set(e.target.files?.[0] ?? null)} />
      <button type="button" onClick={() => input.current?.click()} disabled={running}>
        <img src={icons.small(icon)} width={16} height={16} alt="" /> Browse…
      </button>
    </div>
  );

  return (
    <>
      {picker('Signature file', signature, '.asc, .sig or .gpg, beside the download', sigInput, setSignature, 'shield')}
      {picker('Public key file', key, "The publisher's key: .asc or .gpg", keyInput, setKey, 'key')}
      {!canCheckSignatures() && <p className="sig-indent tone-warning" role="note">{insecurePage(location.host)}</p>}
      {mode === 'local' && (
        <p className="sig-indent muted" role="note">
          This tab checks in this browser, against the chosen key file. Checking against your GPG keyring needs the
          desktop Signature Manager.
        </p>
      )}
      {file && file.size > LARGE_FILE && (
        <p className="sig-indent tone-warning" role="note">
          {file.name} is {size(file.size)}. It's read in pieces, so memory isn't a problem, but checking it in a browser takes a while.
        </p>
      )}
      <div className="form-row sig-indent">
        <button type="button" className="default" onClick={() => void verify()} disabled={running}>Verify</button>
        <button type="button" onClick={() => stopper.current?.abort()} disabled={!running}>Stop</button>
        <progress className="sig-progress" max={shownProgress?.size || 1} value={shownProgress?.read ?? 0} />
        <span className="muted">{shownProgress ? progress(shownProgress.read, shownProgress.size) : ''}</span>
      </div>
      {result && result.headline !== '' && <h3 className={`sig-headline tone-${result.tone}`}>{result.headline}</h3>}
      <p role="status">{result ? result.text : GPG_IDLE}</p>
      {result && result.details.length > 0 && (
        <dl className="sig-details">
          {result.details.map(([label, value]) => (
            <div key={label}>
              <dt>{label}</dt>
              <dd>
                {label === 'Fingerprint' ? <code>{value}</code> : value}
                {label === 'Fingerprint' && (
                  <button type="button" onClick={() => copy(result.fingerprint, 'Copied the fingerprint.')}>Copy</button>
                )}
              </dd>
            </div>
          ))}
        </dl>
      )}
    </>
  );
}

interface KeyRow {
  kind: 'public' | 'private';
  label: string;
  owner: string;
  fingerprint: string;
  keyId: string;
  algorithm: string;
  state: string;
  uses: string;
  details: [string, string][];
}

interface KeysAnswer {
  ok: boolean;
  statusText?: string;
  problem?: string;
  error?: string;
  keys?: KeyRow[];
  commands?: string[];
}

interface ShownKey {
  ok: boolean;
  armour?: string;
  problem?: string;
  error?: string;
}

export const PRIVATE_NOT_SHOWN = 'A private key is never shown or written out by Signature Manager. It stays on your '
  + 'keyring. Its public half is listed as a public key.';

export function KeysTab({ mode, gpgFound, missingGpg, copy, icons, onCommand }: {
  mode: Mode; gpgFound: boolean; missingGpg?: string; copy: Copy; icons: ScreenProps['icons'];
  onCommand: (command: string) => void;
}) {
  const [answer, setAnswer] = useState<KeysAnswer | null>(null);
  const [loading, setLoading] = useState(false);
  const [selected, setSelected] = useState(-1);
  const [shown, setShown] = useState<{ row: KeyRow; text: string } | null>(null);

  const refresh = async () => {
    setLoading(true);
    setShown(null);
    const got = await askLocal<KeysAnswer>('sig/keys');
    setAnswer(got as KeysAnswer);
    onCommand(((got as KeysAnswer).commands ?? []).join('\n'));
    setLoading(false);
  };

  useEffect(() => {
    if (mode === 'local' && gpgFound && answer === null) {
      void refresh();
    }
  }, [mode, gpgFound]);

  if (mode === 'online') {
    return <p className="sig-desktop">{KEYS_IN_BROWSER}</p>;
  }
  if (!gpgFound) {
    return <p className="sig-desktop tone-warning">{missingGpg ?? 'gpg was not found on this computer.'}</p>;
  }

  const keys = answer?.keys ?? [];
  const open = async (row: KeyRow) => {
    if (row.kind === 'private') {
      setShown({ row, text: PRIVATE_NOT_SHOWN });
      return;
    }
    const got = (await askLocal<ShownKey>(`sig/key?fingerprint=${encodeURIComponent(row.fingerprint)}`)) as ShownKey;
    setShown({ row, text: got.ok && got.armour ? got.armour : (got.problem || got.error || "gpg didn't give the key.") });
  };

  return (
    <>
      <div className="form-row">
        <button type="button" onClick={() => void refresh()} disabled={loading}>
          <img src={icons.small('refresh')} width={16} height={16} alt="" /> Refresh
        </button>
        <button type="button" disabled={selected < 0 || selected >= keys.length} onClick={() => void open(keys[selected])}>
          <img src={icons.small('search')} width={16} height={16} alt="" /> Show key
        </button>
        <span className="muted" role="status">{loading ? 'Listing your keyring…' : answer?.statusText ?? answer?.error ?? ''}</span>
      </div>
      {keys.length > 0 && (
        <table className="sig-keys" aria-label="Keys on your GPG keyring">
          <thead>
            <tr><th aria-label="Kind" /><th>Type</th><th>Owner</th><th>Key id</th><th>Algorithm</th><th>State</th></tr>
          </thead>
          <tbody>
            {keys.map((k, i) => (
              <tr key={`${k.kind}-${k.fingerprint}`} aria-selected={i === selected} tabIndex={0}
                onClick={() => setSelected(i)} onDoubleClick={() => void open(k)}
                onKeyDown={(e) => {
                  if (e.key === 'Enter') {
                    void open(k);
                  }
                }}>
                <td><img src={icons.small(k.kind === 'public' ? 'key' : 'lock')} width={16} height={16} alt={k.label} /></td>
                <td>{k.label}</td>
                <td>{k.owner}</td>
                <td><code>{k.keyId}</code></td>
                <td>{k.algorithm}</td>
                <td>{k.state}</td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
      {shown && (
        <div className="sig-key-shown" role="region" aria-label={`${shown.row.label}: ${shown.row.owner}`}>
          <h3>{shown.row.label}: {shown.row.owner}</h3>
          <dl className="sig-details">
            {shown.row.details.map(([label, value]) => <div key={label}><dt>{label}</dt><dd>{value}</dd></div>)}
          </dl>
          <pre className="sig-armour">{shown.text}</pre>
          <div className="form-row">
            {shown.row.kind === 'public' && shown.text.startsWith('-----BEGIN') && (
              <button type="button" onClick={() => copy(shown.text, 'Copied the public key.')}>Copy key</button>
            )}
            <button type="button" onClick={() => copy(shown.row.fingerprint, 'Copied the fingerprint.')}>Copy fingerprint</button>
            <button type="button" onClick={() => setShown(null)}>Close</button>
          </div>
        </div>
      )}
    </>
  );
}
