// DPaint in a browser: the desktop's Outlook bar and its screen. The server paints, with the desktop's own engine.

import { useEffect, useState } from 'react';
import { flatUrl } from '../core/icons';
import { loadPrefs, savePrefs, type Prefs } from '../core/prefs';
import { barFor } from '../export/export';
import { ExportPanel } from '../export/ExportPanel';
import { HelpPanel } from '../help/HelpPanel';
import { useHelp } from '../help/help';
import { useLogin } from '../login/LoginGate';
import { OutlookBar } from '../shell/OutlookBar';
import { Switch } from '../shell/Switch';
import type { BarGroup } from '../shell/bar';
import type { PaintApi, Info } from './api';
import { Dialog } from './Dialogs';
import { Paint } from './Paint';

const PREFS_KEY = 'dpaint';
/** The icons are at the top of the site, a folder up from this page. */
const UP = '../';
/** More screens go here, as they do in the desktop's dpaint.json. */
const BAR: BarGroup[] = [
  { title: 'DPaint', items: [{ id: 'paint', title: 'Paint', iconId: 'theme' }] },
  // These open a window over the picture, which stays.
  {
    title: 'Admin',
    items: [
      { id: 'help', title: 'DPaint Help', iconId: 'help' },
      { id: 'export', title: 'Export DPaint', iconId: 'export' },
      { id: 'about', title: 'About DPaint', iconId: 'about' },
      { id: 'login', title: 'Login', iconId: 'lock' },
    ],
  },
];

export function DPaintApp({ api }: { api: PaintApi }) {
  const [prefs, setPrefs] = useState<Prefs>(() => loadPrefs(undefined, PREFS_KEY));
  const dark = prefs.theme === 'dark';
  const [info, setInfo] = useState<Info | null>(null);
  const [problem, setProblem] = useState('');
  const [group, setGroup] = useState('DPaint');
  const [about, setAbout] = useState(false);
  const login = useLogin();
  const help = useHelp(!login.shut);
  const [exporting, setExporting] = useState(false);

  useEffect(() => {
    document.documentElement.dataset.theme = prefs.theme;
  }, [prefs.theme]);

  useEffect(() => {
    api.info().then(setInfo, (e: Error) => setProblem(e.message));
  }, [api]);

  return (
    <div className="app paint-app">
      <header className="app-header">
        <img src={UP + flatUrl('theme', dark)} width={20} height={20} alt="" />
        <span className="app-name">DPaint</span>
        <div className="header-choices">
          {login.who && <span className="muted">{login.who}</span>}
          <Switch label="Dark" on={dark} onChange={(on) => {
            const now: Prefs = { ...prefs, theme: on ? 'dark' : 'light' };
            setPrefs(now);
            savePrefs(now, undefined, PREFS_KEY);
          }} />
          <button type="button" title="What each tool does, and how to use it (F1)" onClick={help.show}>Help</button>
          <button type="button" onClick={() => setAbout(true)}>About DPaint</button>
        </div>
      </header>

      <div className="app-body">
        <OutlookBar groups={barFor(BAR, info?.mayExport)} openGroup={group} selected="paint" label="DPaint" iconSize={32}
          iconUrl={(item) => UP + flatUrl(item.iconId, dark)} onOpenGroup={setGroup}
          onSelect={(item) => {
            if (item.id === 'help') {
              help.show();
            } else if (item.id === 'login') {
              login.show();
            } else if (item.id === 'export') {
              setExporting(true);
            } else if (item.id === 'about') {
              setAbout(true);
            }
          }} />
        <main className="app-content">
          {info ? <Paint api={api} info={info} dark={dark} /> : <p className="paint-wait" role="status">{problem || 'Starting…'}</p>}
        </main>
      </div>

      {help.open && <HelpPanel name="DPaint" load={api.help} onClose={help.close} />}

      {exporting && <ExportPanel name="DPaint" api={api} onClose={() => setExporting(false)} />}

      {about && (
        <Dialog title="About DPaint" onCancel={() => setAbout(false)}>
          <img src={api.logoUrl} width={300} alt="Image 7 Synthetics" />
          <p>{info?.about ?? 'Built by Image 7 Synthetics.'}</p>
          <div className="paint-buttons"><button type="button" autoFocus onClick={() => setAbout(false)}>OK</button></div>
        </Dialog>
      )}
    </div>
  );
}
