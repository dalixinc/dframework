// DNumeri's screen: the files, how the cells look, a tab for each workbook, the formula, the cells, and the sheets along the
// bottom. As in DVerba, what's done goes to the server in turn, and what's done meanwhile goes together in the next request.

import { useCallback, useEffect, useMemo, useRef, useState, type KeyboardEvent, type ReactNode } from 'react';
import { flatUrl } from '../core/icons';
import { download } from '../export/export';
import type { Action, Button, Info } from './api';
import type { Asking, BookApi, BookKind, BookPage, BookState, CsvForm, InSight, Looked, Meant } from './books';
import { Ask, NameDialog } from './Dialogs';
import { canChoose, write, type Handle } from '../core/saving';
import { bare, bookKindOf, chooseToOpen, chooseWhereToSave, ENDINGS } from './files';
import { Grid, type Drawn, type Typing } from './Grid';
import { BookPageDialog, CsvDialog, SheetDialog, SortDialog } from './NumeriDialogs';
import { css, Stock } from './Pages';
import { printPdf } from './printing';
import { Places, type Area, type Laid } from './sight';
import { Glyph, keysOf, pressed, type Leaving } from './Verba';

const UP = '../';
const ALIGNS = ['LEFT', 'CENTRE', 'RIGHT'];
/** How much of a file is looked at, to see how it's written. */
const START = 64 << 10;

/** The server's lists, in its own order. */
const CELLS: Action[] = [{ do: 'insertRows' }, { do: 'insertColumns' }, { do: 'deleteRows' }, { do: 'deleteColumns' }, { do: 'fillDown' }, { do: 'fillRight' }, { do: 'fit' }];
const BORDERS: Action[] = [{ do: 'lines', lines: 'ALL' }, { do: 'lines', lines: 'OUTSIDE' }, { do: 'lines', lines: 'OUTSIDE', thick: true }, { do: 'lines', lines: 'TOP' },
  { do: 'lines', lines: 'BOTTOM' }, { do: 'lines', lines: 'NONE' }];

/** An open workbook: what the server last said, where its rows and columns are, and the cells that have come. */
interface Tab { id: string; state: BookState; laid: Laid; parts: Drawn[] }

/** What's to be done to a workbook. If what came before was refused, it isn't done. */
interface Waiting { id: string; actions: Action[]; refused: boolean }

const filled = (question: Asking, name: string): Asking => ({
  ...question, title: question.title.replace('%s', () => name), words: question.words.replace('%s', () => name), choices: question.choices.map((each) => each.replace('%s', () => name)),
});

export function Numeri({ api, fontUrl, info, dark, active, leaving, onShow }: {
  api: BookApi; fontUrl: (n: number) => string; info: Info; dark: boolean; active: boolean; leaving: Leaving;
  /** Brings DNumeri to the front, as it has something to ask. */
  onShow: () => void;
}) {
  const [tabs, setTabs] = useState<Tab[]>([]);
  const [shownId, setShownId] = useState('');
  const [typing, setTyping] = useState<Typing | null>(null);
  const [scrolls, setScrolls] = useState<Record<string, [number, number]>>({});
  const [zoom, setZoom] = useState(100);
  const [note, setNote] = useState('');
  const [arrivals, setArrivals] = useState(0);
  const [place, setPlace] = useState<string | null>(null);
  const [finding, setFinding] = useState(false);
  const [finder, setFinder] = useState({ words: '', with: '', matchCase: false, whole: false });
  const [menu, setMenu] = useState('');
  const [popup, setPopup] = useState<{ x: number; y: number; sheets: boolean } | null>(null);
  const [dialog, setDialog] = useState<ReactNode>(null);

  const numeri = info.numeri;
  const latest = useRef<Tab[]>([]);
  const shown = useRef('');
  const typed = useRef<Typing | null>(null);
  const made = useRef(0);
  /** The file each came from, and when it was last changed. */
  const handles = useRef(new Map<string, { handle: Handle; when: number }>());
  const sight = useRef<{ rows: [number, number]; columns: [number, number]; screen: number }>({ rows: [0, 30], columns: [0, 15], screen: 20 });
  const queue = useRef<Promise<unknown>>(Promise.resolve());
  /** What's to be done, and to which workbook, that no request has taken yet. */
  const waiting = useRef<Waiting | null>(null);
  /** What this person has said they mean by a comma or a date. */
  const meant = useRef<Record<string, number>>({});
  const asking = useRef<Promise<unknown>>(Promise.resolve());
  const cell = useRef<HTMLInputElement>(null);
  const formula = useRef<HTMLInputElement>(null);

  const stock = useMemo(() => new Stock(fontUrl, () => ''), [fontUrl]);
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
    setPlace(null);
  }, []);
  const type = useCallback((now: Typing | null) => {
    typed.current = now;
    setTyping(now);
  }, []);
  const toGrid = () => cell.current?.focus({ preventScroll: true });

  const ask = useCallback((title: string, words: string, ...answers: string[]) => new Promise<number>((done) => {
    setDialog(<Ask title={title} words={words} answers={answers} onAnswer={(answer) => {
      setDialog(null);
      toGrid();
      done(answers.indexOf(answer));
    }} />);
  }), []);
  const say = useCallback((title: string, words: string) => ask(title, words, 'OK'), [ask]);
  const put = useCallback((question: Asking) => ask(question.title, question.words, ...question.choices), [ask]);

  const sightOf = useCallback((id: string): InSight => {
    const tab = latest.current.find((each) => each.id === id);
    const { rows, columns } = sight.current;
    return { rows, columns, version: tab?.state.version, have: Object.fromEntries((tab?.parts ?? []).map((part) => [part.area.join(), part.key])) };
  }, []);

  const doing = useRef<(...actions: Action[]) => void>(() => {});
  /** Asks what was meant by a number or a date that can be read in two ways. Once is enough for each of them. */
  const askMeant = useCallback((all: Meant[], id: string) => {
    asking.current = asking.current.then(async () => {
      for (const each of all) {
        const chosen = meant.current[each.ask] ?? await put(each);
        if (chosen < 2 && shown.current === id) {
          meant.current[each.ask] = chosen;
          const { ask: what, text, sheet, row, column } = each;
          doing.current({ do: 'means', ask: what, text, sheet, row, column, chosen });
        }
      }
    });
  }, [put]);

  const take = useCallback((state: BookState) => {
    stock.need(state.fonts);
    const old = latest.current.find((tab) => tab.id === state.id);
    const laid: Laid = {
      rows: state.heights ? Places.rows(state.heights) : old?.laid.rows ?? Places.rows([]),
      columns: state.widths ? Places.columns(state.widths) : old?.laid.columns ?? Places.columns([]), frozen: state.frozen, used: state.used,
    };
    const parts = state.parts.flatMap(({ name, key, ops }): Drawn[] => {
      const was = old?.parts.find((part) => part.key === key && part.area.join() === name);
      return ops ? [{ area: name.split(',').map(Number) as Area, key, ops }] : was ? [was] : [];
    });
    const same = old && parts.length === old.parts.length && parts.every((part, i) => part === old.parts[i]);
    const tab: Tab = { id: state.id, state, laid: old && !state.heights ? { ...old.laid, frozen: state.frozen, used: state.used } : laid, parts: same ? old.parts : parts };
    change(old ? latest.current.map((each) => each === old ? tab : each) : [...latest.current, tab]);
    if (state.note) {
      setNote(state.note);
    }
    if (state.refused !== undefined) {
      if (waiting.current?.id === state.id) {
        waiting.current.refused = true;   // it was meant for the next cell
        waiting.current = null;
      }
      type({ how: 'WITHIN', text: state.refused });
    }
    if (state.problem) {
      void say("That Can't Be Done", state.problem);
    }
    if (state.asked.length) {
      askMeant(state.asked, state.id);
    }
  }, [askMeant, change, say, stock, type]);

  /** Does this once everything before it is done. Resolves to its answer, or null if it couldn't be done. */
  const inTurn = useCallback(<T,>(work: () => Promise<T>, title = ''): Promise<T | null> => {
    const turn = queue.current.then(async () => {
      try {
        return await work();
      } catch (e) {
        if (title) {
          void say(title, (e as Error).message);
        } else {
          setNote((e as Error).message);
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
    if (actions.some((each) => !['select', 'move', 'begin'].includes(each.do))) {
      setNote('');
    }
    if (waiting.current?.id === id) {
      const all = waiting.current.actions;
      for (const action of actions) {
        // Only the last place matters while the pointer is dragged.
        if (action.extend && ['select', 'rows', 'columns'].includes(action.do) && all.at(-1)?.do === action.do && all.at(-1)?.extend) {
          all.pop();
        }
        all.push(action);
      }
      return;
    }
    const now: Waiting = { id, actions: [...actions], refused: false };
    waiting.current = now;
    void inTurn(async () => {
      if (waiting.current === now) {
        waiting.current = null;
      }
      if (!now.refused && latest.current.some((tab) => tab.id === id)) {
        take(await api.act(id, now.actions, sightOf(id)));
      }
    });
  }, [api, inTurn, sightOf, take]);
  useEffect(() => {
    doing.current = send;
  }, [send]);

  const onSight = useCallback((rows: [number, number], columns: [number, number], screen: number) => {
    sight.current = { rows, columns, screen };
    send();
  }, [send]);

  // ---- typing ------------------------------------------------------------------------------

  /** Puts what's typed in its cell, and then does these. If it can't be put there, they aren't done, and it's there again. */
  const run = useCallback((...actions: Action[]) => {
    const now = typed.current;
    if (now) {
      type(null);
      if (document.activeElement === formula.current) {
        toGrid();
      }
      send({ do: 'type', text: now.text }, ...actions);
    } else if (actions.length) {
      send(...actions);
    }
  }, [send, type]);

  /** Whether everything that's typed is in its cell, and what it asked has been answered. */
  const settled = useCallback(async () => {
    run();
    let turn: unknown;
    do {
      turn = queue.current;
      await turn;
      await asking.current;
    } while (turn !== queue.current);
    return !typed.current;
  }, [run]);

  const edit = useCallback(async (inCell: boolean) => {
    if (typed.current) {
      return;
    }
    await queue.current;   // so that it's this cell's
    const now = latest.current.find((each) => each.id === shown.current)?.state;
    if (now && !typed.current) {
      type({ how: 'WITHIN', text: now.editing });
      send({ do: 'begin' });
      if (inCell) {
        toGrid();
        requestAnimationFrame(() => cell.current?.setSelectionRange(now.editing.length, now.editing.length));
      }
    }
  }, [send, type]);

  const caret = useRef<number | null>(null);
  useEffect(() => {
    if (caret.current !== null) {
      const field = document.activeElement === formula.current ? formula.current : cell.current;
      field?.setSelectionRange(caret.current, caret.current);
      caret.current = null;
    }
  });

  const typingKey = (e: KeyboardEvent): boolean => {
    const arrow = { ArrowUp: 'UP', ArrowDown: 'DOWN', ArrowLeft: 'LEFT', ArrowRight: 'RIGHT' }[e.key];
    if (e.nativeEvent.isComposing) {
      return false;
    }
    if (e.key === 'Enter' || e.key === 'Tab') {
      run({ do: 'next', across: e.key === 'Tab', back: e.shiftKey });
    } else if (e.key === 'Escape') {
      type(null);
      send({ do: 'cancel' });
      toGrid();
    } else if (arrow && typed.current?.how === 'OVER' && !e.shiftKey && !e.ctrlKey && !e.metaKey && !e.altKey) {
      run({ do: 'move', to: arrow, extend: false });
    } else {
      return false;
    }
    return true;
  };

  // ---- the workbooks -----------------------------------------------------------------------

  const startNew = useCallback(async () => {
    made.current++;
    const state = await inTurn(() => api.start(made.current === 1 ? 'Untitled' : `Untitled ${made.current}`), "Can't Start a Workbook");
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
    }
    const here = setInterval(() => latest.current.forEach((tab) => api.here(tab.id).catch(() => { /* said when something is done */ })), 60_000);
    const leave = () => latest.current.forEach((tab) => api.close(tab.id));
    const back = (e: PageTransitionEvent) => e.persisted && location.reload();
    const unsaved = (e: BeforeUnloadEvent) => (typed.current || latest.current.some((tab) => tab.state.unsaved)) && e.preventDefault();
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
      document.title = `${state.unsaved ? '• ' : ''}${state.name} - DNumeri`;
    }
  }, [active, state]);
  const ready = state !== undefined;
  useEffect(() => {
    if (active && ready) {
      toGrid();
    }
  }, [active, ready]);

  /** How to read a CSV file. Null is for when the person cancels, or it can't be read. */
  const howToRead = async (file: File): Promise<{ form?: CsvForm } | null> => {
    const start = file.slice(0, START);
    const look = (form?: CsvForm): Promise<Looked> => api.look(file.name, start, file.size > START, form);
    const guess = await look();
    if (guess.kind !== 'CSV') {
      return {};
    }
    return new Promise((done) => {
      setDialog(<CsvDialog name={file.name} info={numeri} guess={guess} look={look} onDone={(form) => {
        setDialog(null);
        toGrid();
        done(form && { form });
      }} />);
    });
  };

  const load = async (file: File, handle: Handle | null) => {
    const how = await inTurn(() => howToRead(file), `Can't Open ${file.name}`);
    const opened = how && await inTurn(() => api.open(file.name, file, how.form), `Can't Open ${file.name}`);
    if (!opened) {
      return;
    }
    // A blank one that was never touched makes way.
    const blank = latest.current.find((each) => each.id === shown.current && !each.state.named && !each.state.unsaved && !each.state.touched);
    take(opened);
    if (handle) {
      handles.current.set(opened.id, { handle, when: file.lastModified });
    }
    choose(opened.id);
    if (blank) {
      api.close(blank.id);
      change(latest.current.filter((each) => each.id !== blank.id));
    }
    if (opened.message) {
      await say(opened.about ?? file.name, opened.message);
    }
  };

  const open = async () => {
    if (!await settled()) {
      return;
    }
    try {
      const chosen = await chooseToOpen('workbooks');
      if (chosen) {
        await load(chosen.file, chosen.handle);
      }
    } catch (e) {
      await say("Can't Open It", (e as Error).message);
    }
  };

  const nameFor = (name: string, kind: BookKind) => new Promise<string | null>((done) => {
    setDialog(<NameDialog name={name} kind={kind} kinds={['ODS', 'CSV']} onDone={(chosen) => {
      setDialog(null);
      toGrid();
      done(chosen);
    }} />);
  });

  /** Whether another program has changed the file since it was read or saved here. */
  const changedElsewhere = async ({ handle, when }: { handle: Handle; when: number }) => {
    try {
      return (await handle.getFile()).lastModified !== when;
    } catch {
      return false;   // it's gone, so there's nothing to lose
    }
  };

  /** Saves the workbook that shows, and says whether it's saved now. */
  const save = async (asNew: boolean, wanted?: BookKind): Promise<boolean> => {
    if (!await settled()) {
      return false;
    }
    const now = latest.current.find((each) => each.id === shown.current)?.state;
    if (!now) {
      return false;
    }
    const { id } = now;
    const own = handles.current.get(id);
    let target = asNew ? null : own?.handle ?? null;
    let { name } = now;
    if (!target && (canChoose() || asNew || !now.named)) {
      const chosen = await nameFor(name, wanted ?? now.kind);
      if (!chosen) {
        return false;
      }
      name = chosen;
    }
    if (target && own && await changedElsewhere(own) && await put(filled(numeri.changed, name)) !== 0) {
      return false;
    }
    const kind = bookKindOf(name);
    if (!kind) {
      await say("Can't Save", `DNumeri saves files whose names end in .ods or .csv, and ${name} doesn't.`);
      return false;
    }
    const questions = await inTurn(() => api.questions(id, kind, !asNew && now.named), "Can't Save");
    if (!questions) {
      return false;
    }
    let guard = '';
    for (const each of questions) {
      const chosen = await put(each);
      if (chosen === each.choices.length - 1) {
        return false;
      }
      if (chosen === 0 && (each.id === 'lost' || each.id === 'values')) {
        return save(true, each.id === 'values' ? 'ODS' : undefined);
      }
      if (each.id === 'risky') {
        guard = chosen === 1 ? 'QUOTE' : 'AS_IS';
      }
    }
    const data = await inTurn(() => api.file(id, kind, guard), "Can't Save");
    if (!data) {
      return false;
    }
    if (!target && canChoose()) {   // last, as choosing a file empties it
      try {
        target = await chooseWhereToSave(name, kind, async () => await ask('Ready to Save', `${name} is ready.`, 'Choose Where…', 'Cancel') === 0);
      } catch (e) {
        await say("Can't Save", (e as Error).message);
      }
      if (!target) {
        return false;
      }
      name = target.name;
      if (bookKindOf(name) !== kind) {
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
      const when = target ? (await target.getFile()).lastModified : 0;
      return { state: await api.saved(id, name, sightOf(id)), when };
    }, "Can't Save");
    if (!saved) {
      return false;
    }
    if (target) {
      handles.current.set(id, { handle: target, when: saved.when });
    } else {
      handles.current.delete(id);
    }
    take(saved.state);
    setNote(`Saved ${name}.`);
    return !saved.state.unsaved;
  };

  /** The pages as a PDF, once it's known which sheets. */
  const pdf = async (title: string) => {
    const now = await settled() && latest.current.find((each) => each.id === shown.current)?.state;
    if (!now) {
      return null;
    }
    const all = now.manySheets ? await put(filled(numeri.whichSheets, now.sheets[now.sheet].name)) : 0;
    if (all === 2) {
      return null;
    }
    const pages = await inTurn(() => api.pdf(now.id, all === 1), title);
    if (pages?.notes) {
      setNote(pages.notes);
    }
    return pages && { ...pages, name: now.name };
  };
  const savePdf = async () => {
    const pages = await pdf("Can't Save as PDF");
    if (pages) {
      const name = `${bare(pages.name, 'ODS')}.pdf`;
      download(name, pages.file);
      setNote(`Saved ${name}. ${pages.notes}`);
    }
  };
  const print = async () => {
    const pages = await pdf("Can't Print");
    if (pages) {
      printPdf(pages.file);
    }
  };

  const mayClose = async (id: string): Promise<boolean> => {
    if (shown.current === id && !await settled()) {
      onShow();
      return false;
    }
    const each = latest.current.find((one) => one.id === id);
    if (!each?.state.unsaved) {
      return true;
    }
    onShow();
    choose(id);
    const answer = await ask('Not Saved', `Save the changes to ${each.state.name}?`, 'Save', "Don't Save", 'Cancel');
    return answer === 0 ? save(false) : answer === 1;
  };

  const close = async (id: string) => {
    if (shown.current !== id && !await settled() || !await mayClose(id)) {
      return;
    }
    api.close(id);
    handles.current.delete(id);
    const at = latest.current.findIndex((each) => each.id === id);
    change(latest.current.filter((each) => each.id !== id));
    if (!latest.current.length) {
      await startNew();
    } else if (shown.current === id) {
      choose(latest.current[Math.min(at, latest.current.length - 1)].id);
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

  const showTab = async (id: string) => {
    if (id !== shown.current && await settled()) {
      choose(id);
      send();
    }
    toGrid();
  };

  // ---- the clipboard -----------------------------------------------------------------------

  /** The browser wants what's copied at once, but the server has it, so it's written as it comes. */
  const copy = async (cut: boolean) => {
    const id = shown.current;
    run();
    const copied = inTurn(() => api.copied(id, cut), cut ? "Can't Cut" : "Can't Copy");
    try {
      await navigator.clipboard.write([new ClipboardItem({ 'text/plain': copied.then((text) => new Blob([text ?? ''], { type: 'text/plain' })) })]);
      send();   // for what's drawn round it
    } catch {
      send({ do: 'letGo' });
      await say(cut ? "Can't Cut" : "Can't Copy", "The browser didn't let the page use the clipboard. Nothing has been changed.");
    }
  };

  const valuesNext = useRef(false);
  const pasteText = async (text: string, values: boolean) => {
    if (await settled()) {
      const id = shown.current;
      const now = await inTurn(() => api.paste(id, text, values, sightOf(id)), "Can't Paste That");
      if (now) {
        setNote('');
        take(now);
      }
    }
  };
  const openAll = async (files: File[]) => {
    for (const file of files) {
      await load(file, null);
    }
  };
  const pasted = (data: DataTransfer) => {
    const text = data.getData('text/plain');
    const values = valuesNext.current;
    valuesNext.current = false;
    void (!text && data.files.length ? openAll([...data.files]) : pasteText(text, values));
  };
  /** From a menu, for which the browser may ask first. */
  const pasteFromMenu = async (values: boolean) => {
    let text;
    try {
      text = await navigator.clipboard.readText();
    } catch {
      setNote(`The browser didn't let the page read the clipboard. Press ${keysOf(values ? 'Shortcut+Shift+V' : 'Shortcut+V').slice(2, -1)} instead.`);
      return;
    }
    await pasteText(text, values);
  };

  // ---- forms -------------------------------------------------------------------------------

  const sort = async () => {
    if (!await settled()) {
      return;
    }
    const id = shown.current;
    const of = await inTurn(() => api.sortable(id));
    if (of?.note) {
      setNote(of.note);
    } else if (of) {
      setDialog(<SortDialog of={of} onDone={(chosen) => {
        setDialog(null);
        toGrid();
        if (chosen) {
          send(chosen);
        }
      }} />);
    }
  };
  const pageSetup = async () => {
    if (await settled() && state) {
      setDialog(<BookPageDialog info={info} was={state.page} onDone={(page: BookPage | null) => {
        setDialog(null);
        toGrid();
        if (page) {
          send({ do: 'page', ...page });
        }
      }} />);
    }
  };
  const renameSheet = async () => {
    if (await settled()) {
      const now = latest.current.find((each) => each.id === shown.current)!.state;
      setDialog(<SheetDialog name={now.sheets[now.sheet].name} onDone={(name) => {
        setDialog(null);
        toGrid();
        if (name !== null) {
          send({ do: 'renameSheet', name });
        }
      }} />);
    }
  };
  const deleteSheet = async () => {
    if (await settled()) {
      const now = latest.current.find((each) => each.id === shown.current)!.state;
      if (now.empty || await put(filled(numeri.deleteSheet, now.sheets[now.sheet].name)) === 0) {
        send({ do: 'deleteSheet' });
      }
    }
  };
  /** Another sheet can be looked at in the middle of a formula, to point at its cells. */
  const toSheet = (sheet: number) => {
    if (typed.current?.text.startsWith('=')) {
      send({ do: 'sheet', sheet });
    } else {
      run({ do: 'sheet', sheet });
      toGrid();
    }
  };

  const zoomBy = (step: number) => {
    const next = step === 0 ? 100 : step > 0 ? numeri.zooms.find((each) => each > zoom) : [...numeri.zooms].reverse().find((each) => each < zoom);
    if (next !== undefined) {
      setZoom(next);
    }
  };
  const seek = () => ({ words: finder.words, matchCase: finder.matchCase, whole: finder.whole });
  const find = (back: boolean) => finder.words ? run({ do: 'find', ...seek(), back }) : setFinding(true);

  const align = (i: number): Action => ({ do: 'align', align: ALIGNS[i] });
  const sheetRuns: (() => unknown)[] = [() => run({ do: 'addSheet' }), renameSheet, () => run({ do: 'moveSheet', back: true }), () => run({ do: 'moveSheet', back: false }), deleteSheet];

  const shortcuts: [string, () => unknown][] = [
    ['Shortcut+O', open], ['Shortcut+S', () => save(false)], ['Shortcut+Shift+S', () => save(true)], ['Shortcut+Shift+E', savePdf], ['Shortcut+P', print],
    ['Shortcut+F', () => setFinding(true)], ['F3', () => find(false)], ['Shift+F3', () => find(true)], ['Shift+F11', () => run({ do: 'addSheet' })],
    ['Shortcut+=', () => zoomBy(1)], ['Shortcut+-', () => zoomBy(-1)], ['Shortcut+0', () => zoomBy(0)],
    ...numeri.effects.map((each, i): [string, () => void] => [each.keys, () => run({ do: i ? 'italic' : 'bold' })]),
    ...numeri.aligns.map((each, i): [string, () => void] => [each.keys, () => run(align(i))]),
  ];
  const inCells: [string, () => unknown][] = [
    ['Shortcut+Z', () => run({ do: 'undo' })], ['Shortcut+Y', () => run({ do: 'redo' })], ['Shortcut+Shift+Z', () => run({ do: 'redo' })], ['Shortcut+A', () => run({ do: 'all' })],
    ...numeri.cells.map((each, i): [string, () => void] => [each.keys, () => run(CELLS[i])]),
  ];

  if (!state || !tab) {
    return <p className="verba-wait" role="status">{note || 'Starting…'}</p>;
  }

  // ---- what's shown ------------------------------------------------------------------------

  const { now } = state;
  const scrollKey = `${state.id} ${state.sheets[state.sheet].name}`;
  const keepFocus = (e: { preventDefault: () => void }) => e.preventDefault();
  const tool = (icon: string, label: string, hint: string, does: () => unknown, off = false, short = false) => (
    <button type="button" title={hint} aria-label={label} disabled={off} onMouseDown={keepFocus} onClick={() => void does()}>
      <img src={UP + flatUrl(icon, dark)} width={16} height={16} alt="" />{!short && <span>{label}</span>}
    </button>
  );
  const toggle = (button: Button, on: boolean | undefined, does: () => void) => (
    <button key={button.label} type="button" aria-label={button.label} aria-pressed={on} title={button.label + keysOf(button.keys)}
      onMouseDown={keepFocus} onClick={does}><Glyph path={button.glyph} /></button>
  );
  const drop = (id: string, label: string, face: ReactNode, items: ReactNode) => (
    <div className="verba-drop" onBlur={(e) => !e.currentTarget.contains(e.relatedTarget) && setMenu('')}>
      <button type="button" aria-label={label} title={label} aria-expanded={menu === id} onClick={() => setMenu(menu === id ? '' : id)}>{face}</button>
      {menu === id && <div className="verba-items numeri-list" role="group" aria-label={label} onClick={() => { setMenu(''); toGrid(); }}>{items}</div>}
    </div>
  );
  const colours = (all: number[], what: 'colour' | 'fill', none: string) => (
    <div className="verba-colours">
      {all.map((colour) => <button key={colour} type="button" aria-label={css(colour)} style={{ background: css(colour) }} onClick={() => run({ do: what, colour })} />)}
      <button type="button" className="verba-none" onClick={() => run({ do: what, colour: null })}>{none}</button>
    </div>
  );
  const items = (all: Button[], does: (i: number) => unknown) => all.map((each, i) => (
    <button key={each.label} type="button" title={each.hint} onClick={() => void does(i)}>{each.label}{each.keys && <kbd>{keysOf(each.keys).slice(2, -1)}</kbd>}</button>
  ));
  const key = (label: string, keys = '', hint = ''): Button => ({ label, keys, glyph: '', hint });

  return (
    <div className="verba numeri" onPointerDown={(e) => {
      const on = e.target as HTMLElement;
      if (menu && !on.closest('.verba-drop')) {
        setMenu('');
      }
      if (popup && !on.closest('.numeri-menu')) {
        setPopup(null);
      }
    }} onKeyDown={(e) => {
      const inCell = e.target === cell.current && !typing;
      if (e.key === 'Escape' && (menu || popup)) {
        setMenu('');
        setPopup(null);
        toGrid();
        return;
      }
      if (inCell && pressed('Shortcut+Shift+V', e)) {
        valuesNext.current = true;   // the paste comes next
        setTimeout(() => { valuesNext.current = false; }, 500);
        return;
      }
      const found = [...(inCell ? inCells : []), ...shortcuts].find(([keys]) => keys && pressed(keys, e));
      if (found && !dialog) {
        e.preventDefault();
        void found[1]();
      }
    }}>
      <div className="verba-top" role="toolbar" aria-label="Workbook">
        {tool('new', 'New', 'Start a new workbook', async () => { if (await settled()) { await startNew(); } })}
        {tool('open', 'Open', `Open a workbook or a CSV file${keysOf('Shortcut+O')}`, open)}
        {tool('save', 'Save', `Save this workbook${keysOf('Shortcut+S')}`, () => save(false))}
        {tool('save', 'Save As', `Save it with another name, or as another kind of file${keysOf('Shortcut+Shift+S')}`, () => save(true))}
        {tool('export', 'PDF', `Save a copy that looks the same everywhere${keysOf('Shortcut+Shift+E')}`, savePdf)}
        {tool('print', 'Print', `Print this sheet, or all of them${keysOf('Shortcut+P')}`, print)}
        {tool('file', 'Page', 'Choose the paper, the margins, and how the sheet fits', pageSetup)}
        <span className="verba-gap" />
        {tool('undo', 'Undo', `Undo the last change${keysOf('Shortcut+Z')}`, () => run({ do: 'undo' }), !now.undo, true)}
        {tool('redo', 'Redo', `Make it again${keysOf('Shortcut+Y')}`, () => run({ do: 'redo' }), !now.redo, true)}
        <span className="verba-gap" />
        {tool('search', 'Find', `Find something, and replace it if you like${keysOf('Shortcut+F')}`, () => setFinding(!finding))}
        {tool('sort', 'Sort', 'Put rows in order', sort)}
        <button type="button" title={numeri.freeze} aria-pressed={state.frozen.some((each) => each > 0)} onMouseDown={keepFocus} onClick={() => run({ do: 'freeze' })}>Freeze</button>
        {drop('cells', 'Rows and Columns', 'Rows and Columns ▾', items(numeri.cells, (i) => run(CELLS[i])))}
      </div>

      <div className="verba-top" role="toolbar" aria-label="How the cells look">
        <select className="numeri-shape" aria-label="How numbers are shown" title="How numbers are shown" value={now.shape}
          onChange={(e) => { run({ do: 'shape', shape: Number(e.target.value) }); toGrid(); }}>
          {now.shape < 0 && <option value={-1}>Another way</option>}
          {numeri.shapes.map((each, i) => <option key={each} value={i}>{each}</option>)}
        </select>
        {numeri.decimals.map((each, i) => toggle(each, undefined, () => run({ do: 'decimals', fewer: i === 0 })))}
        <span className="verba-gap" />
        {numeri.effects.map((each, i) => toggle(each, i ? now.italic : now.bold, () => run({ do: i ? 'italic' : 'bold' })))}
        {drop('colour', 'Text colour', <Glyph path={numeri.glyphs.colour} />, colours(numeri.colours, 'colour', 'Black'))}
        {drop('fill', 'Fill colour', <Glyph path={numeri.glyphs.fill} />, colours(numeri.fills, 'fill', 'None'))}
        {drop('borders', 'Lines round the cells', <Glyph path={numeri.glyphs.borders} />, items(numeri.borders, (i) => run(BORDERS[i])))}
        <span className="verba-gap" />
        {numeri.aligns.map((each, i) => toggle(each, now.align === ALIGNS[i], () => run(align(i))))}
      </div>

      {finding && (
        <form className="verba-top verba-find" aria-label="Find and Replace" onSubmit={(e) => { e.preventDefault(); find(false); }}
          onKeyDown={(e) => {
            if (e.key === 'Escape') {
              setFinding(false);
              toGrid();
            }
          }}>
          <input type="text" aria-label="Find" placeholder="Find" autoFocus value={finder.words} onChange={(e) => setFinder({ ...finder, words: e.target.value })} />
          <button type="submit">Next</button>
          <button type="button" onClick={() => find(true)}>Previous</button>
          <input type="text" aria-label="Replace with" placeholder="Replace with" value={finder.with} onChange={(e) => setFinder({ ...finder, with: e.target.value })} />
          <button type="button" onClick={() => finder.words && run({ do: 'replace', ...seek(), with: finder.with })}>Replace</button>
          <button type="button" onClick={() => finder.words && run({ do: 'replaceAll', ...seek(), with: finder.with })}>Replace All</button>
          <label><input type="checkbox" checked={finder.matchCase} onChange={(e) => setFinder({ ...finder, matchCase: e.target.checked })} /> Match case</label>
          <label><input type="checkbox" checked={finder.whole} onChange={(e) => setFinder({ ...finder, whole: e.target.checked })} /> Whole cell</label>
          <button type="button" aria-label="Close Find" onClick={() => { setFinding(false); toGrid(); }}>×</button>
        </form>
      )}

      <div className="verba-tabs" role="tablist" aria-label="Workbooks">
        {tabs.map((each) => (
          <span key={each.id} className={each.id === shownId ? 'verba-tab verba-chosen' : 'verba-tab'}>
            <button type="button" role="tab" aria-selected={each.id === shownId} onClick={() => void showTab(each.id)}>{each.state.unsaved ? '• ' : ''}{each.state.name}</button>
            <button type="button" aria-label={`Close ${each.state.name}`} onClick={() => void close(each.id)}>×</button>
          </span>
        ))}
      </div>

      <div className="numeri-formula">
        <input type="text" className="numeri-place" aria-label="Selected cell" title="The cell that's selected. Type another, such as B7 or B7:C9, and press Enter to go there"
          value={place ?? state.place} onFocus={(e) => { run(); e.target.select(); }} onChange={(e) => setPlace(e.target.value)} onBlur={() => setPlace(null)}
          onKeyDown={(e) => {
            if (e.key === 'Enter' && !e.nativeEvent.isComposing) {
              e.preventDefault();
              run({ do: 'goTo', place: e.currentTarget.value });
              toGrid();
            } else if (e.key === 'Escape') {
              toGrid();
            }
          }} />
        <input ref={formula} type="text" className="numeri-words" aria-label="Formula" title="What's in the cell. A formula starts with =" autoComplete="off" spellCheck={false}
          value={typing?.text ?? state.editing} onFocus={() => void edit(false)} onChange={(e) => type({ how: typed.current?.how ?? 'WITHIN', text: e.target.value })}
          onKeyDown={(e) => {
            if (typing && typingKey(e)) {
              e.preventDefault();
              e.stopPropagation();
            }
          }} />
      </div>

      <Grid state={state} laid={tab.laid} parts={tab.parts} zoom={zoom} dark={dark} stock={stock} arrivals={arrivals}
        scroll={scrolls[scrollKey] ?? [0, 0]} onScroll={(left, top) => setScrolls((was) => ({ ...was, [scrollKey]: [left, top] }))}
        onSight={onSight} typing={typing} cell={cell} formula={formula}
        onType={(text, at) => {
          type({ how: typed.current?.how ?? 'WITHIN', text });
          caret.current = at ?? null;
        }}
        onBegin={(text) => {
          type({ how: 'OVER', text });
          send({ do: 'begin' });
        }}
        onEdit={() => void edit(true)} run={run} onTypingKey={typingKey} onCopy={(cut) => void copy(cut)} onPaste={pasted}
        onDropped={(files) => void settled().then((may) => { if (may) { void openAll(files); } })} onMenu={(x, y) => setPopup({ x, y, sheets: false })} />

      <div className="numeri-sheets" role="tablist" aria-label="Sheets">
        {state.sheets.map((each, i) => (
          <button key={each.name} type="button" role="tab" aria-selected={i === state.sheet} title="Double-click to rename it. Right-click for more" onMouseDown={keepFocus}
            onClick={() => toSheet(i)} onDoubleClick={() => void renameSheet()} onContextMenu={(e) => {
              e.preventDefault();
              e.stopPropagation();
              toSheet(i);
              setPopup({ x: e.clientX, y: e.clientY, sheets: true });
            }}>{each.name}</button>
        ))}
        <button type="button" aria-label="Add a Sheet" title={`Add a sheet after this one${keysOf('Shift+F11')}`} onMouseDown={keepFocus} onClick={() => run({ do: 'addSheet' })}>+</button>
        {drop('sheets', 'This Sheet', '▾', items(numeri.sheets, (i) => sheetRuns[i]()))}
      </div>

      <div className="verba-bottom">
        <span title={state.status}>{state.status}</span>
        <span className="verba-note" role="status" title={note}>{note}</span>
        <button type="button" aria-label="Smaller" onClick={() => zoomBy(-1)}>−</button>
        <button type="button" title="The usual size" onClick={() => zoomBy(0)}>{zoom}%</button>
        <button type="button" aria-label="Larger" onClick={() => zoomBy(1)}>+</button>
      </div>

      {popup && (
        <div className="numeri-menu" role="group" aria-label={popup.sheets ? 'This Sheet' : 'These Cells'} onClick={() => { setPopup(null); toGrid(); }}
          ref={(it) => {   // it's kept on the screen
            if (it) {
              it.style.left = `${Math.max(4, Math.min(popup.x, window.innerWidth - it.offsetWidth - 4))}px`;
              it.style.top = `${Math.max(4, Math.min(popup.y, window.innerHeight - it.offsetHeight - 4))}px`;
            }
          }}>
          {popup.sheets ? items(numeri.sheets, (i) => sheetRuns[i]()) : (
            <>
              {items([key('Cut', 'Shortcut+X'), key('Copy', 'Shortcut+C'), key('Paste', 'Shortcut+V'),
                key('Paste Only Values', 'Shortcut+Shift+V', 'Paste what the cells came to, without formulas or formatting'), key('Clear', 'Delete')], (i) => [
                () => copy(true), () => copy(false), () => pasteFromMenu(false), () => pasteFromMenu(true), () => run({ do: 'clear' })][i]())}
              {items(numeri.cells, (i) => run(CELLS[i]))}
            </>
          )}
        </div>
      )}
      {dialog}
    </div>
  );
}
