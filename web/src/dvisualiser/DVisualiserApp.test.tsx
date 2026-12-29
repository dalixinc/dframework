// DVisualiser's screen, with a stand-in for its server, and the drawing it does itself.

import { act, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { beforeAll, describe, expect, it, vi } from 'vitest';
import { sampleExport } from '../export/sample';
import { sampleLogin } from '../login/sample';
import { sampleHelp } from '../help/sample';
import type { Answer, Asked, AskedWaves, Axis, GraphApi, WavesAnswer } from './api';
import { DVisualiserApp } from './DVisualiserApp';
import { drawGraph, label, press, roundStep, ticks } from './drawing';

const axis = (ends: { from: string; to: string }): Axis => ends.from !== '' && ends.to !== ''
  ? { from: Number(ends.from), to: Number(ends.to), step: 1, problem: '' }
  : { from: -10, to: 10, step: 1, problem: ends.from === ends.to ? '' : 'Type both ends' };

function answerTo(asked: Asked): Answer {
  const shades = (n: number) => ({ light: `#00000${n}`, dark: `#fffff${n}` });
  const good = asked.equations.filter((e) => e.shown && e.text.startsWith('y = '));
  return {
    equations: asked.equations.map((e, i) => ({
      problem: e.text === '' || e.text.startsWith('y = ') ? '' : 'Write it as y = …', colour: e.colour ?? i,
      ...shades(e.colour ?? i),
    })),
    letters: asked.equations.some((e) => e.text.includes('c')) ? [{ name: 'c', value: asked.letters.c ?? '1', problem: '' }] : [],
    x: axis(asked.x),
    y: axis(asked.y),
    curves: good.map((e, i) => ({ text: e.text, ...shades(i), width: 2, pieces: [{ xs: [-10, 10], ys: [0, 5] }] })),
  };
}

function wavesTo({ shape, count = 3, each }: AskedWaves): WavesAnswer {
  const curve = (text: string) => ({ text, light: '#000', dark: '#fff', width: 1, pieces: [] });
  return {
    shapes: [{ id: 'SQUARE', label: 'Square wave' }, { id: 'SAWTOOTH', label: 'Sawtooth wave' }], most: 5,
    formula: `the formula of ${count}`, note: `about ${shape}`, x: axis({ from: '-6', to: '6' }), y: axis({ from: '-1', to: '1' }),
    curves: [...(each ? [curve('sin x'), curve('')] : []), curve(`Sum of ${count}`)],
  };
}

async function open(fail = false) {
  const asked: Asked[] = [];
  const waves: AskedWaves[] = [];
  const api: GraphApi = {
    logoUrl: 'logo.png',
    info: () => Promise.resolve({ name: 'DVisualiser', version: '1', about: 'DVisualiser 1\n\nBuilt by Image 7 Synthetics.' }),
    ...sampleExport('DVisualiser', 'dvisualiser'),
    ...sampleLogin(),
    help: async () => sampleHelp('DVisualiser'),
    graph: vi.fn((what: Asked) => {
      asked.push(what);
      return fail ? Promise.reject(new Error("DVisualiser's server isn't answering.")) : Promise.resolve(answerTo(what));
    }),
    waves: (what) => {
      waves.push(what);
      return Promise.resolve(wavesTo(what));
    },
  };
  render(<DVisualiserApp api={api} />);
  await act(async () => { /* the first answer */ });
  return { api, last: () => asked[asked.length - 1], lastWaves: () => waves[waves.length - 1] };
}

beforeAll(() => {   // jsdom has no canvas
  vi.spyOn(HTMLCanvasElement.prototype, 'getContext').mockReturnValue(null);
});

const legend = () => within(screen.getByRole('list', { name: 'Legend' })).queryAllByRole('listitem').map((l) => l.textContent);
const type = (box: Element, value: string) => fireEvent.input(box, { target: { value }, inputType: 'insertText' });

describe('DVisualiser', () => {
  it('adds, changes, hides and removes equations, each with its colour', async () => {
    const { last } = await open();
    expect(legend()).toEqual(['y = x^2']);
    fireEvent.keyDown(screen.getByLabelText('Equation'), { key: 'Enter' });
    const second = () => screen.getAllByLabelText('Equation')[1];
    expect(document.activeElement).toBe(second());
    fireEvent.change(second(), { target: { value: 'Sy = 200sin(x)' } });
    expect((await screen.findByRole('alert')).textContent).toBe('Write it as y = …');
    expect(legend()).toEqual(['y = x^2']);
    fireEvent.change(second(), { target: { value: 'y = 2x' } });
    await waitFor(() => expect(legend()).toEqual(['y = x^2', 'y = 2x']));
    fireEvent.click(screen.getAllByLabelText('Show it on the graph')[0]);
    await waitFor(() => expect(legend()).toEqual(['y = 2x']));
    fireEvent.click(screen.getAllByLabelText('Remove this equation')[0]);
    await waitFor(() => expect(last().equations).toEqual([{ text: 'y = 2x', shown: true, colour: 1 }]));
  });

  it('has a box for each letter', async () => {
    const { last } = await open();
    fireEvent.change(screen.getByLabelText('Equation'), { target: { value: 'y = c' } });
    fireEvent.change(await screen.findByLabelText('Value of c'), { target: { value: '-1/2' } });
    await waitFor(() => expect(last().letters).toEqual({ c: '-1/2' }));
  });

  it('sets the ranges by typing and with the arrows', async () => {
    const { last } = await open();
    const low = screen.getByLabelText('Lowest y') as HTMLInputElement;
    const high = screen.getByLabelText('Highest y') as HTMLInputElement;
    expect(low.type).toBe('number');
    type(low, '-5');
    await waitFor(() => expect(screen.getByRole('alert').textContent).toBe('Type both ends'));
    type(high, '5');
    await waitFor(() => expect(last().y).toEqual({ from: '-5', to: '5' }));
    fireEvent.keyDown(high, { key: 'ArrowUp' });
    await waitFor(() => expect(last().y).toEqual({ from: '-5', to: '6' }));
    fireEvent.input(high, { target: { value: '5' } });   // the box's own arrow, clicked: no inputType
    await waitFor(() => expect(last().y).toEqual({ from: '-5', to: '5' }));

    fireEvent.keyDown(screen.getByLabelText('Highest x'), { key: 'ArrowUp' });
    await waitFor(() => expect(last().x).toEqual({ from: '-10', to: '11' }));
    fireEvent.input(high, { target: { value: '' }, inputType: 'deleteContentBackward' });
    await waitFor(() => expect(last().y).toEqual({ from: '-5', to: '' }));
  });

  it('remembers the Dark switch, and says who built it', async () => {
    await open();
    const dark = screen.getByRole('switch', { name: 'Dark' });
    const was = dark.getAttribute('aria-checked') === 'true';
    fireEvent.click(dark);
    expect(document.documentElement.dataset.theme).toBe(was ? 'light' : 'dark');
    expect(window.localStorage.getItem('dvisualiser')).toContain(was ? 'light' : 'dark');
    fireEvent.click(screen.getByText('About DVisualiser'));
    expect(screen.getByRole('dialog').textContent).toContain('Built by Image 7 Synthetics');
    expect(screen.getByAltText('Image 7 Synthetics')).toBeTruthy();
  });

  it('adds sine waves together on the Fourier screen, and keeps the equations', async () => {
    const { lastWaves } = await open();
    fireEvent.change(screen.getByLabelText('Equation'), { target: { value: 'y = 2x' } });
    fireEvent.click(screen.getByRole('button', { name: 'Fourier' }));
    await waitFor(() => expect(legend()).toEqual(['sin x', 'Sum of 3']));
    fireEvent.change(screen.getByLabelText('Shape'), { target: { value: 'SAWTOOTH' } });
    expect(await screen.findByText('about SAWTOOTH')).toBeTruthy();
    fireEvent.change(screen.getByLabelText('Sine waves, as a slider'), { target: { value: '4' } });
    expect(await screen.findByText('the formula of 4')).toBeTruthy();
    const box = screen.getByLabelText('Sine waves') as HTMLInputElement;
    expect(box.value).toBe('4');
    fireEvent.change(box, { target: { value: '' } });
    fireEvent.change(box, { target: { value: '99' } });
    await waitFor(() => expect(lastWaves().count).toBe(5));
    fireEvent.click(screen.getByLabelText('Show each sine wave'));
    await waitFor(() => expect(legend()).toEqual(['Sum of 5']));
    fireEvent.click(screen.getByRole('button', { name: 'Equations' }));
    expect(legend()).toEqual(['y = 2x']);
  });

  it('plays the sine waves one at a time, from the first, and stops at the last', async () => {
    const { lastWaves } = await open();
    fireEvent.click(screen.getByRole('button', { name: 'Fourier' }));
    fireEvent.change(await screen.findByLabelText('Sine waves'), { target: { value: '5' } });
    await waitFor(() => expect(lastWaves().count).toBe(5));
    vi.useFakeTimers();
    try {
      fireEvent.click(screen.getByRole('button', { name: 'Play' }));
      expect(lastWaves().count).toBe(1);
      await act(() => vi.advanceTimersByTimeAsync(450));
      expect(lastWaves().count).toBe(2);
      expect(screen.getByRole('button', { name: 'Stop' })).toBeTruthy();
      for (let i = 0; i < 4; i++) {
        await act(() => vi.advanceTimersByTimeAsync(450));
      }
      expect(lastWaves().count).toBe(5);
      expect(screen.getByRole('button', { name: 'Play' })).toBeTruthy();
      fireEvent.click(screen.getByRole('button', { name: 'Play' }));
      fireEvent.click(screen.getByRole('button', { name: 'Equations' }));
      await act(() => vi.advanceTimersByTimeAsync(2000));
      expect(lastWaves().count).toBe(1);
    } finally {
      vi.useRealTimers();
    }
  });

  it('says when its server has stopped', async () => {
    await open(true);
    expect(screen.getByRole('alert').textContent).toContain("isn't answering");
  });
});

describe('the drawing', () => {
  it('has round numbers on its axes, as the desktop does', () => {
    expect(roundStep(20, 10)).toBe(2);
    expect(ticks({ from: -1, to: 1 }, 0.5)).toEqual([-1, -0.5, 0, 0.5, 1]);
    expect([label(0.1 + 0.2, 0.1), label(-20, 10), label(-1e-17, 0.1), label(2_500_000, 500_000), label(5e-7, 5e-7)])
      .toEqual(['0.3', '-20', '0', '2.5e6', '5e-7']);
  });

  it('moves an end to the next round number, from the graph if it is empty', () => {
    const shown = { from: -6, to: 106, step: 10, problem: '' };
    expect(press({ from: '', to: '' }, true, false, shown)).toEqual({ from: '-10', to: '110' });
    expect(press({ from: '3', to: '55' }, false, true, shown)).toEqual({ from: '3', to: '60' });
    expect(press({ from: '0.1', to: '1' }, true, true, { ...shown, step: 0.05 })).toEqual({ from: '0.15', to: '1' });
  });

  it('draws the curves cut off at the edge, with both axes', () => {
    const calls: string[] = [];
    const g = new Proxy({}, {
      get: (_, name) => name === 'measureText' ? (t: string) => ({ width: 7 * t.length })
        : (...given: unknown[]) => { calls.push(`${String(name)} ${given.join(' ')}`); },
      set: () => true,
    }) as CanvasRenderingContext2D;
    const answer = answerTo({ equations: [{ text: 'y = x', shown: true }], letters: {}, x: { from: '', to: '' },
      y: { from: '-1', to: '1' } });
    drawGraph(g, answer, 500, 400, { text: 'black', muted: 'grey', grid: 'silver', paper: 'white', font: '12px sans', dark: false });
    expect(calls).toContain('rect 10 10 480 380');
    expect(calls.some((c) => c.startsWith('clip'))).toBe(true);
    const words = calls.filter((c) => c.startsWith('fillText')).map((c) => c.split(' ')[1]);
    expect(words).toEqual(expect.arrayContaining(['x', 'y', '-10', '10', '0.5']));
    calls.length = 0;
    drawGraph(g, answer, 30, 30, { text: '', muted: '', grid: '', paper: '', font: '', dark: true });
    expect(calls).toHaveLength(1);
  });
});

describe('the help', () => {
  it('opens with F1, its button and the bar, and leaves the equations', async () => {
    await open();
    fireEvent.change(screen.getAllByRole('textbox', { name: 'Equation' })[0], { target: { value: 'y = 7x' } });
    expect(fireEvent.keyDown(window, { key: 'F1' })).toBe(false);   // so the browser's own help stays shut
    const help = await screen.findByRole('dialog', { name: 'DVisualiser Help' });
    fireEvent.click(await screen.findByRole('button', { name: 'More in the User Guide' }));
    expect(screen.getByRole('heading', { name: 'More about starting' })).toBeTruthy();
    fireEvent.keyDown(help, { key: 'Escape' });
    expect(screen.queryByRole('dialog')).toBeNull();
    fireEvent.click(screen.getByRole('button', { name: 'Help' }));
    fireEvent.click(await screen.findByRole('button', { name: 'Close' }));
    fireEvent.click(screen.getByRole('button', { name: 'Admin' }));
    const items = within(screen.getByRole('group', { name: 'Admin' }));
    fireEvent.click(items.getByRole('button', { name: 'DVisualiser Help' }));
    fireEvent.keyDown(await screen.findByRole('dialog', { name: 'DVisualiser Help' }), { key: 'Escape' });
    fireEvent.click(items.getByRole('button', { name: 'About DVisualiser' }));
    expect(screen.getByRole('dialog', { name: 'About DVisualiser' })).toBeTruthy();
    expect(screen.getAllByRole<HTMLInputElement>('textbox', { name: 'Equation' })[0].value).toBe('y = 7x');
  });
});

describe('the export', () => {
  it('downloads the App Deck from the Admin group, and leaves the screen', async () => {
    const { api } = await open();
    const saved: string[] = [];
    const click = vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(function (this: HTMLAnchorElement) {
      saved.push(this.download);
    });
    URL.createObjectURL = vi.fn(() => 'blob:zip');
    fireEvent.click(await screen.findByRole('button', { name: 'Admin' }));
    const items = within(screen.getByRole('group', { name: 'Admin' }));
    fireEvent.click(items.getByRole('button', { name: 'Export DVisualiser' }));
    const box = await screen.findByRole('dialog', { name: 'Export DVisualiser' });
    expect((await screen.findByRole<HTMLInputElement>('radio', { name: /Condensed Web Zip/ })).checked).toBe(true);
    expect(screen.getByRole<HTMLInputElement>('radio', { name: /Native.*Not here/ }).disabled).toBe(true);
    expect(box.contains(document.activeElement)).toBe(true);
    fireEvent.click(within(box).getByRole('button', { name: 'Export' }));
    expect(await screen.findByText(/^dvisualiser-web.zip is ready/)).toBeTruthy();
    expect(api.export).toHaveBeenCalledWith('WEB');
    expect(saved).toEqual(['dvisualiser-web.zip']);
    await waitFor(() => expect(document.activeElement?.textContent).toBe('Close'));
    fireEvent.keyDown(document.activeElement!, { key: 'Escape' });
    expect(screen.queryByRole('dialog')).toBeNull();
    expect(screen.getAllByRole('textbox', { name: 'Equation' })).toBeTruthy();
    click.mockRestore();
  });
});
