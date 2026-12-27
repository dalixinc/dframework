// DNS Dig, the first Cartridge in DFramework Web. It mirrors the desktop screen (DigView in dframework-dig):
// the form, the Answers and Raw output tabs, the status line, and "Under the hood" with the command.
//
// It has two sources:
//   - Online dig asks a public DNS-over-HTTPS service from the browser, so it works on any static server;
//   - Local dig runs this computer's dig through the API the desktop demos serve beside the app.
// The desktop's Explain button isn't here.

import type { KeyboardEvent } from 'react';
import { useEffect, useMemo, useRef, useState } from 'react';
import type { DigOptions, FlagKey, RecordType } from '../cartridges/dig/digOptions';
import {
  FLAGS, MAX_TIMEOUT, MIN_TIMEOUT, SERVERS, TYPES, commandArguments, display, has, preview,
} from '../cartridges/dig/digOptions';
import { allowedName, allowedServer, nameError, serverError } from '../cartridges/dig/digInput';
import type { DnsRecord, Tone } from '../cartridges/dig/dnsJson';
import { onlineSummary, readDnsJson, toneFor } from '../cartridges/dig/dnsJson';
import type { LocalStatus } from '../cartridges/dig/localDig';
import { NO_ENDPOINT, localLookup, newRunId, probe, stopLocal } from '../cartridges/dig/localDig';
import { LOCAL_ONLY_FLAGS, PROVIDERS, onlineLookup, onlineNameError, provider, requestUrl } from '../cartridges/dig/onlineDig';
import type { DigPrefs, Source } from '../cartridges/dig/digPrefs';
import { loadDigPrefs, saveDigPrefs } from '../cartridges/dig/digPrefs';
import { Switch } from '../shell/Switch';
import { useToast } from '../shell/Toasts';
import type { ScreenProps } from './screen';

/** What the last lookup left on screen. */
interface Result {
  records: DnsRecord[];
  raw: string;
  /** What ran: the dig command, or the online address. */
  ran: string;
  /** Which source ran it, so switching source shows the other's plan instead. */
  source: Source;
}

/** The source in use: the one chosen, if it can be used here, else Online dig. */
export function effectiveSource(chosen: Source | null, local: LocalStatus): Source {
  if (local.kind !== 'ready') {
    return 'online';
  }
  // Opened from a desktop demo with dig installed, and nothing chosen yet: Local dig, the real thing.
  return chosen ?? 'local';
}

export function DigScreen({ icons }: ScreenProps) {
  const toast = useToast();
  const [prefs, setPrefsState] = useState<DigPrefs>(() => loadDigPrefs());
  const [local, setLocal] = useState<LocalStatus>({ kind: 'checking' });
  const [running, setRunning] = useState(false);
  const [status, setStatus] = useState<{ tone: Tone; text: string } | null>(null);
  const [result, setResult] = useState<Result | null>(null);
  const [tab, setTab] = useState<'answers' | 'raw'>('answers');
  const [touched, setTouched] = useState(false);
  const stopOnline = useRef<AbortController | null>(null);
  const localRun = useRef<string | null>(null);

  const options = prefs.options;
  const source = effectiveSource(prefs.source, local);
  const online = source === 'online';
  const service = provider(prefs.provider);
  const reverse = has(options, 'reverse');

  const update = (change: Partial<DigPrefs>) => setPrefsState((p) => {
    const next = { ...p, ...change };
    saveDigPrefs(next);
    return next;
  });
  const setOptions = (change: Partial<DigOptions>) => update({ options: { ...options, ...change } });

  // Look for Local dig once, quietly: anywhere but a desktop demo there's simply nothing there.
  useEffect(() => {
    let current = true;
    probe().then((found) => current && setLocal(found));
    return () => {
      current = false;
    };
  }, []);

  // Stop anything still running when the screen is left.
  useEffect(() => () => {
    stopOnline.current?.abort();
    if (localRun.current) {
      void stopLocal(localRun.current);
    }
  }, []);

  const nameProblem = nameError(options.name, reverse) ?? (online ? onlineNameError(options) : null);
  const serverProblem = online ? null : serverError(options.server);
  const ready = nameProblem === null && serverProblem === null && !running;

  // What would run, for "Under the hood", before anything has.
  const plan = useMemo(() => {
    if (online) {
      return nameProblem === null ? requestUrl(service, options) : `${service.address}?name=NAME&type=${reverse ? 'PTR' : options.type}`;
    }
    return preview(options);
  }, [online, nameProblem, service, options, reverse]);

  const toggle = (flag: FlagKey, on: boolean) => {
    setOptions({ flags: on ? [...options.flags, flag] : options.flags.filter((f) => f !== flag) });
  };

  const dig = async () => {
    setTouched(true);
    if (!ready) {
      return;
    }
    setRunning(true);
    setResult(null);
    if (online) {
      await digOnline();
    } else {
      await digLocal();
    }
    setRunning(false);
  };

  const digOnline = async () => {
    // Switches DNS-over-HTTPS can't honour are left out, as the form shows.
    const asked = { ...options, flags: options.flags.filter((f) => !LOCAL_ONLY_FLAGS.includes(f)) };
    const stop = new AbortController();
    stopOnline.current = stop;
    setStatus({ tone: 'neutral', text: `Asking ${service.label}…  ${requestUrl(service, asked)}` });
    const answer = await onlineLookup(service, asked, stop.signal);
    stopOnline.current = null;
    switch (answer.kind) {
      case 'answer': {
        const { records, summary } = readDnsJson(answer.json, asked);
        setResult({ records, raw: JSON.stringify(answer.json, null, 2), ran: answer.url, source: 'online' });
        setStatus({ tone: toneFor(summary.status), text: onlineSummary(summary, answer.ms, service.label) });
        break;
      }
      case 'cancelled':
        setStatus({ tone: 'warning', text: `Cancelled after ${answer.ms} ms.` });
        break;
      case 'timeout':
        setStatus({ tone: 'bad', text: `No answer from ${service.label} within ${asked.timeout} s.` });
        break;
      case 'failed':
        setStatus({ tone: 'bad', text: answer.reason });
        toast.error(answer.reason);
        break;
    }
  };

  const digLocal = async () => {
    const run = newRunId();
    localRun.current = run;
    setStatus({ tone: 'neutral', text: `Running…  ${display(commandArguments(options))}` });
    const answer = await localLookup(options, run);
    localRun.current = null;
    if (answer.ok) {
      setResult({ records: answer.records ?? [], raw: (answer.lines ?? []).join('\n'), ran: answer.command ?? '', source: 'local' });
      setStatus({ tone: answer.statusTone ?? 'neutral', text: answer.statusText ?? '' });
      return;
    }
    if (answer.digFound === false) {
      // dig went away since the page looked: say so, and fall back to Online dig.
      setLocal({ kind: 'no-dig', missingDig: answer.error ?? '' });
    }
    setStatus({ tone: 'bad', text: answer.error ?? 'Local dig failed.' });
  };

  const stop = () => {
    if (stopOnline.current) {
      stopOnline.current.abort();
    }
    if (localRun.current) {
      void stopLocal(localRun.current);   // stops dig itself; the lookup then answers "Cancelled"
    }
  };

  const copy = (text: string) => {
    // Browsers offer the clipboard only to pages served over https or from this computer.
    if (!navigator.clipboard) {
      toast.info(text);
      return;
    }
    navigator.clipboard.writeText(text).then(
      () => toast.success(online ? 'Copied the address.' : 'Copied the command.'),
      () => toast.warning("The browser wouldn't copy it."),
    );
  };

  const onEnter = (e: KeyboardEvent) => {
    if (e.key === 'Enter') {
      void dig();
    }
  };

  const localReason = local.kind === 'none' ? NO_ENDPOINT
    : local.kind === 'no-dig' ? local.missingDig
      : local.kind === 'checking' ? 'Looking for Local dig…' : null;

  const shown = result !== null && result.source === source ? result.ran : plan;

  return (
    <section className="screen dig-screen">
      <div className="dig-heading">
        <img src={icons.large('dns-dig')} width={32} height={32} alt="" />
        <div>
          <h2>DNS Dig</h2>
          <p className="muted">Look up DNS records with dig, and see exactly what runs.</p>
        </div>
      </div>

      <fieldset className="dig-source">
        <legend>Source</legend>
        <label>
          <input type="radio" name="dig-source" checked={online} onChange={() => update({ source: 'online' })} />
          Online dig
        </label>
        <label title={localReason ?? undefined}>
          <input type="radio" name="dig-source" checked={!online} disabled={local.kind !== 'ready'}
            onChange={() => update({ source: 'local' })} />
          Local dig
        </label>
        <span className="muted dig-source-note">
          {online
            ? `Online dig sends the name you look up to ${service.label} over HTTPS, from this browser.`
            : "Local dig runs this computer's dig, through the Master Studio that opened this page."}
        </span>
      </fieldset>
      {localReason !== null && local.kind !== 'checking' && (
        <p className={local.kind === 'no-dig' ? 'problem dig-local-reason' : 'muted dig-local-reason'}>{localReason}</p>
      )}

      <div className="form-row">
        <label className="dig-label" htmlFor="dig-name">Name</label>
        <input id="dig-name" className="dig-name" value={options.name} placeholder={reverse ? '8.8.8.8' : 'example.com'}
          aria-invalid={touched && nameProblem !== null}
          onChange={(e) => allowedName(e.target.value) && setOptions({ name: e.target.value })}
          onKeyDown={onEnter} />
        <label htmlFor="dig-type">Type</label>
        <select id="dig-type" value={reverse ? 'PTR' : options.type} disabled={reverse}
          onChange={(e) => setOptions({ type: e.target.value as RecordType })}>
          {TYPES.map((t) => <option key={t}>{t}</option>)}
        </select>
        <button type="button" className="default" onClick={() => void dig()} disabled={!ready}
          title={online ? `Ask ${service.label} (Enter)` : 'Run dig (Enter)'}>Dig</button>
        <button type="button" onClick={stop} disabled={!running}>Stop</button>
      </div>
      {touched && nameProblem !== null && options.name !== '' && <p className="problem dig-field-problem">{nameProblem}</p>}

      <div className="form-row">
        {online ? (
          <>
            <label className="dig-label" htmlFor="dig-service">Service</label>
            <select id="dig-service" value={service.id} onChange={(e) => update({ provider: e.target.value as DigPrefs['provider'] })}>
              {PROVIDERS.map((p) => <option key={p.id} value={p.id}>{p.label}</option>)}
            </select>
            <span className="muted">A DNS-over-HTTPS service always asks its own resolvers, so there's no server to choose.
              Local dig can ask any server.</span>
          </>
        ) : (
          <>
            <label className="dig-label" htmlFor="dig-server">Server</label>
            <input id="dig-server" className="dig-server" value={options.server} placeholder="system resolver"
              aria-invalid={serverProblem !== null}
              onChange={(e) => allowedServer(e.target.value) && setOptions({ server: e.target.value })}
              onKeyDown={onEnter} />
            <select className="dig-presets" aria-label="Choose a public DNS server" title="Choose a public DNS server" value=""
              onChange={(e) => setOptions({ server: e.target.value === '-' ? '' : e.target.value })}>
              <option value="" disabled>▾</option>
              {SERVERS.map(([label, address]) => <option key={label} value={address || '-'}>{label}</option>)}
            </select>
          </>
        )}
        <label htmlFor="dig-timeout">Timeout</label>
        <input id="dig-timeout" type="number" min={MIN_TIMEOUT} max={MAX_TIMEOUT} value={options.timeout} className="dig-timeout"
          onChange={(e) => {
            const seconds = Math.round(Number(e.target.value));
            if (seconds >= MIN_TIMEOUT && seconds <= MAX_TIMEOUT) {
              setOptions({ timeout: seconds });
            }
          }} />
        <span>s</span>
      </div>
      {serverProblem !== null && <p className="problem dig-field-problem">{serverProblem}</p>}

      <div className="dig-flags">
        {FLAGS.map((flag) => {
          const needsLocal = online && LOCAL_ONLY_FLAGS.includes(flag.key);
          const covered = flag.key === 'answer-only' && has(options, 'short');
          return (
            <Switch key={flag.key} label={flag.label} on={has(options, flag.key) && !needsLocal}
              disabled={needsLocal || covered}
              title={needsLocal ? `${flag.description}. Needs Local dig.` : flag.description}
              onChange={(on) => toggle(flag.key, on)} />
          );
        })}
      </div>
      {online && <p className="muted dig-flags-note">Trace, TCP and No recursion need Local dig: DNS-over-HTTPS can't do them.</p>}

      <p className={`dig-status tone-${status?.tone ?? 'neutral'}`} role="status">{status?.text ?? ' '}</p>

      <div className="dig-tabs" role="tablist">
        <button type="button" role="tab" aria-selected={tab === 'answers'} onClick={() => setTab('answers')}>Answers</button>
        <button type="button" role="tab" aria-selected={tab === 'raw'} onClick={() => setTab('raw')}>Raw output</button>
      </div>
      <div className="dig-results panel" role="tabpanel">
        {tab === 'answers' ? (
          <table className="dig-answers" aria-label="Answers">
            <thead><tr><th>Section</th><th>Name</th><th>TTL</th><th>Class</th><th>Type</th><th>Data</th></tr></thead>
            <tbody>
              {(result?.records ?? []).map((r, i) => (
                <tr key={i}>
                  <td>{r.section}</td><td>{r.name}</td><td>{r.ttl ?? ''}</td><td>{r.dnsClass ?? ''}</td><td>{r.type}</td><td>{r.data}</td>
                </tr>
              ))}
            </tbody>
          </table>
        ) : (
          <pre className="dig-raw" aria-label="Raw output">{result?.raw ?? ''}</pre>
        )}
      </div>

      <details className="dig-hood" open>
        <summary>Under the hood</summary>
        <p className="muted">{online ? 'The online request, sent by this browser:' : 'The dig command, run on this computer:'}</p>
        <div className="dig-command">
          <code aria-label={online ? 'Online request' : 'dig command'}>{shown}</code>
          <button type="button" onClick={() => copy(shown)}>Copy</button>
        </div>
      </details>
    </section>
  );
}
