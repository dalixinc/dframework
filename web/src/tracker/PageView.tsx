// One Tracker Three screen in the browser, drawn from the page the server describes, as the Swing PageView and the
// JavaFX FxPageView draw it on the desktop: its title and intro, a header, tabs of sections (one or two columns) and
// tables, buttons, and a message line. The page's rules all live on the server, in the desktop's own page classes:
// this sends what was typed, and draws what comes back.
//
// As on the desktop: a choice or a tick box tells the page at once; text tells it when you leave the field; a
// table's row tells it when chosen, and a double-click or Enter presses the table's button; a button's question is
// asked first; a password is sent, never shown back, and forgotten after a button is pressed.

import { useCallback, useEffect, useMemo, useRef, useState, type KeyboardEvent, type ReactNode } from 'react';
import type { FieldInfo, PageInfo, SectionInfo, TableInfo, TrackerApi, Verb } from './api';

export interface PageViewProps {
  api: TrackerApi;
  /** The screen's key, such as my-calls, or login. */
  screen: string;
  /** Sent with each request, such as the login's last name. */
  extra?: Record<string, unknown>;
  /** Another screen's request to pass on, once the page is open; a new object each time. */
  request?: Record<string, unknown> | null;
  onRequestDone?: () => void;
  /** Told about each answer: going elsewhere, a report, logging in. */
  onAnswer?: (page: PageInfo) => void;
}

type Value = string | number | boolean;

export function PageView({ api, screen, extra, request, onRequestDone, onAnswer }: PageViewProps) {
  const [page, setPage] = useState<PageInfo | null>(null);
  const pageRef = useRef<PageInfo | null>(null);
  // Counts the buttons pressed, so the password boxes are drawn empty again after each.
  const [round, setRound] = useState(0);
  const [problem, setProblem] = useState('');
  const [busy, setBusy] = useState(false);
  const [tab, setTab] = useState(0);
  // What's been typed and not yet sent, and passwords, which stay until a button is pressed.
  const [edits, setEdits] = useState<Record<string, Value>>({});
  const editsRef = useRef<Record<string, Value>>({});
  const passwords = useRef<Record<string, string>>({});
  const queue = useRef<Promise<unknown>>(Promise.resolve());
  const answer = useRef(onAnswer);
  answer.current = onAnswer;
  const extraRef = useRef(extra);
  extraRef.current = extra;

  const edit = (key: string, value: Value) => {
    editsRef.current = { ...editsRef.current, [key]: value };
    setEdits(editsRef.current);
  };

  /** Sends one step, after any before it, as the desktop runs one at a time. */
  const send = useCallback((verb: Verb, body: Record<string, unknown> = {}) => {
    const step = queue.current.then(async () => {
      const values = { ...editsRef.current, ...passwords.current, ...(body.values as Record<string, Value> ?? {}) };
      const sentEdits = editsRef.current;
      setBusy(true);
      try {
        const next = await api.page(screen, verb, { ...extraRef.current, ...body, values });
        // Keep what was typed while this was on its way.
        const left: Record<string, Value> = {};
        for (const [key, value] of Object.entries(editsRef.current)) {
          if (sentEdits[key] !== value) {
            left[key] = value;
          }
        }
        editsRef.current = left;
        setEdits(left);
        if (verb === 'action') {
          passwords.current = {};
          setRound((n) => n + 1);
        }
        setProblem('');
        pageRef.current = next;
        setPage(next);
        answer.current?.(next);
        return next;
      } catch (e) {
        setProblem((e as Error).message);
        return null;
      } finally {
        setBusy(false);
      }
    });
    queue.current = step.catch(() => null);
    return step;
  }, [api, screen]);

  useEffect(() => {
    void send('open');
  }, [send]);

  useEffect(() => {
    if (request) {
      void send('request', { request }).then(() => onRequestDone?.());
    }
    // onRequestDone changes with every render of the parent; the request is what matters.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [request, send]);

  if (!page) {
    return <section className="screen tracker-page" aria-busy="true">
      {problem ? <p className="problem" role="alert">{problem}</p> : <p className="muted">Opening…</p>}
    </section>;
  }

  const locked = new Set(page.locked);
  const shown = (key: string): Value => key in edits ? edits[key] : page.values[key] ?? '';

  /** Presses a button once what's on its way has been answered, so a row chosen just before counts. */
  const press = async (key: string) => {
    await queue.current;
    const action = pageRef.current?.actions.find((a) => a.key === key);
    if (!action || action.disabled) {
      return;
    }
    if (action.confirm && !window.confirm(action.confirm)) {
      return;
    }
    await send('action', { key });
  };

  const field = (f: FieldInfo): ReactNode => {
    if (!f.label && f.kind === 'shown') {
      return <div key={f.key} className="tracker-space" />;
    }
    const id = `${screen}-${f.key}`;
    const wrong = page.wrong[f.key];
    const isLocked = locked.has(f.key);
    const common = {
      id,
      name: f.key,
      'aria-invalid': wrong ? true : undefined,
      title: wrong ?? (f.hint || undefined),
      className: wrong ? 'wrong' : undefined,
    };
    let input: ReactNode;
    switch (f.kind) {
      case 'check':
        return (
          <label key={f.key} className="tracker-check">
            <input type="checkbox" {...common} checked={shown(f.key) === true} disabled={isLocked}
              onChange={(e) => void send('change', { key: f.key, values: { [f.key]: e.target.checked } })} />
            {f.label}
          </label>
        );
      case 'choice':
        input = (
          <select {...common} value={String(shown(f.key))} disabled={isLocked}
            onChange={(e) => void send('change', { key: f.key, values: { [f.key]: Number(e.target.value) } })}>
            {(f.choices ?? []).map((c) => <option key={c.id} value={c.id}>{c.text}</option>)}
          </select>
        );
        break;
      case 'long-text':
        input = (
          <textarea {...common} rows={4} value={String(shown(f.key))} readOnly={isLocked}
            onChange={(e) => edit(f.key, e.target.value)}
            onBlur={() => !isLocked && void send('change', { key: f.key })} />
        );
        break;
      case 'password':
        input = (
          <input type="password" {...common} autoComplete={f.key === 'password' ? 'current-password' : 'new-password'}
            key={`${f.key}-${round}`} placeholder={f.hint} disabled={isLocked} defaultValue=""
            onChange={(e) => { passwords.current = { ...passwords.current, [f.key]: e.target.value }; }}
            onKeyDown={(e) => enterPresses(e, page.actions.find((a) => a.style === 'primary')?.key)} />
        );
        break;
      default:
        input = (
          <input type="text" {...common} value={String(shown(f.key))} placeholder={f.hint}
            readOnly={isLocked || f.kind === 'shown'} tabIndex={f.kind === 'shown' ? -1 : undefined}
            className={[common.className, f.kind === 'shown' ? 'shown' : ''].filter(Boolean).join(' ') || undefined}
            onChange={(e) => edit(f.key, e.target.value)}
            onBlur={() => f.kind !== 'shown' && !isLocked && void send('change', { key: f.key })}
            onKeyDown={(e) => enterPresses(e, page.actions.find((a) => a.style === 'primary')?.key)} />
        );
    }
    return (
      <div key={f.key} className="tracker-field">
        <label htmlFor={id}>{f.label}{f.mandatory && <span className="tracker-needed" aria-label="needed"> *</span>}</label>
        {input}
        {wrong && <span className="tracker-wrong">{wrong}</span>}
      </div>
    );
  };

  /** Enter in a one-line field presses the page's main button, as a desktop dialog's default button. */
  function enterPresses(e: KeyboardEvent<HTMLInputElement>, key: string | undefined) {
    if (e.key === 'Enter' && key) {
      e.preventDefault();
      const target = e.currentTarget;
      if (target.type === 'password') {
        passwords.current = { ...passwords.current, [target.name]: target.value };
        void press(key);   // the desktop tells a page nothing when a password is typed
        return;
      }
      void send('change', { key: target.name }).then(() => press(key));
    }
  }

  const sections = (list: SectionInfo[]) => list.map((s, i) => (
    <fieldset key={`${s.title}-${i}`} className={s.columns === 2 ? 'tracker-section two' : 'tracker-section'}>
      {s.title && <legend>{s.title}</legend>}
      {s.fields.map(field)}
    </fieldset>
  ));

  const current = page.tabs[Math.min(tab, page.tabs.length - 1)];
  const showTabs = page.tabs.length > 1 || (page.tabs[0]?.title ?? '') !== '';

  return (
    <section className="screen tracker-page" aria-busy={busy}>
      <h1 className="tracker-title">{page.title}</h1>
      {page.intro && <p className="tracker-intro">{page.intro}</p>}
      {page.header.length > 0 && <div className="tracker-header">{sections(page.header)}</div>}
      {showTabs && (
        <div className="tracker-tabs" role="tablist">
          {page.tabs.map((t, i) => (
            <button key={t.title} type="button" role="tab" aria-selected={i === tab} onClick={() => setTab(i)}>
              {t.title}
            </button>
          ))}
        </div>
      )}
      {current && (
        <div role={showTabs ? 'tabpanel' : undefined}>
          {sections(current.sections)}
          {current.tables.map((t) => (
            <TableView key={t.key} table={t} onChoose={(id) => void send('change', { key: t.key, values: { [t.key]: id } })}
              onOpen={() => t.opens && void press(t.opens)} />
          ))}
        </div>
      )}
      <div className="tracker-actions">
        {page.actions.map((a) => (
          <button key={a.key} type="button" className={a.style === 'primary' ? 'primary' : a.style === 'danger' ? 'danger' : undefined}
            disabled={a.disabled || busy} onClick={() => void press(a.key)}>
            {a.label}
          </button>
        ))}
      </div>
      <p className={`tracker-message ${page.message ? `tone-${page.message.tone}` : ''}`} role="status" aria-live="polite">
        {problem || page.message?.text || ''}
      </p>
    </section>
  );
}

/** A table: a search box, columns that sort when their heading is clicked, and a row to choose, as DTablePanel. */
function TableView({ table, onChoose, onOpen }: { table: TableInfo; onChoose: (id: number) => void; onOpen: () => void }) {
  const [search, setSearch] = useState('');
  const [sort, setSort] = useState<{ key: string; up: boolean } | null>(null);
  const rows = useMemo(() => {
    const words = search.trim().toLowerCase();
    const found = words ? table.rows.filter((row) => Object.values(row.cells).some((cell) => cell.toLowerCase().includes(words)))
      : table.rows;
    if (!sort) {
      return found;
    }
    return [...found].sort((a, b) => {
      const x = a.order[sort.key] ?? null;
      const y = b.order[sort.key] ?? null;
      if (x === null || y === null) {
        return x === y ? 0 : x === null ? 1 : -1;   // blanks last, either way
      }
      const by = typeof x === 'number' && typeof y === 'number' ? x - y : String(x).localeCompare(String(y));
      return sort.up ? by : -by;
    });
  }, [table.rows, search, sort]);

  const onKey = (e: KeyboardEvent<HTMLTableElement>) => {
    const at = rows.findIndex((row) => row.id === table.chosen);
    if (e.key === 'ArrowDown' || e.key === 'ArrowUp') {
      const next = rows[Math.max(0, Math.min(rows.length - 1, at + (e.key === 'ArrowDown' ? 1 : -1)))];
      if (next && next.id !== table.chosen) {
        onChoose(next.id);
      }
      e.preventDefault();
    } else if (e.key === 'Enter' && table.opens && at >= 0) {
      onOpen();
      e.preventDefault();
    }
  };

  return (
    <div className="tracker-table">
      <div className="tracker-table-top">
        {table.title && <h2>{table.title}</h2>}
        <input type="search" placeholder="Search" aria-label={`Search ${table.title || 'the table'}`} value={search}
          onChange={(e) => setSearch(e.target.value)} />
      </div>
      <div className="tracker-table-scroll">
        <table tabIndex={0} onKeyDown={onKey} aria-label={table.title || 'Table'}>
          <thead>
            <tr>
              {table.columns.map((c) => (
                <th key={c.key} style={c.width ? { minWidth: c.width } : undefined}
                  aria-sort={sort?.key === c.key ? (sort.up ? 'ascending' : 'descending') : undefined}>
                  <button type="button" onClick={() => setSort((was) => ({ key: c.key, up: was?.key === c.key ? !was.up : true }))}>
                    {c.title}{sort?.key === c.key ? (sort.up ? ' ▲' : ' ▼') : ''}
                  </button>
                </th>
              ))}
            </tr>
          </thead>
          <tbody>
            {rows.map((row) => (
              <tr key={row.id} aria-selected={row.id === table.chosen}
                className={row.id === table.chosen ? 'chosen' : undefined}
                style={{ color: row.colour || undefined, fontWeight: row.bold ? 600 : undefined }}
                onClick={() => row.id !== table.chosen && onChoose(row.id)}
                onDoubleClick={() => table.opens && onOpen()}>
                {table.columns.map((c) => <td key={c.key}>{row.cells[c.key]}</td>)}
              </tr>
            ))}
          </tbody>
        </table>
        {rows.length === 0 && <p className="muted tracker-empty">{search ? 'Nothing matches the search.' : table.empty}</p>}
      </div>
    </div>
  );
}
