// Adding to Towers' web screen, and going from one lesson to another.

import { fireEvent, render, screen } from '@testing-library/react';
import { useState } from 'react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { NO_ICONS } from '../core/icons';
import { useLessons } from '../core/lessons';
import { loadPrefs } from '../core/prefs';
import { SetsScreen } from './SetsScreen';
import { TowersScreen } from './TowersScreen';
import type { ScreenProps } from './screen';

const props: ScreenProps = {
  prefs: loadPrefs(undefined),
  setPrefs: () => {},
  catalogue: NO_ICONS,
  icons: { large: () => '', small: () => '', set: 'spectrum', dark: false },
};
const both = (lesson: string) => (lesson === 'com.dframework.sets' ? 'sets' : lesson === 'com.dframework.towers' ? 'towers' : undefined);

/** Both lessons, one shown at a time, as the app shows them. */
function App() {
  const [shown, setShown] = useState('towers');
  const lessons = useLessons(both, setShown);
  return shown === 'towers' ? <TowersScreen {...props} lessons={lessons} /> : <SetsScreen {...props} lessons={lessons} />;
}

beforeEach(() => {
  // jsdom has no canvas: the pictures draw nothing, and everything else is tested.
  vi.spyOn(HTMLCanvasElement.prototype, 'getContext').mockReturnValue(null);
});
afterEach(() => vi.restoreAllMocks());

const click = (name: string | RegExp) => fireEvent.click(screen.getByRole('button', { name }));
const beside = () => document.querySelector('.lesson-read')!.textContent;

describe('Adding to Towers', () => {
  it('steps, cuts and turns with its buttons', () => {
    render(<TowersScreen {...props} />);
    expect(beside()).toContain('3 + 2 = 5');
    click('2. Multiplying');
    expect(beside()).toContain('3 × 4 = 12');
    click('Turn it round');
    expect(beside()).toContain('4 × 3 = 12');
    click('3. Beyond counting');
    expect(beside()).toContain('1/2 × 1/3 = 1/6');
    expect(screen.queryByRole('button', { name: 'Same idea elsewhere' })).toBeNull();
  });

  it('goes to the same idea in another lesson and back, and each keeps its place', () => {
    render(<App />);
    click('2. Multiplying');
    click('Turn it round');
    click('Same idea elsewhere');
    expect(screen.getByRole('dialog', { name: 'Same idea elsewhere' })).toBeTruthy();
    click('Sets and Numbers: part 2, Venn diagrams');
    expect(screen.getByRole('button', { name: '2. Venn diagrams', pressed: true })).toBeTruthy();
    expect(screen.queryByRole('dialog')).toBeNull();
    click('A ∪ B');
    click('Same idea elsewhere');
    click('Adding to Towers: part 1, Adding');
    expect(screen.getByRole('button', { name: '1. Adding', pressed: true })).toBeTruthy();
    click('2. Multiplying');
    expect(beside()).toContain('4 × 3 = 12');
    click('Same idea elsewhere');
    click('Sets and Numbers: part 2, Venn diagrams');
    expect(screen.getByRole('button', { name: 'A ∪ B', pressed: true })).toBeTruthy();
  });

  it('marks where they are, and closes with Escape', () => {
    render(<App />);
    click('Same idea elsewhere');
    expect(screen.getByRole('button', { name: /Adding to Towers: part 1, Adding.+/ })).toHaveProperty('disabled', true);
    fireEvent.keyDown(window, { key: 'Escape' });
    expect(screen.queryByRole('dialog')).toBeNull();
  });
});
