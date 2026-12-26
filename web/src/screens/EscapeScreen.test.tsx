// Escape Velocity's web screen: the planet, the speed, the verdict and the background.

import { fireEvent, render, screen, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { EscapeScreen } from './EscapeScreen';
import type { ScreenProps } from './screen';
import { loadPrefs } from '../core/prefs';
import { NO_ICONS } from '../core/icons';

const props: ScreenProps = {
  prefs: loadPrefs(undefined),
  setPrefs: () => {},
  catalogue: NO_ICONS,
  icons: { large: () => '', small: () => '', set: 'spectrum', dark: false },
};

const SPEED = 'Speed when the engines stop, in kilometres a second:';

beforeEach(() => {
  // jsdom has no canvas: the pictures draw nothing, and everything else is tested.
  vi.spyOn(HTMLCanvasElement.prototype, 'getContext').mockReturnValue(null);
});
afterEach(() => vi.restoreAllMocks());

describe('Escape Velocity', () => {
  it('shows the planet, the speed, the verdict and the two pictures, with plain labels', () => {
    render(<EscapeScreen {...props} />);
    expect(screen.getByLabelText('Planet:')).toHaveProperty('value', 'EARTH');
    expect(screen.getByLabelText(SPEED)).toHaveProperty('value', '8');
    expect(screen.getByText('Escape velocity from Earth: 11.19 kilometres a second')).toBeTruthy();
    expect(screen.getByText(/below escape velocity, so gravity brings the rocket back/)).toBeTruthy();
    expect(screen.getAllByRole('img')).toHaveLength(2);
    expect(screen.getByText(/G is the gravitational constant/).textContent).toContain('ignores air resistance');
  });

  it('follows what is typed, the slider, and the planet', () => {
    render(<EscapeScreen {...props} />);
    const field = screen.getByLabelText(SPEED);
    fireEvent.change(field, { target: { value: '3' } });
    expect(screen.getByText(/below escape velocity/)).toBeTruthy();
    expect(screen.getByRole('slider')).toHaveProperty('value', '300');
    fireEvent.change(screen.getByLabelText('Planet:'), { target: { value: 'MOON' } });
    expect(screen.getByText('Escape velocity from the Moon: 2.38 kilometres a second')).toBeTruthy();
    expect(screen.getByText(/above escape velocity: the rocket escapes/)).toBeTruthy();
    expect(field).toHaveProperty('value', '3');
    fireEvent.change(screen.getByRole('slider'), { target: { value: '150' } });
    expect(field).toHaveProperty('value', '1.50');
  });

  it('sets the speed to escape velocity', () => {
    render(<EscapeScreen {...props} />);
    fireEvent.change(screen.getByLabelText('Planet:'), { target: { value: 'MARS' } });
    fireEvent.click(screen.getByRole('button', { name: 'Set to escape velocity' }));
    expect(screen.getByLabelText(SPEED)).toHaveProperty('value', '5.03');
    expect(screen.getByText(/is escape velocity: the rocket just escapes/)).toBeTruthy();
  });

  it('says why a speed is wrong, and keeps the last speed', () => {
    render(<EscapeScreen {...props} />);
    const field = screen.getByLabelText(SPEED);
    fireEvent.change(field, { target: { value: 'fast' } });
    expect(screen.getByRole('alert').textContent).toMatch(/^"fast" isn't a speed/);
    expect(field.getAttribute('aria-invalid')).toBe('true');
    expect(screen.getByText('Escape velocity from Earth: 11.19 kilometres a second')).toBeTruthy();
  });

  it('opens How it works for the planet chosen, and closes it again', () => {
    render(<EscapeScreen {...props} />);
    fireEvent.click(screen.getByRole('button', { name: 'How it works' }));
    const dialog = screen.getByRole('dialog', { name: 'How escape velocity works' });
    for (const words of ['Speed, not engines', 'What escape velocity is', 'escape velocity = √(2 × G × M ÷ r)',
      'Why a slower rocket falls back', "Why it's lower from the Moon", 'For the planet and speed you chose',
      '= √125,130,292 = 11,186 metres a second']) {
      expect(within(dialog).getByText(words)).toBeTruthy();
    }
    expect(within(dialog).getByText(/^G is the gravitational constant/)).toBeTruthy();
    fireEvent.keyDown(window, { key: 'Escape' });
    expect(screen.queryByRole('dialog')).toBeNull();
  });
});
