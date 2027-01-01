// Sets and Numbers' web screen: the parts keeping their place, the ideas, the exercises, and the keys.

import { fireEvent, render, screen } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { NO_ICONS } from '../core/icons';
import { loadPrefs } from '../core/prefs';
import { SetsScreen } from './SetsScreen';
import type { ScreenProps } from './screen';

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
const beside = () => document.querySelector('.lesson-read')!.textContent;
const picture = () => screen.getByRole('group', { name: /Drag/ });

describe('Sets and Numbers', () => {
  it('goes through the ideas, and keeps each part\'s place', () => {
    render(<SetsScreen {...props} />);
    expect(screen.getByText('A set is a collection of things')).toBeTruthy();
    expect(screen.getByRole('button', { name: '‹ Back' })).toHaveProperty('disabled', true);
    click('Next ›');
    expect(screen.getByText('In, or not in')).toBeTruthy();
    fireEvent.keyDown(picture(), { key: ' ' });
    expect(beside()).toContain('plum ∈ A');
    click('2. Venn diagrams');
    click('A ∪ B');
    expect(screen.getByRole('button', { name: 'A ∪ B', pressed: true })).toBeTruthy();
    expect(beside()).toContain('In it: Ana, Ben, Cleo, Dan, Femi');
    click('1. What is a set?');
    expect(beside()).toContain('plum ∈ A');
    click('Reset');
    expect(screen.getByText('A set is a collection of things')).toBeTruthy();
    expect(beside()).toContain('A = {apple, pear}');
  });

  it('gives a hint and then the reason for a wrong number', () => {
    render(<SetsScreen {...props} />);
    click('Challenge');
    const answer = screen.getByLabelText(/Your answer/);
    fireEvent.change(answer, { target: { value: '7' } });
    fireEvent.submit(answer);
    expect(screen.getByText(/^Not yet\./)).toBeTruthy();
    fireEvent.submit(answer);
    expect(screen.getByText(/^7 leaves one out/)).toBeTruthy();
    fireEvent.change(answer, { target: { value: '8' } });
    fireEvent.submit(answer);
    expect(screen.getByText(/^That's right/)).toBeTruthy();
  });

  it('colours and moves people with the keys', () => {
    render(<SetsScreen {...props} />);
    click('2. Venn diagrams');
    fireEvent.keyDown(picture(), { key: 'ArrowDown' });
    fireEvent.keyDown(picture(), { key: 'ArrowDown' });
    fireEvent.keyDown(picture(), { key: 'Enter' });
    expect(beside()).toContain('A ∖ B');
    fireEvent.keyDown(picture(), { key: 'ArrowRight' });
    fireEvent.keyDown(picture(), { key: ' ' });
    expect(beside()).toContain('Ben likes tea, but not coffee.');
  });

  it('opens How it works', () => {
    render(<SetsScreen {...props} />);
    click('How it works');
    expect(screen.getByRole('dialog', { name: 'How sets and numbers work' })).toBeTruthy();
  });
});
