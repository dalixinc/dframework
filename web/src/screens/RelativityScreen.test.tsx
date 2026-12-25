// Special Relativity's web screen: the speed, its numbers and the background.

import { fireEvent, render, screen, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { RelativityScreen } from './RelativityScreen';
import type { ScreenProps } from './screen';
import { loadPrefs } from '../core/prefs';
import { NO_ICONS } from '../core/icons';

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

describe('Special Relativity', () => {
  it('shows the speed, its numbers and the four pictures, with plain labels', () => {
    render(<RelativityScreen {...props} />);
    expect(screen.getByLabelText('Speed, as a fraction of the speed of light:')).toHaveProperty('value', '0.8');
    expect(screen.getByText('Lorentz factor: 1.6667')).toBeTruthy();
    expect(screen.getByText('0.8 of the speed of light: 239,833,966 metres a second')).toBeTruthy();
    expect(screen.getAllByRole('img').map((i) => i.getAttribute('aria-label'))).toEqual([
      'Length: At rest and Moving', 'Time: Clock at rest and Moving clock',
      'Length compared with the length at rest', "Moving clock's time compared with the time at rest"]);
    expect(screen.getByRole('button', { name: 'Restart the clocks' })).toBeTruthy();
  });

  it('follows what is typed, and the slider', () => {
    render(<RelativityScreen {...props} />);
    const field = screen.getByLabelText('Speed, as a fraction of the speed of light:');
    fireEvent.change(field, { target: { value: '99%' } });
    expect(screen.getByText('Lorentz factor: 7.0888')).toBeTruthy();
    expect(screen.getByRole('slider')).toHaveProperty('value', '990');
    fireEvent.change(screen.getByRole('slider'), { target: { value: '600' } });
    expect(field).toHaveProperty('value', '0.6');
    expect(screen.getByText('Lorentz factor: 1.2500')).toBeTruthy();
  });

  it('says why a speed is wrong, and keeps the last speed', () => {
    render(<RelativityScreen {...props} />);
    const field = screen.getByLabelText('Speed, as a fraction of the speed of light:');
    fireEvent.change(field, { target: { value: '1' } });
    expect(screen.getByRole('alert').textContent).toMatch(/^Nothing with mass reaches the speed of light/);
    expect(field.getAttribute('aria-invalid')).toBe('true');
    expect(screen.getByText('Lorentz factor: 1.6667')).toBeTruthy();
  });

  it('opens How it works at the speed chosen, and closes it again', () => {
    render(<RelativityScreen {...props} />);
    fireEvent.click(screen.getByRole('button', { name: 'How it works' }));
    const dialog = screen.getByRole('dialog', { name: 'How special relativity works' });
    for (const words of ['What special relativity says', 'The Lorentz factor', 'γ = 1 ÷ √(1 − v² ÷ c²)',
      'time on the moving clock = time at rest ÷ γ', 'length moving = length at rest ÷ γ', 'At the speed you chose',
      'γ = 1 ÷ 0.6 = 1.6667']) {
      expect(within(dialog).getByText(words)).toBeTruthy();
    }
    expect(within(dialog).getByText(/^c is the speed of light/)).toBeTruthy();
    fireEvent.click(within(dialog).getByRole('button', { name: 'Close' }));
    expect(screen.queryByRole('dialog')).toBeNull();

    fireEvent.change(screen.getByLabelText('Speed, as a fraction of the speed of light:'), { target: { value: '0.6' } });
    fireEvent.click(screen.getByRole('button', { name: 'How it works' }));
    expect(within(screen.getByRole('dialog')).getByText('γ = 1 ÷ 0.8 = 1.2500')).toBeTruthy();
    fireEvent.keyDown(window, { key: 'Escape' });
    expect(screen.queryByRole('dialog')).toBeNull();
  });
});
