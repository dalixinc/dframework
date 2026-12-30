// DVerba's screen: the files, the formatting, a tab for each document, and its pages. Each thing that's done goes to the
// server in turn. Keys that are typed while an answer is on its way go together in the next request, so typing doesn't wait.

import { useCallback, useEffect, useMemo, useRef, useState, type ReactNode } from 'react';
import { flatUrl } from '../core/icons';
import { download } from '../export/export';
import type { Action, Button, Info, Kind, OfficeApi, PageDrawn, State } from './api';
import { Ask, LinkDialog, NameDialog, PageDialog } from './Dialogs';
import { canChoose, write, type Handle } from '../core/saving';
import { bare, chooseToOpen, chooseWhereToSave, ENDINGS, kindOf } from './files';
import { css, Pages, Stock } from './Pages';
import { printPdf } from './printing';

/** The icons are at the top of the site, a folder up from this page. */
const UP = '../';
const MAC = navigator.platform.startsWith('Mac');
const ZOOMS = [50, 75, 100, 125, 150, 200, 300];
const PICTURE = /\.(png|jpe?g|jfif|gif|bmp)$/i;
const EFFECTS = ['BOLD', 'ITALIC', 'UNDERLINE', 'STRIKE'];
const ALIGNS = ['LEFT', 'CENTRE', 'RIGHT', 'JUSTIFIED'];

/** An open document: what the server last said, and the pages that have come so far. */
interface Tab { id: string; state: State; pages: Map<number, PageDrawn> }

export const Glyph = ({ path }: { path: string }) => <svg viewBox="0 0 20 20" width={18} height={18} aria-hidden="true"><path d={path} /></svg>;
export const keysOf = (keys: string) => keys ? ` (${keys.replace('Shortcut', MAC ? 'Cmd' : 'Ctrl')})` : '';

/** Whether a key is the one that a button names, such as Shortcut+Shift+L. */
export function pressed(keys: string, e: { key: string; code: string; ctrlKey: boolean; metaKey: boolean; shiftKey: boolean; altKey: boolean }, mac = MAC) {
  const parts = keys.split('+');
  const name = parts.pop()!;
  const main = mac ? e.metaKey : e.ctrlKey;
  return parts.includes('Shortcut') === main && parts.includes('Shift') === e.shiftKey && parts.includes('Alt') === e.altKey
    && (e.key.toUpperCase() === name || e.code === `Key${name}` || e.code === `Digit${name}`);
}

/** Asks about what isn't saved, and answers whether the page can be left. */
export interface Leaving { current: (() => Promise<boolean>) | null }

export function Verba({ api, info, dark, active, leaving, onShow }: {
  api: OfficeApi; info: Info; dark: boolean; active: boolean; leaving: Leaving;
  /** Brings DVerba to the front, as it has something to ask. */
  onShow: () => void;
}) {
  const [tabs, setTabs] = useState<Tab[]>([]);
  const [shownId, setShownId] = useState('');
  const [fonts, setFonts] = useState<string[]>([]);
  const [zoom, setZoom] = useState(0);
  const [percent, setPercent] = useState(100);
  const [note, setNote] = useState('');
  const [arrivals, setArrivals] = useState(0);
  const [finding, setFinding] = useState(false);
  const [finder, setFinder] = useState({ words: '', with: '', matchCase: false, wholeWords: false });
  const [size, setSize] = useState<string | null>(null);
  const [menu, setMenu] = useState('');
  const [dialog, setDialog] = useState<ReactNode>(null);

  const latest = useRef<Tab[]>([]);
  const shown = useRef('');
  const made = useRef(0);
  const handles = useRef(new Map<string, Handle>());
  const showing = useRef({ first: 0, last: 1 });
  const queue = useRef<Promise<unknown>>(Promise.resolve());
  /** What's to be done, and to which document, that no request has taken yet. */
  const waiting = useRef<{ id: string; actions: Action[] } | null>(null);
  const root = useRef<HTMLDivElement>(null);

  const stock = useMemo(() => new Stock(api.fontUrl, api.pictureUrl), [api]);
  useEffect(() => {
    stock.arrived = () => setArrivals((n) => n + 1);
  }, [stock]);

  const change = useCallback((now: Tab[]) => {
    latest.current = now;
    setTabs(now);
  }, []);
  const choose = useCallback((id: string) => {
    shown.current = id;
    setShownId(id);
    setNote('');
  }, []);
  const toPage = () => root.current?.querySelector<HTMLElement>('.verba-keys')?.focus({ preventScroll: true });

  const ask = useCallback((title: string, words: string, ...answers: string[]) => new Promise<string>((done) => {
    setDialog(<Ask title={title} words={words} answers={answers} onAnswer={(answer) => {
      setDialog(null);
      toPage();
      done(answer);
    }} />);
  }), []);
  const say = useCallback((title: string, words: string) => ask(title, words, 'OK'), [ask]);

  /** Takes an answer in: the pages that came with it go beside those that came before. */
  const take = useCallback((state: State) => {
    stock.need(state.fonts);
    const old = latest.current.find((tab) => tab.id === state.id);
    const pages = new Map([...old?.pages ?? []].filter(([n]) => n < state.pages && Math.abs(n - state.caret.page) + Math.abs(n - showing.current.first) < 60));
    state.drawn.forEach((page) => pages.set(page.n, page));
    const tab = { id: state.id, state, pages };
    change(old ? latest.current.map((each) => each === old ? tab : each) : [...latest.current, tab]);
    if (state.note) {
      setNote(state.note);
    }
    if (state.full) {
      void say("There Isn't Room", state.full);
    }
  }, [change, say, stock]);

  /** Does this once everything before it is done. Resolves to its answer, or null if it couldn't be done. */
  const inTurn = useCallback(<T,>(work: () => Promise<T>, title = ''): Promise<T | null> => {
    const turn = queue.current.then(async () => {
      try {
        return await work();
      } catch (e) {
        const why = (e as Error).message;
        if (title) {
          void say(title, why);
        } else {
          setNote(why);
        }
        return null;
      }
    });
    queue.current = turn;
    return turn;
  }, [say]);

  const send = useCallback((...actions: Action[]) => {
    const id = shown.current;
    if (!id) {
      return;
    }
    if (waiting.current?.id === id) {
      const all = waiting.current.actions;
      for (const action of actions) {
        // Only the last place matters while the pointer is dragged.
        if (action.do === 'click' && action.extend && all.at(-1)?.do === 'click' && all.at(-1)?.extend) {
          all.pop();
        }
        all.push(action);
      }
      return;
    }
    if (actions.length && actions[0].do !== 'move' && actions[0].do !== 'click') {
      setNote('');
    }
    const now = { id, actions: [...actions] };
    waiting.current = now;
    void inTurn(async () => {
      // Another tab may have been chosen since, and have its own waiting. These still go to the one they were for.
      if (waiting.current === now) {
        waiting.current = null;
      }
      const tab = latest.current.find((each) => each.id === id);
      if (tab) {
        take(await api.act(id, now.actions, { ...showing.current, have: Object.fromEntries([...tab.pages].map(([n, page]) => [n, page.key])) }));
      }
    });
  }, [api, inTurn, take]);

  const onShowing = useCallback((first: number, last: number) => {
    showing.current = { first, last };
    const tab = latest.current.find((each) => each.id === shown.current);
    if (tab) {
      send();   // also for what's selected on them
    }
  }, [send]);

  const startNew = useCallback(async () => {
    made.current++;
    const state = await inTurn(() => api.start(made.current === 1 ? 'Untitled' : `Untitled ${made.current}`), "Can't Start a Document");
    if (state) {
      take(state);
      choose(state.id);
    }
  }, [api, choose, inTurn, take]);

  const begun = useRef(false);
  useEffect(() => {
    if (!begun.current) {   // once, though React's strict mode comes here twice
      begun.current = true;
      void startNew();
      api.fonts().then(setFonts, () => { /* a font can still be typed by the server's own default */ });
    }
    const here = setInterval(() => latest.current.forEach((tab) => api.here(tab.id).catch(() => { /* said when something is done */ })), 60_000);
    const leave = () => latest.current.forEach((tab) => api.close(tab.id));
    const back = (e: PageTransitionEvent) => e.persisted && location.reload();
    const unsaved = (e: BeforeUnloadEvent) => latest.current.some((tab) => tab.state.unsaved) && e.preventDefault();
    window.addEventListener('pagehide', leave);
    window.addEventListener('pageshow', back);
    window.addEventListener('beforeunload', unsaved);
    return () => {
      clearInterval(here);
      window.removeEventListener('pagehide', leave);
      window.removeEventListener('pageshow', back);
      window.removeEventListener('beforeunload', unsaved);
    };
  }, [api, startNew]);

  const tab = tabs.find((each) => each.id === shownId);
  const state = tab?.state;
  useEffect(() => {
    if (state && active) {
      document.title = `${state.unsaved ? '• ' : ''}${state.name} - DVerba`;
    }
  }, [active, state]);
  useEffect(() => {
    if (active) {
      toPage();
    }
  }, [active]);

  // ---- files -------------------------------------------------------------------------------

  const load = async (file: File, handle: Handle | null) => {
    const opened = await inTurn(() => api.open(file.name, file), `Can't Open ${file.name}`);
    if (!opened) {
      return;
    }
    // A blank one that was never touched makes way.
    const blank = latest.current.find((each) => each.id === shown.current && !each.state.named && !each.state.unsaved);
    take(opened);
    if (handle) {
      handles.current.set(opened.id, handle);
    }
    choose(opened.id);
    if (blank) {
      api.close(blank.id);
      change(latest.current.filter((each) => each.id !== blank.id));
    }
    if (opened.cantKeep) {
      await say(`Some of ${file.name} Can't Be Kept`, opened.cantKeep);
    }
  };

  const insert = async (file: Blob) => {
    const id = shown.current;
    const now = await inTurn(() => api.picture(id, file), "Can't Insert That Picture");
    if (now) {
      take(now);
    }
  };

  const open = async (pictures: boolean) => {
    try {
      const chosen = await chooseToOpen(pictures ? 'pictures' : 'documents');
      if (chosen) {
        await (pictures ? insert(chosen.file) : load(chosen.file, chosen.handle));
      }
    } catch (e) {
      await say("Can't Open It", (e as Error).message);
    }
  };

  /** Saves the document that shows, and says whether it's saved now. */
  const save = async (asNew: boolean, wanted?: Kind): Promise<boolean> => {
    await queue.current;
    const now = latest.current.find((each) => each.id === shown.current)?.state;
    if (!now) {
      return false;
    }
    const { id } = now;
    let target = asNew ? null : handles.current.get(id) ?? null;
    let name = target?.name ?? now.name;
    if (!target && (canChoose() || asNew || !now.named)) {
      const typed = await new Promise<string | null>((done) => {
        setDialog(<NameDialog name={name} kind={wanted ?? now.kind} kinds={['RICH', 'TEXT']} onDone={(chosen) => {
          setDialog(null);
          toPage();
          done(chosen);
        }} />);
      });
      if (!typed) {
        return false;
      }
      name = typed;
    }
    const kind = kindOf(name);
    const questions = await inTurn(() => api.questions(id, kind, !asNew && now.named), "Can't Save");
    if (!questions) {
      return false;
    }
    for (const each of questions) {
      const answer = await ask(each.title, each.words, each.yes, ...(each.other ? [each.other] : []), 'Cancel');
      if (answer === each.other && each.other) {
        return save(true, each.id === 'words' ? 'RICH' : undefined);
      }
      if (answer !== each.yes) {
        return false;
      }
    }
    const data = await inTurn(() => api.file(id, kind), "Can't Save");
    if (!data) {
      return false;
    }
    if (!target && canChoose()) {   // last, as choosing a file empties it
      try {
        target = await chooseWhereToSave(name, kind, async () => await ask('Ready to Save', `${name} is ready.`, 'Choose Where…', 'Cancel') === 'Choose Where…');
      } catch (e) {
        await say("Can't Save", (e as Error).message);
      }
      if (!target) {
        return false;
      }
      name = target.name;
      if (kindOf(name) !== kind) {
        await say("Can't Save", `The name has to end in ${ENDINGS[kind]}, and ${name} doesn't. Nothing was saved.`);
        return false;
      }
    }
    const saved = await inTurn(async () => {
      if (target) {
        await write(target, data);
      } else {
        download(name, data);
      }
      return api.saved(id, name);
    }, "Can't Save");
    if (saved) {
      if (target) {
        handles.current.set(id, target);
      } else {
        handles.current.delete(id);
      }
      take(saved);
      setNote(`Saved ${name}.`);
    }
    return saved !== null && !saved.unsaved;
  };

  const savePdf = async () => {
    if (state) {
      const made = await inTurn(() => api.pdf(state.id), "Can't Save as PDF");
      if (made) {
        download(`${bare(state.name)}.pdf`, made.file);
        setNote(`Saved ${bare(state.name)}.pdf. ${made.notes}`);
      }
    }
  };

  /** The pages are printed from the PDF, so that they come out as they show here. */
  const print = async () => {
    if (!state) {
      return;
    }
    const made = await inTurn(() => api.pdf(state.id), "Can't Print");
    if (made) {
      printPdf(made.file);
    }
  };

  /** Whether a document can go: it's saved, or it doesn't need to be. */
  const mayClose = async (id: string): Promise<boolean> => {
    await queue.current;
    const each = latest.current.find((one) => one.id === id);
    if (!each?.state.unsaved) {
      return true;
    }
    onShow();
    choose(id);
    const answer = await ask('Not Saved', `Save the changes to ${each.state.name}?`, 'Save', "Don't Save", 'Cancel');
    return answer === 'Save' ? save(false) : answer === "Don't Save";
  };

  const close = async (id: string) => {
    if (!await mayClose(id)) {
      return;
    }
    api.close(id);
    handles.current.delete(id);
    const place = latest.current.findIndex((each) => each.id === id);
    change(latest.current.filter((each) => each.id !== id));
    if (!latest.current.length) {
      await startNew();
    } else if (shown.current === id) {
      choose(latest.current[Math.min(place, latest.current.length - 1)].id);
    }
  };

  useEffect(() => {
    leaving.current = async () => {
      for (const each of latest.current) {
        if (!await mayClose(each.id)) {
          return false;
        }
      }
      return true;
    };
    return () => { leaving.current = null; };
  });

  // ---- the clipboard, links and the page ---------------------------------------------------

  /** The browser wants what's copied at once, but the server has it, so it's written as it comes. */
  const copy = async (cut: boolean) => {
    const id = shown.current;
    const copied = inTurn(() => api.copied(id), "Can't Copy");
    try {
      const part = async (key: 'html' | 'text') => {
        const now = await copied;
        const words = now?.[key] ?? '';
        return new Blob([key === 'html' ? words.replace('<body>', `<body><!--dverba:${now?.own ?? ''}-->`) : words], { type: key === 'html' ? 'text/html' : 'text/plain' });
      };
      if (!(await copied)?.own) {
        return;
      }
      await navigator.clipboard.write([new ClipboardItem({ 'text/html': part('html'), 'text/plain': part('text') })]);
      if (cut) {
        send({ do: 'cut' });
      }
    } catch {
      await say(cut ? "Can't Cut" : "Can't Copy", "The browser didn't let the page use the clipboard. Nothing has been changed.");
    }
  };

  const plainNext = useRef(false);
  const paste = async (data: DataTransfer) => {
    const files = [...data.files];
    const text = data.getData('text/plain');
    const html = data.getData('text/html');
    if (plainNext.current) {
      plainNext.current = false;
      send({ do: 'plain', text });
      return;
    }
    if (!html && !text && files.length) {
      for (const file of files) {
        await (file.type.startsWith('image/') || PICTURE.test(file.name) ? insert(file) : load(file, null));
      }
      return;
    }
    const own = /<!--dverba:([0-9a-f-]{36})-->/.exec(html)?.[1];
    const id = shown.current;
    const now = await inTurn(() => api.paste(id, { own, html, text, rtf: data.getData('text/rtf') || undefined }), "Can't Paste That");
    if (now) {
      take(now);
    }
  };

  const link = async () => {
    send({ do: 'selectLink' });
    await queue.current;
    const id = shown.current;
    const copied = await inTurn(() => api.copied(id));
    const address = latest.current.find((each) => each.id === id)?.state.now.link ?? '';
    setDialog(<LinkDialog words={(copied?.text ?? '').replace(/\n/g, ' ')} address={address} onDone={(now) => {
      setDialog(null);
      if (now) {
        send({ do: 'link', ...now });
      }
      toPage();
    }} />);
  };

  const pageSetup = () => state && setDialog(<PageDialog info={info} was={state.page} onDone={(page) => {
    setDialog(null);
    if (page) {
      send({ do: 'page', ...page });
    }
    toPage();
  }} />);

  const zoomBy = (step: number) => {
    const next = step === 0 ? 0 : step > 0 ? ZOOMS.find((each) => each > percent) : [...ZOOMS].reverse().find((each) => each < percent);
    if (next !== undefined) {
      setZoom(next);
    }
  };
  const find = (back: boolean) => finder.words && send({ do: 'find', words: finder.words, matchCase: finder.matchCase, wholeWords: finder.wholeWords, back });
  const align = (i: number) => send({ do: 'align', align: ALIGNS[i] });
  const lists: Action[] = [{ do: 'list', numbered: false }, { do: 'list', numbered: true }, { do: 'indent', back: true }, { do: 'indent', back: false }];

  const shortcuts: [string, () => unknown][] = [
    ['Shortcut+O', () => open(false)], ['Shortcut+S', () => save(false)], ['Shortcut+Shift+S', () => save(true)], ['Shortcut+Shift+E', savePdf],
    ['Shortcut+P', print], ['Shortcut+F', () => setFinding(true)], ['Shortcut+K', link], ['F3', () => find(false)], ['Shift+F3', () => find(true)],
    ['Shortcut+=', () => zoomBy(1)], ['Shortcut+-', () => zoomBy(-1)], ['Shortcut+0', () => zoomBy(0)],
    ...info.effects.map((each, i): [string, () => void] => [each.keys, () => send({ do: 'toggle', effect: EFFECTS[i] })]),
    ...info.aligns.map((each, i): [string, () => void] => [each.keys, () => align(i)]),
    ...info.lists.map((each, i): [string, () => void] => [each.keys, () => send(lists[i])]),
    ...info.styles.map((each, i): [string, () => void] => [`Shortcut+Alt+${i}`, () => send({ do: 'style', style: each.id })]),
  ];
  const inText: [string, () => unknown][] = [
    ['Shortcut+Z', () => send({ do: 'undo' })], ['Shortcut+Y', () => send({ do: 'redo' })], ['Shortcut+Shift+Z', () => send({ do: 'redo' })],
    ['Shortcut+A', () => send({ do: 'all' })], ['Shortcut+ ', () => send({ do: 'clear' })],
  ];

  if (!state || !tab) {
    return <p className="verba-wait" role="status">{note || 'Starting…'}</p>;
  }

  // ---- what's shown ------------------------------------------------------------------------

  const { now } = state;
  const tool = (icon: string, label: string, hint: string, run: () => unknown, off = false, short = false) => (
    <button type="button" title={hint} aria-label={label} disabled={off} onMouseDown={(e) => e.preventDefault()} onClick={() => void run()}>
      <img src={UP + flatUrl(icon, dark)} width={16} height={16} alt="" />{!short && <span>{label}</span>}
    </button>
  );
  const toggle = (button: Button, on: boolean | undefined, run: () => void) => (
    <button key={button.label} type="button" aria-label={button.label} aria-pressed={on} title={button.label + keysOf(button.keys)}
      onMouseDown={(e) => e.preventDefault()} onClick={run}><Glyph path={button.glyph} /></button>
  );
  const drop = (id: string, label: string, glyph: string, items: ReactNode) => (
    <div className="verba-drop" onBlur={(e) => !e.currentTarget.contains(e.relatedTarget) && setMenu('')}>
      <button type="button" aria-label={label} title={label} aria-expanded={menu === id} onClick={() => setMenu(menu === id ? '' : id)}><Glyph path={glyph} /></button>
      {menu === id && <div className="verba-items" role="group" aria-label={label} onClick={() => { setMenu(''); toPage(); }}>{items}</div>}
    </div>
  );
  const colours = (all: number[], what: 'colour' | 'highlight') => (
    <div className="verba-colours">
      {all.map((colour) => <button key={colour} type="button" aria-label={css(colour)} style={{ background: css(colour) }} onClick={() => send({ do: what, colour })} />)}
      {what === 'highlight' && <button type="button" className="verba-none" onClick={() => send({ do: 'highlight', colour: null })}>None</button>}
    </div>
  );
  const setTo = (typed: string) => {
    setSize(null);
    if (Number(typed) > 0) {
      send({ do: 'size', size: Number(typed) });
    }
  };
  const shortSize = String(Math.round(now.size * 10) / 10);

  return (
    <div className="verba" ref={root} onPointerDown={(e) => menu && !(e.target as HTMLElement).closest('.verba-drop') && setMenu('')} onKeyDown={(e) => {
      const inPage = (e.target as HTMLElement).classList.contains('verba-keys');
      if (inPage && pressed('Shortcut+Shift+V', e)) {
        plainNext.current = true;   // the paste comes next
        setTimeout(() => { plainNext.current = false; }, 500);
        return;
      }
      const found = [...(inPage ? inText : []), ...shortcuts].find(([keys]) => pressed(keys, e));
      if (found && !dialog) {
        e.preventDefault();
        void found[1]();
      }
    }}>
      <div className="verba-top" role="toolbar" aria-label="Document">
        {tool('new', 'New', 'Start a new document', startNew)}
        {tool('open', 'Open', `Open a document${keysOf('Shortcut+O')}`, () => open(false))}
        {tool('save', 'Save', `Save this document${keysOf('Shortcut+S')}`, () => save(false))}
        {tool('save', 'Save As', `Save it with another name, or as another kind of file${keysOf('Shortcut+Shift+S')}`, () => save(true))}
        {tool('export', 'PDF', `Save a copy that looks the same everywhere${keysOf('Shortcut+Shift+E')}`, savePdf)}
        {tool('print', 'Print', `Print this document${keysOf('Shortcut+P')}`, print)}
        {tool('file', 'Page', 'Choose the paper and the margins', pageSetup)}
        <span className="verba-gap" />
        {tool('undo', 'Undo', `Undo the last change${keysOf('Shortcut+Z')}`, () => send({ do: 'undo' }), !now.undo, true)}
        {tool('redo', 'Redo', `Make it again${keysOf('Shortcut+Y')}`, () => send({ do: 'redo' }), !now.redo, true)}
        <span className="verba-gap" />
        {tool('import', 'Picture', 'Insert a picture from a file', () => open(true))}
        {tool('link', 'Link', `Make a link, or change one${keysOf('Shortcut+K')}`, link)}
        {tool('search', 'Find', `Find some words, and replace them if you like${keysOf('Shortcut+F')}`, () => setFinding(!finding))}
      </div>

      <div className="verba-top" role="toolbar" aria-label="Formatting">
        <select aria-label="Style" value={now.style} onChange={(e) => { send({ do: 'style', style: e.target.value }); toPage(); }}>
          {info.styles.map((each) => <option key={each.id} value={each.id}>{each.label}</option>)}
        </select>
        <select aria-label="Font" className="verba-font" value={now.font} onChange={(e) => { send({ do: 'font', font: e.target.value }); toPage(); }}>
          {!fonts.includes(now.font) && <option>{now.font}</option>}
          {fonts.map((font) => <option key={font}>{font}</option>)}
        </select>
        <input aria-label="Size" className="verba-size" list="verba-sizes" value={size ?? shortSize} inputMode="decimal"
          onFocus={(e) => e.target.select()} onChange={(e) => setSize(e.target.value)} onBlur={() => size !== null && setTo(size)}
          onKeyDown={(e) => {
            if (e.key === 'Enter') {
              e.preventDefault();
              toPage();   // which takes it, as the box is left
            }
          }} />
        <datalist id="verba-sizes">{info.sizes.map((each) => <option key={each} value={each} />)}</datalist>
        <span className="verba-gap" />
        {info.effects.map((each, i) => toggle(each, now.effects.includes(EFFECTS[i]), () => send({ do: 'toggle', effect: EFFECTS[i] })))}
        {drop('colour', 'Text colour', info.glyphs.colour, colours(info.colours, 'colour'))}
        {drop('highlight', 'Highlight', info.glyphs.highlight, colours(info.highlights, 'highlight'))}
        <span className="verba-gap" />
        {info.aligns.map((each, i) => toggle(each, now.align === ALIGNS[i], () => align(i)))}
        {drop('spacing', 'Line spacing', info.glyphs.spacing, info.spacings.map((lines) => (
          <button key={lines} type="button" aria-pressed={now.spacing === lines} onClick={() => send({ do: 'spacing', lines })}>{lines}</button>)))}
        <span className="verba-gap" />
        {info.lists.map((each, i) => toggle(each, i < 2 ? now.list === (i ? 'NUMBER' : 'BULLET') : undefined, () => send(lists[i])))}
      </div>

      <div className="verba-tabs" role="tablist" aria-label="Documents">
        {tabs.map((each) => (
          <span key={each.id} className={each.id === shownId ? 'verba-tab verba-chosen' : 'verba-tab'}>
            <button type="button" role="tab" aria-selected={each.id === shownId} onClick={() => { choose(each.id); send(); toPage(); }}>
              {each.state.unsaved ? '• ' : ''}{each.state.name}
            </button>
            <button type="button" aria-label={`Close ${each.state.name}`} onClick={() => void close(each.id)}>×</button>
          </span>
        ))}
      </div>

      {finding && (
        <form className="verba-top verba-find" aria-label="Find and Replace" onSubmit={(e) => { e.preventDefault(); find(false); }}
          onKeyDown={(e) => {
            if (e.key === 'Escape') {
              setFinding(false);
              toPage();
            }
          }}>
          <input type="text" aria-label="Find" placeholder="Find" autoFocus value={finder.words} onChange={(e) => setFinder({ ...finder, words: e.target.value })} />
          <button type="submit">Next</button>
          <button type="button" onClick={() => find(true)}>Previous</button>
          <input type="text" aria-label="Replace with" placeholder="Replace with" value={finder.with} onChange={(e) => setFinder({ ...finder, with: e.target.value })} />
          <button type="button" onClick={() => finder.words && send({ do: 'replace', ...finder })}>Replace</button>
          <button type="button" onClick={() => finder.words && send({ do: 'replaceAll', ...finder })}>Replace All</button>
          <label><input type="checkbox" checked={finder.matchCase} onChange={(e) => setFinder({ ...finder, matchCase: e.target.checked })} /> Match case</label>
          <label><input type="checkbox" checked={finder.wholeWords} onChange={(e) => setFinder({ ...finder, wholeWords: e.target.checked })} /> Whole words</label>
          <button type="button" aria-label="Close Find" onClick={() => { setFinding(false); toPage(); }}>×</button>
        </form>
      )}

      <Pages key={state.id} state={state} pages={tab.pages} zoom={zoom} stock={stock} arrivals={arrivals} send={send} onShowing={onShowing}
        onPercent={setPercent} onCopy={(cut) => void copy(cut)} onPaste={(data) => void paste(data)} onDropped={(data) => void paste(data)} />

      <div className="verba-bottom">
        <span title={state.counted}>{state.status}</span>
        <span className="verba-note" role="status">{note}</span>
        <button type="button" aria-label="Smaller" onClick={() => zoomBy(-1)}>−</button>
        <button type="button" title="As large as fits" onClick={() => zoomBy(0)}>{percent}%</button>
        <button type="button" aria-label="Larger" onClick={() => zoomBy(1)}>+</button>
      </div>
      {dialog}
    </div>
  );
}
