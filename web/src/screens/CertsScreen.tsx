// Certificate Inspector in DFramework Web. It mirrors the desktop screen (CertsView in dframework-certs): the chain
// table (Role, Issued to, Issued by, Expires, Key), the chosen certificate's details, and "Under the hood".
//
// In-browser: paste certificates or choose files, and they're read here by x509.ts; nothing is uploaded. A browser
// can't open a TLS connection and read the chain itself, so inspecting a server is Local mode's: the desktop demo
// that opened the page connects, with the desktop Cartridge's own engine (dframework-api/certs).

import { useEffect, useRef, useState } from 'react';
import type { CertRow, Tone } from '../cartridges/certs/certReport';
import {
  BROWSER_CAPTION, BROWSER_IDLE, LOCAL_CAPTION, LOCAL_IDLE, browserCommand, rows, summary,
} from '../cartridges/certs/certReport';
import { NotACertificate, readCertificates } from '../cartridges/certs/x509';
import { askLocal } from '../core/localApi';
import { ModeSwitch, useMode } from '../shell/ModeSwitch';
import { useToast } from '../shell/Toasts';
import type { ScreenProps } from './screen';

const CARTRIDGE = 'com.dframework.certs';
const ADDRESS_KEY = 'dframework-web.certs.address';

interface LocalAnswer {
  ok: boolean;
  error?: string;
  command?: string;
  statusTone?: Tone;
  statusText?: string;
  connection?: string;
  chain?: CertRow[];
}

function savedAddress(): string {
  try {
    return localStorage.getItem(ADDRESS_KEY) ?? 'example.com';
  } catch {
    return 'example.com';
  }
}

export function CertsScreen({ icons }: ScreenProps) {
  const toast = useToast();
  const { mode, setMode, localReason } = useMode(CARTRIDGE, (b) => b.certs);
  const [pasted, setPasted] = useState('');
  const [address, setAddress] = useState(savedAddress);
  const [chain, setChain] = useState<CertRow[]>([]);
  const [selected, setSelected] = useState(0);
  const [status, setStatus] = useState<{ tone: Tone; text: string }>({ tone: 'neutral', text: '' });
  const [connection, setConnection] = useState('');
  const [command, setCommand] = useState('');
  const [running, setRunning] = useState(false);
  const fileInput = useRef<HTMLInputElement>(null);
  const stopper = useRef<AbortController | null>(null);

  useEffect(() => () => stopper.current?.abort(), []);
  useEffect(() => {
    setChain([]);
    setConnection('');
    setStatus({ tone: 'neutral', text: mode === 'local' ? LOCAL_IDLE : BROWSER_IDLE });
    setCommand(mode === 'local' ? '' : browserCommand('FILE.pem'));
  }, [mode]);

  const show = (certs: ReturnType<typeof readCertificates>, from: string) => {
    const now = new Date();
    setChain(rows(certs, now));
    setSelected(0);
    setStatus(summary(certs, now));
    setCommand(browserCommand(from));
  };

  const fail = (e: unknown) => {
    setChain([]);
    setStatus({ tone: 'bad', text: e instanceof NotACertificate ? e.message : `Couldn't read it: ${e instanceof Error ? e.message : String(e)}` });
  };

  const readPasted = () => {
    try {
      show(readCertificates(pasted), 'FILE.pem');
    } catch (e) {
      fail(e);
    }
  };

  const readFiles = async (files: FileList | null) => {
    if (!files || files.length === 0) {
      return;
    }
    try {
      const certs = [];
      for (const file of [...files]) {
        if (file.size > 1024 * 1024) {
          throw new NotACertificate(`${file.name} is bigger than 1 MB, so it isn't a certificate file.`);
        }
        try {
          certs.push(...readCertificates(new Uint8Array(await file.arrayBuffer())));
        } catch (e) {
          throw e instanceof NotACertificate ? new NotACertificate(`${file.name}: ${e.message}`) : e;
        }
      }
      show(certs, files.length === 1 ? files[0].name : 'FILE.pem');
    } catch (e) {
      fail(e);
    }
  };

  const inspect = async () => {
    if (running) {
      return;
    }
    try {
      localStorage.setItem(ADDRESS_KEY, address);
    } catch {
      // Private browsing: it just isn't remembered.
    }
    const controller = new AbortController();
    stopper.current = controller;
    setRunning(true);
    setChain([]);
    setConnection('');
    setStatus({ tone: 'neutral', text: `Connecting to ${address.trim()}…` });
    const got = (await askLocal<LocalAnswer>(`certs?address=${encodeURIComponent(address.trim())}`, controller.signal)) as LocalAnswer;
    stopper.current = null;
    setRunning(false);
    if (!got.ok || got.error) {
      setStatus({ tone: 'bad', text: got.error ?? 'The local bridge couldn\'t inspect it.' });
      return;
    }
    setChain(got.chain ?? []);
    setSelected(0);
    setStatus({ tone: got.statusTone ?? 'neutral', text: got.statusText ?? '' });
    setConnection(got.connection ?? '');
    setCommand(got.command ?? '');
  };

  const copy = (text: string, said: string) => {
    if (!navigator.clipboard) {
      toast.info(text);
      return;
    }
    navigator.clipboard.writeText(text).then(() => toast.success(said), () => toast.warning("The browser wouldn't copy it."));
  };

  const chosen = chain[selected];

  return (
    <section className="screen certs-screen">
      <div className="dig-heading">
        <img src={icons.large('certificate-inspector')} width={32} height={32} alt="" />
        <div>
          <h2>Certificate Inspector</h2>
          <p className="muted">See a certificate chain: who each certificate is for, who signed it, and when it expires.</p>
        </div>
      </div>

      <ModeSwitch cartridge={CARTRIDGE} mode={mode} onChange={setMode} localReason={localReason}
        notes={{
          online: 'Paste certificates or choose files: they\'re read in this browser, and nothing is uploaded.',
          local: 'This computer connects to the server and checks its chain, as the desktop does.',
        }} />

      {mode === 'online' ? (
        <>
          <div className="form-row sig-top">
            <label className="sig-label" htmlFor="certs-pasted">Certificates</label>
            <textarea id="certs-pasted" className="sig-expected certs-pasted" rows={5} value={pasted}
              placeholder={'-----BEGIN CERTIFICATE-----\n…\n-----END CERTIFICATE-----'} onChange={(e) => setPasted(e.target.value)} />
          </div>
          <div className="form-row sig-indent">
            <button type="button" className="default" onClick={readPasted}>Read</button>
            <input ref={fileInput} type="file" hidden multiple accept=".pem,.crt,.cer,.der,.cert"
              aria-label="Choose certificate files" onChange={(e) => {
                void readFiles(e.target.files);
                e.target.value = '';
              }} />
            <button type="button" onClick={() => fileInput.current?.click()}>Choose files…</button>
            <button type="button" onClick={() => {
              setPasted('');
              setChain([]);
              setStatus({ tone: 'neutral', text: BROWSER_IDLE });
            }}>Clear</button>
          </div>
        </>
      ) : (
        <div className="form-row">
          <label className="sig-label" htmlFor="certs-address">Server</label>
          <input id="certs-address" className="certs-address" value={address} placeholder="example.com, example.com:8443 or a URL"
            onChange={(e) => setAddress(e.target.value)} onKeyDown={(e) => {
              if (e.key === 'Enter') {
                void inspect();
              }
            }} />
          <button type="button" className="default" onClick={() => void inspect()} disabled={running || address.trim() === ''}>Inspect</button>
          <button type="button" onClick={() => stopper.current?.abort()} disabled={!running}>Stop</button>
        </div>
      )}

      <p role="status" className={`certs-status tone-${status.tone}`}>{status.text}</p>
      {connection !== '' && <p className="muted">{connection}</p>}

      {chain.length > 0 && (
        <table className="sig-keys certs-chain" aria-label="Certificate chain">
          <thead><tr><th>Role</th><th>Issued to</th><th>Issued by</th><th>Expires</th><th>Key</th></tr></thead>
          <tbody>
            {chain.map((c, i) => (
              <tr key={`${i}-${c.sha256}`} aria-selected={i === selected} tabIndex={0} onClick={() => setSelected(i)}
                onKeyDown={(e) => {
                  if (e.key === 'ArrowDown') {
                    setSelected(Math.min(i + 1, chain.length - 1));
                  } else if (e.key === 'ArrowUp') {
                    setSelected(Math.max(i - 1, 0));
                  }
                }}>
                <td>{c.role}</td>
                <td>{c.subjectName}</td>
                <td>{c.issuerName}</td>
                <td className={`tone-${c.expiryTone}`}>{c.expiry}</td>
                <td>{c.key}</td>
              </tr>
            ))}
          </tbody>
        </table>
      )}

      {chosen && (
        <div className="sig-key-shown" role="region" aria-label="Certificate details">
          <dl className="sig-details">
            {chosen.details.map(([label, value]) => <div key={label}><dt>{label}</dt><dd>{label === 'SHA-256' ? <code>{value}</code> : value}</dd></div>)}
          </dl>
          <div className="form-row">
            <button type="button" onClick={() => copy(chosen.pem, 'Copied the certificate (PEM).')}>Copy PEM</button>
            <button type="button" onClick={() => copy(chosen.sha256, 'Copied the SHA-256 fingerprint.')}>Copy fingerprint</button>
          </div>
        </div>
      )}

      <details className="dig-hood" open>
        <summary>Under the hood</summary>
        <p className="muted">{mode === 'local' ? LOCAL_CAPTION : BROWSER_CAPTION}</p>
        {command !== '' && (
          <div className="dig-command">
            <code aria-label="Command">{command}</code>
            <button type="button" onClick={() => copy(command, 'Copied the command.')}>Copy</button>
          </div>
        )}
      </details>
    </section>
  );
}
