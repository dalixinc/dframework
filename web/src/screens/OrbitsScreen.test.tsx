// Orbits' web screen: the planet, the height, the speed, which path it gives, and the background.

import { fireEvent, render, screen, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { OrbitsScreen } from './OrbitsScreen';
import type { ScreenProps } from './screen';
import { loadPrefs } from '../core/prefs';
import { NO_ICONS } from '../core/icons';

const props: ScreenProps = {
  prefs: loadPrefs(undefined),
  setPrefs: () => {},
  catalogue: NO_ICONS,
  icons: { large: () => '', small: () => '', set: 'spectrum', dark: false },
};

const HEIGHT = 'Height above the surface, in kilometres:';
const SPEED = 'Sideways speed when the engines stop, in kilometres a second:';
const START = '400 kilometres above Earth: circular orbital speed 7.67, escape velocity 10.85 kilometres a second';

beforeEach(() => {
  // jsdom has no canvas: the pictures draw nothing, and everything else is tested.
  vi.spyOn(HTMLCanvasElement.prototype, 'getContext').mockReturnValue(null);
});
afterEach(() => vi.restoreAllMocks());

const sliders = () => screen.getAllByRole('slider');

describe('Orbits', () => {
  it('shows the planet, the height, the speed, both speeds and the two pictures, with plain labels', () => {
    render(<OrbitsScreen {...props} />);
    expect(screen.getByLabelText('Planet:')).toHaveProperty('value', 'EARTH');
    expect(screen.getByLabelText(HEIGHT)).toHaveProperty('value', '400');
    expect(screen.getByLabelText(SPEED)).toHaveProperty('value', '7');
    expect(screen.getByText(START)).toBeTruthy();
    expect(screen.getByText(/below the circular orbital speed\. The ground doesn't curve away/)).toBeTruthy();
    expect(screen.getAllByRole('img')).toHaveLength(2);
    expect(sliders()).toHaveLength(2);
    expect(screen.getByText(/G is the gravitational constant/).textContent).toContain('ignores air resistance');
  });

  it('follows what is typed, the sliders, and the planet', () => {
    render(<OrbitsScreen {...props} />);
    const speed = screen.getByLabelText(SPEED);
    fireEvent.change(speed, { target: { value: '9' } });
    expect(screen.getByText(/the path is an ellipse, higher on the far side/)).toBeTruthy();
    expect(sliders()[1]).toHaveProperty('value', '900');
    fireEvent.change(screen.getByLabelText(HEIGHT), { target: { value: '35,786' } });
    expect(screen.getByText(/^35,786 kilometres above Earth: circular orbital speed 3.07/)).toBeTruthy();
    fireEvent.change(sliders()[0], { target: { value: '100' } });
    expect(screen.getByLabelText(HEIGHT)).toHaveProperty('value', '1,000');
    fireEvent.change(speed, { target: { value: '1.6' } });
    fireEvent.change(screen.getByLabelText('Planet:'), { target: { value: 'MOON' } });
    expect(screen.getByText(/^1,000 kilometres above the Moon/)).toBeTruthy();
    expect(speed).toHaveProperty('value', '1.6');
  });

  it('sets the speed to circular orbital speed, and to escape velocity', () => {
    render(<OrbitsScreen {...props} />);
    fireEvent.click(screen.getByRole('button', { name: 'Set to circular orbital speed' }));
    expect(screen.getByLabelText(SPEED)).toHaveProperty('value', '7.67');
    expect(screen.getByText(/is the circular orbital speed: the path is a circle/)).toBeTruthy();
    fireEvent.click(screen.getByRole('button', { name: 'Set to escape velocity' }));
    expect(screen.getByLabelText(SPEED)).toHaveProperty('value', '10.85');
    expect(screen.getByText(/is escape velocity: the path is a parabola/)).toBeTruthy();
  });

  it('says why a height or speed is wrong, and keeps the last one', () => {
    render(<OrbitsScreen {...props} />);
    const height = screen.getByLabelText(HEIGHT);
    fireEvent.change(height, { target: { value: 'high' } });
    expect(screen.getByRole('alert').textContent).toMatch(/^"high" isn't a height/);
    expect(height.getAttribute('aria-invalid')).toBe('true');
    expect(screen.getByText(START)).toBeTruthy();
    fireEvent.change(height, { target: { value: '400' } });
    fireEvent.change(screen.getByLabelText(SPEED), { target: { value: 'fast' } });
    expect(screen.getByRole('alert').textContent).toMatch(/^"fast" isn't a speed/);
  });

  it('opens How it works for what was chosen, and closes it again', () => {
    render(<OrbitsScreen {...props} />);
    fireEvent.click(screen.getByRole('button', { name: 'How it works' }));
    const dialog = screen.getByRole('dialog', { name: 'How orbits work' });
    for (const words of ['An orbit is falling', 'What circular orbital speed is', 'circular orbital speed = √(G × M ÷ r)',
      'Why a slower rocket falls back', "Why a faster rocket's path is an ellipse",
      'Why escape velocity is about 1.414 times circular orbital speed', 'For the planet, height and speed you chose',
      '= √58,869,081 = 7,673 metres a second']) {
      expect(within(dialog).getByText(words)).toBeTruthy();
    }
    expect(within(dialog).getByText(/^G is the gravitational constant/)).toBeTruthy();
    fireEvent.keyDown(window, { key: 'Escape' });
    expect(screen.queryByRole('dialog')).toBeNull();
  });
});
