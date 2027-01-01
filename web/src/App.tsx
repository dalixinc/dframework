// DFramework Web: the shell, laid out like the desktop demos. The Outlook bar on the left, the breadcrumbs and
// the chosen screen on the right, the look's choices at the top, and a status bar at the bottom.
//
// Each screen has an address after the #, such as #/icons, so a reload or a bookmark comes back to it. The part
// after the # never reaches the server, so any static server can serve the page, the D Server included.

import { useCallback, useEffect, useMemo, useRef, useState, type ComponentType } from 'react';
import { ICON_SETS, NO_ICONS, barIconSize, barIconUrl, flatUrl, loadCatalogue, type IconCatalogue } from './core/icons';
import { useLessons } from './core/lessons';
import { loadPrefs, savePrefs, type Prefs } from './core/prefs';
import { Breadcrumbs } from './shell/Breadcrumbs';
import { CommandPalette, newCommandSearch, opensPalette, type Command } from './shell/CommandPalette';
import { ContextMenu } from './shell/ContextMenu';
import { OutlookBar } from './shell/OutlookBar';
import { Switch } from './shell/Switch';
import { useToast } from './shell/Toasts';
import { findItem, groupOf, type BarGroup } from './shell/bar';
import { DiskDoctor } from './screens/DiskDoctor';
import { DigScreen } from './screens/DigScreen';
import { CertsScreen } from './screens/CertsScreen';
import { SigScreen } from './screens/SigScreen';
import { EscapeScreen } from './screens/EscapeScreen';
import { SpringScreen } from './screens/SpringScreen';
import { OrbitsScreen } from './screens/OrbitsScreen';
import { GravityScreen } from './screens/GravityScreen';
import { ProcessorScreen } from './screens/ProcessorScreen';
import { SetsScreen } from './screens/SetsScreen';
import { TowersScreen } from './screens/TowersScreen';
import { RelativityScreen } from './screens/RelativityScreen';
import { IconsScreen } from './screens/IconsScreen';
import { ToastsScreen } from './screens/ToastsScreen';
import { Welcome } from './screens/Welcome';
import type { ScreenProps } from './screens/screen';

/** The app's own bar: the groups, and the screens in each with their icons. */
export const BAR: BarGroup[] = [
  {
    title: 'Showcase',
    items: [
      { id: 'welcome', title: 'Welcome', iconId: 'dframework' },
      { id: 'toasts', title: 'Toasts', iconId: 'toasts' },
      { id: 'icons', title: 'Icons', iconId: 'showcase' },
    ],
  },
  {
    // Cartridges: the capabilities apps are made of, here working in the browser.
    title: 'Cartridges',
    items: [
      { id: 'dig', title: 'DNS Dig', iconId: 'dns-dig' },
      { id: 'sig', title: 'Signature Manager', iconId: 'shield' },
      { id: 'certs', title: 'Certificate Inspector', iconId: 'certificate-inspector' },
    ],
  },
  {
    // Tutorials: visual lessons, as on the desktop.
    title: 'Tutorials',
    items: [
      { id: 'relativity', title: 'Special Relativity', iconId: 'time-in-java' },
      { id: 'escape', title: 'Escape Velocity', iconId: 'upload' },
      { id: 'spring', title: 'Spring and Spring Boot', iconId: 'services' },
      { id: 'orbits', title: 'Orbits', iconId: 'refresh' },
      { id: 'gravity', title: 'General Relativity', iconId: 'download' },
      { id: 'processor', title: 'How a Processor Works', iconId: 'cpu' },
    ],
  },
  {
    title: 'Learning System',
    items: [
      { id: 'sets', title: 'Sets and Numbers', iconId: 'packages' },
      { id: 'towers', title: 'Adding to Towers', iconId: 'packages' },
    ],
  },
  {
    // App Decks: applications made of Cartridges, saved as one file. The files keep their old folder name, applets/.
    title: 'App Decks',
    items: [{ id: 'disk-doctor', title: 'Disk Doctor', iconId: 'os-commander', colour: 'amber' }],
  },
];

const SCREENS: Record<string, ComponentType<ScreenProps>> = {
  welcome: Welcome,
  toasts: ToastsScreen,
  icons: IconsScreen,
  dig: DigScreen,
  sig: SigScreen,
  certs: CertsScreen,
  relativity: RelativityScreen,
  escape: EscapeScreen,
  spring: SpringScreen,
  orbits: OrbitsScreen,
  gravity: GravityScreen,
  processor: ProcessorScreen,
  sets: SetsScreen,
  towers: TowersScreen,
  'disk-doctor': DiskDoctor,
};

/** The lessons' screens, by their Cartridges' ids. */
const LESSONS: Record<string, string> = { 'com.dframework.sets': 'sets', 'com.dframework.towers': 'towers' };
const lessonScreen = (lesson: string): string | undefined => LESSONS[lesson];

const HOME = 'welcome';

/** The screen named after the # (#/icons), or the Welcome screen for anything else. */
export function screenFromHash(hash: string): string {
  const id = hash.replace(/^#\/?/, '');
  return id in SCREENS ? id : HOME;
}

export interface AppProps {
  /** How to fetch the icon manifests; tests pass their own. */
  fetchText?: (path: string) => Promise<string>;
}

const fetchFromServer = (path: string) => fetch(path).then((response) => {
  if (!response.ok) {
    throw new Error(`${path}: ${response.status}`);
  }
  return response.text();
});

export function App({ fetchText = fetchFromServer }: AppProps) {
  const toast = useToast();
  const [prefs, setPrefsState] = useState<Prefs>(() => loadPrefs());
  const [catalogue, setCatalogue] = useState<IconCatalogue>(NO_ICONS);
  const [selected, setSelected] = useState(() => screenFromHash(window.location.hash));
  const [openGroup, setOpenGroup] = useState(() => groupOf(BAR, selected)?.title ?? BAR[0].title);
  const [paletteOpen, setPaletteOpen] = useState(false);
  const search = useRef(newCommandSearch()).current;
  const dark = prefs.theme === 'dark';

  const setPrefs = useCallback((change: Partial<Prefs>) => {
    setPrefsState((was) => {
      const now = { ...was, ...change };
      savePrefs(now);
      return now;
    });
  }, []);

  // The theme is a data-theme attribute on the page, which styles.css reads.
  useEffect(() => {
    document.documentElement.dataset.theme = prefs.theme;
  }, [prefs.theme]);

  // Erin's manifests say which icons have jewels. Until they arrive, flat icons are shown.
  useEffect(() => {
    loadCatalogue(fetchText).then(setCatalogue, () => toast.error("The icons' lists couldn't be loaded."));
  }, [fetchText, toast]);

  /** Goes to a screen: chooses it, opens its group, and puts it in the address so the Back button works. */
  const go = useCallback((id: string) => {
    setSelected(id);
    setOpenGroup((was) => groupOf(BAR, id)?.title ?? was);
    if (screenFromHash(window.location.hash) !== id || window.location.hash === '') {
      window.location.hash = `#/${id}`;
    }
  }, []);

  const lessons = useLessons(lessonScreen, go);

  // Back, Forward, and addresses typed or pasted.
  useEffect(() => {
    const onHash = () => {
      const id = screenFromHash(window.location.hash);
      setSelected(id);
      setOpenGroup((was) => groupOf(BAR, id)?.title ?? was);
    };
    window.addEventListener('hashchange', onHash);
    return () => window.removeEventListener('hashchange', onHash);
  }, []);

  // The palette's keys. The page only hears them while it has focus, so it takes F1 from the browser only then.
  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      if (opensPalette(e)) {
        e.preventDefault();
        setPaletteOpen(true);
      }
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, []);

  const commands = useMemo<Command[]>(() => [
    ...BAR.flatMap((group) => group.items.map((item) => ({
      category: `Go to › ${group.title}`, name: item.title, run: () => go(item.id),
    }))),
    { category: 'Theme', name: 'Light', run: () => setPrefs({ theme: 'light' }) },
    { category: 'Theme', name: 'Dark', run: () => setPrefs({ theme: 'dark' }) },
    ...ICON_SETS.map((set) => ({ category: 'Icons', name: set.name, run: () => setPrefs({ iconSet: set.id }) })),
    { category: 'View', name: prefs.breadcrumbs ? 'Hide breadcrumbs' : 'Show breadcrumbs',
      run: () => setPrefs({ breadcrumbs: !prefs.breadcrumbs }) },
  ], [go, setPrefs, prefs.breadcrumbs]);

  const icons: ScreenProps['icons'] = {
    large: (id, colour) => barIconUrl(catalogue, prefs.iconSet, id, dark, colour),
    small: (id, colour) => flatUrl(id, dark, colour),
    set: prefs.iconSet,
    dark,
  };
  const Screen = SCREENS[selected];
  const item = findItem(BAR, selected);
  const group = groupOf(BAR, selected);

  return (
    <div className="app">
      <header className="app-header">
        <img src={flatUrl('dframework', dark)} width={20} height={20} alt="" />
        <span className="app-name">DFramework Web</span>
        <div className="header-choices">
          <Switch label="Dark" on={dark} onChange={(on) => setPrefs({ theme: on ? 'dark' : 'light' })} />
          <label>
            Icons{' '}
            <select value={prefs.iconSet} onChange={(e) => setPrefs({ iconSet: e.target.value as Prefs['iconSet'] })}>
              {ICON_SETS.map((set) => <option key={set.id} value={set.id}>{set.name}</option>)}
            </select>
          </label>
          <Switch label="Breadcrumbs" on={prefs.breadcrumbs} onChange={(breadcrumbs) => setPrefs({ breadcrumbs })} />
          <button type="button" onClick={() => setPaletteOpen(true)} title="Ctrl+Shift+P, F1 or Ctrl+K">
            Commands…
          </button>
        </div>
      </header>

      <div className="app-body">
        <OutlookBar
          groups={BAR}
          openGroup={openGroup}
          selected={selected}
          onOpenGroup={setOpenGroup}
          onSelect={(chosen) => go(chosen.id)}
          iconUrl={(i) => barIconUrl(catalogue, prefs.iconSet, i.iconId, dark, i.colour)}
          iconSize={barIconSize(prefs.iconSet)}
        />
        <main className="app-content">
          {prefs.breadcrumbs && item && group && (
            <Breadcrumbs crumbs={[
              { label: 'DFramework', go: () => go(HOME) },
              { label: group.title, go: () => go(group.items[0].id) },
              { label: item.title },
            ]} />
          )}
          <Screen prefs={prefs} setPrefs={setPrefs} catalogue={catalogue} icons={icons} lessons={lessons} />
        </main>
      </div>

      <footer className="status-bar">
        <span>{item?.title ?? 'Ready'}</span>
        {/* The same version as the desktop demos' status bars, from gradle.properties. */}
        <span>DFramework Web {__DFRAMEWORK_VERSION__}</span>
      </footer>

      {paletteOpen && <CommandPalette commands={commands} search={search} onClose={() => setPaletteOpen(false)} />}
      {/* Right-click anywhere. About is the Welcome screen, DFramework Web's About box. */}
      <ContextMenu onPalette={() => setPaletteOpen(true)} onAbout={() => go(HOME)} />
    </div>
  );
}
