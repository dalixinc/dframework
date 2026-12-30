// Office's screen, with a stand-in for its server that says what it was asked.

import { act, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { afterEach, beforeAll, beforeEach, describe, expect, it, vi } from 'vitest';
import { sampleLogin } from '../login/sample';
import type { Action, Info, OfficeApi, State } from './api';
import { bare, kindOf, named } from './files';
import { OfficeApp } from './OfficeApp';
import { draw, moveFor, Stock } from './Pages';
import { BOOKS, sampleBooks } from './sampleBooks';
import { pressed } from './Verba';

const button = (label: string, keys = '') => ({ label, keys, glyph: 'M1 1' });
const INFO: Info = {
  name: 'Office', version: '1', about: 'Office 1\n\nBuilt by Image 7 Synthetics.', sizes: [11, 12], spacings: [1, 1.5], colours: [0, 0xc00000], highlights: [0xffff00],
  effects: [button('Bold', 'Shortcut+B'), button('Italic', 'Shortcut+I'), button('Underline', 'Shortcut+U'), button('Strikethrough')],
  aligns: [button('Left', 'Shortcut+L'), button('Centre', 'Shortcut+E'), button('Right', 'Shortcut+R'), button('Justified', 'Shortcut+J')],
  lists: [button('Bulleted List', 'Shortcut+Shift+L'), button('Numbered List'), button('Indent Less'), button('Indent More')],
  glyphs: { colour: 'M1 1', highlight: 'M1 1', spacing: 'M1 1' },
  styles: [{ id: 'NORMAL', label: 'Normal Text' }, { id: 'HEADING_1', label: 'Heading 1' }], papers: [{ id: 'A4', label: 'A4' }, { id: 'LETTER', label: 'US Letter' }], numeri: BOOKS,
};

function server() {
  const asked: Action[] = [];
  const showings: object[] = [];
  const states = new Map<string, State>();
  let made = 0;
  let hold: Promise<void> | null = null;
  const make = (name: string, more: Partial<State> = {}): State => {
    const state: State = {
      id: `d${++made}`, name, named: false, kind: 'RICH', unsaved: false, page: { width: 595, height: 842, paper: 'A4', sideways: false, margins: [2.5, 2, 3, 1.5] }, pages: 1,
      caret: { page: 0, x: 72, y: 72, height: 14 }, selected: false, status: 'Page 1 of 1', counted: '', drawn: [{ n: 0, key: 'k0', ops: [['w', 0, 11, 0, 84, 72, 'Hi']] }],
      now: { style: 'NORMAL', font: 'Arial', size: 11, colour: 0, effects: [], align: 'LEFT', spacing: 1, list: '', undo: false, redo: false, link: '' },
      fonts: [{ n: 0, family: 'Liberation Sans', thicken: false, lean: false, index: 0 }], marked: [], note: '', full: '', ...more,
    };
    states.set(state.id, state);
    return state;
  };
  const set = (id: string, more: Partial<State>) => {
    const now = { ...states.get(id)!, drawn: [], ...more };
    states.set(id, now);
    return now;
  };
  const api: OfficeApi = {
    logoUrl: 'logo.png', ...sampleLogin(),
    info: () => Promise.resolve(INFO),
    help: () => Promise.resolve({ title: 'Office Help', guideTitle: 'User Guide', topics: [{ kind: 'paragraph', text: [{ kind: 'text', text: 'Writing in DVerba.' }] }], guide: [] }),
    exports: () => Promise.resolve({ title: 'Export Office', intro: 'Make Office into one zip.', kinds: [] }),
    export: () => Promise.resolve(new Blob()),
    books: sampleBooks().api,
    fonts: () => Promise.resolve(['Arial', 'Serif']),
    fontUrl: (n) => `font${n}`, pictureUrl: (id, n) => `${id}/${n}`,
    start: vi.fn((name: string) => Promise.resolve(make(name))),
    open: vi.fn((name: string) => name.endsWith('.pdf') ? Promise.reject(new Error("That's a PDF, and DVerba can't read PDFs yet."))
      : Promise.resolve(make(name, { named: true, cantKeep: name.startsWith('table') ? 'Its table.' : undefined }))),
    act: vi.fn(async (id: string, actions: Action[], showing: object) => {
      await hold;
      asked.push(...actions);
      showings.push(showing);
      return set(id, actions.some((each) => ['type', 'plain', 'toggle', 'link'].includes(each.do)) ? { unsaved: true } : {});
    }),
    picture: vi.fn((id: string) => Promise.resolve(set(id, { unsaved: true }))),
    copied: vi.fn(() => Promise.resolve({ own: '12345678-1234-1234-1234-123456789012', html: '<body>Hi', text: 'Hi' })),
    paste: vi.fn((id: string) => Promise.resolve(set(id, { unsaved: true }))),
    questions: vi.fn((_id: string, as: string) => Promise.resolve(as === 'TEXT'
      ? [{ id: 'words' as const, title: 'Save as Plain Text?', words: 'Only the words.', yes: 'Save as Plain Text', other: 'Save as Rich Text…' }] : [])),
    file: vi.fn(() => Promise.resolve(new Blob(['data']))),
    pdf: vi.fn(() => Promise.resolve({ file: new Blob(['%PDF']), notes: '' })),
    saved: vi.fn((id: string, name: string) => Promise.resolve(set(id, { name, named: true, kind: kindOf(name), unsaved: false }))),
    here: (id) => Promise.resolve(states.get(id)!),
    close: vi.fn(),
  };
  return { api, asked, showings, set, wait: (until: Promise<void>) => { hold = until; } };
}

beforeAll(() => {   // jsdom has no canvas
  vi.spyOn(HTMLCanvasElement.prototype, 'getContext').mockReturnValue(null);
  HTMLElement.prototype.setPointerCapture = () => {};
});
const saved: string[] = [];
beforeEach(() => {
  localStorage.clear();
  saved.length = 0;
  URL.createObjectURL = () => 'blob:x';
  URL.revokeObjectURL = () => {};
  vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(function (this: HTMLAnchorElement) { saved.push(this.download); });
});
afterEach(() => {
  Reflect.deleteProperty(window, 'showSaveFilePicker');
  Reflect.deleteProperty(navigator, 'clipboard');
});

const settle = () => act(async () => { await new Promise((done) => setTimeout(done, 5)); });
const page = () => screen.getByRole('textbox', { name: 'Document' });
const click = (name: string) => fireEvent.click(screen.getByRole('button', { name }));
async function open() {
  const it = server();
  render(<OfficeApp api={it.api} />);
  await screen.findByRole('tab', { name: 'Untitled' });
  await settle();
  it.asked.length = 0;
  return it;
}
async function type(text: string) {
  (page() as HTMLTextAreaElement).value = text;
  fireEvent.input(page());
  await settle();
}
const pasted = (data: Record<string, string>, files: File[] = []) => ({ clipboardData: { files, getData: (kind: string) => data[kind] ?? '' } });

describe('Office in the browser', () => {
  it('has both programs, and each keeps what is open in it', async () => {
    const { api } = await open();
    await type('a');
    expect(api.books.start).not.toHaveBeenCalled();   // until it's wanted
    click('DNumeri');
    await screen.findByRole('textbox', { name: 'Formula' });
    await settle();
    expect(document.title).toBe('Untitled - DNumeri');
    expect(screen.queryByRole('textbox', { name: 'Document' })).toBeNull();
    fireEvent.change(screen.getByLabelText('Program'), { target: { value: 'verba' } });
    await settle();
    expect(document.title).toBe('• Untitled - DVerba');
    expect(document.activeElement).toBe(page());
    click('DNumeri');
    await settle();
    expect(api.start).toHaveBeenCalledTimes(1);
    expect(api.books.start).toHaveBeenCalledTimes(1);
  });
});

describe('DVerba in the browser', () => {
  it('sends what is typed, and says that it is not saved', async () => {
    const { asked } = await open();
    await type('a');
    fireEvent.keyDown(page(), { key: 'Enter' });
    fireEvent.keyDown(page(), { key: 'Backspace' });
    await settle();
    expect(asked).toEqual([{ do: 'type', text: 'a' }, { do: 'enter' }, { do: 'delete', forward: false, word: false }]);
    expect((page() as HTMLTextAreaElement).value).toBe('');
    expect(screen.getByRole('tab', { name: '• Untitled' })).toBeTruthy();
  });

  it('keeps what was typed just before another tab was chosen', async () => {
    const it = await open();
    click('New');
    await screen.findByRole('tab', { name: 'Untitled 2' });
    await settle();
    it.asked.length = 0;
    let go = () => {};
    it.wait(new Promise((done) => { go = done; }));
    await type('a');
    await type('b');   // waits, as the answer about the first is on its way
    fireEvent.click(screen.getByRole('tab', { name: 'Untitled' }));
    go();
    await settle();
    expect(it.asked).toEqual([{ do: 'type', text: 'a' }, { do: 'type', text: 'b' }]);
    const act = vi.mocked(it.api.act).mock.calls.filter(([, actions]) => actions.length);
    expect(act.map(([id]) => id)).toEqual(['d2', 'd2']);
  });

  it('puts keys together while an answer is on its way, in the order they were typed', async () => {
    const it = await open();
    let go = () => {};
    it.wait(new Promise((done) => { go = done; }));
    for (const each of ['a', 'b', 'c']) {
      await type(each);
    }
    go();
    await settle();
    expect(it.asked.map((each) => each.text)).toEqual(['a', 'b', 'c']);
    expect(vi.mocked(it.api.act).mock.calls.at(-1)![1]).toHaveLength(2);
  });

  it('only asks for pages that it does not have', async () => {
    const { showings } = await open();
    await type('a');
    expect(showings.at(-1)).toEqual({ first: 0, last: 0, have: { 0: 'k0' } });
  });

  it('formats with the buttons, the lists and the keys', async () => {
    const { asked } = await open();
    click('Bold');
    click('Centre');
    click('Numbered List');
    fireEvent.change(screen.getByRole('combobox', { name: 'Style' }), { target: { value: 'HEADING_1' } });
    fireEvent.change(screen.getByRole('combobox', { name: 'Font' }), { target: { value: 'Serif' } });
    fireEvent.keyDown(page(), { key: 'i', code: 'KeyI', ctrlKey: true });
    fireEvent.keyDown(page(), { key: 'z', code: 'KeyZ', ctrlKey: true });
    click('Text colour');
    click('#c00000');
    await settle();
    expect(asked).toEqual([{ do: 'toggle', effect: 'BOLD' }, { do: 'align', align: 'CENTRE' }, { do: 'list', numbered: true }, { do: 'style', style: 'HEADING_1' },
      { do: 'font', font: 'Serif' }, { do: 'toggle', effect: 'ITALIC' }, { do: 'undo' }, { do: 'colour', colour: 0xc00000 }]);
  });

  it('opens a file in a tab, in place of a blank one, and says what cannot be kept', async () => {
    const { api } = await open();
    fireEvent.paste(page(), pasted({}, [new File(['x'], 'table.rtf')]));
    await screen.findByText('Its table.');
    click('OK');
    expect(screen.getAllByRole('tab').map((tab) => tab.textContent)).toEqual(['table.rtf']);
    expect(api.close).toHaveBeenCalledWith('d1');
    fireEvent.paste(page(), pasted({}, [new File(['x'], 'other.pdf')]));
    await screen.findByText("That's a PDF, and DVerba can't read PDFs yet.");
    expect(screen.getAllByRole('tab')).toHaveLength(1);
  });

  it('saves to the downloads under a name, and asks before plain text', async () => {
    const { api } = await open();
    await type('a');
    click('Save');
    const name = await screen.findByLabelText('Name');
    fireEvent.change(name, { target: { value: 'letter' } });
    fireEvent.submit(name.closest('form')!);
    await screen.findByText('Saved letter.rtf.');
    expect(saved).toEqual(['letter.rtf']);
    expect(screen.getByRole('tab', { name: 'letter.rtf' })).toBeTruthy();

    click('Save As');
    fireEvent.change(await screen.findByLabelText('Kind'), { target: { value: 'TEXT' } });
    fireEvent.submit(screen.getByLabelText('Name').closest('form')!);
    await screen.findByText('Only the words.');
    click('Cancel');
    await settle();
    expect(saved).toHaveLength(1);
    expect(api.file).toHaveBeenCalledTimes(1);
  });

  it('saves back to the file it was given, where the browser can', async () => {
    const wrote: Blob[] = [];
    const handle = { name: 'mine.txt', getFile: vi.fn(), createWritable: () => Promise.resolve({ write: (data: Blob) => { wrote.push(data); return Promise.resolve(); }, close: () => Promise.resolve() }) };
    const where = vi.fn(() => Promise.resolve(handle));
    Object.assign(window, { showSaveFilePicker: where });
    const { api } = await open();
    const asPlainText = async () => {
      fireEvent.change(await screen.findByLabelText('Kind'), { target: { value: 'TEXT' } });
      fireEvent.submit(screen.getByLabelText('Name').closest('form')!);
      await screen.findByText('Only the words.');
    };
    click('Save');
    await asPlainText();
    click('Cancel');
    await settle();
    expect(where).not.toHaveBeenCalled();   // choosing a file empties it, so that's last
    click('Save');
    await asPlainText();
    fireEvent.click(await screen.findByRole('button', { name: 'Save as Plain Text' }));
    await screen.findByText('Saved mine.txt.');
    expect(api.file).toHaveBeenCalledTimes(1);
    expect(api.file).toHaveBeenCalledWith('d1', 'TEXT');
    expect(wrote).toHaveLength(1);
    expect(saved).toEqual([]);

    where.mockResolvedValue({ ...handle, name: 'other.rtf', createWritable: () => Promise.reject(new Error('The disk is full.')) });
    click('Save As');
    fireEvent.change(await screen.findByLabelText('Kind'), { target: { value: 'RICH' } });
    fireEvent.submit(screen.getByLabelText('Name').closest('form')!);
    await screen.findByText('The disk is full.');
    expect(api.saved).toHaveBeenCalledTimes(1);
    expect(screen.getByRole('tab', { name: 'mine.txt' })).toBeTruthy();
  });

  it('asks before closing something that is not saved', async () => {
    const { api } = await open();
    await type('a');
    click('Close Untitled');
    fireEvent.click(await screen.findByRole('button', { name: 'Cancel' }));
    await settle();
    expect(api.close).not.toHaveBeenCalled();
    click('Close Untitled');
    fireEvent.click(await screen.findByRole('button', { name: "Don't Save" }));
    await screen.findByRole('tab', { name: 'Untitled 2' });
    expect(api.close).toHaveBeenCalledWith('d1');
    expect(screen.getAllByRole('tab')).toHaveLength(1);
  });

  it('copies its own text so that it can be pasted whole, and cuts only once it is copied', async () => {
    const it = await open();
    fireEvent.cut(page());
    await screen.findByText(/Nothing has been changed/);   // there's no clipboard here
    expect(it.asked).toEqual([]);
    click('OK');
    const own = '12345678-1234-1234-1234-123456789012';
    fireEvent.paste(page(), pasted({ 'text/html': `<body><!--dverba:${own}-->Hi`, 'text/plain': 'Hi' }));
    await settle();
    expect(it.api.paste).toHaveBeenCalledWith('d1', expect.objectContaining({ own, text: 'Hi' }));
    fireEvent.keyDown(page(), { key: 'V', code: 'KeyV', ctrlKey: true, shiftKey: true });
    fireEvent.paste(page(), pasted({ 'text/html': '<b>Hi</b>', 'text/plain': 'Hi' }));
    await settle();
    expect(it.asked).toEqual([{ do: 'plain', text: 'Hi' }]);
  });

  it('finds and replaces, and sets the page', async () => {
    const { asked } = await open();
    click('Find');
    const find = screen.getByRole('textbox', { name: 'Find' });
    fireEvent.change(find, { target: { value: 'one' } });
    fireEvent.submit(find.closest('form')!);
    fireEvent.change(screen.getByRole('textbox', { name: 'Replace with' }), { target: { value: 'two' } });
    click('Replace All');
    click('Close Find');
    click('Page');
    fireEvent.change(screen.getByLabelText('Paper'), { target: { value: 'LETTER' } });
    // The server's order and units, which are the desktop's too.
    expect(['Top', 'Bottom', 'Left', 'Right'].map((side) => (screen.getByLabelText(new RegExp(`${side} margin`)) as HTMLInputElement).value)).toEqual(['2.5', '2', '3', '1.5']);
    expect(screen.getAllByText(/cm/)).toHaveLength(4);
    fireEvent.change(screen.getByLabelText(/Top margin/), { target: { value: '1.3' } });
    fireEvent.submit(screen.getByLabelText('Paper').closest('form')!);
    await settle();
    expect(asked[0]).toEqual({ do: 'find', words: 'one', matchCase: false, wholeWords: false, back: false });
    expect(asked[1]).toEqual({ do: 'replaceAll', words: 'one', with: 'two', matchCase: false, wholeWords: false });
    expect(asked[2]).toEqual({ do: 'page', paper: 'LETTER', sideways: false, margins: [1.3, 2, 3, 1.5] });
  });

  it('selects a word with two clicks, and by dragging', async () => {
    const { asked } = await open();
    const scroll = document.querySelector('.verba-scroll')!;
    const at = { button: 0, buttons: 1, clientX: 100, clientY: 100, pointerId: 1, bubbles: true };
    const point = (kind: string, more = {}) => fireEvent(scroll, new MouseEvent(kind, { ...at, ...more }));
    point('pointerdown');
    point('pointerup');
    point('pointerdown');
    point('pointerup');
    point('pointerdown', { clientX: 200 });
    point('pointermove', { clientX: 300 });
    point('pointerup');
    await settle();
    expect(asked.map((each) => [each.do, each.extend])).toEqual([['click', false], ['word', undefined], ['click', false], ['click', true]]);
  });

  it('has the help, about and login in the Admin group', async () => {
    await open();
    click('Admin');
    const bar = screen.getByRole('navigation', { name: 'Office' });
    expect(['Office Help', 'Export Office', 'About Office', 'Login'].every((name) => within(bar).getByRole('button', { name }))).toBe(true);
    fireEvent.keyDown(window, { key: 'F1' });
    await waitFor(() => expect(screen.getByText('Writing in DVerba.')).toBeTruthy());
  });
});

describe('the parts underneath', () => {
  it('knows the keys, on a Mac too', () => {
    const key = (key: string, more = {}) => ({ key, code: `Key${key.toUpperCase()}`, ctrlKey: false, metaKey: false, shiftKey: false, altKey: false, ...more });
    expect(pressed('Shortcut+B', key('b', { ctrlKey: true }), false)).toBe(true);
    expect(pressed('Shortcut+B', key('b', { ctrlKey: true }), true)).toBe(false);
    expect(pressed('Shortcut+B', key('b', { metaKey: true }), true)).toBe(true);
    expect(pressed('Shortcut+S', key('S', { ctrlKey: true, shiftKey: true }), false)).toBe(false);
    expect(pressed('', key('b'), false)).toBe(false);
    expect(moveFor(key('ArrowLeft', { ctrlKey: true }), false)).toBe('WORD_LEFT');
    expect(moveFor(key('ArrowLeft', { metaKey: true }), true)).toBe('LINE_START');
    expect(moveFor(key('ArrowLeft', { altKey: true }), true)).toBe('WORD_LEFT');
    expect(moveFor(key('a'), false)).toBeNull();
  });

  it('names files as the server does', () => {
    expect([kindOf('A.RTF'), kindOf('a.txt'), kindOf('a')]).toEqual(['RICH', 'TEXT', 'TEXT']);
    expect([bare('a.b.rtf'), named('a.txt', 'RICH')]).toEqual(['a.b', 'a.rtf']);
  });

  it('draws words, boxes and what stands in for a picture that is on its way', () => {
    const did: unknown[] = [];
    const g = { fillRect: (...at: number[]) => did.push(at), fillText: (...at: unknown[]) => did.push([...at, g.font, g.fillStyle]), save() {}, restore() {}, transform() {}, font: '', fillStyle: '' };
    const stock = new Stock((n) => `font${n}`, () => 'data:,');
    stock.need([{ n: 0, family: 'Odd "name', thicken: true, lean: false, index: 1 }]);
    draw(g as unknown as CanvasRenderingContext2D, [['b', 1, 2, 3, 4, 0xffff00], ['w', 0, 30, 0xff, 50, 10, 'Hi', 40, 'there'], ['p', '1', 5, 6, 7, 8]], stock, 'd1');
    const font = '30px "office-0", "Odd name", sans-serif';
    expect(did).toEqual([[1, 2, 3, 4], ['Hi', 10, 50, font, '#0000ff'], ['Hi', 11, 50, font, '#0000ff'], ['there', 40, 50, font, '#0000ff'],
      ['there', 41, 50, font, '#0000ff'], [5, 6, 7, 8]]);
  });
});
