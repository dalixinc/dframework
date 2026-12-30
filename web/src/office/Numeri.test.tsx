// DNumeri's screen, with a stand-in for its server that says what it was asked.

import { act, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { afterEach, beforeAll, beforeEach, describe, expect, it, vi } from 'vitest';
import type { Info } from './api';
import type { Asking } from './books';
import { bare, bookKindOf, named } from './files';
import { Numeri } from './Numeri';
import { BOOKS, sampleBooks } from './sampleBooks';
import { TALLEST } from './Grid';
import type { Leaving } from './Verba';

const INFO = { papers: [{ id: 'A4', label: 'A4' }, { id: 'A3', label: 'A3' }], numeri: BOOKS } as unknown as Info;
/** At 100% a point is this many pixels. */
const FULL = 96 / 72;
const X = (column: number) => (38 + 64 * (column + 0.5)) * FULL;
const Y = (row: number) => (16 + 15 * (row + 0.5)) * FULL;

beforeAll(() => {   // jsdom has no canvas
  vi.spyOn(HTMLCanvasElement.prototype, 'getContext').mockReturnValue(null);
  HTMLElement.prototype.setPointerCapture = () => {};
});
const saved: string[] = [];
beforeEach(() => {
  saved.length = 0;
  URL.createObjectURL = () => 'blob:x';
  URL.revokeObjectURL = () => {};
  vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(function (this: HTMLAnchorElement) { saved.push(this.download); });
});
afterEach(() => {
  Reflect.deleteProperty(window, 'showSaveFilePicker');
  Reflect.deleteProperty(window, 'showOpenFilePicker');
  Reflect.deleteProperty(navigator, 'clipboard');
});

const settle = () => act(async () => { await new Promise((done) => setTimeout(done, 8)); });
const cell = () => document.querySelector<HTMLInputElement>('.numeri-typing')!;
const formula = () => screen.getByRole<HTMLInputElement>('textbox', { name: 'Formula' });
const grid = () => document.querySelector<HTMLElement>('.numeri-screen')!;
const click = (name: string) => fireEvent.click(screen.getByRole('button', { name }));
const dialog = (name: string | RegExp) => screen.findByRole('dialog', { name });
let clock = 1000;
/** Each press is long after the last, so that two aren't taken for a double click. */
const point = (kind: 'pointerDown' | 'pointerMove' | 'pointerUp', x: number, y: number, more = {}) => {
  const event = new MouseEvent(kind.toLowerCase(), { bubbles: true, cancelable: true, clientX: x, clientY: y, button: 0, buttons: kind === 'pointerUp' ? 0 : 1, ...more });
  Object.defineProperty(event, 'timeStamp', { value: clock += kind === 'pointerDown' ? 1000 : 1 });
  Object.assign(event, { pointerId: 1, pointerType: 'mouse', ...more });
  fireEvent(grid(), event);
};
const press = (row: number, column: number, more = {}) => {
  point('pointerDown', X(column), Y(row), more);
  point('pointerUp', X(column), Y(row), more);
};

async function open() {
  const it = sampleBooks();
  const leaving: Leaving = { current: null };
  render(<Numeri api={it.api} fontUrl={(n) => `font${n}`} info={INFO} dark={false} active leaving={leaving} onShow={() => {}} />);
  await screen.findByRole('tab', { name: 'Untitled' });
  await settle();
  it.asked.length = 0;
  return { ...it, leaving };
}
const type = (text: string) => fireEvent.change(cell(), { target: { value: text } });
const file = (name: string) => new File(['data'], name);
const drop = async (...files: File[]) => {
  fireEvent.drop(grid(), { dataTransfer: { files } });
  await settle();
};

describe('typing in DNumeri', () => {
  it('starts with a letter, and Enter puts it in and goes down', async () => {
    const { asked, cells } = await open();
    type('12');
    expect(formula().value).toBe('12');
    fireEvent.keyDown(cell(), { key: 'Enter' });
    await settle();
    expect(asked).toEqual([{ do: 'begin' }, { do: 'type', text: '12' }, { do: 'next', across: false, back: false }]);
    expect(cells.get('A1')).toBe('12');
    expect(cell().value).toBe('');
    expect(screen.getByRole('tab', { name: '• Untitled' })).toBeTruthy();
  });

  it('does not wait for the server, and keeps everything in order', async () => {
    const it = await open();
    let go = () => {};
    it.wait(new Promise((done) => { go = done; }));
    for (const each of ['1', '2', '3']) {
      type(each);
      fireEvent.keyDown(cell(), { key: 'Enter' });
    }
    go();
    await settle();
    expect([it.cells.get('A1'), it.cells.get('A2'), it.cells.get('A3')]).toEqual(['1', '2', '3']);
    expect(it.api.act.mock.calls.length).toBeLessThan(5);
  });

  it('finishes with an arrow when it was typed over, but not when it is being changed', async () => {
    const { asked } = await open();
    type('5');
    fireEvent.keyDown(cell(), { key: 'ArrowRight' });
    await settle();
    expect(asked.at(-1)).toEqual({ do: 'move', to: 'RIGHT', extend: false });
    fireEvent.keyDown(cell(), { key: 'F2' });
    await settle();
    asked.length = 0;
    fireEvent.keyDown(cell(), { key: 'ArrowLeft' });
    await settle();
    expect(asked).toEqual([]);
    fireEvent.keyDown(cell(), { key: 'Escape' });
    await settle();
    expect(asked).toEqual([{ do: 'cancel' }]);
  });

  it('gives back what cannot be typed, and leaves out what came after it', async () => {
    const it = await open();
    let go = () => {};
    it.wait(new Promise((done) => { go = done; }));
    it.next.push({}, { refused: '=1+', problem: 'The formula stops too soon.' });
    type('=1+');
    await settle();
    fireEvent.keyDown(cell(), { key: 'Enter' });
    type('9');
    go();
    const said = await dialog("That Can't Be Done");
    expect(said.textContent).toContain('stops too soon');
    fireEvent.click(within(said).getByRole('button', { name: 'OK' }));
    await settle();
    expect(cell().value).toBe('=1+');
    expect([...it.cells]).toEqual([]);
  });

  it('asks once what a date means, and answers the same for the next', async () => {
    const it = await open();
    const asking = (text: string, row: number) => ({
      asked: [{ id: 'DATE_ORDER', title: 'Which Date Is It?', words: 'Which?', choices: ['Day First', 'Month First', 'Leave It as Text'], ask: 'DATE_ORDER', text, sheet: 0, row, column: 0 }],
    });
    it.next.push({}, asking('3/4/2026', 0), {}, {}, asking('5/6/2026', 1));
    for (const text of ['3/4/2026', '5/6/2026']) {
      type(text);
      await settle();
      fireEvent.keyDown(cell(), { key: 'Enter' });
      await settle();
      if (text.startsWith('3')) {
        fireEvent.click(within(await dialog('Which Date Is It?')).getByRole('button', { name: 'Day First' }));
        await settle();
      }
    }
    expect(screen.queryByRole('dialog')).toBeNull();
    expect(it.asked.filter((each) => each.do === 'means')).toEqual(
      [['3/4/2026', 0], ['5/6/2026', 1]].map(([text, row]) => ({ do: 'means', ask: 'DATE_ORDER', text, sheet: 0, row, column: 0, chosen: 0 })));
  });

  it('puts in the cells that are pointed at, on another sheet too', async () => {
    const { asked, cells } = await open();
    type('=SUM(');
    cell().setSelectionRange(5, 5);
    await settle();
    point('pointerDown', X(1), Y(1));
    point('pointerMove', X(2), Y(3));
    point('pointerUp', X(2), Y(3));
    expect(cell().value).toBe('=SUM(B2:C4');
    type('=A2+');
    fireEvent.click(screen.getByRole('tab', { name: 'Sheet2' }));
    await settle();
    expect(document.activeElement).toBe(formula());   // the cell is out of sight
    formula().setSelectionRange(4, 4);
    press(0, 0);
    expect(formula().value).toBe('=A2+Sheet2!A1');
    fireEvent.keyDown(formula(), { key: 'Enter' });
    await settle();
    expect(asked.some((each) => each.do === 'select')).toBe(false);
    expect(cells.get('A1')).toBe('=A2+Sheet2!A1');
    expect(screen.getByRole('tab', { name: 'Sheet1' }).getAttribute('aria-selected')).toBe('true');
  });

  it('types in the formula bar', async () => {
    const { cells } = await open();
    act(() => formula().focus());
    await settle();
    fireEvent.change(formula(), { target: { value: '=1+1' } });
    expect(cell().value).toBe('=1+1');
    fireEvent.keyDown(formula(), { key: 'Enter' });
    await settle();
    expect(cells.get('A1')).toBe('=1+1');
    expect(document.activeElement).toBe(cell());
  });
});

describe("DNumeri's cells", () => {
  it('selects by pressing, dragging and the headings', async () => {
    const { asked } = await open();
    point('pointerDown', X(1), Y(1));
    point('pointerMove', X(2), Y(2));
    point('pointerMove', X(2), Y(3));
    point('pointerUp', X(2), Y(3));
    point('pointerDown', X(3), 5);
    point('pointerDown', 5, Y(4));
    point('pointerDown', 5, 5);
    await settle();
    expect(asked[0]).toEqual({ do: 'select', row: 1, column: 1, extend: false });
    expect(asked.filter((each) => each.extend).at(-1)).toEqual({ do: 'select', row: 3, column: 2, extend: true });
    expect(asked.slice(-3)).toEqual([{ do: 'columns', column: 3, extend: false }, { do: 'rows', row: 4, extend: false }, { do: 'all' }]);
  });

  it("changes a column's width when its edge is let go", async () => {
    const { asked } = await open();
    const edge = (38 + 64) * FULL;
    point('pointerDown', edge - 1, 5);
    point('pointerMove', edge + 39, 5);
    point('pointerUp', edge + 39, 5);
    await settle();
    expect(asked).toEqual([{ do: 'width', column: 0, points: expect.closeTo(64 + 30, 5) }]);
  });

  it('lets a finger scroll, and only selects when it is lifted', async () => {
    const { asked } = await open();
    point('pointerDown', X(1), Y(1), { pointerType: 'touch' });
    fireEvent(grid(), new MouseEvent('pointercancel', { bubbles: true }));
    await settle();
    expect(asked).toEqual([]);
    press(2, 2, { pointerType: 'touch' });
    await settle();
    expect(asked).toEqual([{ do: 'select', row: 2, column: 2, extend: false }]);
  });

  it('asks for more cells only once they come near, and says which it has', async () => {
    const it = await open();
    const box = document.querySelector<HTMLElement>('.numeri-scroll')!;
    const before = it.api.act.mock.calls.length;
    box.scrollTop = 40;
    fireEvent.scroll(box);
    await settle();
    expect(it.api.act.mock.calls.length).toBe(before);
    box.scrollTop = 100 * 20;
    fireEvent.scroll(box);
    await settle();
    expect(it.api.act.mock.calls.length).toBe(before + 1);
    expect(it.sights.at(-1)).toMatchObject({ rows: [100, expect.any(Number)], have: { '0,0,39,19': 'k' }, version: 1 });
  });

  it('goes to the last row, though no browser has a box that tall', async () => {
    const it = await open();
    it.next.push({ row: 1048575, toRow: 1048575 });
    const place = screen.getByRole('textbox', { name: 'Selected cell' });
    act(() => place.focus());
    fireEvent.change(place, { target: { value: 'A1048576' } });
    fireEvent.keyDown(place, { key: 'Enter' });
    await settle();
    expect(it.asked).toContainEqual({ do: 'goTo', place: 'A1048576' });
    const box = document.querySelector<HTMLElement>('.numeri-scroll')!;
    expect(parseFloat((box.firstElementChild as HTMLElement).style.height)).toBeLessThan(TALLEST + 1000);
    expect(it.sights.at(-1)!.rows[1]).toBe(1048575);
    expect(document.activeElement).toBe(cell());
  });

  it('formats, inserts, sorts and sets the page', async () => {
    const { asked } = await open();
    fireEvent.keyDown(cell(), { key: 'b', ctrlKey: true });
    click('Centre');
    click('Rows and Columns');
    click('Insert Rows Above');
    click('Lines round the cells');
    click('Round the Outside');
    click('Fill colour');
    click('None');
    fireEvent.change(screen.getByLabelText('How numbers are shown'), { target: { value: '1' } });
    click('Sort');
    const sort = await dialog('Sort B1:C9');
    fireEvent.change(within(sort).getByLabelText('Column 1 to sort by'), { target: { value: '1' } });
    fireEvent.change(within(sort).getByLabelText('Which way for column 1'), { target: { value: 'down' } });
    fireEvent.click(within(sort).getByRole('checkbox'));
    fireEvent.submit(sort);
    click('Page');
    const page = await dialog('Page Setup');
    fireEvent.change(within(page).getByLabelText('Paper'), { target: { value: 'A3' } });
    fireEvent.click(within(page).getByLabelText(/Print the lines/));
    fireEvent.submit(page);
    await settle();
    expect(asked).toEqual([{ do: 'bold' }, { do: 'align', align: 'CENTRE' }, { do: 'insertRows' }, { do: 'lines', lines: 'OUTSIDE' }, { do: 'fill', colour: null }, { do: 'shape', shape: 1 },
      { do: 'sort', heading: true, by: [{ column: 2, down: true }] }, { do: 'page', paper: 'A3', sideways: false, margins: [1.5, 1.5, 1.5, 1.5], fit: true, lines: true }]);
  });

  it('adds, renames and deletes sheets', async () => {
    const { asked, next } = await open();
    click('Add a Sheet');
    fireEvent.doubleClick(screen.getByRole('tab', { name: 'Sheet1' }));
    const rename = await dialog('Rename Sheet');
    fireEvent.change(within(rename).getByRole('textbox'), { target: { value: 'Costs' } });
    fireEvent.submit(rename);
    next.push({ empty: false });
    await settle();
    fireEvent.contextMenu(screen.getByRole('tab', { name: 'Sheet1' }));
    click('Delete Sheet');
    fireEvent.click(within(await dialog('Delete Sheet1?')).getByRole('button', { name: 'Cancel' }));
    await settle();
    expect(asked.map((each) => each.do)).toEqual(['addSheet', 'renameSheet', 'sheet']);
  });

  it('copies for other programs, and pastes from them', async () => {
    const it = await open();
    const write = vi.fn((_items: unknown[]) => Promise.resolve());
    Object.defineProperty(navigator, 'clipboard', { value: { write }, configurable: true });
    vi.stubGlobal('ClipboardItem', class { constructor(readonly parts: Record<string, Promise<Blob>>) {} });
    fireEvent.cut(cell());
    await settle();
    expect(it.api.copied).toHaveBeenCalledWith('b1', true);
    const [item] = write.mock.calls[0][0] as { parts: Record<string, Promise<Blob>> }[];
    expect(await (await item.parts['text/plain']).text()).toBe('A\tB\n');
    const data = { files: [], getData: (kind: string) => kind === 'text/plain' ? '1\t2' : '' };
    fireEvent.paste(cell(), { clipboardData: data });
    await settle();
    fireEvent.keyDown(cell(), { key: 'V', code: 'KeyV', ctrlKey: true, shiftKey: true });
    fireEvent.paste(cell(), { clipboardData: data });
    await settle();
    expect(it.api.paste.mock.calls.map((call) => (call as unknown[]).slice(1, 3))).toEqual([['1\t2', false], ['1\t2', true]]);
    write.mockRejectedValueOnce(new Error('no'));
    it.asked.length = 0;
    fireEvent.cut(cell());
    await dialog("Can't Cut");
    await settle();
    expect(it.asked).toContainEqual({ do: 'letGo' });   // or it would go when something else was pasted
  });
});

describe("DNumeri's files", () => {
  it('asks how to read a CSV file, and shows how it would be', async () => {
    const { api } = await open();
    await drop(file('list.csv'));
    const form = await dialog('Open list.csv');
    expect(within(form).getByRole('cell', { name: '1,5' })).toBeTruthy();
    fireEvent.change(within(form).getByLabelText('In a decimal'), { target: { value: 'COMMA' } });
    fireEvent.change(within(form).getByLabelText('Between the values'), { target: { value: 'TAB' } });
    await settle();
    expect(api.look.mock.lastCall).toEqual(['list.csv', expect.any(Blob), false, { separator: 'TAB', encoding: 1, numbers: true, decimal: 'POINT', dates: 'TEXT' }]);
    fireEvent.submit(form);
    await screen.findByRole('tab', { name: 'list.csv' });
    expect(api.open).toHaveBeenCalledWith('list.csv', expect.any(File), { separator: 'TAB', encoding: 1, numbers: true, decimal: 'COMMA', dates: 'TEXT' });
    expect(screen.queryByRole('tab', { name: 'Untitled' })).toBeNull();
  });

  it('says what a file has that cannot be kept, and why one cannot be opened', async () => {
    const { api } = await open();
    await drop(file('chart.ods'));
    const said = await dialog("Some of chart.ods Can't Be Kept");
    expect(said.textContent).toContain('Its chart.');
    fireEvent.click(within(said).getByRole('button', { name: 'OK' }));
    await drop(file('book.xlsx'));
    expect((await dialog("Can't Open book.xlsx")).textContent).toContain('Excel');
    expect(api.open).toHaveBeenCalledTimes(1);
  });

  it('puts in what is being typed before it saves, and asks what has to be asked', async () => {
    const it = await open();
    it.api.questions.mockResolvedValue([{ id: 'values', title: 'Save as CSV?', words: '', choices: ['Save as a Spreadsheet…', 'Save as CSV', 'Cancel'] },
      { id: 'risky', title: 'Some Text Looks Like a Formula', words: 'A1', choices: ['Save It Unchanged', "Put a ' Before Each", 'Cancel'] }]);
    type('+44');
    fireEvent.keyDown(cell(), { key: 's', ctrlKey: true });
    const name = await dialog('Save As');
    expect(it.cells.get('A1')).toBe('+44');
    fireEvent.change(within(name).getByLabelText('Kind'), { target: { value: 'CSV' } });
    fireEvent.submit(name);
    fireEvent.click(within(await dialog('Save as CSV?')).getByRole('button', { name: 'Save as CSV' }));
    fireEvent.click(within(await dialog(/Looks Like a Formula/)).getByRole('button', { name: "Put a ' Before Each" }));
    await screen.findByText('Saved Untitled.csv.');
    expect(it.api.file).toHaveBeenCalledWith('b1', 'CSV', 'QUOTE');
    expect(saved).toEqual(['Untitled.csv']);
    expect(screen.getByRole('tab', { name: 'Untitled.csv' })).toBeTruthy();
  });

  it('saves nothing when a question is cancelled or what is typed cannot be put in', async () => {
    const it = await open();
    it.api.questions.mockResolvedValue([{ id: 'lost', title: 'Save Over It?', words: '', choices: ['Save As…', 'Save Anyway', 'Cancel'] }]);
    click('Save');
    fireEvent.submit(await dialog('Save As'));
    fireEvent.click(within(await dialog('Save Over It?')).getByRole('button', { name: 'Cancel' }));
    await settle();
    it.next.push({}, { refused: '=', problem: 'There is no formula.' });
    type('=');
    await settle();
    click('Save');
    await dialog("That Can't Be Done");
    await settle();
    expect(it.api.file).not.toHaveBeenCalled();
    expect(screen.queryByRole('dialog', { name: 'Save As' })).toBeNull();
  });

  it('warns before replacing a file that another program has changed', async () => {
    const it = await open();
    let when = 5;
    const written = vi.fn(() => { when = 9; return Promise.resolve(); });
    const handle = { name: 'mine.ods', getFile: () => Promise.resolve({ lastModified: when } as File), createWritable: () => Promise.resolve({ write: written, close: () => Promise.resolve() }) };
    Object.defineProperty(window, 'showSaveFilePicker', { value: () => Promise.resolve(handle), configurable: true });
    click('Save');
    fireEvent.submit(await dialog('Save As'));
    await screen.findByText('Saved mine.ods.');
    click('Save');
    await waitFor(() => expect(written).toHaveBeenCalledTimes(2));
    await settle();
    when = 100;
    click('Save');
    fireEvent.click(within(await dialog('Replace mine.ods?')).getByRole('button', { name: 'Cancel' }));
    await settle();
    expect(written).toHaveBeenCalledTimes(2);
    expect(it.api.file).toHaveBeenCalledTimes(2);
  });

  it('will not save under a name for another kind of file', async () => {
    const it = await open();
    Object.defineProperty(window, 'showSaveFilePicker', { value: () => Promise.resolve({ name: 'mine.xlsx' }), configurable: true });
    click('Save');
    fireEvent.submit(await dialog('Save As'));
    expect((await dialog("Can't Save")).textContent).toContain('has to end in .ods');
    expect(it.api.saved).not.toHaveBeenCalled();
  });

  /** A CSV file that's open, and can be saved over. What's in each file is kept, and choosing one empties it, as a browser does. */
  const openCsv = async () => {
    const it = await open();
    const files = new Map([['list.csv', 'Item,Price'], ['other.csv', 'precious'], ['book.ods', 'precious too']]);
    const full = { now: false };
    const handle = (name: string) => ({
      name, getFile: () => Promise.resolve(new File([files.get(name)!], name, { lastModified: 5 })),
      createWritable: () => Promise.resolve({
        write: () => full.now ? Promise.reject(new Error('The disk is full.')) : Promise.resolve(),
        close: () => { files.set(name, 'saved'); return Promise.resolve(); }, abort: () => Promise.resolve(),
      }),
    });
    const where = vi.fn((_options: { suggestedName: string }) => Promise.resolve(handle('book.ods')));
    Object.defineProperty(window, 'showOpenFilePicker', { value: () => Promise.resolve([handle('list.csv')]), configurable: true });
    Object.defineProperty(window, 'showSaveFilePicker', { value: where, configurable: true });
    click('Open');
    fireEvent.submit(await dialog('Open list.csv'));
    await screen.findByRole('tab', { name: 'list.csv' });
    await settle();
    const choose = (name: string) => where.mockImplementation(() => {
      files.set(name, '');
      return Promise.resolve(handle(name));
    });
    return { ...it, files, full, where, choose };
  };
  const VALUES: Asking = { id: 'values', title: 'Save as CSV?', words: '', choices: ['Save as a Spreadsheet…', 'Save as CSV', 'Cancel'] };

  it('leaves a CSV file, and its kind, when saving it as a spreadsheet is cancelled', async () => {
    const it = await openCsv();
    it.api.questions.mockResolvedValue([VALUES]);
    click('Save');
    fireEvent.click(within(await dialog('Save as CSV?')).getByRole('button', { name: 'Save as a Spreadsheet…' }));
    const name = await dialog('Save As');
    expect(within(name).getByLabelText<HTMLSelectElement>('Kind').value).toBe('ODS');
    fireEvent.click(within(name).getByRole('button', { name: 'Cancel' }));
    await settle();
    expect(it.api.file).not.toHaveBeenCalled();
    click('Save');   // it's still CSV, and asks again
    fireEvent.click(within(await dialog('Save as CSV?')).getByRole('button', { name: 'Save as CSV' }));
    await screen.findByText('Saved list.csv.');
    expect(it.api.file.mock.calls).toEqual([['b2', 'CSV', '']]);
    expect(it.where).not.toHaveBeenCalled();
  });

  it('has asked everything before a file is chosen, as choosing one empties it', async () => {
    const it = await openCsv();
    it.choose('other.csv');
    it.api.questions.mockResolvedValue([VALUES]);
    click('Save As');
    fireEvent.submit(await dialog('Save As'));
    fireEvent.click(within(await dialog('Save as CSV?')).getByRole('button', { name: 'Cancel' }));
    await settle();
    it.api.questions.mockResolvedValue([]);
    it.api.file.mockRejectedValueOnce(new Error('It is too large.'));
    click('Save As');
    fireEvent.submit(await dialog('Save As'));
    await dialog("Can't Save");
    await settle();
    expect(it.where).not.toHaveBeenCalled();
    expect(it.files.get('other.csv')).toBe('precious');
  });

  it('leaves the file that was open when a write fails', async () => {
    const it = await openCsv();
    it.full.now = true;
    click('Save');
    const said = await dialog("Can't Save");
    expect(said.textContent).toContain('The disk is full.');
    fireEvent.click(within(said).getByRole('button', { name: 'OK' }));
    expect(it.files.get('list.csv')).toBe('Item,Price');
    click('Save As');
    const name = await dialog('Save As');
    fireEvent.change(within(name).getByLabelText('Kind'), { target: { value: 'ODS' } });
    fireEvent.submit(name);
    fireEvent.click(within(await dialog("Can't Save")).getByRole('button', { name: 'OK' }));
    await settle();
    expect(it.api.saved).not.toHaveBeenCalled();
    expect(screen.getByRole('tab', { name: 'list.csv' })).toBeTruthy();
    it.full.now = false;
    click('Save');
    await screen.findByText('Saved list.csv.');
    expect(it.api.file.mock.lastCall).toEqual(['b2', 'CSV', '']);
    expect(it.files.get('list.csv')).toBe('saved');
  });

  it('asks for another click if the browser wants one before it shows its window', async () => {
    const it = await openCsv();
    it.where.mockRejectedValueOnce(Object.assign(new Error('no'), { name: 'SecurityError' }));
    click('Save As');
    const name = await dialog('Save As');
    fireEvent.change(within(name).getByLabelText('Kind'), { target: { value: 'ODS' } });
    fireEvent.submit(name);
    fireEvent.click(within(await dialog('Ready to Save')).getByRole('button', { name: 'Choose Where…' }));
    await screen.findByText('Saved book.ods.');
    expect(it.where.mock.lastCall![0]).toMatchObject({ suggestedName: 'list.ods' });
    expect(it.api.file).toHaveBeenCalledTimes(1);
  });

  it('asks which sheets go in a PDF', async () => {
    const it = await open();
    it.next.push({ manySheets: true });
    fireEvent.keyDown(cell(), { key: 'ArrowDown' });
    await settle();
    click('PDF');
    fireEvent.click(within(await dialog('Which Sheets?')).getByRole('button', { name: 'All of Them' }));
    await screen.findByText(/Saved Untitled.pdf/);
    expect(it.api.pdf).toHaveBeenCalledWith('b1', true);
  });

  it('asks about what is not saved, before closing it or leaving', async () => {
    const it = await open();
    type('1');
    let may = it.leaving.current!();
    fireEvent.click(within(await dialog('Not Saved')).getByRole('button', { name: 'Cancel' }));
    expect(await may).toBe(false);
    const leave = new Event('beforeunload', { cancelable: true });
    window.dispatchEvent(leave);
    expect(leave.defaultPrevented).toBe(true);
    may = it.leaving.current!();
    fireEvent.click(within(await dialog('Not Saved')).getByRole('button', { name: "Don't Save" }));
    expect(await may).toBe(true);
    click('Close Untitled');
    fireEvent.click(within(await dialog('Not Saved')).getByRole('button', { name: "Don't Save" }));
    await screen.findByRole('tab', { name: 'Untitled 2' });
    expect(it.api.close).toHaveBeenCalledWith('b1');
  });

  it('knows its own kinds of file', () => {
    expect(['a.ods', 'a.CSV', 'a.tsv', 'a.xlsx', 'a'].map(bookKindOf)).toEqual(['ODS', 'CSV', 'CSV', null, null]);
    expect(named('list.csv', 'ODS')).toBe('list.ods');
    expect(bare('data.csv')).toBe('data.csv');   // as it was, for DVerba
  });
});
