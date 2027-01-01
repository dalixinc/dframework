// An exported App Deck: the page a Condensed Web Zip opens into. Its Outlook bar is the App Deck's own groups and
// items, then an Admin group (Settings, Backups, About DFramework, Plugin Manager, as the export chose), and
// nothing else: no Showcase. The usual DFramework Web is in App.tsx.
//
// A Cartridge that works live in a browser (DNS Dig, Signature Manager, Certificate Inspector and Special
// Relativity) shows its real screen; every other one shows the
// read-only preview card from the Disk Doctor screen, labelled as a preview.

import { useCallback, useEffect, useMemo, useRef, useState, type ReactNode } from 'react';
import type { Applet, AppletItem } from './core/applet';
import { appletBar, itemId } from './core/appletBar';
import { loadOff, prefsKey, saveOff, type AdminId, type ExportSettings } from './core/deck';
import { ICON_SETS, NO_ICONS, barIconSize, barIconUrl, flatUrl, loadCatalogue, type IconCatalogue } from './core/icons';
import { useLessons } from './core/lessons';
import { loadPrefs, savePrefs, type Prefs } from './core/prefs';
import { Breadcrumbs } from './shell/Breadcrumbs';
import { CommandPalette, newCommandSearch, opensPalette, type Command } from './shell/CommandPalette';
import { ContextMenu } from './shell/ContextMenu';
import { OutlookBar } from './shell/OutlookBar';
import { useToast } from './shell/Toasts';
import { findItem, groupOf, type BarGroup } from './shell/bar';
import { AboutScreen, BackupsScreen, PluginManagerScreen, SettingsScreen } from './screens/AdminScreens';
import { DigScreen } from './screens/DigScreen';
import { CertsScreen } from './screens/CertsScreen';
import { SigScreen } from './screens/SigScreen';
import { EscapeScreen } from './screens/EscapeScreen';
import { SpringScreen } from './screens/SpringScreen';
import { OrbitsScreen } from './screens/OrbitsScreen';
import { GravityScreen } from './screens/GravityScreen';
import { ProcessorScreen } from './screens/ProcessorScreen';
import { RelativityScreen } from './screens/RelativityScreen';
import { SetsScreen } from './screens/SetsScreen';
import { TowersScreen } from './screens/TowersScreen';
import { PluginPreview } from './screens/DiskDoctor';
import type { ScreenProps } from './screens/screen';

/** The Cartridges that work live in a browser, and their screens. The rest are previews. */
const LIVE: Record<string, (props: ScreenProps) => ReactNode> = {
  'com.dframework.dig': (props) => <DigScreen {...props} />,
  'com.dframework.sig': (props) => <SigScreen {...props} />,
  'com.dframework.certs': (props) => <CertsScreen {...props} />,
  'com.dframework.relativity': (props) => <RelativityScreen {...props} />,
  'com.dframework.escape': (props) => <EscapeScreen {...props} />,
  'com.dframework.spring': (props) => <SpringScreen {...props} />,
  'com.dframework.orbits': (props) => <OrbitsScreen {...props} />,
  'com.dframework.gravity': (props) => <GravityScreen {...props} />,
  'com.dframework.processor': (props) => <ProcessorScreen {...props} />,
  'com.dframework.sets': (props) => <SetsScreen {...props} />,
  'com.dframework.towers': (props) => <TowersScreen {...props} />,
};

const ADMIN_ITEMS: Record<AdminId, { title: string; iconId: string }> = {
  settings: { title: 'Settings', iconId: 'settings' },
  backups: { title: 'Backups', iconId: 'backup' },
  about: { title: 'About DFramework', iconId: 'dframework' },
  plugins: { title: 'Plugin Manager', iconId: 'plugins' },
};

/** An item's address after the #: its id on the bar, with ~ for the # a settings name adds (os#logs). */
export function deckAddress(id: string): string {
  return id.replace('#', '~');
}

export interface DeckAppProps {
  applet: Applet;
  settings: ExportSettings;
  /** How to fetch the icon manifests; tests pass their own. */
  fetchText?: (path: string) => Promise<string>;
}

const fetchFromServer = (path: string) => fetch(path).then((response) => {
  if (!response.ok) {
    throw new Error(`${path}: ${response.status}`);
  }
  return response.text();
});

export function DeckApp({ applet, settings, fetchText = fetchFromServer }: DeckAppProps) {
  const toast = useToast();
  const start: Partial<Prefs> = { breadcrumbs: applet.breadcrumbs, ...(applet.iconSet ? { iconSet: applet.iconSet } : {}) };
  const [prefs, setPrefsState] = useState<Prefs>(() => loadPrefs(undefined, prefsKey(applet), start));
  const [off, setOffState] = useState<string[]>(() => loadOff(applet));
  const [catalogue, setCatalogue] = useState<IconCatalogue>(NO_ICONS);
  const [paletteOpen, setPaletteOpen] = useState(false);
  const search = useRef(newCommandSearch()).current;
  const dark = prefs.theme === 'dark';

  // The bar: the App Deck's groups, without the Cartridges turned off, then Admin. Addresses use ~ for #.
  const items = useMemo(() => {
    const found = new Map<string, AppletItem>();
    applet.bar.forEach((group) => group.items.forEach((item) => found.set(deckAddress(itemId(item)), item)));
    return found;
  }, [applet]);
  const bar = useMemo<BarGroup[]>(() => {
    const deckGroups = appletBar(applet).map((group) => ({
      ...group,
      items: group.items.map((item) => ({ ...item, id: deckAddress(item.id) }))
        .filter((item) => !off.includes(items.get(item.id)?.plugin ?? '')),
    })).filter((group) => group.items.length > 0);
    const admin: BarGroup = {
      title: 'Admin',
      items: settings.admin.map((id) => ({ id: `admin-${id}`, ...ADMIN_ITEMS[id] })),
    };
    return [...deckGroups, admin];
  }, [applet, settings, off, items]);

  const home = bar[0].items[0].id;
  const screenFromHash = useCallback((hash: string) => {
    const id = decodeURIComponent(hash.replace(/^#\/?/, ''));
    return findItem(bar, id) ? id : home;
  }, [bar, home]);

  const [selected, setSelected] = useState(() => screenFromHash(window.location.hash));
  const [openGroup, setOpenGroup] = useState(() => groupOf(bar, selected)?.title ?? bar[0].title);

  const setPrefs = useCallback((change: Partial<Prefs>) => {
    setPrefsState((was) => {
      const now = { ...was, ...change };
      savePrefs(now, undefined, prefsKey(applet));
      return now;
    });
  }, [applet]);

  const setOff = useCallback((now: string[]) => {
    saveOff(applet, now);
    setOffState(now);
  }, [applet]);

  // The tab's title and the page's theme.
  useEffect(() => {
    document.title = applet.name;
  }, [applet.name]);
  useEffect(() => {
    document.documentElement.dataset.theme = prefs.theme;
  }, [prefs.theme]);

  useEffect(() => {
    loadCatalogue(fetchText).then(setCatalogue, () => toast.error("The icons' lists couldn't be loaded."));
  }, [fetchText, toast]);

  // A Cartridge turned off while it's showing: go to the first thing still on the bar.
  useEffect(() => {
    if (!findItem(bar, selected)) {
      setSelected(home);
      setOpenGroup(groupOf(bar, home)?.title ?? bar[0].title);
    }
  }, [bar, selected, home]);

  const go = useCallback((id: string) => {
    setSelected(id);
    setOpenGroup((was) => groupOf(bar, id)?.title ?? was);
    if (screenFromHash(window.location.hash) !== id || window.location.hash === '') {
      window.location.hash = `#/${id}`;
    }
  }, [bar, screenFromHash]);

  // A lesson is there to go to if it's on the bar. One that's turned off isn't.
  const lessonScreen = useCallback((lesson: string) => bar.flatMap((group) => group.items)
    .find((item) => items.get(item.id)?.plugin === lesson)?.id, [bar, items]);
  const lessons = useLessons(lessonScreen, go);

  useEffect(() => {
    const onHash = () => {
      const id = screenFromHash(window.location.hash);
      setSelected(id);
      setOpenGroup((was) => groupOf(bar, id)?.title ?? was);
    };
    window.addEventListener('hashchange', onHash);
    return () => window.removeEventListener('hashchange', onHash);
  }, [bar, screenFromHash]);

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
    ...bar.flatMap((group) => group.items.map((item) => ({
      category: `Go to › ${group.title}`, name: item.title, run: () => go(item.id),
    }))),
    { category: 'Theme', name: 'Light', run: () => setPrefs({ theme: 'light' }) },
    { category: 'Theme', name: 'Dark', run: () => setPrefs({ theme: 'dark' }) },
    ...ICON_SETS.map((set) => ({ category: 'Icons', name: set.name, run: () => setPrefs({ iconSet: set.id }) })),
    { category: 'View', name: prefs.breadcrumbs ? 'Hide breadcrumbs' : 'Show breadcrumbs',
      run: () => setPrefs({ breadcrumbs: !prefs.breadcrumbs }) },
  ], [bar, go, setPrefs, prefs.breadcrumbs]);

  const icons: ScreenProps['icons'] = {
    large: (id, colour) => barIconUrl(catalogue, prefs.iconSet, id, dark, colour),
    small: (id, colour) => flatUrl(id, dark, colour),
    set: prefs.iconSet,
    dark,
  };
  const props: ScreenProps = { prefs, setPrefs, catalogue, icons, lessons };
  const item = findItem(bar, selected);
  const group = groupOf(bar, selected);

  // After Backups puts settings back, read them again.
  const reload = () => {
    setPrefsState(loadPrefs(undefined, prefsKey(applet), start));
    setOffState(loadOff(applet));
  };

  let screen: ReactNode;
  const deckItem = items.get(selected);
  if (deckItem && item) {
    const live = LIVE[deckItem.plugin];
    screen = live ? live(props)
      : <section className="screen"><PluginPreview item={deckItem} title={item.title} dark={dark} labelled /></section>;
  } else {
    switch (selected) {
      case 'admin-settings': screen = <SettingsScreen {...props} />; break;
      case 'admin-backups': screen = <BackupsScreen applet={applet} onRestored={reload} />; break;
      case 'admin-about': screen = <AboutScreen {...props} applet={applet} settings={settings} />; break;
      default: screen = <PluginManagerScreen {...props} applet={applet} off={off} setOff={setOff} />;
    }
  }

  return (
    <div className="app">
      <header className="app-header">
        <img src={flatUrl('applet-builder', dark)} width={20} height={20} alt="" />
        <span className="app-name">{applet.name}</span>
        <div className="header-choices">
          <button type="button" onClick={() => setPaletteOpen(true)} title="Ctrl+Shift+P, F1 or Ctrl+K">
            Commands…
          </button>
        </div>
      </header>

      <div className="app-body">
        <OutlookBar
          groups={bar}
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
              { label: applet.name, go: () => go(home) },
              { label: group.title, go: () => go(group.items[0].id) },
              { label: item.title },
            ]} />
          )}
          {screen}
        </main>
      </div>

      <footer className="status-bar">
        <span>{item?.title ?? 'Ready'}</span>
        <span>Made with DFramework Web {__DFRAMEWORK_VERSION__}</span>
      </footer>

      {paletteOpen && <CommandPalette commands={commands} search={search} onClose={() => setPaletteOpen(false)} />}
      {/* Right-click anywhere. About is the Admin group's About DFramework, when the export kept it. */}
      <ContextMenu onPalette={() => setPaletteOpen(true)}
        onAbout={settings.admin.includes('about') ? () => go('admin-about') : undefined} />
    </div>
  );
}

/** What the page shows when app-deck.json is there but can't be read. */
export function DeckProblem({ message }: { message: string }) {
  return (
    <section className="deck-problem" role="alert">
      <h1>This App Deck can't be opened</h1>
      <p className="problem">{message}</p>
      <p className="muted">It's in app-deck.json, beside this page. Export it again from the Meta Creator, or fix the
        file, then reload.</p>
    </section>
  );
}
