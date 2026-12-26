// General Relativity's web screen: the four parts, each keeping its place, the choices, problems typed, and the
// background.

import { fireEvent, render, screen } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { GravityScreen } from './GravityScreen';
import type { ScreenProps } from './screen';
import { loadPrefs } from '../core/prefs';
import { NO_ICONS } from '../core/icons';
import { TEXT } from '../cartridges/gravity/gravity';

const props: ScreenProps = {
  prefs: loadPrefs(undefined),
  setPrefs: () => {},
  catalogue: NO_ICONS,
  icons: { large: () => '', small: () => '', set: 'spectrum', dark: false },
};

beforeEach(() => {
  // jsdom has no canvas: the pictures draw nothing, and everything else is tested.
  vi.spyOn(HTMLCanvasElement.prototype, 'getContext').mockReturnValue(null);
});
afterEach(() => vi.restoreAllMocks());

const click = (name: string) => fireEvent.click(screen.getByRole('button', { name }));
const numbers = () => document.querySelector('.gravity-words strong')!.textContent;

describe('General Relativity', () => {
  it('shows the four parts, starting with the lift, with plain labels', () => {
    render(<GravityScreen {...props} />);
    expect(screen.getByRole('group', { name: TEXT.PARTS_LABEL }).querySelectorAll('button[aria-pressed]').length).toBe(4);
    expect(screen.getByRole('button', { name: '1. Equivalence principle', pressed: true })).toBeTruthy();
    expect(screen.getByRole('button', { name: TEXT.ON_EARTH, pressed: true })).toBeTruthy();
    expect(numbers()).toContain('0.55 seconds');
    expect(screen.getAllByRole('img')).toHaveLength(2);
    expect(screen.getByText(TEXT.EQUIVALENCE_NOTE)).toBeTruthy();
  });

  it('switches the lift between Earth and the rocket', () => {
    render(<GravityScreen {...props} />);
    click(TEXT.IN_ROCKET);
    expect(screen.getByRole('button', { name: TEXT.IN_ROCKET, pressed: true })).toBeTruthy();
    expect(screen.getByText(/the rocket speeds the lift up/)).toBeTruthy();
  });

  it('keeps each part’s place when moving between them', () => {
    render(<GravityScreen {...props} />);
    click(TEXT.IN_ROCKET);
    click('2. Curved spacetime');
    fireEvent.change(screen.getByLabelText(`${TEXT.MASS_LABEL}:`), { target: { value: 'SUN' } });
    expect(numbers()).toMatch(/^The Sun: /);
    click('3. Light bending');
    fireEvent.change(screen.getByLabelText(`${TEXT.CLOSEST_LABEL}:`), { target: { value: '2.5' } });
    expect(numbers()).toContain('0.70 seconds of arc');
    click('4. Time dilation');
    expect(numbers()).toContain('45.7 microseconds a day');
    click('1. Equivalence principle');
    expect(screen.getByRole('button', { name: TEXT.IN_ROCKET, pressed: true })).toBeTruthy();
    click('2. Curved spacetime');
    expect(numbers()).toMatch(/^The Sun: /);
    click('3. Light bending');
    expect((screen.getByLabelText(`${TEXT.CLOSEST_LABEL}:`) as HTMLInputElement).value).toBe('2.5');
    expect(numbers()).toContain('0.70 seconds of arc');
  });

  it('sets the starlight to the Sun’s edge and the clock to satellite navigation’s height', () => {
    render(<GravityScreen {...props} />);
    click('3. Light bending');
    fireEvent.change(screen.getByRole('slider', { name: TEXT.CLOSEST_LABEL }), { target: { value: '500' } });
    expect(numbers()).toContain('5.00 Sun radii');
    click(TEXT.TO_EDGE);
    expect(numbers()).toContain('1.75 seconds of arc');
    click('4. Time dilation');
    fireEvent.change(screen.getByLabelText(`${TEXT.HEIGHT_LABEL}:`), { target: { value: '400' } });
    expect(numbers()).toMatch(/^At 400 kilometres up/);
    click(TEXT.TO_SATNAV);
    expect((screen.getByLabelText(`${TEXT.HEIGHT_LABEL}:`) as HTMLInputElement).value).toBe('20,200');
  });

  it('says what’s wrong with what’s typed, in its own part, and keeps the pictures', () => {
    render(<GravityScreen {...props} />);
    click('3. Light bending');
    fireEvent.change(screen.getByLabelText(`${TEXT.CLOSEST_LABEL}:`), { target: { value: '0.5' } });
    expect(screen.getByRole('alert').textContent).toBe(TEXT.TOO_CLOSE);
    expect(numbers()).toContain('1.75 seconds of arc');
    click('4. Time dilation');
    expect(screen.queryByRole('alert')).toBeNull();
    click('3. Light bending');
    expect(screen.getByRole('alert').textContent).toBe(TEXT.TOO_CLOSE);
  });

  it('opens How it works at the part shown, and closes it', () => {
    render(<GravityScreen {...props} />);
    click('3. Light bending');
    click(TEXT.BACKGROUND_BUTTON);
    const dialog = screen.getByRole('dialog', { name: TEXT.BACKGROUND_TITLE });
    expect(dialog.textContent).toContain('Where you are: light bending');
    expect(dialog.textContent).toContain('1919');
    click('Close');
    expect(screen.queryByRole('dialog')).toBeNull();
  });
});
