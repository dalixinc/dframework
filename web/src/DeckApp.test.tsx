import { act, cleanup, fireEvent, render, screen, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { DeckApp } from './DeckApp';
import { readApplet } from './core/applet';
import { forgetBridge } from './core/localApi';
import type { ExportSettings } from './core/deck';
import { readBackup } from './screens/AdminScreens';
import { ToastProvider } from './shell/Toasts';
import { diskDoctorText } from './testFiles';

const MANIFESTS: Record<string, string> = {
  'icons/jewels.json': JSON.stringify({ icons: [] }),
  'icons/flat.json': JSON.stringify({ icons: [] }),
};

const ALL: ExportSettings = { admin: ['settings', 'backups', 'about', 'plugins'], madeWith: '4.3.0', exported: '2026-12-20' };

/** Disk Doctor with DNS Dig and Signature Manager added, to have Cartridges that work live. */
const withDig = readApplet(diskDoctorText.replace('{"plugin": "com.dframework.apps"}',
  '{"plugin": "com.dframework.apps"}, {"plugin": "com.dframework.dig"}, {"plugin": "com.dframework.sig"}'));

async function open(applet = readApplet(diskDoctorText), settings = ALL) {
  render(<ToastProvider><DeckApp applet={applet} settings={settings} fetchText={async (path) => MANIFESTS[path]} /></ToastProvider>);
  await act(async () => {});
}

function bar() {
  return within(screen.getByRole('navigation', { name: 'Outlook bar' }));
}

function groups(): string[] {
  return bar().getAllByRole('button').filter((b) => b.getAttribute('aria-expanded') !== null).map((b) => b.textContent ?? '');
}

describe('DeckApp', () => {
  beforeEach(() => {
    forgetBridge();
    vi.stubGlobal('fetch', vi.fn(async () => new Response('Not found', { status: 404 })));   // a static server
  });

  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it("opens straight into the App Deck: its name, its bar, and Admin, but none of DFramework Web's own screens", async () => {
    await open();
    expect(document.title).toBe('Disk Doctor');
    expect(screen.getByRole('banner').textContent).toContain('Disk Doctor');
    expect(groups()).toEqual(['Examine', 'Tools', 'Admin']);
    expect(screen.queryByText('Showcase')).toBeNull();
    expect(screen.getByRole('navigation', { name: 'Breadcrumbs' }).textContent).toBe('Disk Doctor›Examine›Disks');
    // The first item is a preview, labelled as one, with its settings from the file.
    expect(screen.getByText('Preview')).toBeTruthy();
    expect(screen.getByText('Only look')).toBeTruthy();
    expect(screen.getByRole('contentinfo').textContent).toContain('Made with DFramework Web');
  });

  it("has the right-click menu, whose About is the Admin group's About DFramework, if the export kept it", async () => {
    await open();
    fireEvent.contextMenu(screen.getByRole('main'));
    fireEvent.click(within(screen.getByRole('menu')).getByRole('menuitem', { name: 'About DFramework' }));
    await act(async () => new Promise((resolve) => setTimeout(resolve, 5)));
    expect(screen.getByRole('heading', { name: 'About DFramework' })).toBeTruthy();
    cleanup();

    await open(readApplet(diskDoctorText), { ...ALL, admin: ['settings'] });
    fireEvent.contextMenu(screen.getByRole('main'));
    const about = within(screen.getByRole('menu')).getByRole('menuitem', { name: 'About DFramework' }) as HTMLButtonElement;
    expect(about.disabled).toBe(true);
  });

  it("has the Admin screens the export chose, and only those", async () => {
    await open(readApplet(diskDoctorText), { ...ALL, admin: ['settings', 'about', 'plugins'] });
    fireEvent.click(bar().getByRole('button', { name: 'Admin' }));
    expect(bar().getByRole('button', { name: 'Settings' })).toBeTruthy();
    expect(bar().getByRole('button', { name: 'About DFramework' })).toBeTruthy();
    expect(bar().getByRole('button', { name: 'Plugin Manager' })).toBeTruthy();
    expect(bar().queryByRole('button', { name: 'Backups' })).toBeNull();

    fireEvent.click(bar().getByRole('button', { name: 'About DFramework' }));
    expect(screen.getByText(/Exported from DFramework 4.3.0 on 2026-12-20/)).toBeTruthy();
  });

  it('shows DNS Dig live, with Local dig off on a static server', async () => {
    await open(withDig);
    fireEvent.click(bar().getByRole('button', { name: 'Tools' }));
    fireEvent.click(bar().getByRole('button', { name: 'DNS Dig' }));
    await act(async () => {});
    expect(window.location.hash).toBe('#/com.dframework.dig');
    expect(screen.getByRole('heading', { name: 'DNS Dig' })).toBeTruthy();
    expect(screen.queryByText('Preview')).toBeNull();
  });

  it('shows Escape Velocity live, the tutorial itself', async () => {
    vi.spyOn(HTMLCanvasElement.prototype, 'getContext').mockReturnValue(null);
    await open(readApplet(diskDoctorText.replace('{"plugin": "com.dframework.apps"}',
      '{"plugin": "com.dframework.apps"}, {"plugin": "com.dframework.escape"}')));
    fireEvent.click(bar().getByRole('button', { name: 'Tools' }));
    fireEvent.click(bar().getByRole('button', { name: 'Escape Velocity' }));
    await act(async () => {});
    expect(window.location.hash).toBe('#/com.dframework.escape');
    expect(screen.getByText('Escape velocity from Earth: 11.19 kilometres a second')).toBeTruthy();
    expect(screen.queryByText('Preview')).toBeNull();
  });

  it('shows Spring and Spring Boot live, the tutorial itself', async () => {
    vi.spyOn(HTMLCanvasElement.prototype, 'getContext').mockReturnValue(null);
    await open(readApplet(diskDoctorText.replace('{"plugin": "com.dframework.apps"}',
      '{"plugin": "com.dframework.apps"}, {"plugin": "com.dframework.spring"}')));
    fireEvent.click(bar().getByRole('button', { name: 'Tools' }));
    fireEvent.click(bar().getByRole('button', { name: 'Spring and Spring Boot' }));
    await act(async () => {});
    expect(window.location.hash).toBe('#/com.dframework.spring');
    expect(screen.getByText('Step 1 of 10: The application context starts')).toBeTruthy();
    expect(screen.queryByText('Preview')).toBeNull();
  });

  it('shows Orbits live, the tutorial itself', async () => {
    vi.spyOn(HTMLCanvasElement.prototype, 'getContext').mockReturnValue(null);
    await open(readApplet(diskDoctorText.replace('{"plugin": "com.dframework.apps"}',
      '{"plugin": "com.dframework.apps"}, {"plugin": "com.dframework.orbits"}')));
    fireEvent.click(bar().getByRole('button', { name: 'Tools' }));
    fireEvent.click(bar().getByRole('button', { name: 'Orbits' }));
    await act(async () => {});
    expect(window.location.hash).toBe('#/com.dframework.orbits');
    expect(screen.getByText('400 kilometres above Earth: circular orbital speed 7.67, escape velocity 10.85 '
      + 'kilometres a second')).toBeTruthy();
    expect(screen.queryByText('Preview')).toBeNull();
  });

  it('shows General Relativity live, the tutorial itself', async () => {
    vi.spyOn(HTMLCanvasElement.prototype, 'getContext').mockReturnValue(null);
    await open(readApplet(diskDoctorText.replace('{"plugin": "com.dframework.apps"}',
      '{"plugin": "com.dframework.apps"}, {"plugin": "com.dframework.gravity"}')));
    fireEvent.click(bar().getByRole('button', { name: 'Tools' }));
    fireEvent.click(bar().getByRole('button', { name: 'General Relativity' }));
    await act(async () => {});
    expect(window.location.hash).toBe('#/com.dframework.gravity');
    expect(screen.getByRole('button', { name: '1. Equivalence principle', pressed: true })).toBeTruthy();
    expect(screen.queryByText('Preview')).toBeNull();
  });

  it('shows How a Processor Works live, the tutorial itself', async () => {
    vi.spyOn(HTMLCanvasElement.prototype, 'getContext').mockReturnValue(null);
    await open(readApplet(diskDoctorText.replace('{"plugin": "com.dframework.apps"}',
      '{"plugin": "com.dframework.apps"}, {"plugin": "com.dframework.processor"}')));
    fireEvent.click(bar().getByRole('button', { name: 'Tools' }));
    fireEvent.click(bar().getByRole('button', { name: 'How a Processor Works' }));
    await act(async () => {});
    expect(window.location.hash).toBe('#/com.dframework.processor');
    expect(screen.getByRole('button', { name: 'Whole program', pressed: true })).toBeTruthy();
    expect(screen.queryByText('Preview')).toBeNull();
  });

  it('shows Sets and Numbers live, the lesson itself', async () => {
    vi.spyOn(HTMLCanvasElement.prototype, 'getContext').mockReturnValue(null);
    await open(readApplet(diskDoctorText.replace('{"plugin": "com.dframework.apps"}',
      '{"plugin": "com.dframework.apps"}, {"plugin": "com.dframework.sets"}')));
    fireEvent.click(bar().getByRole('button', { name: 'Tools' }));
    fireEvent.click(bar().getByRole('button', { name: 'Sets and Numbers' }));
    await act(async () => {});
    expect(window.location.hash).toBe('#/com.dframework.sets');
    expect(screen.getByRole('button', { name: '1. What is a set?', pressed: true })).toBeTruthy();
    expect(screen.queryByText('Preview')).toBeNull();
  });

  it('links lessons only to those in the same App Deck', async () => {
    vi.spyOn(HTMLCanvasElement.prototype, 'getContext').mockReturnValue(null);
    const withLessons = (...ids: string[]) => readApplet(diskDoctorText.replace('{"plugin": "com.dframework.apps"}',
      ['com.dframework.apps', ...ids].map((id) => `{"plugin": "${id}"}`).join(', ')));
    await open(withLessons('com.dframework.towers'));
    fireEvent.click(bar().getByRole('button', { name: 'Tools' }));
    fireEvent.click(bar().getByRole('button', { name: 'Adding to Towers' }));
    await act(async () => {});
    expect(screen.getByRole('button', { name: '1. Adding', pressed: true })).toBeTruthy();
    expect(screen.queryByRole('button', { name: 'Same idea elsewhere' })).toBeNull();
    cleanup();

    window.location.hash = '';
    await open(withLessons('com.dframework.towers', 'com.dframework.sets'));
    fireEvent.click(bar().getByRole('button', { name: 'Tools' }));
    fireEvent.click(bar().getByRole('button', { name: 'Adding to Towers' }));
    await act(async () => {});
    fireEvent.click(screen.getByRole('button', { name: 'Same idea elsewhere' }));
    fireEvent.click(screen.getByRole('button', { name: 'Sets and Numbers: part 2, Venn diagrams' }));
    await act(async () => {});
    expect(window.location.hash).toBe('#/com.dframework.sets');
    expect(screen.getByRole('button', { name: '2. Venn diagrams', pressed: true })).toBeTruthy();
  });

  it('shows Signature Manager live, In-browser on a static server', async () => {
    await open(withDig);
    fireEvent.click(bar().getByRole('button', { name: 'Tools' }));
    fireEvent.click(bar().getByRole('button', { name: 'Signature Manager' }));
    await act(async () => {});
    expect(window.location.hash).toBe('#/com.dframework.sig');
    expect(screen.getByRole('heading', { name: 'Signature Manager' })).toBeTruthy();
    expect(screen.getByRole('tab', { name: 'GPG signature' })).toBeTruthy();
    expect((screen.getByRole('radio', { name: 'In-browser' }) as HTMLInputElement).checked).toBe(true);
    expect(screen.queryByText('Preview')).toBeNull();
  });

  it('shows Connectors Demo by its name, as a preview, as it works only on the desktop', async () => {
    await open(readApplet('{"format": 1, "name": "Connectors", "bar": [{"group": "Demos", "items": '
      + '[{"plugin": "com.dframework.connectors"}]}]}'));
    expect(bar().getByRole('button', { name: 'Connectors Demo' })).toBeTruthy();
    expect(screen.getByRole('heading', { name: 'Connectors Demo' })).toBeTruthy();
    expect(screen.getByText(/A preview: Connectors Demo works on the desktop/)).toBeTruthy();
    expect(screen.queryByText(/isn't a Cartridge this page knows/)).toBeNull();
  });

  it('turns a Cartridge off in the Plugin Manager, which takes it off the bar, and keeps one on', async () => {
    await open();
    fireEvent.click(bar().getByRole('button', { name: 'Admin' }));
    fireEvent.click(bar().getByRole('button', { name: 'Plugin Manager' }));
    const list = within(screen.getByRole('list', { name: 'Cartridges' }));
    const switches = list.getAllByRole('switch');
    expect(switches).toHaveLength(2);

    fireEvent.click(switches[0]);   // OS Commander off: Disks and Logs go, and with them the Examine group
    expect(groups()).toEqual(['Tools', 'Admin']);
    expect(window.localStorage.getItem('dframework-web.deck.disk-doctor.off')).toBe('["com.dframework.os"]');
    expect((list.getAllByRole('switch')[1] as HTMLButtonElement).disabled).toBe(true);   // the last one stays on

    fireEvent.click(list.getAllByRole('switch')[0]);
    expect(groups()).toEqual(['Examine', 'Tools', 'Admin']);
  });

  it("keeps its own settings, starting from the App Deck's", async () => {
    await open();
    fireEvent.click(bar().getByRole('button', { name: 'Admin' }));
    fireEvent.click(bar().getByRole('button', { name: 'Settings' }));
    expect((screen.getByLabelText('Icons') as HTMLSelectElement).value).toBe('jewels');
    fireEvent.click(screen.getByRole('switch', { name: 'Dark' }));
    expect(document.documentElement.dataset.theme).toBe('dark');
    expect(window.localStorage.getItem('dframework-web.deck.disk-doctor.prefs')).toContain('"dark"');
    expect(window.localStorage.getItem('dframework-web.prefs')).toBeNull();
  });
});

describe('readBackup', () => {
  const applet = readApplet(diskDoctorText);

  it("takes only this App Deck's own settings", () => {
    const text = JSON.stringify({ format: 1, kind: 'dframework-web-backup', appDeck: 'disk-doctor', saved: 'now',
      values: { 'dframework-web.deck.disk-doctor.prefs': '{"theme":"dark"}', 'someone-else': 'x' } });
    expect(readBackup(text, applet)).toEqual({ 'dframework-web.deck.disk-doctor.prefs': '{"theme":"dark"}' });
  });

  it("takes the live Cartridges' own choices too", () => {
    const values = { 'dframework-web.mode.com.dframework.certs': 'online', 'dframework.sig.algorithm': 'SHA-512',
      'dframework-web.certs.address': 'example.com:8443', 'dframework-web.mode.com.dframework.sig': 'local' };
    const text = JSON.stringify({ format: 1, kind: 'dframework-web-backup', appDeck: 'disk-doctor', saved: 'now', values });
    expect(readBackup(text, applet)).toEqual(values);
  });

  it("refuses what isn't a backup of this App Deck", () => {
    expect(() => readBackup('nope', applet)).toThrow("isn't JSON");
    expect(() => readBackup('{}', applet)).toThrow("isn't a DFramework Web backup");
    expect(() => readBackup(JSON.stringify({ format: 1, kind: 'dframework-web-backup', appDeck: 'other', values: {} }), applet))
      .toThrow('another App Deck');
  });
});
