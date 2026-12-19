import { act, fireEvent, render, screen, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { IconCatalogue } from '../core/icons';
import { diskDoctorText } from '../testFiles';
import { DISK_DOCTOR, DiskDoctor } from './DiskDoctor';
import type { ScreenProps } from './screen';

const catalogue: IconCatalogue = {
  jewels: [{ id: 'os-commander', label: 'OS Commander', group: 'Plugins' }, { id: 'app-manager', label: 'App Manager', group: 'Plugins' }],
  flat: [],
};

const props: ScreenProps = {
  prefs: { theme: 'light', iconSet: 'spectrum', breadcrumbs: true },
  setPrefs: () => {},
  catalogue,
  icons: { large: (id) => id, small: (id) => id, set: 'spectrum', dark: false },
};

describe('DiskDoctor', () => {
  beforeEach(() => {
    vi.stubGlobal('fetch', vi.fn(async (path: string) => (path === DISK_DOCTOR
      ? new Response(diskDoctorText) : new Response('', { status: 404, statusText: 'Not Found' }))));
  });

  afterEach(() => {
    vi.unstubAllGlobals();
  });

  async function open() {
    render(<DiskDoctor {...props} />);
    await act(async () => {});
    return within(screen.getByRole('navigation', { name: "Disk Doctor's Outlook bar" }));
  }

  it('builds its bar from the file, with its names and colours', async () => {
    const bar = await open();
    const icon = (name: string) => bar.getByRole('button', { name }).querySelector('img')!;
    // The file asks for jewels, whatever the page uses.
    expect(icon('Disks').getAttribute('src')).toBe('icons/jewels/os-commander-amber.svg');
    expect(icon('Logs').getAttribute('src')).toBe('icons/jewels/os-commander-emerald.svg');
    fireEvent.click(bar.getByRole('button', { name: 'Tools' }));
    expect(icon('App Manager').getAttribute('src')).toBe('icons/jewels/app-manager.svg');
  });

  it("shows each item's settings, read-only, and which are fixed", async () => {
    const bar = await open();
    const rows = () => within(screen.getByRole('table', { name: 'Its settings' })).getAllByRole('row').map((r) => r.textContent);
    expect(rows()).toEqual([
      'SettingValueCan people change it?',
      'AllowDisksYes: this is where it starts',
      'Time limit300Yes: this is where it starts',
      'SafetyOnly lookNo: fixed by the file',
    ]);
    fireEvent.click(bar.getByRole('button', { name: 'Logs' }));
    expect(rows()[2]).toBe('Most lines5000Yes: this is where it starts');
    expect(screen.getByText('Sample data: live data comes in a later version.')).toBeTruthy();
    expect(screen.queryByRole('textbox')).toBeNull();   // nothing to edit
  });

  it('says so if the file cannot be loaded', async () => {
    vi.stubGlobal('fetch', vi.fn(async () => new Response('', { status: 404, statusText: 'Not Found' })));
    render(<DiskDoctor {...props} />);
    await act(async () => {});
    expect(screen.getByRole('alert').textContent).toBe("The file couldn't be loaded: 404 Not Found.");
  });
});
