// DPaint's screen, with a stand-in for its server that says what it was asked.

import { act, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeAll, beforeEach, describe, expect, it, vi } from 'vitest';
import { read, type Area, type Info, type PaintApi, type Shown, type State } from './api';
import { DPaintApp } from './DPaintApp';
import { named } from './files';

const NONE: Area = { x: 0, y: 0, width: 0, height: 0 };
const INFO: Info = {
  name: 'DPaint', version: '1', about: 'DPaint 1\n\nBuilt by Image 7 Synthetics.', thickest: 100, zooms: [25, 50, 100, 200],
  colours: ['#000000', '#c62828'],
  tools: [
    { id: 'PENCIL', label: 'Pencil', hint: '', glyph: 'M1 1', thickness: true, fills: false },
    { id: 'ELLIPSE', label: 'Ellipse', hint: '', glyph: 'M1 1', thickness: true, fills: true },
    { id: 'CROP', label: 'Crop', hint: '', glyph: 'M1 1', thickness: false, fills: false },
  ],
};

function server() {
  const asked: [string, object?][] = [];
  const state: State = {
    id: 'one', width: 800, height: 600, area: NONE, marked: NONE, undo: false, redo: false, changed: false, notice: '',
  };
  const shown = (now: Partial<State> = {}): Shown => {
    Object.assign(state, { notice: '' }, now);
    const area = { x: 0, y: 0, width: state.width, height: 1 };
    return { state: { ...state, area }, pixels: new Uint8ClampedArray(state.width * 4) };
  };
  const api: PaintApi = {
    logoUrl: 'logo.png',
    info: () => Promise.resolve(INFO),
    start: () => Promise.resolve(shown()),
    act: vi.fn((_id: string, route: string, what?: object) => {
      asked.push(what ? [route, what] : [route]);
      const size = what as { width: number; height: number };
      switch (route) {
        case 'release': return Promise.resolve(shown({ changed: true, undo: true }));
        case 'saved': return Promise.resolve(shown({ changed: false }));
        case 'new': return Promise.resolve(shown({ ...size, changed: false, undo: false }));
        case 'scale': return size.width === 0 ? Promise.reject(new Error('1 pixel or more')) : Promise.resolve(shown(size));
        default: return Promise.resolve(shown());
      }
    }),
    open: vi.fn((_id: string, file: Blob) => (file as File).name === 'bad.png'
      ? Promise.reject(new Error("It isn't a PNG, JPEG or GIF picture."))
      : Promise.resolve(shown({ width: 40, height: 30, changed: false, notice: 'Only the first frame was opened.' }))),
    file: vi.fn(() => Promise.resolve(new Blob(['data']))),
    close: vi.fn(),
  };
  return { api, asked, shown, mark: (marked: Area) => Object.assign(state, { marked }) };
}

const put = vi.fn();
beforeAll(() => {   // jsdom has no canvas
  vi.stubGlobal('ImageData', class { constructor(public data: Uint8ClampedArray, public width: number, public height: number) {} });
  vi.spyOn(HTMLCanvasElement.prototype, 'getContext').mockReturnValue({ putImageData: put } as unknown as null);
});
beforeEach(() => localStorage.clear());
afterEach(() => {
  for (const name of ['showOpenFilePicker', 'showSaveFilePicker']) {
    Reflect.deleteProperty(window, name);
  }
});

async function open() {
  const it = server();
  render(<DPaintApp api={it.api} />);
  await screen.findByText('Untitled: 800 × 600 pixels');
  return it;
}

const paper = () => screen.getByRole('img', { name: 'Picture' });
const settle = () => act(async () => { await new Promise((done) => setTimeout(done, 5)); });

async function draw() {
  fireEvent.pointerDown(paper(), { button: 0, clientX: 10, clientY: 20 });
  fireEvent.pointerMove(paper(), { clientX: 12, clientY: 22 });
  fireEvent.pointerMove(paper(), { clientX: 14, clientY: 24 });
  fireEvent.pointerUp(paper());
  await screen.findByText('Untitled, not saved: 800 × 600 pixels');
}

const pick = (file: File, saved: Blob[] = []) => ({
  name: file.name,
  getFile: () => Promise.resolve(file),
  createWritable: () => Promise.resolve({ write: (data: Blob) => { saved.push(data); return Promise.resolve(); }, close: () => Promise.resolve() }),
});

describe('DPaint', () => {
  it('sends what is drawn, in order, with the chosen brush', async () => {
    const { asked } = await open();
    await settle();   // it fits the picture to the window first
    expect(put).toHaveBeenCalled();
    fireEvent.click(screen.getByLabelText('Zoom in'));   // from the 1% that fits a window with no size, to 25%
    fireEvent.click(screen.getByRole('radio', { name: 'Ellipse' }));
    fireEvent.click(screen.getByLabelText('Filled in'));
    fireEvent.click(screen.getByLabelText('Colour #c62828'));
    fireEvent.change(screen.getByLabelText('Thickness, in pixels'), { target: { value: '500' } });
    await settle();
    asked.length = 0;
    await draw();
    expect(asked.map(([route]) => route)).toEqual(['press', 'drag', 'release']);
    expect(asked[0][1]).toEqual({ tool: 'ELLIPSE', colour: 0xc62828, thickness: 100, filled: true, x: 42, y: 82 });
    expect(asked[1][1]).toEqual({ places: [50, 90, 58, 98] });
    fireEvent.keyDown(window, { key: 'z', ctrlKey: true });
    await waitFor(() => expect(asked[3]).toEqual(['undo']));
  });

  it('crops to what is marked', async () => {
    const { asked, mark } = await open();
    expect(screen.getByRole<HTMLButtonElement>('button', { name: 'Crop to it' }).disabled).toBe(true);
    fireEvent.click(screen.getByRole('radio', { name: 'Crop' }));
    expect(screen.getByLabelText<HTMLInputElement>('Thickness, in pixels').disabled).toBe(true);
    mark({ x: 1, y: 2, width: 30, height: 40 });
    await draw().catch(() => { /* it says what's marked too */ });
    await screen.findByText(/Marked: 30 × 40 pixels/);
    fireEvent.click(screen.getByRole('button', { name: 'Crop to it' }));
    await waitFor(() => expect(asked[asked.length - 1]).toEqual(['crop']));
  });

  it('scales in pixels or as a percentage, in proportion or not', async () => {
    const { asked } = await open();
    const box = (name: string) => screen.getByRole<HTMLInputElement>('spinbutton', { name: new RegExp(`^${name}`) });
    fireEvent.click(screen.getByRole('button', { name: 'Scale' }));
    await screen.findByRole('dialog', { name: 'Scale the Picture' });
    fireEvent.change(box('Width'), { target: { value: '400' } });
    expect(box('Height').value).toBe('300');
    fireEvent.click(screen.getByLabelText('Percentage'));
    expect(box('Width').value).toBe('50');
    fireEvent.click(screen.getByLabelText('Keep the proportions'));
    fireEvent.change(box('Height'), { target: { value: '100' } });
    fireEvent.click(screen.getByRole('button', { name: 'OK' }));
    await waitFor(() => expect(asked[asked.length - 1]).toEqual(['scale', { width: 400, height: 600 }]));
    await screen.findByText(/400 × 600 pixels/);
    fireEvent.click(screen.getByRole('button', { name: 'Scale' }));
    await screen.findByRole('dialog');
    fireEvent.change(box('Width'), { target: { value: '0' } });
    fireEvent.click(screen.getByRole('button', { name: 'OK' }));
    expect(await screen.findByText('1 pixel or more')).toBeTruthy();
  });

  it('opens a file, says what it left out, and saves back to it', async () => {
    const { api } = await open();
    const saved: Blob[] = [];
    Object.assign(window, { showOpenFilePicker: () => Promise.resolve([pick(new File(['x'], 'cat.jpg'), saved)]), showSaveFilePicker: vi.fn() });
    fireEvent.click(screen.getByRole('button', { name: 'Open' }));
    await screen.findByText('Only the first frame was opened.');
    fireEvent.click(screen.getByRole('button', { name: 'OK' }));
    await screen.findByText('cat.jpg: 40 × 30 pixels');
    fireEvent.click(screen.getByRole('button', { name: 'Save' }));
    await waitFor(() => expect(saved).toHaveLength(1));
    expect(api.file).toHaveBeenLastCalledWith('one', 'JPEG');
  });

  it('keeps the picture when a file cannot be opened, and says why', async () => {
    await open();
    Object.assign(window, { showOpenFilePicker: () => Promise.resolve([pick(new File(['x'], 'bad.png'))]) });
    fireEvent.click(screen.getByRole('button', { name: 'Open' }));
    await screen.findByRole('dialog', { name: "Can't Open bad.png" });
    expect(screen.getByText("It isn't a PNG, JPEG or GIF picture.")).toBeTruthy();
    expect(screen.getByText('Untitled: 800 × 600 pixels')).toBeTruthy();
  });

  it('asks before losing a picture that is not saved', async () => {
    const { asked } = await open();
    await draw();
    fireEvent.click(screen.getByRole('button', { name: 'New' }));
    fireEvent.click(await screen.findByRole('button', { name: 'Cancel' }));
    await settle();
    expect(screen.queryByRole('dialog')).toBeNull();
    fireEvent.click(screen.getByRole('button', { name: 'New' }));
    fireEvent.click(await screen.findByRole('button', { name: "Don't Save" }));
    await screen.findByRole('dialog', { name: 'New Picture' });
    fireEvent.click(screen.getByRole('button', { name: 'OK' }));
    await waitFor(() => expect(asked[asked.length - 1]).toEqual(['new', { width: 800, height: 600 }]));
    const leaving = new Event('beforeunload', { cancelable: true });
    window.dispatchEvent(leaving);
    expect(leaving.defaultPrevented).toBe(false);
  });

  it('asks for a name when the browser can only download', async () => {
    const { api } = await open();
    URL.createObjectURL = () => 'blob:1';
    const click = vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(() => { /* no download here */ });
    await draw();
    fireEvent.click(screen.getByRole('button', { name: 'Save' }));
    fireEvent.change(await screen.findByLabelText('Name'), { target: { value: 'boat' } });
    fireEvent.click(screen.getByLabelText('JPEG'));
    fireEvent.click(screen.getAllByRole('button', { name: 'Save' })[1]);
    await screen.findByText('boat.jpg: 800 × 600 pixels');
    expect(api.file).toHaveBeenLastCalledWith('one', 'JPEG');
    expect(click).toHaveBeenCalledOnce();
  });

  it('remembers Dark, lets the picture go with the page, and says who built it', async () => {
    const { api } = await open();
    fireEvent.click(screen.getByRole('switch', { name: 'Dark' }));
    expect(document.documentElement.dataset.theme).toBe('dark');
    expect(JSON.stringify(localStorage)).toContain('dark');
    fireEvent.click(screen.getByRole('button', { name: 'About DPaint' }));
    expect(screen.getByText(/Built by Image 7 Synthetics/)).toBeTruthy();
    window.dispatchEvent(new Event('pagehide'));
    expect(api.close).toHaveBeenCalledWith('one');
  });

  it('names files, and reads the state and pixels of an answer', () => {
    expect([named('a.gif', 'PNG'), named('a.JPEG', 'JPEG'), named('a.b', 'JPEG')]).toEqual(['a.png', 'a.JPEG', 'a.b.jpg']);
    const words = new TextEncoder().encode('{"width":7}');
    const data = new Uint8Array([0, 0, 0, words.length, ...words, 1, 2, 3, 4]);
    const answer = read(data.buffer);
    expect(answer.state.width).toBe(7);
    expect([...answer.pixels]).toEqual([1, 2, 3, 4]);
  });
});
