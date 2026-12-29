// DVisualiser in a browser: the desktop's Outlook bar and its screens. The server works out what to draw, with the
// desktop's own engine.

import { useEffect, useState } from 'react';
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
import type { GraphApi, Info } from './api';
import { Equations } from './Equations';
import { Fourier } from './Fourier';

const PREFS_KEY = 'dvisualiser';
/** The icons are at the top of the site, a folder up from this page. */
const UP = '../';
/** More screens go here, as they do in the desktop's dvisualiser.json. */
const BAR: BarGroup[] = [{
  title: 'DVisualiser',
  items: [
    { id: 'equations', title: 'Equations', iconId: 'processes' },
    { id: 'fourier', title: 'Fourier', iconId: 'controls' },
  ],
}, {
  // These open a window over the screen, which stays.
  title: 'Admin',
  items: [
    { id: 'help', title: 'DVisualiser Help', iconId: 'help' },
    { id: 'export', title: 'Export DVisualiser', iconId: 'export' },
    { id: 'about', title: 'About DVisualiser', iconId: 'about' },
    { id: 'login', title: 'Login', iconId: 'lock' },
  ],
}];

export function DVisualiserApp({ api }: { api: GraphApi }) {
  const [prefs, setPrefs] = useState<Prefs>(() => loadPrefs(undefined, PREFS_KEY));
  const dark = prefs.theme === 'dark';
  const [screen, setScreen] = useState('equations');
  /** The Fourier screen is made when it's first opened. After that, each screen is kept as it was left. */
  const [fourier, setFourier] = useState(false);
  const [info, setInfo] = useState<Info | null>(null);
  const [about, setAbout] = useState(false);
  const [exporting, setExporting] = useState(false);
  const [group, setGroup] = useState('DVisualiser');
  const login = useLogin();
  const help = useHelp(!login.shut);

  useEffect(() => {
    document.documentElement.dataset.theme = prefs.theme;
  }, [prefs.theme]);

  useEffect(() => {
    api.info().then(setInfo, () => { /* the graph says so too */ });
  }, [api]);

  return (
    <div className="app graph-app">
      <header className="app-header">
        <img src={UP + flatUrl('processes', dark)} width={20} height={20} alt="" />
        <span className="app-name">DVisualiser</span>
        <div className="header-choices">
          {login.who && <span className="muted">{login.who}</span>}
          <Switch label="Dark" on={dark} onChange={(on) => {
            const now: Prefs = { ...prefs, theme: on ? 'dark' : 'light' };
            setPrefs(now);
            savePrefs(now, undefined, PREFS_KEY);
          }} />
          <button type="button" title={HELP_HINT} onClick={help.show}>Help</button>
          <button type="button" onClick={() => setAbout(true)}>About DVisualiser</button>
        </div>
      </header>

      <div className="app-body">
        <OutlookBar groups={barFor(BAR, info?.mayExport)} openGroup={group} selected={screen} label="DVisualiser" iconSize={32}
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
            } else {
              setScreen(id);
              setFourier((was) => was || id === 'fourier');
            }
          }} />
        <main className="app-content">
          <div className="graph-screen" hidden={screen !== 'equations'}><Equations api={api} dark={dark} /></div>
          {fourier && (
            <div className="graph-screen" hidden={screen !== 'fourier'}>
              <Fourier api={api} dark={dark} showing={screen === 'fourier'} />
            </div>
          )}
        </main>
      </div>

      {help.open && <HelpPanel name="DVisualiser" load={api.help} onClose={help.close} />}

      {exporting && <ExportPanel name="DVisualiser" api={api} onClose={() => setExporting(false)} />}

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
