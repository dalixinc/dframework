// DScribbler's browser version against a pretend server. The browser's own editing (paste, undo, removing a picture)
// isn't in jsdom; the real server's tests are in dframework-dscribbler-web.

import { act, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { sampleExport } from '../export/sample';
import { sampleLogin } from '../login/sample';
import { sampleHelp } from '../help/sample';
import type { NotesApi, PageText, Tree } from './api';
import { DScribblerApp } from './DScribblerApp';
import { readText } from './PageEditor';
import { marker, pasteText, pieces, removeQuestion } from './pictures';

const ONE = 'n1/s1/p1.txt';
const TWO = 'n1/s1/p2.txt';

function server(over: Partial<NotesApi> = {}) {
  const pages: Record<string, PageText> = {
    [ONE]: { id: ONE, title: 'First', text: 'a\n[picture: p1-picture-1.gif]b\n', version: 'v1' },
    [TWO]: { id: TWO, title: '', text: 'second', version: 'v1' },
  };
  const tree = (): Tree => ({ notebooks: [{ id: 'n1', name: 'Mine', sections: [{ id: 'n1/s1', name: 'Notes',
    pages: Object.values(pages).map((p) => ({ id: p.id, name: p.title })) }] }] });
  const api: NotesApi = {
    logoUrl: 'logo.png',
    info: async () => ({ name: 'DScribbler', version: '4.4.31', about: 'Built by Image 7 Synthetics.' }),
    ...sampleExport('DScribbler', 'dscribbler'),
    ...sampleLogin(),
    help: async () => sampleHelp('DScribbler'),
    notes: async () => tree(),
    page: async (id) => ({ ...pages[id] }),
    save: vi.fn(async (page: PageText) => {
      pages[page.id] = { ...page, version: `${page.version}+` };
      return { version: pages[page.id].version, title: page.title };
    }),
    add: async () => tree(),
    rename: vi.fn(async (id: string, name: string) => {
      pages[id].title = name;
      return tree();
    }),
    remove: vi.fn(async (id: string) => {
      delete pages[id];
      return tree();
    }),
    question: async () => "Delete the page “First”? This can't be undone.",
    search: async () => [{ id: TWO, title: 'Untitled page', where: 'Mine › Notes', extract: 'second' }],
    addPicture: async () => 'p1-picture-2.png',
    pictureUrl: (id, name) => `picture/${id}/${name}`,
    adopt: async (_, text) => text,
    here: async () => ({}),
    bye: vi.fn(),
    ...over,
  };
  return { api, pages };
}

const text = () => screen.getByRole('textbox', { name: 'Text' });

function type(words: string) {
  text().textContent = words;
  fireEvent.input(text());
}

beforeEach(() => window.localStorage.clear());

describe('a page\'s text', () => {
  it('is cut at its own pictures only', () => {
    expect(pieces(ONE, 'a[picture: p1-picture-1.gif]b[picture: p2-picture-1.png]')).toEqual(
      [{ text: 'a' }, { picture: 'p1-picture-1.gif' }, { text: 'b[picture: p2-picture-1.png]' }]);
    expect(pieces(ONE, '[picture: p1-picture-3.jpg]')).toEqual([{ picture: 'p1-picture-3.jpg' }]);
    expect(removeQuestion(2)).toBe('Remove these 2 pictures from the page?');
  });

  it('is read back from what browsers make of it', () => {
    const box = document.createElement('div');
    box.innerHTML = 'one<br><img data-picture="p1-picture-1.png">two<div>three</div><div><br></div>';
    expect(readText(box)).toBe(`one\n${marker('p1-picture-1.png')}two\nthree\n`);
    box.innerHTML = '<br>';
    expect(readText(box)).toBe('');
  });

  it('pastes a picture rather than its address', () => {
    expect(pasteText('https://example.com/a.png', true)).toBe(false);
    expect(pasteText('https://example.com/a.png', false)).toBe(true);
    expect(pasteText('some words', true)).toBe(true);
  });
});

describe('DScribbler', () => {
  it('opens a page with its picture, and saves what is typed without losing a line', async () => {
    const { api, pages } = server();
    render(<DScribblerApp api={api} />);
    expect(await screen.findByDisplayValue('First')).toBeTruthy();
    expect((await within(text()).findByRole('img')).getAttribute('src')).toBe(`picture/${ONE}/p1-picture-1.gif`);
    expect(readText(text())).toBe(pages[ONE].text);
    type('new words');
    await waitFor(() => expect(pages[ONE].text).toBe('new words'), { timeout: 2000 });
    expect(await screen.findByText('Saved')).toBeTruthy();
  });

  it('switches between light and dark, and remembers it', async () => {
    const { api } = server();
    const { unmount } = render(<DScribblerApp api={api} />);
    fireEvent.click(await screen.findByRole('switch', { name: 'Dark' }));
    expect(document.documentElement.dataset.theme).toBe('dark');
    unmount();
    render(<DScribblerApp api={api} />);
    expect((await screen.findByRole('switch', { name: 'Dark' })).getAttribute('aria-checked')).toBe('true');
  });

  it('saves before it opens another page', async () => {
    const { api, pages } = server();
    render(<DScribblerApp api={api} />);
    await screen.findByDisplayValue('First');
    type('quick');
    fireEvent.click(screen.getByRole('button', { name: 'Untitled page' }));
    await waitFor(() => expect(text().textContent).toBe('second'));
    expect(pages[ONE].text).toBe('quick');
    expect(pages[TWO].text).toBe('second');
  });

  it('keeps what is typed on the page when it can\'t be saved', async () => {
    const { api } = server({ save: async () => { throw new Error('This page was changed in another tab.'); } });
    render(<DScribblerApp api={api} />);
    await screen.findByDisplayValue('First');
    type('precious');
    fireEvent.click(screen.getByRole('button', { name: 'Untitled page' }));
    expect(await screen.findByText(/changed in another tab/)).toBeTruthy();
    expect(text().textContent).toBe('precious');
  });

  it('asks before a delete', async () => {
    const { api } = server();
    render(<DScribblerApp api={api} />);
    await screen.findByDisplayValue('First');
    fireEvent.click(screen.getByRole('button', { name: 'Delete this page (Delete)' }));
    fireEvent.click(await screen.findByRole('button', { name: 'Cancel' }));
    expect(api.remove).not.toHaveBeenCalled();
    fireEvent.click(screen.getByRole('button', { name: 'Delete this page (Delete)' }));
    fireEvent.click(await screen.findByRole('button', { name: 'Delete' }));
    await waitFor(() => expect(text().textContent).toBe('second'));
    expect(api.remove).toHaveBeenCalledWith(ONE);
  });

  it('renames, searches, and opens what it found', async () => {
    const { api } = server();
    render(<DScribblerApp api={api} />);
    await screen.findByDisplayValue('First');
    fireEvent.keyDown(screen.getByRole('button', { name: 'First' }), { key: 'F2' });
    fireEvent.change(await screen.findByRole('textbox', { name: 'New name for this page:' }), { target: { value: 'Renamed' } });
    fireEvent.click(screen.getByRole('button', { name: 'OK' }));
    expect(await screen.findByDisplayValue('Renamed')).toBeTruthy();
    fireEvent.change(screen.getByRole('searchbox'), { target: { value: 'sec' } });
    fireEvent.click(await screen.findByRole('button', { name: /Mine › Notes/ }));
    await waitFor(() => expect(text().textContent).toBe('second'));
  });

  it('sends what was just typed as the tab closes', async () => {
    const { api } = server();
    render(<DScribblerApp api={api} />);
    await screen.findByDisplayValue('First');
    type('last words');
    act(() => { window.dispatchEvent(new Event('pagehide')); });
    expect(api.bye).toHaveBeenCalledWith(expect.objectContaining({ id: ONE, text: 'last words', version: 'v1' }));
  });

  it('says why when the notes are open on the desktop, and tries again', async () => {
    let locked = true;
    const { api } = server();
    const notes = api.notes;
    api.notes = async () => {
      if (locked) {
        throw new Error('DScribbler is already open.');
      }
      return notes();
    };
    render(<DScribblerApp api={api} />);
    expect(await screen.findByText('DScribbler is already open.')).toBeTruthy();
    locked = false;
    fireEvent.click(screen.getByRole('button', { name: 'Try again' }));
    expect(await screen.findByDisplayValue('First')).toBeTruthy();
  });
});

describe('the help', () => {
  it('opens with F1, its button and the bar, and leaves what was typed', async () => {
    const { api } = server();
    render(<DScribblerApp api={api} />);
    await waitFor(() => expect(text().textContent).toContain('a'));
    text().focus();
    type('half a thought');
    expect(fireEvent.keyDown(window, { key: 'F1' })).toBe(false);   // so the browser's own help stays shut
    const help = await screen.findByRole('dialog', { name: 'DScribbler Help' });
    fireEvent.click(await screen.findByRole('button', { name: 'More in the User Guide' }));
    expect(screen.getByRole('heading', { name: 'More about starting' })).toBeTruthy();
    fireEvent.keyDown(help, { key: 'Escape' });
    expect(screen.queryByRole('dialog')).toBeNull();
    fireEvent.click(screen.getByRole('button', { name: 'Help' }));
    fireEvent.click(await screen.findByRole('button', { name: 'Close' }));
    fireEvent.click(screen.getByRole('button', { name: 'Admin' }));
    const items = within(screen.getByRole('group', { name: 'Admin' }));
    fireEvent.click(items.getByRole('button', { name: 'DScribbler Help' }));
    fireEvent.keyDown(await screen.findByRole('dialog', { name: 'DScribbler Help' }), { key: 'Escape' });
    fireEvent.click(items.getByRole('button', { name: 'About DScribbler' }));
    expect(screen.getByRole('dialog', { name: 'About DScribbler' })).toBeTruthy();
    expect(text().textContent).toBe('half a thought');
  });

  it('puts the keyboard back on the page when it closes', async () => {
    const { api } = server();
    render(<DScribblerApp api={api} />);
    const title = await screen.findByRole('textbox', { name: 'Title' });
    title.focus();
    fireEvent.keyDown(window, { key: 'F1' });
    const help = await screen.findByRole('dialog', { name: 'DScribbler Help' });
    expect(help.contains(document.activeElement)).toBe(true);
    fireEvent.keyDown(help, { key: 'Escape' });
    expect(document.activeElement).toBe(title);
  });

  it('opens when the notes cannot', async () => {
    const { api } = server({ notes: () => Promise.reject(new Error('DScribbler is open already.')) });
    render(<DScribblerApp api={api} />);
    expect(await screen.findByText('DScribbler is open already.')).toBeTruthy();
    fireEvent.click(screen.getByRole('button', { name: 'Help' }));
    expect(await screen.findByRole('dialog', { name: 'DScribbler Help' })).toBeTruthy();
  });
});

describe('the export', () => {
  it('downloads the App Deck from the Admin group, and leaves the screen', async () => {
    const { api } = server();
    render(<DScribblerApp api={api} />);
    await waitFor(() => expect(text().textContent).toContain('a'));
    const saved: string[] = [];
    const click = vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(function (this: HTMLAnchorElement) {
      saved.push(this.download);
    });
    URL.createObjectURL = vi.fn(() => 'blob:zip');
    fireEvent.click(await screen.findByRole('button', { name: 'Admin' }));
    const items = within(screen.getByRole('group', { name: 'Admin' }));
    fireEvent.click(items.getByRole('button', { name: 'Export DScribbler' }));
    const box = await screen.findByRole('dialog', { name: 'Export DScribbler' });
    expect((await screen.findByRole<HTMLInputElement>('radio', { name: /Condensed Web Zip/ })).checked).toBe(true);
    expect(screen.getByRole<HTMLInputElement>('radio', { name: /Native.*Not here/ }).disabled).toBe(true);
    expect(box.contains(document.activeElement)).toBe(true);
    fireEvent.click(within(box).getByRole('button', { name: 'Export' }));
    expect(await screen.findByText(/^dscribbler-web.zip is ready/)).toBeTruthy();
    expect(api.export).toHaveBeenCalledWith('WEB');
    expect(saved).toEqual(['dscribbler-web.zip']);
    await waitFor(() => expect(document.activeElement?.textContent).toBe('Close'));
    fireEvent.keyDown(document.activeElement!, { key: 'Escape' });
    expect(screen.queryByRole('dialog')).toBeNull();
    expect(text().textContent).toContain('a');
    click.mockRestore();
  });
});
