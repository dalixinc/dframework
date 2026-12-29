// Tracker Three's browser version against a pretend server: the login, the bar, a page's fields, tables and
// buttons, going to another screen, a report, About and logging out. The real server's own tests are in
// dframework-tracker-web.

import { act, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { describe, expect, it, vi } from 'vitest';
import { ToastProvider } from '../shell/Toasts';
import { sampleExport } from '../export/sample';
import { sampleHelp } from '../help/sample';
import type { BarInfo, Info, PageInfo, TrackerApi, Verb } from './api';
import { LAST_NAME_KEY } from './api';
import { TrackerApp } from './TrackerApp';

const INFO: Info = {
  name: 'Tracker Three', version: '4.4.25', builtBy: 'Image 7 Synthetics', rebuilds: 'Tracker Two',
  about: 'Tracker Three 4.4.25\n\nBuilt by Image 7 Synthetics.', database: 'tracker-three.db', loggedIn: false,
};

const BAR: BarInfo = {
  groups: [
    { title: 'Logging', items: [
      { id: 'my-calls', title: 'My Calls', iconId: 'my-calls', description: '' },
      { id: 'open-call', title: 'Open Call', iconId: 'open-call', description: '' },
    ] },
    { title: 'Reports', items: [{ id: 'report-customers', title: 'Customers', iconId: 'table', description: '' }] },
  ],
};

function page(partial: Partial<PageInfo>): PageInfo {
  return { title: '', intro: '', header: [], tabs: [{ title: '', sections: [], tables: [] }], values: {}, wrong: {},
    locked: [], actions: [], ...partial };
}

const login = (values: PageInfo['values'], extra: Partial<PageInfo> = {}) => page({
  title: 'Log in to Tracker Three',
  tabs: [{ title: '', tables: [], sections: [
    { title: '', columns: 1, fields: [
      { key: 'name', label: 'User name', kind: 'text', mandatory: true, hint: '' },
      { key: 'password', label: 'Password', kind: 'password', mandatory: false, hint: '' },
    ] },
  ] }],
  actions: [{ key: 'login', label: 'Log in', style: 'primary', confirm: '', disabled: false }],
  values, ...extra,
});

const myCalls = (chosen: number) => page({
  title: 'My Calls',
  tabs: [{ title: '', sections: [
    { title: 'Show', columns: 2, fields: [
      { key: 'openOnly', label: 'Open calls only', kind: 'check', mandatory: false, hint: '' },
      { key: 'from', label: 'From', kind: 'date', mandatory: false, hint: 'such as 26 Dec 2026' },
    ] },
  ], tables: [{
    key: 'calls', title: 'Calls', opens: 'open', empty: 'No calls.', chosen,
    columns: [{ key: 'ref', title: 'Ref', width: 40 }, { key: 'customer', title: 'Customer', width: 120 }],
    rows: [
      { id: 7, cells: { ref: '7', customer: 'Kestrel' }, order: { ref: 7, customer: 'kestrel' }, colour: '#cc0000', bold: false },
      { id: 12, cells: { ref: '12', customer: 'Harbour Lights' }, order: { ref: 12, customer: 'harbour lights' }, colour: '', bold: true },
    ],
  }] }],
  values: { openOnly: true, from: '' },
  actions: [{ key: 'open', label: 'Open call', style: 'primary', confirm: '', disabled: chosen === 0 }],
});

/** A pretend server that records what it was asked. */
function fakeApi() {
  const asked: { key: string; verb: Verb; body: Record<string, unknown> }[] = [];
  let loggedIn = false;
  let chosen = 0;
  const api: TrackerApi = {
    info: async () => ({ ...INFO, loggedIn, ...(loggedIn ? { who: 'Alex Morgan (alex)', title: 'Tracker Three - Alex Morgan (alex) - on tracker-three.db' } : {}) }),
    ...sampleExport('Tracker Three', 'tracker-three'),
    help: async () => sampleHelp('Tracker Three'),
    bar: async () => BAR,
    logOut: async () => { loggedIn = false; },
    logoUrl: 'logo.png',
    reportPageUrl: (id, n) => `report/${id}/${n}.png`,
    reportHtmlUrl: (id) => `report/${id}/report.html`,
    page: async (key, verb, body) => {
      asked.push({ key, verb, body });
      const values = (body.values ?? {}) as Record<string, string>;
      if (key === 'login') {
        if (verb === 'action' && values.password === 'right one') {
          loggedIn = true;
          return login({ name: values.name ?? 'alex' }, { loggedIn: true, message: { text: 'Logged in.', tone: 'success' } });
        }
        if (verb === 'action') {
          return login({ name: 'alex' }, { loggedIn: false, message: { text: "That user name and password don't match.", tone: 'warning' } });
        }
        return login({ name: (body.lastName as string) ?? '' }, { loggedIn: false });
      }
      if (key === 'my-calls') {
        if (verb === 'change' && typeof body.values === 'object' && 'calls' in (body.values as object)) {
          chosen = Number((body.values as Record<string, unknown>).calls);
        }
        if (verb === 'change' && values.from === 'soon') {
          return { ...myCalls(chosen), values: { openOnly: true, from: 'soon' }, wrong: { from: "That isn't a date." } };
        }
        if (verb === 'action') {
          return { ...myCalls(chosen), open: { screen: 'open-call', request: { call: chosen } } };
        }
        return myCalls(chosen);
      }
      if (key === 'open-call') {
        const ref = verb === 'request' ? String((body.request as Record<string, unknown>).call) : '';
        return page({ title: 'Open a Call', intro: ref ? `Call ${ref}.` : '', values: {} });
      }
      return page({
        title: 'Customers Report',
        actions: [{ key: 'show', label: 'Show report', style: 'primary', confirm: '', disabled: false }],
        ...(verb === 'action' ? { report: { id: 3, title: 'Customers Report', pages: 2 } } : {}),
      });
    },
  };
  return { api, asked };
}

const noIcons = () => Promise.resolve('{"icons":[]}');

async function start(api: TrackerApi) {
  render(<ToastProvider><TrackerApp api={api} splashMillis={0} fetchText={noIcons} /></ToastProvider>);
  await screen.findByRole('heading', { name: 'Log in to Tracker Three' });
}

async function logIn() {
  fireEvent.change(screen.getByLabelText('Password'), { target: { value: 'right one' } });
  fireEvent.click(screen.getByRole('button', { name: 'Log in' }));
  await screen.findByRole('heading', { name: 'My Calls' });
}

describe('Tracker Three in the browser', () => {
  it('says on the login page where the work goes, on a cloud host', async () => {
    const { api } = fakeApi();
    api.info = async () => ({ ...INFO, notice: 'What you do here is sent to the server.' });
    await start(api);
    expect(screen.getByText('What you do here is sent to the server.')).toBeTruthy();
  });

  it('shows the splash with the Image 7 Synthetics logo first', async () => {
    const { api } = fakeApi();
    render(<ToastProvider><TrackerApp api={api} splashMillis={60_000} fetchText={noIcons} /></ToastProvider>);
    expect(screen.getByRole('status', { name: 'Tracker Three is starting' })).toBeTruthy();
    expect(screen.getByAltText('Image 7 Synthetics')).toBeTruthy();
    expect(await screen.findByText('Version 4.4.25. Built by Image 7 Synthetics.')).toBeTruthy();
    expect(document.body.textContent).not.toMatch(/Independent/);
  });

  it('has the Dark switch on the login and at the top once logged in, and remembers it', async () => {
    const { api } = fakeApi();
    await start(api);
    const dark = () => screen.getByRole('switch', { name: 'Dark' });
    expect(dark().getAttribute('aria-checked')).toBe('false');
    fireEvent.click(dark());
    expect(document.documentElement.dataset.theme).toBe('dark');
    await logIn();
    expect(dark().getAttribute('aria-checked')).toBe('true');
    fireEvent.click(dark());
    expect(document.documentElement.dataset.theme).toBe('light');
  });

  it('starts the login with the name this browser used last, and says when it is wrong', async () => {
    window.localStorage.setItem(LAST_NAME_KEY, 'alex');
    const { api, asked } = fakeApi();
    await start(api);
    expect(asked[0]).toMatchObject({ key: 'login', verb: 'open', body: { lastName: 'alex' } });
    expect((screen.getByLabelText(/User name/) as HTMLInputElement).value).toBe('alex');
    fireEvent.change(screen.getByLabelText('Password'), { target: { value: 'wrong' } });
    fireEvent.click(screen.getByRole('button', { name: 'Log in' }));
    expect(await screen.findByText("That user name and password don't match.")).toBeTruthy();
    // The password was sent, and the box is empty again.
    expect(asked.at(-1)?.body.values).toMatchObject({ password: 'wrong' });
    expect((screen.getByLabelText('Password') as HTMLInputElement).value).toBe('');
  });

  it('logs in to the bar, with who it is in the title', async () => {
    const { api } = fakeApi();
    await start(api);
    await logIn();
    expect(screen.getByRole('navigation', { name: 'Tracker Three' }).textContent).toContain('My Calls');
    expect(screen.getByRole('button', { name: 'Reports' })).toBeTruthy();
    await waitFor(() => expect(document.title).toBe('Tracker Three - Alex Morgan (alex) - on tracker-three.db'));
  });

  it('chooses a row, and a double-click opens it in another screen with a request', async () => {
    const { api, asked } = fakeApi();
    await start(api);
    await logIn();
    const row = screen.getByText('Harbour Lights').closest('tr')!;
    expect(row.style.fontWeight).toBe('600');
    expect(screen.getByText('Kestrel').closest('tr')!.style.color).toBe('rgb(204, 0, 0)');
    fireEvent.click(row);
    fireEvent.doubleClick(row);
    expect(await screen.findByText('Call 12.')).toBeTruthy();
    expect(asked.map((a) => `${a.key} ${a.verb}`)).toEqual(expect.arrayContaining([
      'my-calls change', 'my-calls action', 'open-call open', 'open-call request']));
    expect(window.location.hash).toBe('#/open-call');
    // My Calls is kept as it was, for going back.
    fireEvent.click(screen.getByRole('button', { name: /My Calls/ }));
    expect(screen.getByText('Harbour Lights').closest('tr')!.getAttribute('aria-selected')).toBe('true');
  });

  it('sorts and searches a table as DTablePanel does', async () => {
    const { api } = fakeApi();
    await start(api);
    await logIn();
    const customers = () => Array.from(document.querySelectorAll('tbody tr')).map((r) => r.children[1].textContent);
    expect(customers()).toEqual(['Kestrel', 'Harbour Lights']);
    fireEvent.click(screen.getByRole('button', { name: 'Customer' }));
    expect(customers()).toEqual(['Harbour Lights', 'Kestrel']);
    fireEvent.change(screen.getByRole('searchbox'), { target: { value: 'kest' } });
    expect(customers()).toEqual(['Kestrel']);
  });

  it('sends text when the field is left, and shows why a date is wrong', async () => {
    const { api, asked } = fakeApi();
    await start(api);
    await logIn();
    const from = screen.getByLabelText('From') as HTMLInputElement;
    fireEvent.change(from, { target: { value: 'soon' } });
    expect(asked.at(-1)?.verb).toBe('open');   // nothing sent while typing
    fireEvent.blur(from);
    expect(await screen.findByText("That isn't a date.")).toBeTruthy();
    expect(asked.at(-1)).toMatchObject({ key: 'my-calls', verb: 'change', body: { key: 'from', values: { from: 'soon' } } });
    expect(from.getAttribute('aria-invalid')).toBe('true');
    expect(from.value).toBe('soon');
  });

  it('shows a report, with Save as web page', async () => {
    const { api } = fakeApi();
    await start(api);
    await logIn();
    fireEvent.click(screen.getByRole('button', { name: 'Reports' }));
    fireEvent.click(screen.getByRole('button', { name: /Customers/ }));
    fireEvent.click(await screen.findByRole('button', { name: 'Show report' }));
    const dialog = await screen.findByRole('dialog', { name: 'Customers Report' });
    expect(dialog.querySelectorAll('img')).toHaveLength(2);
    expect(screen.getByText('Save as web page').getAttribute('href')).toBe('report/3/report.html');
  });

  it('has About, saying it is built by Image 7 Synthetics, and logs out', async () => {
    const { api } = fakeApi();
    await start(api);
    await logIn();
    fireEvent.click(screen.getByRole('button', { name: 'About Tracker Three' }));
    const about = screen.getByRole('dialog', { name: 'About Tracker Three' });
    expect(about.textContent).toContain('Built by Image 7 Synthetics.');
    expect(about.querySelector('img')?.getAttribute('alt')).toBe('Image 7 Synthetics');
    fireEvent.click(screen.getByRole('button', { name: 'OK' }));
    await act(async () => { fireEvent.click(screen.getByRole('button', { name: 'Log out' })); });
    expect(await screen.findByRole('heading', { name: 'Log in to Tracker Three' })).toBeTruthy();
  });

  it('asks a button\'s question first, and does nothing if the answer is no', async () => {
    const { api, asked } = fakeApi();
    const original = api.page;
    api.page = async (key, verb, body) => key === 'my-calls' && verb === 'open'
      ? { ...myCalls(0), actions: [{ key: 'delete', label: 'Delete', style: 'danger', confirm: 'Delete it?', disabled: false }] }
      : original(key, verb, body);
    const confirm = vi.spyOn(window, 'confirm').mockReturnValue(false);
    await start(api);
    fireEvent.change(screen.getByLabelText('Password'), { target: { value: 'right one' } });
    fireEvent.click(screen.getByRole('button', { name: 'Log in' }));
    fireEvent.click(await screen.findByRole('button', { name: 'Delete' }));
    await waitFor(() => expect(confirm).toHaveBeenCalledWith('Delete it?'));
    expect(asked.some((a) => a.key === 'my-calls' && a.verb === 'action')).toBe(false);
    confirm.mockRestore();
  });
});

describe("Tracker Three's help", () => {
  it('opens on the login, before anyone logs in, and leaves what was typed', async () => {
    const { api } = fakeApi();
    await start(api);
    fireEvent.change(screen.getByLabelText(/^User name/), { target: { value: 'prudence' } });
    expect(fireEvent.keyDown(window, { key: 'F1' })).toBe(false);   // so the browser's own help stays shut
    const help = await screen.findByRole('dialog', { name: 'Tracker Three Help' });
    fireEvent.click(await screen.findByRole('button', { name: 'More in the User Guide' }));
    expect(screen.getByRole('heading', { name: 'More about starting' })).toBeTruthy();
    fireEvent.keyDown(help, { key: 'Escape' });
    expect(screen.queryByRole('dialog')).toBeNull();
    fireEvent.click(screen.getByRole('button', { name: 'Help' }));
    fireEvent.click(await screen.findByRole('button', { name: 'Close' }));
    expect(screen.getByLabelText<HTMLInputElement>(/^User name/).value).toBe('prudence');
  });

  it('opens with F1, its button and a bar group of its own', async () => {
    const { api } = fakeApi();
    await start(api);
    await logIn();
    expect(fireEvent.keyDown(window, { key: 'F1' })).toBe(false);   // so the browser's own help stays shut
    const help = await screen.findByRole('dialog', { name: 'Tracker Three Help' });
    fireEvent.click(await screen.findByRole('button', { name: 'More in the User Guide' }));
    expect(screen.getByRole('heading', { name: 'More about starting' })).toBeTruthy();
    fireEvent.keyDown(help, { key: 'Escape' });
    expect(screen.queryByRole('dialog')).toBeNull();
    fireEvent.click(within(screen.getByRole('banner')).getByRole('button', { name: 'Help' }));
    fireEvent.click(await screen.findByRole('button', { name: 'Close' }));
    fireEvent.click(within(screen.getByRole('navigation', { name: 'Tracker Three' })).getByRole('button', { name: 'Help' }));
    fireEvent.click(within(screen.getByRole('navigation', { name: 'Tracker Three' })).getByRole('button', { name: 'Help' }));
    const items = within(screen.getByRole('group', { name: 'Help' }));
    fireEvent.click(items.getByRole('button', { name: 'Tracker Three Help' }));
    fireEvent.keyDown(await screen.findByRole('dialog', { name: 'Tracker Three Help' }), { key: 'Escape' });
    fireEvent.click(items.getByRole('button', { name: 'About Tracker Three' }));
    expect(screen.getByRole('dialog', { name: 'About Tracker Three' })).toBeTruthy();
    expect(screen.getByRole('heading', { name: 'My Calls' })).toBeTruthy();
  });

  it('is on the bar of someone with no screens', async () => {
    const { api } = fakeApi();
    api.bar = async () => ({ groups: [] });
    await start(api);
    fireEvent.change(screen.getByLabelText('Password'), { target: { value: 'right one' } });
    fireEvent.click(screen.getByRole('button', { name: 'Log in' }));
    fireEvent.click(await screen.findByRole('button', { name: 'Tracker Three Help' }));
    expect(await screen.findByRole('dialog', { name: 'Tracker Three Help' })).toBeTruthy();
  });
});

describe('the export', () => {
  it('downloads the App Deck from the Admin group, and leaves the screen', async () => {
    const { api } = fakeApi();
    api.bar = async () => ({ ...BAR, mayExport: true });
    await start(api);
    await logIn();
    const saved: string[] = [];
    const click = vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(function (this: HTMLAnchorElement) {
      saved.push(this.download);
    });
    URL.createObjectURL = vi.fn(() => 'blob:zip');
    fireEvent.click(await screen.findByRole('button', { name: 'Admin' }));
    const items = within(screen.getByRole('group', { name: 'Admin' }));
    fireEvent.click(items.getByRole('button', { name: 'Export Tracker Three' }));
    const box = await screen.findByRole('dialog', { name: 'Export Tracker Three' });
    expect((await screen.findByRole<HTMLInputElement>('radio', { name: /Condensed Web Zip/ })).checked).toBe(true);
    expect(screen.getByRole<HTMLInputElement>('radio', { name: /Native.*Not here/ }).disabled).toBe(true);
    expect(box.contains(document.activeElement)).toBe(true);
    fireEvent.click(within(box).getByRole('button', { name: 'Export' }));
    expect(await screen.findByText(/^tracker-three-web.zip is ready/)).toBeTruthy();
    expect(api.export).toHaveBeenCalledWith('WEB');
    expect(saved).toEqual(['tracker-three-web.zip']);
    await waitFor(() => expect(document.activeElement?.textContent).toBe('Close'));
    fireEvent.keyDown(document.activeElement!, { key: 'Escape' });
    expect(screen.queryByRole('dialog')).toBeNull();
    expect(screen.getByRole('heading', { name: 'My Calls' })).toBeTruthy();
    click.mockRestore();
  });

  it('is not offered to someone whose access level has no Admin group', async () => {
    const { api } = fakeApi();
    await start(api);
    await logIn();
    expect(screen.queryByRole('button', { name: 'Export Tracker Three' })).toBeNull();
    expect(screen.queryByRole('button', { name: 'Admin' })).toBeNull();
  });
});
