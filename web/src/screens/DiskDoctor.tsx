// Disk Doctor, read-only: the same applets/disk-doctor.json the desktop demos run, read in the browser and
// built into its own Outlook bar, to show the one file describes the application on the web too.
// Nothing here looks at this computer: the plugins' screens show sample data, labelled as such.

import { useEffect, useState } from 'react';
import { readApplet, type Applet, type AppletItem } from '../core/applet';
import { appletBar, itemId } from '../core/appletBar';
import { barIconSize, barIconUrl, flatUrl } from '../core/icons';
import { knownPlugin, settingLabel, settingValue } from '../core/plugins';
import { Breadcrumbs } from '../shell/Breadcrumbs';
import { OutlookBar } from '../shell/OutlookBar';
import { findItem } from '../shell/bar';
import type { ScreenProps } from './screen';

/** Where the sync script puts a copy of the file, beside the page. */
export const DISK_DOCTOR = 'applets/disk-doctor.json';

type Loaded = { applet: Applet } | { problem: string } | null;

export function DiskDoctor(props: ScreenProps) {
  const [loaded, setLoaded] = useState<Loaded>(null);

  useEffect(() => {
    let current = true;
    fetch(DISK_DOCTOR)
      .then((response) => {
        if (!response.ok) {
          throw new Error(`The file couldn't be loaded: ${response.status} ${response.statusText}.`);
        }
        return response.text();
      })
      .then((text) => current && setLoaded({ applet: readApplet(text) }))
      .catch((e: Error) => current && setLoaded({ problem: e.message }));
    return () => {
      current = false;
    };
  }, []);

  return (
    <section className="screen applet-screen">
      <p className="muted">
        A preview of the Disk Doctor App Deck, <code>applets/disk-doctor.json</code>, the file the desktop demos run with
        {' '}<code>--applet disk-doctor</code>. It's read here as it is, comments and all. It can't be changed here.
      </p>
      {loaded === null && <p>Loading…</p>}
      {loaded !== null && 'problem' in loaded && <p className="problem" role="alert">{loaded.problem}</p>}
      {loaded !== null && 'applet' in loaded && <AppletPreview applet={loaded.applet} {...props} />}
    </section>
  );
}

/** The applet in a frame of its own: its title, its breadcrumbs, its bar, and the chosen plugin. */
export function AppletPreview({ applet, prefs, catalogue, icons }: ScreenProps & { applet: Applet }) {
  const groups = appletBar(applet);
  const [openGroup, setOpenGroup] = useState(groups[0]?.title ?? '');
  const [selected, setSelected] = useState<string | null>(groups[0]?.items[0]?.id ?? null);
  // The applet says which icons it uses; the page's choice is the fallback, as the demos' is.
  const set = applet.iconSet ?? prefs.iconSet;

  const item = applet.bar.flatMap((g) => g.items).find((i) => itemId(i) === selected);
  const group = applet.bar.find((g) => g.items.some((i) => itemId(i) === selected));
  const barItem = selected ? findItem(groups, selected) : undefined;

  return (
    <div className="applet-frame" aria-label={applet.name}>
      <div className="applet-title">
        <img src={flatUrl('applet-builder', icons.dark)} width={16} height={16} alt="" />
        {applet.name}
      </div>
      <div className="applet-body">
        <OutlookBar
          label={`${applet.name}'s Outlook bar`}
          groups={groups}
          openGroup={openGroup}
          selected={selected}
          onOpenGroup={setOpenGroup}
          onSelect={(chosen) => setSelected(chosen.id)}
          iconUrl={(i) => barIconUrl(catalogue, set, i.iconId, icons.dark, i.colour)}
          iconSize={barIconSize(set)}
        />
        <div className="applet-content">
          {applet.breadcrumbs && group && barItem && (
            <Breadcrumbs crumbs={[
              { label: applet.name, go: () => setSelected(groups[0]?.items[0]?.id ?? null) },
              { label: group.title, go: () => setOpenGroup(group.title) },
              { label: barItem.title },
            ]} />
          )}
          {item && barItem ? <PluginPreview item={item} title={barItem.title} dark={icons.dark} />
            : <p className="muted">Choose a Cartridge on the bar.</p>}
        </div>
      </div>
    </div>
  );
}

/**
 * What a plugin on the bar would show: its name, its settings from the file, and sample data. An exported App Deck
 * shows it for each Cartridge that doesn't work live in a browser yet, labelled as a preview.
 */
export function PluginPreview({ item, title, dark, labelled = false }: {
  item: AppletItem; title: string; dark: boolean; labelled?: boolean;
}) {
  const plugin = knownPlugin(item.plugin);
  if (!plugin) {
    return (
      <div className="plugin-preview">
        <h2>{title}</h2>
        <p className="problem">{item.plugin} isn't a Cartridge this page knows. On the desktop, its place on the bar
          says it's missing.</p>
      </div>
    );
  }
  const settings = Object.entries(item.values);
  return (
    <div className="plugin-preview">
      <div className="plugin-heading">
        <img src={flatUrl(plugin.iconId, dark, item.colour)} width={24} height={24} alt="" />
        <h2>{title}</h2>
        {labelled && <span className="preview-badge">Preview</span>}
        <span className="muted">{plugin.description}</span>
      </div>
      {labelled && (
        <p className="sample-note">
          A preview: {plugin.name} works on the desktop, where it can look at the computer it runs on. A web page
          can't, so this shows its settings and sample data.
        </p>
      )}

      <h3>Its settings in the file</h3>
      {settings.length === 0
        ? <p className="muted">None: {plugin.name} starts as it usually does.</p>
        : (
          <table className="settings" aria-label="Its settings">
            <thead><tr><th>Setting</th><th>Value</th><th>Can people change it?</th></tr></thead>
            <tbody>
              {settings.map(([name, value]) => (
                <tr key={name}>
                  <td title={name}>{settingLabel(item.plugin, name)}</td>
                  <td>{settingValue(item.plugin, name, value)}</td>
                  <td>{item.fixed.includes(name) ? 'No: fixed by the file' : 'Yes: this is where it starts'}</td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      {item.with !== '' && <p className="muted">Kept under the name <code>{item.with}</code>, in <code>{item.plugin}</code>.</p>}

      <h3>What it shows</h3>
      <p className="sample-note">Sample data: live data comes in a later version.</p>
      <SampleData item={item} />
    </div>
  );
}

/** Made-up rows in the shape the desktop plugin shows, so the screen isn't empty. Never this computer's. */
function SampleData({ item }: { item: AppletItem }) {
  const allow = Array.isArray(item.values.allow) ? item.values.allow.map(String) : [];
  let header: string[];
  let rows: string[][];
  if (item.plugin === 'com.dframework.os' && allow.includes('Logs')) {
    header = ['Time', 'Program', 'Message'];
    rows = [
      ['09:14:02', 'kernel', 'usb 1-2: new high-speed USB device number 5'],
      ['09:15:40', 'NetworkManager', 'device (wlan0): state change: activated'],
      ['10:02:11', 'systemd', 'Started Daily apt download activities.'],
    ];
  } else if (item.plugin === 'com.dframework.os') {
    header = ['Disk', 'Used', 'Free', 'Type'];
    rows = [
      ['/', '41.2 GB of 64.0 GB (64%)', '22.8 GB', 'ext4'],
      ['/boot/efi', '6.1 MB of 511.0 MB (1%)', '504.9 MB', 'vfat'],
      ['/home', '310.5 GB of 931.5 GB (33%)', '621.0 GB', 'ext4'],
    ];
  } else if (item.plugin === 'com.dframework.apps') {
    header = ['App', 'Memory', 'Started'];
    rows = [
      ['Text Editor', '84 MB', '08:55'],
      ['Web Browser', '1.2 GB', '08:57'],
      ['Music', '210 MB', '09:30'],
    ];
  } else {
    return <p className="muted">There's no sample for {knownPlugin(item.plugin)?.name ?? item.plugin} yet.</p>;
  }
  return (
    <table className="sample" aria-label="Sample data">
      <thead><tr>{header.map((h) => <th key={h}>{h}</th>)}</tr></thead>
      <tbody>{rows.map((row) => <tr key={row[0]}>{row.map((cell, i) => <td key={i}>{cell}</td>)}</tr>)}</tbody>
    </table>
  );
}
