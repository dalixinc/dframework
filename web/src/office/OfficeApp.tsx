// Office in a browser: the desktop's Outlook bar, DVerba and DNumeri. The server has the documents, with the desktop's own engine.

import { useEffect, useRef, useState } from 'react';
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
import type { OfficeApi, Info } from './api';
import { Dialog } from './Dialogs';
import { Numeri } from './Numeri';
import { Verba, type Leaving } from './Verba';

const PREFS_KEY = 'office';
/** The icons are at the top of the site, a folder up from this page. */
const UP = '../';
/** More screens go here, as they do in the desktop's office.json. */
const BAR: BarGroup[] = [
  { title: 'Office', items: [{ id: 'verba', title: 'DVerba', iconId: 'notes' }, { id: 'numeri', title: 'DNumeri', iconId: 'table' }] },
  // These open a window over the document, which stays.
  {
    title: 'Admin',
    items: [
      { id: 'help', title: 'Office Help', iconId: 'help' },
      { id: 'export', title: 'Export Office', iconId: 'export' },
      { id: 'about', title: 'About Office', iconId: 'about' },
      { id: 'login', title: 'Login', iconId: 'lock' },
    ],
  },
];

export function OfficeApp({ api }: { api: OfficeApi }) {
  const [prefs, setPrefs] = useState<Prefs>(() => loadPrefs(undefined, PREFS_KEY));
  const dark = prefs.theme === 'dark';
  const [info, setInfo] = useState<Info | null>(null);
  const [problem, setProblem] = useState('');
  const [group, setGroup] = useState('Office');
  const [selected, setSelected] = useState('verba');
  /** DNumeri starts when it's first chosen. After that both stay, with what's open in them. */
  const [counting, setCounting] = useState(false);
  const verba = useRef<(() => Promise<boolean>) | null>(null) as Leaving;
  const numeri = useRef<(() => Promise<boolean>) | null>(null) as Leaving;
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

  const choose = (id: string) => {
    setCounting((was) => was || id === 'numeri');
    setSelected(id);
  };
  // Each asks about what isn't saved in it.
  useEffect(() => {
    login.leaving.current = async () => {
      for (const may of [verba, numeri]) {
        if (may.current && !await may.current()) {
          return false;
        }
      }
      return true;
    };
    return () => { login.leaving.current = null; };
  }, [login.leaving, numeri, verba]);

  return (
    <div className="app verba-app">
      <header className="app-header">
        <img src={UP + flatUrl('file', dark)} width={20} height={20} alt="" />
        <span className="app-name">Office</span>
        <select className="office-which" aria-label="Program" value={selected} onChange={(e) => choose(e.target.value)}>
          {BAR[0].items.map((each) => <option key={each.id} value={each.id}>{each.title}</option>)}
        </select>
        <div className="header-choices">
          {login.who && <span className="muted">{login.who}</span>}
          <Switch label="Dark" on={dark} onChange={(on) => {
            const now: Prefs = { ...prefs, theme: on ? 'dark' : 'light' };
            setPrefs(now);
            savePrefs(now, undefined, PREFS_KEY);
          }} />
          <button type="button" title="How to use Office (F1)" onClick={help.show}>Help</button>
          <button type="button" onClick={() => setAbout(true)}>About Office</button>
        </div>
      </header>

      <div className="app-body">
        <OutlookBar groups={barFor(BAR, info?.mayExport)} openGroup={group} selected={selected} label="Office" iconSize={32}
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
            } else {
              choose(item.id);
            }
          }} />
        <main className="app-content">
          {info && (
            <>
              <div className="office-program" aria-hidden={selected !== 'verba'}>
                <Verba api={api} info={info} dark={dark} active={selected === 'verba'} leaving={verba} onShow={() => choose('verba')} />
              </div>
              {counting && (
                <div className="office-program" aria-hidden={selected !== 'numeri'}>
                  <Numeri api={api.books} fontUrl={api.fontUrl} info={info} dark={dark} active={selected === 'numeri'} leaving={numeri} onShow={() => choose('numeri')} />
                </div>
              )}
            </>
          )}
          {!info && <p className="verba-wait" role="status">{problem || 'Starting…'}</p>}
        </main>
      </div>

      {help.open && <HelpPanel name="Office" load={api.help} onClose={help.close} />}

      {exporting && <ExportPanel name="Office" api={api} onClose={() => setExporting(false)} />}

      {about && (
        <Dialog title="About Office" onCancel={() => setAbout(false)}>
          <img src={api.logoUrl} width={300} alt="Image 7 Synthetics" />
          <p>{info?.about ?? 'Built by Image 7 Synthetics.'}</p>
          <div className="verba-buttons"><button type="button" autoFocus onClick={() => setAbout(false)}>OK</button></div>
        </Dialog>
      )}
    </div>
  );
}
