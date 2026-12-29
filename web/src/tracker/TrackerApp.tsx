// Tracker Three in the browser, as the Swing and JavaFX versions start: a splash with the Image 7 Synthetics logo,
// then a login, then the App Deck's Outlook bar (Logging, Reports, Admin), showing only what this person's access
// level allows, with About and the reports. Each screen, once opened, is kept as it was left, as the desktop keeps
// a Cartridge's view. The server (dframework-tracker-web) holds the pages and the database.

import { useCallback, useEffect, useMemo, useState } from 'react';
import { NO_ICONS, barIconSize, barIconUrl, flatUrl, loadCatalogue, type IconCatalogue } from '../core/icons';
import { loadPrefs, savePrefs, type Prefs } from '../core/prefs';
import { ExportPanel } from '../export/ExportPanel';
import { HelpPanel } from '../help/HelpPanel';
import { HELP_HINT, useHelp } from '../help/help';
import { OutlookBar } from '../shell/OutlookBar';
import { Switch } from '../shell/Switch';
import { useToast } from '../shell/Toasts';
import { findItem, groupOf, type BarGroup } from '../shell/bar';
import { LAST_NAME_KEY, type BarInfo, type Info, type PageInfo, type TrackerApi } from './api';
import { PageView } from './PageView';

/** How long the splash stays, at the least, as Tracker Two's did (TrackerThreeApp.SPLASH_MILLIS). */
export const SPLASH_MILLIS = 2000;

/** The page sits in tracker/, one folder below the icons. */
const UP = '../';

const PREFS_KEY = 'tracker-three.prefs';

/** The Outlook bar's last group, whatever someone's access level allows. These open a window over the screen. */
const HELP: BarGroup = {
  title: 'Help',
  items: [
    { id: 'deck-help', title: 'Tracker Three Help', iconId: 'help' },
    { id: 'deck-about', title: 'About Tracker Three', iconId: 'about' },
  ],
};

/** In the Admin group, for those who may. It opens a window over the screen too. */
const EXPORT = { id: 'deck-export', title: 'Export Tracker Three', iconId: 'export' };

/** The bar with what isn't a screen: the export, for those who may, and the help, for everyone. */
function withDeckItems(groups: BarGroup[], mayExport: boolean): BarGroup[] {
  if (!mayExport) {
    return [...groups, HELP];
  }
  const admin = groups.some((group) => group.title === 'Admin') ? groups : [...groups, { title: 'Admin', items: [] }];
  return [...admin.map((group) => group.title === 'Admin' ? { ...group, items: [...group.items, EXPORT] } : group), HELP];
}

export interface TrackerAppProps {
  api: TrackerApi;
  splashMillis?: number;
  fetchText?: (path: string) => Promise<string>;
}

const fetchFromServer = (path: string) => fetch(UP + path).then((response) => {
  if (!response.ok) {
    throw new Error(`${path}: ${response.status}`);
  }
  return response.text();
});

function lastName(): string {
  try {
    return window.localStorage.getItem(LAST_NAME_KEY) ?? '';
  } catch {
    return '';
  }
}

export function TrackerApp({ api, splashMillis = SPLASH_MILLIS, fetchText = fetchFromServer }: TrackerAppProps) {
  const toast = useToast();
  const [info, setInfo] = useState<Info | null>(null);
  const [problem, setProblem] = useState('');
  const [splashing, setSplashing] = useState(true);
  const [bar, setBar] = useState<BarInfo | null>(null);
  const [prefs, setPrefsState] = useState<Prefs>(() => loadPrefs(undefined, PREFS_KEY, { iconSet: 'spectrum' }));
  const [catalogue, setCatalogue] = useState<IconCatalogue>(NO_ICONS);
  const dark = prefs.theme === 'dark';
  const help = useHelp();
  const helpPanel = help.open && <HelpPanel name="Tracker Three" load={api.help} onClose={help.close} />;

  useEffect(() => {
    document.documentElement.dataset.theme = prefs.theme;
  }, [prefs.theme]);

  useEffect(() => {
    const timer = window.setTimeout(() => setSplashing(false), splashMillis);
    api.info().then(setInfo, (e: Error) => setProblem(e.message));
    return () => window.clearTimeout(timer);
  }, [api, splashMillis]);

  useEffect(() => {
    loadCatalogue(fetchText).then(setCatalogue, () => { /* the flat icons need no list */ });
  }, [fetchText]);

  const loadDeck = useCallback(async () => {
    const [now, groups] = await Promise.all([api.info(), api.bar()]);
    setInfo(now);
    setBar(groups);
    if (groups.error) {
      toast.error(groups.error);
    }
  }, [api, toast]);

  useEffect(() => {
    if (info?.loggedIn && !bar) {
      loadDeck().catch((e: Error) => setProblem(e.message));
    }
  }, [info, bar, loadDeck]);

  useEffect(() => {
    document.title = info?.title ?? 'Tracker Three';
  }, [info?.title]);

  const setPrefs = (change: Partial<Prefs>) => setPrefsState((was) => {
    const now = { ...was, ...change };
    savePrefs(now, undefined, PREFS_KEY);
    return now;
  });

  if (splashing || (!info && !problem)) {
    return <Splash api={api} info={info} />;
  }
  if (!info) {
    return (
      <section className="tracker-problem" role="alert">
        <h1>Tracker Three can't start</h1>
        <p className="problem">{problem}</p>
        <p className="muted">This page needs Tracker Three's server. Start it with tracker-three-web, or from Master Studio's
          App Decks group, then reload.</p>
      </section>
    );
  }
  if (!info.loggedIn) {
    return (
      <div className="tracker-login">
        <div className="tracker-login-theme">
          <Switch label="Dark" on={dark} onChange={(on) => setPrefs({ theme: on ? 'dark' : 'light' })} />
          <button type="button" title={HELP_HINT} onClick={help.show}>Help</button>
        </div>
        <div className="tracker-login-box">
          <img className="tracker-logo" src={api.logoUrl} alt="Image 7 Synthetics" width={260} />
          {info.notice && <p className="tracker-notice">{info.notice}</p>}
          <PageView api={api} screen="login" extra={{ lastName: lastName() }} onAnswer={(page) => {
            if (page.loggedIn) {
              const name = page.values.name;
              try {
                window.localStorage.setItem(LAST_NAME_KEY, typeof name === 'string' ? name : '');
              } catch { /* private browsing: nothing remembered */ }
              setBar(null);
              setInfo({ ...info, loggedIn: true });
            }
          }} />
        </div>
        {helpPanel}
      </div>
    );
  }
  if (!bar) {
    return <Splash api={api} info={info} />;
  }
  return (
    <>
      <Deck api={api} info={info} bar={bar} prefs={prefs} setPrefs={setPrefs} dark={dark} catalogue={catalogue}
        onHelp={help.show} onLoggedOut={() => {
          setBar(null);
          setInfo({ ...info, loggedIn: false, who: undefined, title: undefined });
        }} />
      {helpPanel}
    </>
  );
}

function Splash({ api, info }: { api: TrackerApi; info: Info | null }) {
  return (
    <div className="tracker-splash" role="status" aria-label="Tracker Three is starting">
      <img className="tracker-logo" src={api.logoUrl} alt="Image 7 Synthetics" width={320} />
      <h1>Tracker Three</h1>
      <p className="muted">{info ? `Version ${info.version}. Built by ${info.builtBy}.` : 'Starting…'}</p>
    </div>
  );
}

interface DeckProps {
  api: TrackerApi;
  info: Info;
  bar: BarInfo;
  prefs: Prefs;
  setPrefs: (change: Partial<Prefs>) => void;
  dark: boolean;
  catalogue: IconCatalogue;
  onHelp: () => void;
  onLoggedOut: () => void;
}

function Deck({ api, info, bar, prefs, setPrefs, dark, catalogue, onHelp, onLoggedOut }: DeckProps) {
  const toast = useToast();
  const groups = useMemo<BarGroup[]>(() => bar.groups.map((g) => ({
    title: g.title, items: g.items.map((i) => ({ id: i.id, title: i.title, iconId: i.iconId })),
  })), [bar]);
  const home = groups[0]?.items[0]?.id ?? '';
  const fromHash = useCallback((hash: string) => {
    const id = decodeURIComponent(hash.replace(/^#\/?/, ''));
    return findItem(groups, id) ? id : home;
  }, [groups, home]);
  const [selected, setSelected] = useState(() => fromHash(window.location.hash));
  const [openGroup, setOpenGroup] = useState(() => groupOf(groups, selected)?.title ?? groups[0]?.title ?? HELP.title);
  const [opened, setOpened] = useState<string[]>(() => selected ? [selected] : []);
  const [requests, setRequests] = useState<Record<string, Record<string, unknown> | null>>({});
  const [report, setReport] = useState<NonNullable<PageInfo['report']> | null>(null);
  const [about, setAbout] = useState(false);
  const [exporting, setExporting] = useState(false);

  const go = useCallback((id: string) => {
    setSelected(id);
    setOpened((was) => was.includes(id) ? was : [...was, id]);
    setOpenGroup((was) => groupOf(groups, id)?.title ?? was);
    if (window.location.hash !== `#/${id}`) {
      window.location.hash = `#/${id}`;
    }
  }, [groups]);

  useEffect(() => {
    const onHash = () => go(fromHash(window.location.hash));
    window.addEventListener('hashchange', onHash);
    return () => window.removeEventListener('hashchange', onHash);
  }, [go, fromHash]);

  useEffect(() => {
    if (bar.elsewhere) {
      toast.info(`${bar.elsewhere} of this App Deck's Cartridges run only on the desktop, so they aren't on this bar.`);
    }
  }, [bar.elsewhere, toast]);

  const onAnswer = (page: PageInfo) => {
    if (page.report) {
      setReport(page.report);
    }
    if (page.open) {
      const { screen, request } = page.open;
      if (findItem(groups, screen)) {
        setRequests((was) => ({ ...was, [screen]: { ...request } }));
        go(screen);
      } else {
        toast.warning("That screen isn't on your bar.");
      }
    }
  };

  const logOut = async () => {
    try {
      await api.logOut();
    } finally {
      window.location.hash = '';
      onLoggedOut();
    }
  };

  const item = findItem(groups, selected);
  const shownGroups = withDeckItems(groups, bar.mayExport ?? false);

  return (
    <div className="app tracker-app">
      <header className="app-header">
        <img src={UP + flatUrl('tracker', dark)} width={20} height={20} alt="" />
        <span className="app-name">{info.title ?? 'Tracker Three'}</span>
        <div className="header-choices">
          <Switch label="Dark" on={dark} onChange={(on) => setPrefs({ theme: on ? 'dark' : 'light' })} />
          <button type="button" title={HELP_HINT} onClick={onHelp}>Help</button>
          <button type="button" onClick={() => setAbout(true)}>About Tracker Three</button>
          <button type="button" onClick={() => void logOut()}>Log out</button>
        </div>
      </header>

      <div className="app-body">
        <OutlookBar groups={shownGroups} openGroup={openGroup} selected={selected} onOpenGroup={setOpenGroup}
          onSelect={(chosen) => {
            if (chosen.id === 'deck-help') {
              onHelp();
            } else if (chosen.id === EXPORT.id) {
              setExporting(true);
            } else if (chosen.id === 'deck-about') {
              setAbout(true);
            } else {
              go(chosen.id);
            }
          }}
          iconUrl={(i) => UP + barIconUrl(catalogue, prefs.iconSet, i.iconId, dark, i.colour)}
          iconSize={barIconSize(prefs.iconSet)} label="Tracker Three" />
        <main className="app-content">
          {groups.length === 0 && <p className="screen muted">Your access level has no screens on this bar.</p>}
          {opened.map((id) => (
            <div key={id} hidden={id !== selected} className="tracker-screen">
              <PageView api={api} screen={id} request={requests[id] ?? null}
                onRequestDone={() => setRequests((was) => ({ ...was, [id]: null }))} onAnswer={onAnswer} />
            </div>
          ))}
        </main>
      </div>

      <footer className="status-bar">
        <span>{item?.title ?? 'Ready'}{info.who ? ` · ${info.who}` : ''}</span>
        <span>On {info.database} · Made with DFramework Web {info.version}</span>
      </footer>

      {exporting && <ExportPanel name="Tracker Three" api={api} onClose={() => setExporting(false)} />}
      {about && <About api={api} info={info} onClose={() => setAbout(false)} />}
      {report && <ReportView api={api} report={report} onClose={() => setReport(null)} />}
    </div>
  );
}

/** About Tracker Three: the Image 7 Synthetics logo, and who built it, as the desktop's About says. */
export function About({ api, info, onClose }: { api: TrackerApi; info: Info; onClose: () => void }) {
  return (
    <div className="tracker-dialog-back" onClick={onClose}>
      <div className="tracker-dialog" role="dialog" aria-modal="true" aria-label="About Tracker Three"
        onClick={(e) => e.stopPropagation()} onKeyDown={(e) => e.key === 'Escape' && onClose()}>
        <img className="tracker-logo" src={api.logoUrl} alt="Image 7 Synthetics" width={300} />
        <p className="tracker-about">{info.about}</p>
        <div className="tracker-actions">
          <button type="button" className="primary" autoFocus onClick={onClose}>OK</button>
        </div>
      </div>
    </div>
  );
}

/** A report's pages, as the JavaFX version shows them, with Print and Save as web page. */
function ReportView({ api, report, onClose }: { api: TrackerApi; report: NonNullable<PageInfo['report']>;
  onClose: () => void }) {
  const pages = Array.from({ length: report.pages }, (_, i) => i);
  return (
    <div className="tracker-dialog-back tracker-report-back">
      <div className="tracker-dialog tracker-report" role="dialog" aria-modal="true" aria-label={report.title}
        onKeyDown={(e) => e.key === 'Escape' && onClose()}>
        <div className="tracker-report-bar">
          <strong>{report.title}</strong>
          <span className="muted">{report.pages === 1 ? '1 page' : `${report.pages} pages`}</span>
          <button type="button" onClick={() => window.print()}>Print</button>
          <a className="button" href={api.reportHtmlUrl(report.id)} download>Save as web page</a>
          <button type="button" className="primary" autoFocus onClick={onClose}>Close</button>
        </div>
        <div className="tracker-report-pages">
          {pages.map((i) => (
            <img key={i} src={api.reportPageUrl(report.id, i)} alt={`Page ${i + 1} of ${report.title}`} />
          ))}
        </div>
      </div>
    </div>
  );
}
