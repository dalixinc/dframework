// DPaint's screen, with a stand-in for its server that says what it was asked.

import { sampleLogin } from '../login/sample';
import { act, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { afterEach, beforeAll, beforeEach, describe, expect, it, vi } from 'vitest';
import { PaintError, read, type Area, type Info, type PaintApi, type Shown, type State } from './api';
import { DPaintApp } from './DPaintApp';
import { best, kindOf, named } from './files';

const NONE: Area = { x: 0, y: 0, width: 0, height: 0 };
const INFO: Info = {
  name: 'DPaint', version: '1', about: 'DPaint 1\n\nBuilt by Image 7 Synthetics.', thickest: 100, zooms: [25, 50, 100, 200],
  colours: ['#000000', '#c62828'], filters: [{ id: 'BLUR', label: 'Blur', least: 0, most: 30, first: 0 }],
  shadow: [{ id: 'ACROSS', label: 'Across', least: -100, most: 100, first: 8 }], thickestOutline: 50,
  turns: [{ id: 'LEFT', label: 'Rotate Left' }, { id: 'OVER', label: 'Flip Top to Bottom' }],
  turned: [{ id: 'PICTURE', label: 'The Whole Picture' }, { id: 'PART', label: 'The Selected Part' }],
  gradient: { glyph: 'M1 1', hint: '', wheres: [{ id: 'PICTURE', label: 'The whole picture, as a new layer' }, { id: 'LAYER', label: 'This layer' }, { id: 'PART', label: 'The selected part' }] },
  faintest: 5,
  tools: [
    { id: 'PENCIL', label: 'Pencil', hint: '', glyph: 'M1 1', thickness: true, strength: false, tolerance: false, fills: false, matches: false, moves: false, picks: false },
    { id: 'ELLIPSE', label: 'Ellipse', hint: '', glyph: 'M1 1', thickness: true, strength: false, tolerance: false, fills: true, matches: false, moves: false, picks: false },
    { id: 'TEXT', label: 'Text', hint: '', glyph: 'M1 1', thickness: false, strength: false, tolerance: false, fills: false, matches: false, moves: true, picks: false },
    { id: 'RECOLOUR', label: 'Recolour', hint: '', glyph: 'M1 1', thickness: true, strength: false, tolerance: false, fills: false, matches: true, moves: false, picks: false },
    { id: 'SELECT', label: 'Select', hint: '', glyph: 'M1 1', thickness: false, strength: false, tolerance: false, fills: false, matches: false, moves: true, picks: false },
    { id: 'PICK', label: 'Pick colour', hint: '', glyph: 'M1 1', thickness: false, strength: false, tolerance: false, fills: false, matches: false, moves: false, picks: true },
    { id: 'SOFT', label: 'Soft brush', hint: '', glyph: 'M1 1', thickness: true, strength: true, tolerance: false, fills: false, matches: false, moves: false, picks: false },
    { id: 'WAND', label: 'Wand', hint: '', glyph: 'M1 1', thickness: false, strength: false, tolerance: true, fills: false, matches: false, moves: true, picks: false },
    { id: 'CROP', label: 'Crop', hint: '', glyph: 'M1 1', thickness: false, strength: false, tolerance: false, fills: false, matches: false, moves: false, picks: false },
  ],
};

function server() {
  const asked: [string, object?][] = [];
  const state: State = {
    id: 'one', width: 800, height: 600, area: NONE, marked: NONE, selection: false, outlines: [], layers: [{ name: 'Background', visible: true, opacity: 100, animated: false }],
    layer: 0, animation: false, frames: 1, frame: 0, milliseconds: 0, repeats: 0, hint: '', undo: false, redo: false, changed: false, notice: '',
  };
  const shown = (now: Partial<State> = {}): Shown => {
    Object.assign(state, { notice: '' }, now);
    const area = { x: 0, y: 0, width: state.width, height: 1 };
    return { state: { ...state, area }, pixels: new Uint8ClampedArray(state.width * 4) };
  };
  const api: PaintApi = {
    logoUrl: 'logo.png',
    info: () => Promise.resolve(INFO),
    fonts: () => Promise.resolve(['SansSerif', 'Serif']),
    ...sampleLogin(),
    help: () => Promise.resolve({
      title: 'DPaint Help', guideTitle: 'User Guide',
      topics: [{ kind: 'heading', level: 3, anchor: 'pencil', text: [{ kind: 'text', text: 'Pencil' }] },
        { kind: 'paragraph', text: [{ kind: 'text', text: 'Draws freehand. ' }, { kind: 'link', to: 'guide#drawing', children: [{ kind: 'text', text: 'More in the User Guide' }] }] }],
      guide: [{ kind: 'heading', level: 3, anchor: 'drawing', text: [{ kind: 'text', text: 'Drawing' }] },
        { kind: 'table', header: [[{ kind: 'text', text: 'Choose' }]], rows: [[[{ kind: 'strong', children: [{ kind: 'text', text: 'Eraser' }] }]]] }],
    }),
    exports: () => Promise.resolve({ title: 'Export DPaint', intro: 'Make DPaint into one zip.', kinds: [
      { id: 'WEB', label: 'Condensed Web Zip', sentence: 'In the browser.', cannot: '', warning: '', file: 'dpaint-web.zip' },
      { id: 'NATIVE', label: 'Self-Contained Native Zip', sentence: '', cannot: "It can't be made from the browser.", warning: '', file: 'x.zip' },
    ] }),
    export: vi.fn(() => Promise.resolve(new Blob(['zip']))),
    start: () => Promise.resolve(shown()),
    act: vi.fn((_id: string, route: string, what?: object) => {
      asked.push(what ? [route, what] : [route]);
      const size = what as { width: number; height: number };
      switch (route) {
        case 'release': return Promise.resolve(shown({ changed: true, undo: true }));
        case 'saved': return Promise.resolve(shown({ changed: false, notice: state.layers.length > 1 ? 'The layers are now one.' : '' }));
        case 'pick': return Promise.resolve(shown({ picked: (what as { x: number }).x > 100 ? { colour: 0xc62828, words: 'Picked #C62828' } : { colour: -1, words: "There's no colour there" } }));
        case 'frame': return Promise.resolve(shown({ frame: (what as { frame: number }).frame % state.frames }));
        case 'addFrame': return Promise.resolve(shown({ animation: true, frames: state.frames + 1, frame: state.frame + 1 }));
        case 'removeFrame': return Promise.reject(new Error("It's the only frame, and a picture needs one."));
        case 'new': return Promise.resolve(shown({ ...size, changed: false, undo: false }));
        case 'scale': return size.width === 0 ? Promise.reject(new Error('1 pixel or more')) : Promise.resolve(shown(size));
        default: return Promise.resolve(shown());
      }
    }),
    open: vi.fn((_id: string, file: Blob) => (file as File).name === 'bad.png'
      ? Promise.reject(new Error("It isn't a PNG, JPEG or GIF picture."))
      : Promise.resolve(shown({ width: 40, height: 30, changed: false, notice: 'Only the first frame was opened.' }))),
    paste: vi.fn((_id: string, file: Blob, _at: object, grow?: boolean) => file.size > 5 && grow === undefined
      ? Promise.reject(new PaintError('Make the picture larger?', 409)) : Promise.resolve(shown({ changed: true, selection: true }))),
    copied: vi.fn(() => Promise.resolve(new Blob(['png'], { type: 'image/png' }))),
    file: vi.fn(() => Promise.resolve(new Blob(['data']))),
    close: vi.fn(),
  };
  return { api, asked, shown, mark: (marked: Area) => Object.assign(state, { marked }), set: (now: Partial<State>) => Object.assign(state, now) };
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
  Reflect.deleteProperty(navigator, 'clipboard');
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
    expect(asked[0][1]).toEqual({ tool: 'ELLIPSE', colour: 0xc62828, thickness: 100, filled: true, matching: true, strength: 100, tolerance: 15, x: 42, y: 82 });
    expect(asked[1][1]).toEqual({ places: [50, 90, 58, 98] });
    fireEvent.keyDown(window, { key: 'z', ctrlKey: true });
    await waitFor(() => expect(asked[3]).toEqual(['undo']));
  });

  it('keeps quick strokes apart while the server is busy', async () => {
    const { asked } = await open();
    await settle();
    fireEvent.click(screen.getByLabelText('Zoom in'));
    await settle();
    asked.length = 0;
    for (const at of [10, 50]) {   // the second begins before the first has gone
      fireEvent.pointerDown(paper(), { button: 0, clientX: at, clientY: at });
      fireEvent.pointerMove(paper(), { clientX: at + 2, clientY: at + 2 });
      fireEvent.pointerUp(paper());
    }
    await waitFor(() => expect(asked.map(([route]) => route)).toEqual(['press', 'drag', 'release', 'press', 'drag', 'release']));
    expect(asked[1][1]).toEqual({ places: [50, 50] });
    expect(asked[4][1]).toEqual({ places: [210, 210] });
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

  /** Asks for Save As, and says where the picture is to go, which empties a file that's there. */
  const saveAs = async () => {
    fireEvent.click(screen.getByRole('button', { name: 'Save as' }));
    fireEvent.click(await screen.findByRole('button', { name: 'Next…' }));
  };

  it('makes the picture before a file is chosen, as choosing one empties it', async () => {
    const { api, asked } = await open();
    const where = vi.fn(() => Promise.resolve(pick(new File([], 'old.png'))));
    Object.assign(window, { showSaveFilePicker: where });
    vi.mocked(api.file).mockRejectedValueOnce(new Error('It is too large.'));
    await saveAs();
    await screen.findByText('It is too large.');
    expect(where).not.toHaveBeenCalled();
    fireEvent.click(screen.getByRole('button', { name: 'OK' }));

    where.mockRejectedValueOnce(Object.assign(new Error('no'), { name: 'AbortError' }));   // cancelled there
    await saveAs();
    await settle();
    expect(where).toHaveBeenCalledTimes(1);
    expect(screen.queryByRole('dialog')).toBeNull();
    where.mockResolvedValueOnce(pick(new File([], 'old.jpg')));   // not the kind that was made
    await saveAs();
    await screen.findByText(/has to end in .png/);
    fireEvent.click(screen.getByRole('button', { name: 'OK' }));
    where.mockResolvedValueOnce({ ...pick(new File([], 'old.png')), createWritable: () => Promise.reject(new Error('The disk is full.')) });
    await saveAs();
    await screen.findByText('The disk is full.');
    fireEvent.click(screen.getByRole('button', { name: 'OK' }));
    expect(asked.some(([route]) => route === 'saved')).toBe(false);
    expect(screen.getByText('Untitled: 800 × 600 pixels')).toBeTruthy();

    where.mockRejectedValueOnce(Object.assign(new Error('no'), { name: 'SecurityError' }));   // too long since a click
    await saveAs();
    fireEvent.click(await screen.findByRole('button', { name: 'Choose Where…' }));
    await screen.findByText('old.png: 800 × 600 pixels');
    expect(asked.filter(([route]) => route === 'saved')).toHaveLength(1);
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

  it('puts words where the picture is clicked, and deletes them', async () => {
    const { asked, set } = await open();
    await settle();
    fireEvent.click(screen.getByLabelText('Zoom in'));
    fireEvent.click(screen.getByRole('radio', { name: 'Text' }));
    await draw();
    await screen.findByRole('dialog', { name: 'Text' });
    fireEvent.change(screen.getByLabelText('Words'), { target: { value: 'Hello' } });
    fireEvent.change(screen.getByLabelText('Size, in pixels'), { target: { value: '20' } });
    fireEvent.click(screen.getByLabelText('Bold'));
    fireEvent.change(screen.getByLabelText('Outline, in pixels'), { target: { value: '2' } });
    set({ selection: true, marked: { x: 40, y: 80, width: 50, height: 20 }, outlines: [[40, 80, 90, 80, 90, 100, 40, 100]] });
    fireEvent.click(screen.getByRole('button', { name: 'OK' }));
    await waitFor(() => expect(asked[asked.length - 1]).toEqual(
      ['write', { words: 'Hello', font: 'SansSerif', size: 20, bold: true, italic: false, outline: 2, outlineColour: 0xc62828, colour: 0, x: 42, y: 82 }]));
    expect(asked.some(([route]) => route === 'tryWords')).toBe(true);
    await settle();
    fireEvent.pointerDown(paper(), { button: 0, clientX: 11, clientY: 21 });   // on the words, so it's to move them
    fireEvent.pointerUp(paper());
    await settle();
    expect(screen.queryByRole('dialog')).toBeNull();
    fireEvent.keyDown(screen.getByLabelText('Opacity: 100%'), { key: 'Delete' });
    fireEvent.keyDown(window, { key: 'Delete' });
    await settle();
    expect(asked.filter(([route]) => route === 'clear')).toHaveLength(1);
  });

  it('lists the layers, the top one first, and changes them', async () => {
    const { api, asked, set } = await open();
    set({ layer: 1, layers: [
      { name: 'Background', visible: true, opacity: 100, animated: false }, { name: 'Layer 2', visible: true, opacity: 80, animated: false },
    ] });
    fireEvent.click(screen.getByRole('button', { name: 'Add' }));
    await screen.findByText('Opacity: 80%');
    expect(screen.getAllByRole('listitem').map((each) => each.textContent)).toEqual(['Layer 2', 'Background']);
    fireEvent.click(screen.getByRole('checkbox', { name: 'Show Layer 2' }));
    fireEvent.click(screen.getByRole('button', { name: 'Background' }));
    fireEvent.doubleClick(screen.getByRole('button', { name: 'Layer 2' }));
    fireEvent.change(screen.getByLabelText("Layer's name"), { target: { value: 'Words' } });
    fireEvent.keyDown(screen.getByLabelText("Layer's name"), { key: 'Enter' });
    fireEvent.click(screen.getByRole('button', { name: 'Down' }));
    await settle();
    expect(asked.slice(-5)).toEqual([['add'], ['show', { layer: 1, visible: false }], ['choose', { layer: 0 }],
      ['name', { layer: 1, name: 'Words' }], ['move', { by: -1 }]]);
    const saved: Blob[] = [];
    const where = vi.fn((_options: { suggestedName: string }) => Promise.resolve(pick(new File([], 'a.png'), saved)));
    Object.assign(window, { showSaveFilePicker: where });
    fireEvent.click(screen.getByRole('button', { name: 'Save' }));
    expect((await screen.findByRole<HTMLInputElement>('radio', { name: 'ORA' })).checked).toBe(true);   // which keeps the layers
    fireEvent.click(screen.getByRole('radio', { name: 'PNG' }));
    fireEvent.click(screen.getByRole('button', { name: 'Next…' }));
    await screen.findByText('The layers are now one.');
    expect(where.mock.calls[0][0].suggestedName).toBe('picture.png');
    expect(api.file).toHaveBeenLastCalledWith('one', 'PNG');
    fireEvent.click(screen.getByRole('button', { name: 'OK' }));
    fireEvent.click(screen.getByRole('button', { name: 'Save' }));
    await waitFor(() => expect(saved).toHaveLength(2));
    await settle();
    expect(screen.queryByRole('dialog')).toBeNull();
    fireEvent.click(screen.getByRole('button', { name: 'Layers' }));
    expect(screen.queryByRole('listitem')).toBeNull();
  });

  it('plays an animation until something else is done', async () => {
    const { asked, set } = await open();
    expect(screen.queryByRole('button', { name: 'Play' })).toBeNull();
    set({ animation: true, frames: 3, milliseconds: 1 });
    fireEvent.click(screen.getByRole('button', { name: 'Add' }));
    fireEvent.click(await screen.findByRole('button', { name: 'Play' }));
    await waitFor(() => expect(asked.filter(([route]) => route === 'frame').length).toBeGreaterThan(4));
    expect(asked.filter(([route]) => route === 'frame').slice(0, 4).map(([, what]) => what))
      .toEqual([{ frame: 1 }, { frame: 2 }, { frame: 0 }, { frame: 1 }]);
    fireEvent.click(screen.getByRole('radio', { name: 'Ellipse' }));
    await screen.findByRole('button', { name: 'Play' });
  });

  it('shows the soft brush its strength and the wand its tolerance', async () => {
    const { asked } = await open();
    fireEvent.click(screen.getByRole('radio', { name: 'Soft brush' }));
    fireEvent.change(screen.getByLabelText('Strength'), { target: { value: '40' } });
    expect(screen.queryByLabelText(/Filled in/)).toBeNull();
    fireEvent.click(screen.getByRole('radio', { name: 'Wand' }));
    expect(screen.queryByLabelText('Strength')).toBeNull();
    fireEvent.change(screen.getByLabelText('Tolerance'), { target: { value: '30' } });
    await settle();
    asked.length = 0;
    await draw();
    expect(asked[0][1]).toMatchObject({ tool: 'WAND', strength: 40, tolerance: 30 });
  });

  it('draws a line round a part of any shape, and fills it with a gradient', async () => {
    const { asked, set } = await open();
    set({ selection: true, marked: { x: 0, y: 0, width: 50, height: 50 }, outlines: [[0, 0, 50, 0, 0, 50]] });
    fireEvent.click(screen.getByRole('radio', { name: 'Wand' }));
    await settle();
    expect(document.querySelectorAll('.paint-outline path')).toHaveLength(2);
    expect(document.querySelector('.paint-outline path')?.getAttribute('d')).toBe('M0 0 50 0 0 50Z');
    fireEvent.click(screen.getByLabelText('Zoom in'));   // to 25%
    fireEvent.pointerMove(paper(), { clientX: 2, clientY: 2 });
    expect(paper().className).toBe('paint-move');
    fireEvent.pointerMove(paper(), { clientX: 10, clientY: 10 });   // in the box, but outside the line
    expect(paper().className).toBe('');
    fireEvent.click(screen.getByRole('button', { name: 'Gradient' }));
    await screen.findByRole('dialog', { name: 'Gradient' });
    expect(screen.getByLabelText<HTMLInputElement>('The selected part').checked).toBe(true);
    fireEvent.change(screen.getByLabelText('To'), { target: { value: '#c62828' } });
    fireEvent.click(screen.getByLabelText('Down'));
    fireEvent.submit(screen.getByRole('dialog'));
    await waitFor(() => expect(asked[asked.length - 1]).toEqual(['blend', { from: 0, to: 0xc62828, down: true, where: 'PART' }]));
  });

  it('makes an animation: adds and moves frames, and sets the speed and repeats', async () => {
    const { asked } = await open();
    expect(screen.queryByRole('group', { name: 'Animation' })).toBeNull();
    fireEvent.click(screen.getByRole('button', { name: 'Frames' }));
    await screen.findByText('Frame 1 of 1');
    const button = (name: string) => screen.getByRole<HTMLButtonElement>('button', { name });
    expect([button('Play').disabled, button('Set how long frames are shown, and how often it repeats').disabled]).toEqual([true, true]);
    fireEvent.click(button('Take this frame away'));
    await screen.findByText("It's the only frame, and a picture needs one.");
    fireEvent.click(button('OK'));
    fireEvent.click(button('Add an empty frame after this one'));
    await screen.findByText('Frame 2 of 2');
    expect(button('Move this frame one place later').disabled).toBe(true);
    fireEvent.click(button('Move this frame one place earlier'));
    await waitFor(() => expect(asked[asked.length - 1]).toEqual(['moveFrame', { by: -1 }]));
    fireEvent.click(button('Set how long frames are shown, and how often it repeats'));
    await screen.findByRole('dialog', { name: 'Speed and Repeats' });
    fireEvent.change(screen.getByLabelText(/^Show this frame for/), { target: { value: '0.5' } });
    fireEvent.click(screen.getByLabelText('Show every frame for this long'));
    fireEvent.click(screen.getByLabelText('Repeat a number of times'));
    fireEvent.change(screen.getByLabelText('Times after the first'), { target: { value: '3' } });
    fireEvent.submit(screen.getByRole('dialog'));
    await waitFor(() => expect(asked[asked.length - 1]).toEqual(['time', { seconds: 0.5, every: true, percent: 100, forever: false, times: 3 }]));
  });

  it('plays as often as it says, then stops', async () => {
    const { asked, set } = await open();
    set({ animation: true, frames: 2, frame: 1, milliseconds: 1, repeats: 1 });
    fireEvent.keyDown(window, { key: 'z', ctrlKey: true });   // which brings the new state
    await screen.findByText('Frame 2 of 2');
    asked.length = 0;
    fireEvent.click(screen.getByRole('button', { name: 'Play' }));
    await screen.findByRole('button', { name: 'Stop' });
    await screen.findByRole('button', { name: 'Play' });
    expect(asked.map(([, what]) => (what as { frame: number }).frame)).toEqual([0, 1, 0, 1]);
  });

  it('starts an animation', async () => {
    const { asked } = await open();
    fireEvent.click(screen.getByRole('button', { name: 'New' }));
    fireEvent.click(await screen.findByLabelText('An animation, with frames'));
    fireEvent.submit(screen.getByRole('dialog'));
    await waitFor(() => expect(asked[asked.length - 1]).toEqual(['new', { width: 800, height: 600, animation: true }]));
    await screen.findByText('Frame 1 of 1');
  });

  it('shows filters as they are tried, and keeps them or not', async () => {
    const { asked } = await open();
    for (const answer of ['OK', 'Cancel']) {
      asked.length = 0;
      fireEvent.click(screen.getByRole('button', { name: /Effects/ }));
      fireEvent.click(screen.getByRole('menuitem', { name: /Filters/ }));
      const blur = await screen.findByRole('slider', { name: /Blur/ });
      fireEvent.change(blur, { target: { value: '4' } });
      fireEvent.change(blur, { target: { value: '9' } });
      fireEvent.click(screen.getByRole('button', { name: answer }));
      await waitFor(() => expect(asked[asked.length - 1]).toEqual(['keep', { every: false }]));
      expect(asked.slice(0, -1)).toEqual([['filter', {}], ['filter', { BLUR: 9 }], ...(answer === 'OK' ? [] : [['filter', {}]])]);
    }
  });

  it('shows a shadow as it is tried, and keeps it or not', async () => {
    const { asked } = await open();
    for (const [answer, across, colour] of [['OK', 20, '#c62828'], ['Cancel', 30, '#0000ff']] as const) {
      asked.length = 0;
      fireEvent.click(screen.getByRole('button', { name: /Effects/ }));
      fireEvent.click(screen.getByRole('menuitem', { name: /Drop Shadow/ }));
      await screen.findByRole('dialog', { name: 'Shadow of This Layer' });
      fireEvent.change(screen.getByRole('slider', { name: /Across/ }), { target: { value: String(across) } });
      fireEvent.change(screen.getByLabelText('Colour', { selector: '[role=dialog] input' }), { target: { value: colour } });
      fireEvent.click(screen.getByRole('button', { name: answer }));
      await waitFor(() => expect(asked[asked.length - 1]).toEqual(['keepShadow', { every: false }]));
      expect(asked[0]).toEqual(['shadow', answer === 'OK' ? { colour: 0, ACROSS: 8 } : { colour: 0xc62828, ACROSS: 20 }]);
      expect(asked[1]).toEqual(['shadow', { colour: parseInt(colour.slice(1), 16), ACROSS: across }]);
      expect(asked[2]).toEqual(answer === 'OK' ? ['keepShadow', { every: false }] : ['shadow', {}]);
    }
  });

  it('takes away words that were being tried when Text is cancelled', async () => {
    const { asked } = await open();
    fireEvent.click(screen.getByRole('radio', { name: 'Text' }));
    await draw();
    await screen.findByRole('dialog', { name: 'Text' });
    fireEvent.change(screen.getByLabelText('Words'), { target: { value: 'No' } });
    fireEvent.click(screen.getByRole('button', { name: 'Cancel' }));
    await waitFor(() => expect(asked[asked.length - 1][0]).toBe('cancel'));
    expect(asked.some(([route]) => route === 'tryWords')).toBe(true);
    expect(asked.some(([route]) => route === 'write')).toBe(false);
  });

  const pasteFiles = (...files: File[]) => {
    const e = Object.assign(new Event('paste', { bubbles: true, cancelable: true }), { clipboardData: { files } });
    act(() => void paper().dispatchEvent(e));
  };

  it('pastes what Ctrl+V brings as a layer, ready to move, and asks if it is larger', async () => {
    const { api, asked } = await open();
    pasteFiles(new File(['tiny'], 'a.png'));
    await waitFor(() => expect(screen.getByRole<HTMLInputElement>('radio', { name: 'Select' }).checked).toBe(true));
    expect(api.paste).toHaveBeenCalledTimes(1);
    expect(asked.some(([route]) => route === 'cancel')).toBe(false);   // which would put it down
    for (const [answer, grow] of [['Make It Larger', true], ['Keep Its Size', false], ['Cancel', null]] as const) {
      vi.mocked(api.paste).mockClear();
      pasteFiles(new File(['a large one'], 'b.png'));
      fireEvent.click(await screen.findByRole('button', { name: answer }));
      await settle();
      expect(vi.mocked(api.paste).mock.calls.map((call) => call[3])).toEqual(grow === null ? [undefined] : [undefined, grow]);
    }
    pasteFiles();
    expect(await screen.findByText(/no picture on the clipboard/)).toBeTruthy();
  });

  it('copies and cuts through the browser, and cuts nothing if the browser refuses', async () => {
    const { asked } = await open();
    const written: unknown[] = [];
    vi.stubGlobal('ClipboardItem', class { constructor(public data: Record<string, Promise<Blob>>) {} });
    const write = vi.fn(async ([item]: { data: Record<string, Promise<Blob>> }[]) => { written.push(await item.data['image/png']); });
    Object.defineProperty(navigator, 'clipboard', { configurable: true, value: { write, read: () => Promise.reject(new Error('no')) } });
    fireEvent.keyDown(paper(), { key: 'c', ctrlKey: true });
    await waitFor(() => expect(written).toHaveLength(1));
    expect(asked.some(([route]) => route === 'cut')).toBe(false);
    fireEvent.keyDown(paper(), { key: 'x', ctrlKey: true });
    await waitFor(() => expect(asked.filter(([route]) => route === 'cut')).toHaveLength(1));
    fireEvent.keyDown(screen.getByLabelText('Thickness, in pixels'), { key: 'c', ctrlKey: true });
    await settle();
    expect(written).toHaveLength(2);
    write.mockRejectedValue(new Error('no'));
    fireEvent.click(screen.getByRole('button', { name: /Edit/ }));
    fireEvent.click(screen.getByRole('menuitem', { name: /Cut/ }));
    expect(await screen.findByText(/didn't let the page use the clipboard/)).toBeTruthy();
    expect(asked.filter(([route]) => route === 'cut')).toHaveLength(1);
    fireEvent.click(screen.getByRole('button', { name: 'OK' }));
    fireEvent.click(screen.getByRole('button', { name: /Edit/ }));
    fireEvent.click(screen.getByRole('menuitem', { name: /Paste/ }));
    expect(await screen.findByText(/didn't let the page read the clipboard.*drop the file on the page/)).toBeTruthy();
  });

  it('turns the picture, and the selected part once there is one', async () => {
    const { asked, set } = await open();
    fireEvent.click(screen.getByRole('button', { name: /Turn/ }));
    const over = screen.getAllByRole<HTMLButtonElement>('menuitem', { name: 'Flip Top to Bottom' });
    expect(over.map((each) => each.disabled)).toEqual([false, true]);
    set({ selection: true });
    fireEvent.click(over[0]);
    await waitFor(() => expect(asked).toContainEqual(['turn', { how: 'OVER', what: 'PICTURE' }]));
    fireEvent.click(screen.getByRole('button', { name: /Turn/ }));
    fireEvent.click(screen.getAllByRole('menuitem', { name: 'Rotate Left' })[1]);
    await waitFor(() => expect(asked).toContainEqual(['turn', { how: 'LEFT', what: 'PART' }]));
  });

  it('picks a colour and draws with it', async () => {
    const { asked } = await open();
    await settle();
    fireEvent.click(screen.getByRole('radio', { name: 'Pick colour' }));
    fireEvent.pointerDown(paper(), { button: 0, clientX: 0, clientY: 0 });
    expect(await screen.findByText(/There's no colour there/)).toBeTruthy();
    fireEvent.pointerMove(paper(), { clientX: 300, clientY: 20 });
    fireEvent.pointerUp(paper());
    expect(await screen.findByText(/Picked #C62828/)).toBeTruthy();
    expect(screen.getByLabelText<HTMLInputElement>('Colour').value).toBe('#c62828');
    expect(asked.some(([route]) => route === 'press' || route === 'release')).toBe(false);
  });

  it('opens a dropped file, but asks about the picture first', async () => {
    const { api } = await open();
    const drop = (type: string, ...files: File[]) => {
      const e = Object.assign(new Event(type, { bubbles: true, cancelable: true }), { dataTransfer: { types: ['Files'], files } });
      act(() => void document.body.dispatchEvent(e));
      return e.defaultPrevented;
    };
    expect(drop('dragover')).toBe(true);   // or the browser would leave the page for the file
    await draw();
    drop('drop', new File(['x'], 'cat.png'));
    fireEvent.click(await screen.findByRole('button', { name: 'Cancel' }));
    await settle();
    expect(api.open).not.toHaveBeenCalled();
    drop('drop', new File(['x'], 'cat.png'), new File(['x'], 'dog.png'));
    fireEvent.click(await screen.findByRole('button', { name: "Don't Save" }));
    expect(await screen.findByText(/only cat.png was opened/)).toBeTruthy();
    expect(await screen.findByText(/^cat.png: 40/)).toBeTruthy();
  });

  it('has an Admin group that opens the help and About over the picture', async () => {
    await open();
    fireEvent.click(screen.getByRole('button', { name: 'Admin' }));
    const admin = within(screen.getByRole('group', { name: 'Admin' }));
    fireEvent.click(admin.getByRole('button', { name: 'DPaint Help' }));
    fireEvent.keyDown(await screen.findByRole('dialog', { name: 'DPaint Help' }), { key: 'Escape' });
    fireEvent.click(admin.getByRole('button', { name: 'About DPaint' }));
    expect(screen.getByRole('dialog', { name: 'About DPaint' })).toBeTruthy();
    expect(screen.getByText(/^Untitled/)).toBeTruthy();
  });

  it('offers no export when the server says so, as on a cloud host', async () => {
    const { api } = server();
    api.info = () => Promise.resolve({ ...INFO, mayExport: false });
    render(<DPaintApp api={api} />);
    fireEvent.click(await screen.findByRole('button', { name: 'Admin' }));
    await waitFor(() => expect(screen.queryByRole('button', { name: 'Export DPaint' })).toBeNull());
  });

  it('exports DPaint as a download, and says which kinds it cannot make', async () => {
    const { api } = await open();
    const saved: string[] = [];
    const click = vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(function (this: HTMLAnchorElement) {
      saved.push(this.download);
    });
    URL.createObjectURL = vi.fn(() => 'blob:zip');
    fireEvent.click(screen.getByRole('button', { name: 'Admin' }));
    fireEvent.click(screen.getByRole('button', { name: 'Export DPaint' }));
    expect((await screen.findByRole<HTMLInputElement>('radio', { name: /Condensed Web Zip/ })).checked).toBe(true);
    const desktop = screen.getByRole<HTMLInputElement>('radio', { name: /Self-Contained Native Zip.*Not here: It can't be made from the browser/ });
    expect(desktop.disabled).toBe(true);
    fireEvent.click(screen.getByRole('button', { name: 'Export' }));
    expect(await screen.findByText(/^dpaint-web.zip is ready/)).toBeTruthy();
    expect(api.export).toHaveBeenCalledWith('WEB');
    expect(saved).toEqual(['dpaint-web.zip']);
    vi.mocked(api.export).mockRejectedValueOnce(new Error('The disk is full.'));
    fireEvent.click(screen.getByRole('button', { name: 'Export' }));
    expect(await screen.findByText('The disk is full.')).toBeTruthy();
    fireEvent.click(screen.getByRole('button', { name: 'Close' }));
    expect(screen.queryByRole('dialog')).toBeNull();
    click.mockRestore();
  });

  it('opens the help with F1 or its button, goes on to the User Guide, and leaves the picture to paint on', async () => {
    const { asked } = await open();
    expect(fireEvent.keyDown(window, { key: 'F1' })).toBe(false);   // so the browser's own help stays shut
    const help = await screen.findByRole('dialog', { name: 'DPaint Help' });
    expect(await screen.findByText(/Draws freehand/)).toBeTruthy();
    fireEvent.click(screen.getByRole('button', { name: 'More in the User Guide' }));
    expect(screen.getByRole('cell', { name: 'Eraser' })).toBeTruthy();
    expect(screen.queryByText(/Draws freehand/)).toBeNull();
    asked.length = 0;
    await draw();
    expect(asked.map(([route]) => route)).toEqual(['press', 'drag', 'release']);
    fireEvent.keyDown(help, { key: 'Escape' });
    expect(screen.queryByRole('dialog')).toBeNull();
    fireEvent.click(screen.getByRole('button', { name: 'Help' }));
    fireEvent.click(await screen.findByRole('button', { name: 'Close' }));
    expect(screen.queryByRole('dialog')).toBeNull();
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
    expect([named('a.gif', 'PNG'), named('a.JPEG', 'JPEG'), named('a.b', 'JPEG'), named('a.png', 'ORA')])
      .toEqual(['a.png', 'a.JPEG', 'a.b.jpg', 'a.ora']);
    expect([kindOf('A.GIF'), kindOf('a.jfif'), kindOf('a.txt'), kindOf('png')]).toEqual(['GIF', 'JPEG', null, null]);
    expect([best({ animation: true, layers: [1, 2] }, 'a.png'), best({ animation: false, layers: [1, 2] }, 'a.png'), best({ animation: false, layers: [1] }, 'a.jpg')])
      .toEqual(['GIF', 'ORA', 'JPEG']);
    const words = new TextEncoder().encode('{"width":7}');
    const data = new Uint8Array([0, 0, 0, words.length, ...words, 1, 2, 3, 4]);
    const answer = read(data.buffer);
    expect(answer.state.width).toBe(7);
    expect([...answer.pixels]).toEqual([1, 2, 3, 4]);
  });
});
