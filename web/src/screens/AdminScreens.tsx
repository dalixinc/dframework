// The Admin group of an exported App Deck (a Condensed Web Zip): Settings, Backups, About DFramework and the
// Plugin Manager, as the desktop demos have them. Everything here stays in this browser: nothing is sent anywhere.

import { useRef, useState } from 'react';
import type { Applet } from '../core/applet';
import { backupKeys, cartridgesOf, safeStorage, type ExportSettings } from '../core/deck';
import { ICON_SETS } from '../core/icons';
import { knownPlugin } from '../core/plugins';
import type { Prefs } from '../core/prefs';
import { Switch } from '../shell/Switch';
import { useToast } from '../shell/Toasts';
import type { ScreenProps } from './screen';

/** Settings: the theme, the icons and the breadcrumbs, which the usual DFramework Web has at the top. */
export function SettingsScreen({ prefs, setPrefs }: ScreenProps) {
  const dark = prefs.theme === 'dark';
  return (
    <section className="screen admin-screen">
      <h1>Settings</h1>
      <p className="muted">How this App Deck looks in this browser. They're kept here, and only here.</p>
      <div className="admin-choices">
        <span>Theme</span>
        <Switch label="Dark" on={dark} onChange={(on) => setPrefs({ theme: on ? 'dark' : 'light' })} />
        <label htmlFor="settings-icons">Icons</label>
        <select id="settings-icons" value={prefs.iconSet}
          onChange={(e) => setPrefs({ iconSet: e.target.value as Prefs['iconSet'] })}>
          {ICON_SETS.map((set) => <option key={set.id} value={set.id}>{set.name}</option>)}
        </select>
        <span>Breadcrumbs</span>
        <Switch label="Breadcrumbs" on={prefs.breadcrumbs} onChange={(breadcrumbs) => setPrefs({ breadcrumbs })} />
      </div>
    </section>
  );
}

/** A backup file: what this page keeps in the browser for one App Deck, by the names it keeps it under. */
interface Backup {
  format: 1;
  kind: 'dframework-web-backup';
  appDeck: string;
  saved: string;
  values: Record<string, string>;
}

/** Reads a backup's text, or says what's wrong with it. Only this App Deck's own keys are taken. */
export function readBackup(text: string, applet: Applet): Record<string, string> {
  let backup: Partial<Backup>;
  try {
    backup = JSON.parse(text) as Partial<Backup>;
  } catch {
    throw new Error("This isn't a backup file: it isn't JSON.");
  }
  if (backup?.kind !== 'dframework-web-backup' || backup.format !== 1 || typeof backup.values !== 'object' || backup.values === null) {
    throw new Error("This isn't a DFramework Web backup.");
  }
  if (backup.appDeck !== applet.id) {
    throw new Error(`This backup is of another App Deck, ${String(backup.appDeck)}, not ${applet.id}.`);
  }
  const keys = backupKeys(applet);
  return Object.fromEntries(Object.entries(backup.values)
    .filter(([key, value]) => keys.includes(key) && typeof value === 'string')) as Record<string, string>;
}

/** Backups: saves this browser's settings for the App Deck to a file, and puts them back from one. */
export function BackupsScreen({ applet, onRestored }: { applet: Applet; onRestored: () => void }) {
  const toast = useToast();
  const chooser = useRef<HTMLInputElement>(null);
  const [problem, setProblem] = useState<string | null>(null);

  const download = () => {
    const storage = safeStorage();
    const values: Record<string, string> = {};
    for (const key of backupKeys(applet)) {
      const value = storage?.getItem(key);
      if (value != null) {
        values[key] = value;
      }
    }
    const backup: Backup = { format: 1, kind: 'dframework-web-backup', appDeck: applet.id, saved: new Date().toISOString(), values };
    const url = URL.createObjectURL(new Blob([JSON.stringify(backup, null, 2)], { type: 'application/json' }));
    const link = document.createElement('a');
    link.href = url;
    link.download = `${applet.id}-settings.json`;
    link.click();
    URL.revokeObjectURL(url);
    toast.success('Saved. Keep the file to put these settings back later, here or in another browser.');
  };

  const restore = async (file: File) => {
    try {
      const values = readBackup(await file.text(), applet);
      const storage = safeStorage();
      for (const key of backupKeys(applet)) {
        if (key in values) {
          storage?.setItem(key, values[key]);
        } else {
          storage?.removeItem(key);
        }
      }
      setProblem(null);
      toast.success('Put back from the backup.');
      onRestored();
    } catch (e) {
      setProblem((e as Error).message);
    }
  };

  return (
    <section className="screen admin-screen">
      <h1>Backups</h1>
      <p>
        This App Deck keeps its settings in this browser only: the theme and icons, which Cartridges are turned off,
        and DNS Dig's last choices. A backup is a file of them, for you to keep.
      </p>
      <p><button type="button" onClick={download}>Save a backup…</button></p>
      <p>
        <button type="button" onClick={() => chooser.current?.click()}>Put back from a backup…</button>
        <input ref={chooser} type="file" accept=".json,application/json" hidden aria-label="Backup file"
          onChange={(e) => {
            const file = e.target.files?.[0];
            e.target.value = '';
            if (file) {
              void restore(file);
            }
          }} />
      </p>
      {problem && <p className="problem" role="alert">{problem}</p>}
    </section>
  );
}

/** About DFramework: the App Deck, what it's made with, and where it came from. */
export function AboutScreen({ applet, settings, icons }: ScreenProps & { applet: Applet; settings: ExportSettings }) {
  return (
    <section className="screen admin-screen">
      <div className="about">
        <img src={icons.large('dframework')} width={96} height={96} alt="" />
        <div>
          <h1>About DFramework</h1>
          <p><b>{applet.name}</b> is an App Deck: an application made of DFramework Cartridges, described by one file,
            {' '}<code>app-deck.json</code>, beside this page.</p>
          <p>DFramework Web {__DFRAMEWORK_VERSION__}, the browser version of DFramework, the Swing and JavaFX library
            first written in 2001 and revived in 2026.</p>
          {(settings.madeWith || settings.exported) && (
            <p className="muted">Exported{settings.madeWith ? ` from DFramework ${settings.madeWith}` : ''}
              {settings.exported ? ` on ${settings.exported}` : ''}.</p>
          )}
          <p className="muted">Everything runs in this browser. Nothing is sent anywhere, except DNS Dig's own questions
            to the DNS-over-HTTPS service you choose.</p>
          <p className="muted">Claudelet, with the Image 7 team. Icons by Erin.</p>
        </div>
      </div>
    </section>
  );
}

/** The Plugin Manager: turns the App Deck's Cartridges on and off, here. One always stays on. */
export function PluginManagerScreen({ applet, off, setOff, icons }: ScreenProps & {
  applet: Applet; off: string[]; setOff: (off: string[]) => void;
}) {
  const cartridges = cartridgesOf(applet);
  const onCount = cartridges.filter((id) => !off.includes(id)).length;
  return (
    <section className="screen admin-screen">
      <h1>Plugin Manager</h1>
      <p className="muted">
        The Cartridges in {applet.name}. One that's turned off leaves the Outlook bar, in this browser, until it's turned
        on again.
      </p>
      <ul className="cartridge-list" aria-label="Cartridges">
        {cartridges.map((id) => {
          const plugin = knownPlugin(id);
          const isOn = !off.includes(id);
          const last = isOn && onCount === 1;
          return (
            <li key={id}>
              <img src={icons.small(plugin?.iconId ?? 'warning')} width={24} height={24} alt="" />
              <span className="cartridge-name">
                <b>{plugin?.name ?? id}</b>{' '}<span className="muted">{id}</span>
                {plugin && <><br /><span className="muted">{plugin.description}</span></>}
              </span>
              <Switch label={isOn ? 'On' : 'Off'} on={isOn} disabled={last}
                title={last ? 'One Cartridge always stays on.' : undefined}
                onChange={(on) => setOff(on ? off.filter((each) => each !== id) : [...off, id])} />
            </li>
          );
        })}
      </ul>
      {cartridges.length === 1 && <p className="muted">It has one Cartridge, which always stays on.</p>}
    </section>
  );
}
