// DVisualiser in a browser: the desktop's one screen. The equations, their letters and the ranges are on the left, and
// their graph is on the right. The server works it out again at each key, and this draws the answer.

import { useCallback, useEffect, useLayoutEffect, useRef, useState, type KeyboardEvent } from 'react';
import { flatUrl } from '../core/icons';
import { loadPrefs, savePrefs, type Prefs } from '../core/prefs';
import { Switch } from '../shell/Switch';
import type { Answer, Axis, Ends, GraphApi, Info } from './api';
import { drawGraph, press } from './drawing';

const PREFS_KEY = 'dvisualiser';
const FIRST = 'y = x^2';
const AUTO: Ends = { from: '', to: '' };
/** The icons are at the top of the site, a folder up from this page. */
const UP = '../';

interface Row { id: number; text: string; shown: boolean }

export function DVisualiserApp({ api }: { api: GraphApi }) {
  const [prefs, setPrefs] = useState<Prefs>(() => loadPrefs(undefined, PREFS_KEY));
  const dark = prefs.theme === 'dark';
  const [rows, setRows] = useState<Row[]>([{ id: 1, text: FIRST, shown: true }]);
  const [letters, setLetters] = useState<Record<string, string>>({});
  const [x, setX] = useState(AUTO);
  const [y, setY] = useState(AUTO);
  /** The last answer, and which rows it was about. */
  const [drawn, setDrawn] = useState<{ answer: Answer; ids: number[] } | null>(null);
  const [problem, setProblem] = useState('');
  const [info, setInfo] = useState<Info | null>(null);
  const [about, setAbout] = useState(false);
  /** Each row's colour, once the server has given it one. */
  const colours = useRef(new Map<number, number>());
  const nextId = useRef(2);

  useEffect(() => {
    document.documentElement.dataset.theme = prefs.theme;
  }, [prefs.theme]);

  useEffect(() => {
    api.info().then(setInfo, () => { /* the graph says so too */ });
  }, [api]);

  useEffect(() => {
    const going = new AbortController();
    const ids = rows.map((row) => row.id);
    api.graph({
      equations: rows.map(({ id, text, shown }) => ({ text, shown, colour: colours.current.get(id) })), letters, x, y,
    }, going.signal).then((answer) => {
      if (!going.signal.aborted) {
        ids.forEach((id, i) => colours.current.set(id, answer.equations[i].colour));
        setDrawn({ answer, ids });
        setProblem('');
      }
    }, (e: Error) => {
      if (!going.signal.aborted) {
        setProblem(e.message);
      }
    });
    return () => going.abort();   // something newer is typed
  }, [api, rows, letters, x, y]);

  const change = (id: number, to: Partial<Row>) => setRows((was) => was.map((r) => r.id === id ? { ...r, ...to } : r));
  const add = () => {
    const id = nextId.current++;
    setRows((was) => [...was, { id, text: '', shown: true }]);
  };
  const remove = (id: number) => {
    colours.current.delete(id);
    setRows((was) => was.filter((r) => r.id !== id));
  };

  const answer = drawn?.answer;
  const tool = (icon: string, label: string, run: () => void) => (
    <button type="button" className="graph-tool" title={label} aria-label={label} onClick={run}>
      <img src={UP + flatUrl(icon, dark)} width={16} height={16} alt="" />
    </button>
  );

  return (
    <div className="app graph-app">
      <header className="app-header">
        <img src={UP + flatUrl('processes', dark)} width={20} height={20} alt="" />
        <span className="app-name">DVisualiser</span>
        <div className="header-choices">
          <Switch label="Dark" on={dark} onChange={(on) => {
            const now: Prefs = { ...prefs, theme: on ? 'dark' : 'light' };
            setPrefs(now);
            savePrefs(now, undefined, PREFS_KEY);
          }} />
          <button type="button" onClick={() => setAbout(true)}>About DVisualiser</button>
        </div>
      </header>

      <main className="graph-desk">
        <div className="graph-left">
          <h2><span>Equations</span>{tool('add', 'Add an equation (Enter, in an equation)', add)}</h2>
          {rows.map((row) => {
            const at = drawn?.ids.indexOf(row.id) ?? -1;
            const said = at >= 0 ? answer!.equations[at] : undefined;
            return (
              <div key={row.id} className="graph-row">
                <input type="checkbox" checked={row.shown} title="Show it on the graph" aria-label="Show it on the graph"
                  onChange={(e) => change(row.id, { shown: e.target.checked })} />
                <span className="graph-swatch" style={{ background: said && (dark ? said.dark : said.light) }} />
                <input type="text" value={row.text} aria-label="Equation" aria-invalid={!!said?.problem} spellCheck={false}
                  autoCapitalize="off" autoComplete="off" autoFocus={row.id > 1} placeholder="such as y = 2x + 1"
                  onChange={(e) => change(row.id, { text: e.target.value })}
                  onKeyDown={(e) => e.key === 'Enter' && add()} />
                {tool('delete', 'Remove this equation', () => remove(row.id))}
                <Problem text={said?.problem} />
              </div>
            );
          })}

          {!!answer?.letters.length && <h2>Values</h2>}
          {answer?.letters.map(({ name, problem: wrong }) => (
            <label key={name} className="graph-letter">
              <span>{name} =</span>
              <input type="text" value={letters[name] ?? '1'} aria-label={`Value of ${name}`} aria-invalid={!!wrong}
                onChange={(e) => setLetters((was) => ({ ...was, [name]: e.target.value }))} />
              <Problem text={wrong} />
            </label>
          ))}

          <RangeRow name="x" ends={x} axis={answer?.x} onChange={setX} />
          <RangeRow name="y" ends={y} axis={answer?.y} onChange={setY} />
          <p className="muted">Leave both ends empty for a range that shows the curves.</p>
        </div>

        <div className="graph-right">
          <Problem text={problem} />
          <ul className="graph-legend" aria-label="Legend">
            {answer?.curves.map((curve, i) => (
              <li key={i}><i style={{ background: dark ? curve.dark : curve.light }} />{curve.text}</li>
            ))}
          </ul>
          {answer && <Picture answer={answer} dark={dark} />}
        </div>
      </main>

      {about && (
        <div className="graph-veil" onKeyDown={(e) => e.key === 'Escape' && setAbout(false)}>
          <div className="graph-window" role="dialog" aria-modal="true" aria-label="About DVisualiser">
            <img src={api.logoUrl} width={300} alt="Image 7 Synthetics" />
            <p>{info?.about ?? 'Built by Image 7 Synthetics.'}</p>
            <button type="button" autoFocus onClick={() => setAbout(false)}>OK</button>
          </div>
        </div>
      )}
    </div>
  );
}

function Problem({ text }: { text: string | undefined }) {
  return text ? <p className="graph-problem problem" role="alert">{text}</p> : null;
}

/** An axis's range: a number box for each end. Its arrows move by the graph's own round step. */
function RangeRow({ name, ends, axis, onChange }: {
  name: string; ends: Ends; axis: Axis | undefined; onChange: (ends: Ends) => void;
}) {
  // A number box says it's empty when what's in it isn't a number, so that has to be asked for.
  const [bad, setBad] = useState({ from: false, to: false });

  const box = (end: 'from' | 'to') => {
    const low = end === 'from';
    const arrow = (up: boolean) => axis && onChange(press(ends, low, up, axis));
    return (
      <input type="number" step={axis?.step ?? 1} value={ends[end]} placeholder="auto"
        aria-label={`${low ? 'Lowest' : 'Highest'} ${name}`} aria-invalid={bad[end] || !!axis?.problem}
        onChange={() => { /* onInput hears more: a lone minus sign isn't a change to React */ }}
        onInput={(e) => {
          const value = e.currentTarget.value;
          setBad({ ...bad, [end]: e.currentTarget.validity.badInput });
          if (typedIt(e.nativeEvent) || value === '') {
            onChange({ ...ends, [end]: value });
          } else {
            arrow(Number(value) > Number(ends[end]));
          }
        }}
        onKeyDown={(e: KeyboardEvent) => {
          if (e.key === 'ArrowUp' || e.key === 'ArrowDown') {
            e.preventDefault();
            arrow(e.key === 'ArrowUp');
          }
        }} />
    );
  };
  return (
    <section aria-label={`Range of ${name}`}>
      <h2>Range of {name}</h2>
      <div className="graph-range">
        <label>From {box('from')}</label>
        <label>to {box('to')}</label>
      </div>
      <Problem text={bad.from || bad.to ? 'Type a number, such as -5 or 2.5.' : axis?.problem} />
    </section>
  );
}

/** Whether an input event came from typing, pasting or deleting, rather than from a number box's own arrows. */
function typedIt(event: Event): boolean {
  const kind = (event as InputEvent).inputType ?? '';
  return /^(insert(?!ReplacementText)|delete|history)/.test(kind);
}

/** The graph, on a canvas the size of the space it's given. */
function Picture({ answer, dark }: { answer: Answer; dark: boolean }) {
  const holder = useRef<HTMLDivElement>(null);
  const canvas = useRef<HTMLCanvasElement>(null);

  const draw = useCallback(() => {
    const paper = canvas.current!;
    const { clientWidth: width, clientHeight: height } = holder.current!;
    const sharp = window.devicePixelRatio || 1;
    paper.width = Math.round(width * sharp);
    paper.height = Math.round(height * sharp);
    const g = paper.getContext('2d');
    if (!g) {
      return;
    }
    g.scale(sharp, sharp);
    const style = getComputedStyle(paper);
    drawGraph(g, answer, width, height, {
      text: style.color, muted: style.getPropertyValue('--muted').trim(), grid: style.getPropertyValue('--graph-grid').trim(),
      paper: style.getPropertyValue('--field').trim(),
      font: `12px ${style.fontFamily}`, dark,
    });
  }, [answer, dark]);

  useLayoutEffect(() => {
    draw();
    if (typeof ResizeObserver === 'undefined') {
      return;
    }
    const watch = new ResizeObserver(draw);
    watch.observe(holder.current!);
    return () => watch.disconnect();
  }, [draw]);

  return (
    <div ref={holder} className="graph-picture">
      <canvas ref={canvas} role="img"
        aria-label={`Graph of ${answer.curves.map((c) => c.text).join(', ') || 'nothing yet'}`} />
    </div>
  );
}
