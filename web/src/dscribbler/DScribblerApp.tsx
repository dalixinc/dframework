// DScribbler in a browser: the desktop's one screen. The notebooks and the chosen one's sections, then the chosen
// section's pages (or what a search found), then the page, saved half a second after the last key.

import { useCallback, useEffect, useRef, useState, type FormEvent, type ReactNode } from 'react';
import { flatUrl } from '../core/icons';
import { loadPrefs, savePrefs, type Prefs } from '../core/prefs';
import { barFor } from '../export/export';
import { ExportPanel } from '../export/ExportPanel';
import { HelpPanel } from '../help/HelpPanel';
import { HELP_HINT, useHelp } from '../help/help';
import { useLogin } from '../login/LoginGate';
import { OutlookBar } from '../shell/OutlookBar';
import { Switch } from '../shell/Switch';
import type { BarGroup } from '../shell/bar';
import type { Hit, Info, NotesApi, PageText, Tree } from './api';
import { PageEditor, type EditorHandle } from './PageEditor';

const PREFS_KEY = 'dscribbler';
const LAST_KEY = 'dscribbler.page';
const SAVE_AFTER = 500;
const HERE_EVERY = 30_000;
/** The most text sent as a tab closes: three bytes a letter at worst, within the browser's 64 KB. */
const LONG = 20_000;
/** The icons are at the top of the site, a folder up from this page. */
const UP = '../';
/** More screens go here, as they do in the desktop's dscribbler.json. */
const BAR: BarGroup[] = [
  { title: 'DScribbler', items: [{ id: 'notes', title: 'Notes', iconId: 'notes' }] },
  // These open a window over the notes, which stay.
  {
    title: 'Admin',
    items: [
      { id: 'help', title: 'DScribbler Help', iconId: 'help' },
      { id: 'export', title: 'Export DScribbler', iconId: 'export' },
      { id: 'about', title: 'About DScribbler', iconId: 'about' },
      { id: 'login', title: 'Login', iconId: 'lock' },
    ],
  },
];

type Kind = 'notebook' | 'section' | 'page';
type Asked = { question: string; yes: string; start?: string; danger: boolean; answer: (value: string | null) => void };
type Desk = { notebook?: string; section?: string; page: PageText | null };

/** The notebook and section a page is in, from its id. */
const placeOf = (id: string) => {
  const [notebook, section] = id.split('/');
  return { notebook, section: `${notebook}/${section}` };
};

const allPages = (tree: Tree) => tree.notebooks.flatMap((n) => n.sections.flatMap((s) => s.pages.map((p) => p.id)));

function remembered(): string {
  try {
    return window.localStorage.getItem(LAST_KEY) ?? '';
  } catch {
    return '';
  }
}

export function DScribblerApp({ api }: { api: NotesApi }) {
  const [prefs, setPrefs] = useState<Prefs>(() => loadPrefs(undefined, PREFS_KEY));
  const dark = prefs.theme === 'dark';
  const [info, setInfo] = useState<Info | null>(null);
  const [tree, setTree] = useState<Tree | null>(null);
  const [desk, setDesk] = useState<Desk>({ page: null });
  const [load, setLoad] = useState(0);
  const [title, setTitle] = useState('');
  const [status, setStatus] = useState<{ text: string; bad: boolean }>({ text: '', bad: false });
  const [problem, setProblem] = useState('');
  const [query, setQuery] = useState('');
  const [hits, setHits] = useState<Hit[] | null>(null);
  const [asked, setAsked] = useState<Asked | null>(null);
  const [about, setAbout] = useState(false);
  const [exporting, setExporting] = useState(false);
  const [group, setGroup] = useState('DScribbler');
  const login = useLogin();
  const help = useHelp(!login.shut);
  const editor = useRef<EditorHandle>(null);
  const titleBox = useRef<HTMLInputElement>(null);
  /** What's typed, and whether it isn't saved yet. */
  const typed = useRef<{ page: PageText; dirty: boolean } | null>(null);
  const timer = useRef(0);
  const saving = useRef<Promise<boolean>>(Promise.resolve(true));

  useEffect(() => {
    document.documentElement.dataset.theme = prefs.theme;
  }, [prefs.theme]);

  const say = useCallback((text: string, bad = false) => setStatus({ text, bad }), []);

  const ask = useCallback((question: string, yes: string, start?: string) => new Promise<string | null>((answer) => {
    setAsked({ question, yes, start, danger: start === undefined, answer: (value) => {
      setAsked(null);
      answer(value);
    } });
  }), []);
  const confirm = useCallback(async (question: string, yes: string) => await ask(question, yes) !== null, [ask]);

  /** Saves what's typed, one save at a time. False if it couldn't, and then it's still on the page. */
  const save = useCallback((): Promise<boolean> => {
    window.clearTimeout(timer.current);
    saving.current = saving.current.then(async () => {
      const mine = typed.current;
      if (!mine?.dirty) {
        return true;
      }
      const sent = mine.page;
      try {
        const saved = await api.save(sent);
        const same = mine.page.title === sent.title && mine.page.text === sent.text;   // or more was typed meanwhile
        mine.page = { ...mine.page, version: saved.version };
        mine.dirty = !same;
        if (typed.current === mine) {
          say(same ? 'Saved' : 'Saving…');
          setTree((was) => was && renamed(was, sent.id, saved.title));
        }
        return same || !mine.dirty;
      } catch (e) {
        say(`Couldn't save this page: ${(e as Error).message}`, true);
        return false;
      }
    });
    return saving.current;
  }, [api, say]);

  const edited = (change: Partial<PageText>) => {
    const mine = typed.current;
    if (!mine) {
      return;
    }
    mine.page = { ...mine.page, ...change };
    mine.dirty = true;
    say('Saving…');
    window.clearTimeout(timer.current);
    timer.current = window.setTimeout(() => void save(), SAVE_AFTER);
  };

  /** Shows this page, or the first in this section or notebook. */
  const show = useCallback(async (now: Tree, at: { notebook?: string; section?: string; page?: string }) => {
    const place = at.page ? placeOf(at.page) : at;
    const notebook = now.notebooks.find((n) => n.id === place.notebook) ?? now.notebooks[0];
    const section = notebook?.sections.find((s) => s.id === place.section) ?? notebook?.sections[0];
    const id = section?.pages.find((p) => p.id === at.page)?.id ?? section?.pages[0]?.id;
    const page = id ? await api.page(id) : null;
    typed.current = page && { page, dirty: false };
    setDesk({ notebook: notebook?.id, section: section?.id, page });
    setTitle(page?.title ?? '');
    setLoad((n) => n + 1);
    say(page ? 'Saved' : !notebook ? 'No notebooks. Add one with + beside Notebooks.'
      : !section ? 'No sections. Add one with + beside Sections.' : 'No pages. Add one with + beside Pages.');
    if (id) {
      try {
        window.localStorage.setItem(LAST_KEY, id);
      } catch { /* private browsing: nothing remembered */ }
    }
  }, [api, say]);

  /** Does it once the page is saved. A failure is said, and leaves the page as it is. */
  const attempt = useCallback(async (work: () => Promise<void>) => {
    if (!await save()) {
      return;
    }
    try {
      await work();
    } catch (e) {
      say(`That didn't work: ${(e as Error).message}`, true);
    }
  }, [save, say]);

  // What's typed is saved before someone logs out, and again once they're back after their login ended.
  useEffect(() => {
    login.leaving.current = save;
    if (!login.shut) {
      void save();
    }
  }, [login.leaving, login.shut, save]);

  const start = useCallback(async () => {
    try {
      const now = await api.notes();
      const last = remembered();
      await show(now, allPages(now).includes(last) ? { page: last } : {});
      setTree(now);
      setProblem('');
    } catch (e) {
      setProblem((e as Error).message);
    }
  }, [api, show]);

  useEffect(() => {
    api.info().then(setInfo, () => { /* About says less */ });
    void start();
  }, [api, start]);

  useEffect(() => {
    void api.here().catch(() => { /* the next save says so */ });
    const beat = window.setInterval(() => void api.here().catch(() => { /* as above */ }), HERE_EVERY);
    const hidden = () => {
      if (document.visibilityState === 'hidden') {
        void save();
      }
    };
    const leaving = () => api.bye(typed.current?.dirty ? typed.current.page : null);
    // The browser sends at most 64 KB as a tab closes, so a longer page not saved yet is worth a question first.
    const closing = (e: BeforeUnloadEvent) => {
      if (typed.current?.dirty && typed.current.page.text.length > LONG) {
        void save();
        e.preventDefault();
      }
    };
    const back = (e: PageTransitionEvent) => {
      if (e.persisted) {
        window.location.reload();   // kept by the browser since it was left, so it may be old
      }
    };
    document.addEventListener('visibilitychange', hidden);
    window.addEventListener('beforeunload', closing);
    window.addEventListener('pagehide', leaving);
    window.addEventListener('pageshow', back);
    return () => {
      window.clearInterval(beat);
      document.removeEventListener('visibilitychange', hidden);
      window.removeEventListener('beforeunload', closing);
      window.removeEventListener('pagehide', leaving);
      window.removeEventListener('pageshow', back);
    };
  }, [api, save]);

  useEffect(() => {
    if (query.trim() === '') {
      setHits(null);
      return undefined;
    }
    let old = false;
    const wait = window.setTimeout(() => void attempt(async () => {
      const found = await api.search(query);
      if (!old) {
        setHits(found);
      }
    }), 150);
    return () => {
      old = true;
      window.clearTimeout(wait);
    };
  }, [query, api, attempt]);

  const helpPanel = help.open && <HelpPanel name="DScribbler" load={api.help} onClose={help.close} />;

  if (problem) {
    return (
      <section className="notes-problem" role="alert">
        <h1>DScribbler can't open your notes</h1>
        <p className="problem">{problem}</p>
        <p className="muted">Only one DScribbler can have the notes open: this one, or the one on the desktop.</p>
        <button type="button" onClick={() => void start()}>Try again</button>{' '}
        <button type="button" title={HELP_HINT} onClick={help.show}>Help</button>
        {helpPanel}
      </section>
    );
  }
  if (!tree) {
    return <p className="notes-problem muted" role="status">Opening your notes…</p>;
  }

  const notebook = tree.notebooks.find((n) => n.id === desk.notebook);
  const section = notebook?.sections.find((s) => s.id === desk.section);
  const open = (at: { notebook?: string; section?: string; page?: string }) => void attempt(() => show(tree, at));

  const add = async (kind: Kind) => {
    const into = kind === 'section' ? notebook?.id : kind === 'page' ? section?.id : undefined;
    const name = kind === 'page' ? '' : await ask(`Name of the new ${kind}:`, 'OK', '');
    if (name === null || (kind !== 'page' && !name.trim())) {
      return;
    }
    await attempt(async () => {
      const now = await api.add(kind, name, into);
      setTree(now);
      setQuery('');
      await show(now, { page: now.page });
      titleBox.current?.focus();
    });
  };

  const rename = async (kind: Kind, id: string, was: string) => {
    const name = await ask(`New name for this ${kind}:`, 'OK', was);
    if (name?.trim()) {
      await attempt(async () => {
        const now = await api.rename(id, name);
        setTree(now);
        if (id === desk.page?.id) {
          await show(now, { page: id });
        }
      });
    }
  };

  const remove = async (id: string) => attempt(async () => {
    if (!await confirm(await api.question(id), 'Delete')) {
      return;
    }
    const now = await api.remove(id);
    setTree(now);
    const still = desk.page && allPages(now).includes(desk.page.id);
    await show(now, still ? { page: desk.page!.id } : { notebook: desk.notebook, section: desk.section });
  });

  const column = (heading: string, kind: Kind, items: { id: string; name: string }[], chosen: string | undefined,
    canAdd: boolean) => (
    <Column heading={heading} kind={kind} items={items} chosen={chosen} canAdd={canAdd} dark={dark}
      onChoose={(id) => open({ [kind]: id })} onAdd={() => void add(kind)}
      onRename={(id, name) => void rename(kind, id, name)} onDelete={(id) => void remove(id)} />
  );

  return (
    <div className="app notes-app">
      <header className="app-header">
        <img src={UP + flatUrl('notes', dark)} width={20} height={20} alt="" />
        <span className="app-name">DScribbler</span>
        <div className="header-choices">
          {login.who && <span className="muted">{login.who}</span>}
          <Switch label="Dark" on={dark} onChange={(on) => {
            const now: Prefs = { ...prefs, theme: on ? 'dark' : 'light' };
            setPrefs(now);
            savePrefs(now, undefined, PREFS_KEY);
          }} />
          <button type="button" title={HELP_HINT} onClick={help.show}>Help</button>
          <button type="button" onClick={() => setAbout(true)}>About DScribbler</button>
        </div>
      </header>

      <div className="app-body">
        <OutlookBar groups={barFor(BAR, info?.mayExport)} openGroup={group} selected="notes" label="DScribbler" iconSize={32}
          iconUrl={(item) => UP + flatUrl(item.iconId, dark)} onOpenGroup={setGroup}
          onSelect={({ id }) => {
            if (id === 'help') {
              help.show();
            } else if (id === 'login') {
              login.show();
            } else if (id === 'export') {
              setExporting(true);
            } else if (id === 'about') {
              setAbout(true);
            }
          }} />
        <main className="notes-desk">
          <input type="search" className="notes-search" aria-label="Search" value={query}
            placeholder="Search the titles and text of every page" onChange={(e) => setQuery(e.target.value)}
            onKeyDown={(e) => e.key === 'Escape' && setQuery('')} />
          <div className="notes-left">
            {column('Notebooks', 'notebook', tree.notebooks, notebook?.id, true)}
            {column('Sections', 'section', notebook?.sections ?? [], section?.id, !!notebook)}
          </div>
          <div className="notes-middle">
            {hits === null
              ? column('Pages', 'page', (section?.pages ?? []).map((p) => ({ ...p, name: p.name || 'Untitled page' })),
                desk.page?.id, !!section)
              : (
                <section className="notes-column" aria-label="Search results">
                  <h2>{hits.length === 0 ? 'No pages found' : `${hits.length} page${hits.length === 1 ? '' : 's'} found`}</h2>
                  <ul>
                    {hits.map((hit) => (
                      <li key={hit.id}>
                        <button type="button" className={hit.id === desk.page?.id ? 'chosen' : ''}
                          onClick={() => open({ page: hit.id })}>
                          <b>{hit.title}</b><i>{hit.where}</i><span>{hit.extract}</span>
                        </button>
                      </li>
                    ))}
                  </ul>
                </section>
              )}
          </div>
          <div className="notes-page">
            <input ref={titleBox} className="notes-title" aria-label="Title" placeholder="Title" value={title}
              disabled={!desk.page} maxLength={200}
              onChange={(e) => {
                setTitle(e.target.value);
                edited({ title: e.target.value });
              }}
              onKeyDown={(e) => {
                if (e.key === 'Enter') {
                  e.preventDefault();
                  editor.current?.focus();
                }
              }} />
            <PageEditor ref={editor} pageId={desk.page?.id ?? ''} text={desk.page?.text ?? ''} load={load}
              disabled={!desk.page} pictureUrl={(name) => api.pictureUrl(desk.page!.id, name)}
              onText={(text) => edited({ text })} addPicture={(picture) => api.addPicture(desk.page!.id, picture)}
              adopt={(text) => api.adopt(desk.page!.id, text)} ask={confirm} onProblem={(m) => say(m, true)} />
            <p className={status.bad ? 'notes-status problem' : 'notes-status muted'} role="status">{status.text}</p>
          </div>
        </main>
      </div>

      {helpPanel}

      {asked && <Question key={asked.question} asked={asked} />}
      {exporting && <ExportPanel name="DScribbler" api={api} onClose={() => setExporting(false)} />}

      {about && (
        <Window label="About DScribbler" onClose={() => setAbout(false)}>
          <img src={api.logoUrl} width={300} alt="Image 7 Synthetics" />
          <p className="notes-about">{info?.about ?? 'Built by Image 7 Synthetics.'}</p>
          <div className="notes-buttons"><button type="button" autoFocus onClick={() => setAbout(false)}>OK</button></div>
        </Window>
      )}
    </div>
  );
}

function renamed(tree: Tree, id: string, name: string): Tree {
  return { notebooks: tree.notebooks.map((n) => !id.startsWith(`${n.id}/`) ? n : { ...n, sections: n.sections.map((s) =>
    !id.startsWith(`${s.id}/`) ? s : { ...s, pages: s.pages.map((p) => p.id === id ? { ...p, name } : p) }) }) };
}

interface ColumnProps {
  heading: string;
  kind: Kind;
  items: { id: string; name: string }[];
  chosen: string | undefined;
  canAdd: boolean;
  dark: boolean;
  onChoose: (id: string) => void;
  onAdd: () => void;
  onRename: (id: string, name: string) => void;
  onDelete: (id: string) => void;
}

function Column({ heading, kind, items, chosen, canAdd, dark, onChoose, onAdd, onRename, onDelete }: ColumnProps) {
  const item = items.find((i) => i.id === chosen);
  const tool = (icon: string, label: string, enabled: boolean, run: () => void) => (
    <button type="button" className="notes-tool" title={label} aria-label={label} disabled={!enabled} onClick={run}>
      <img src={UP + flatUrl(icon, dark)} width={16} height={16} alt="" />
    </button>
  );
  return (
    <section className="notes-column" aria-label={heading}>
      <h2>
        <span>{heading}</span>
        {tool('add', `New ${kind}`, canAdd, onAdd)}
        {tool('edit', `Rename this ${kind} (F2)`, !!item, () => item && onRename(item.id, item.name))}
        {tool('delete', `Delete this ${kind} (Delete)`, !!item, () => item && onDelete(item.id))}
      </h2>
      <ul>
        {items.map((i) => (
          <li key={i.id}>
            <button type="button" className={i.id === chosen ? 'chosen' : ''} aria-current={i.id === chosen}
              title={i.name} onClick={() => onChoose(i.id)}
              onKeyDown={(e) => {
                if (e.key === 'F2') {
                  onRename(i.id, i.name);
                } else if (e.key === 'Delete') {
                  onDelete(i.id);
                }
              }}>{i.name}</button>
          </li>
        ))}
      </ul>
    </section>
  );
}

function Window({ label, onClose, children }: { label: string; onClose: () => void; children: ReactNode }) {
  return (
    <div className="notes-veil" onKeyDown={(e) => e.key === 'Escape' && onClose()}>
      <div className="notes-window" role="dialog" aria-modal="true" aria-label={label}>{children}</div>
    </div>
  );
}

/** Asks for a name, or for a yes. Null if cancelled. */
function Question({ asked }: { asked: Asked }) {
  const [value, setValue] = useState(asked.start ?? '');
  const submit = (e: FormEvent) => {
    e.preventDefault();
    asked.answer(value);
  };
  return (
    <Window label={asked.question} onClose={() => asked.answer(null)}>
      <form onSubmit={submit}>
        <label>{asked.question}
          {!asked.danger && <input autoFocus value={value} maxLength={200} onFocus={(e) => e.target.select()}
            onChange={(e) => setValue(e.target.value)} />}
        </label>
        <div className="notes-buttons">
          <button type="submit">{asked.yes}</button>
          <button type="button" autoFocus={asked.danger} onClick={() => asked.answer(null)}>Cancel</button>
        </div>
      </form>
    </Window>
  );
}
