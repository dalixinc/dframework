// Spring and Spring Boot's web screen: the parts, the steps, each part keeping its place, and the background.

import { fireEvent, render, screen } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { SpringScreen } from './SpringScreen';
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
  // jsdom has no canvas: the picture draws nothing, and everything else is tested.
  vi.spyOn(HTMLCanvasElement.prototype, 'getContext').mockReturnValue(null);
});
afterEach(() => vi.restoreAllMocks());

const heading = () => screen.getByText(/^Step \d+ of \d+:/).textContent;
const click = (name: string) => fireEvent.click(screen.getByRole('button', { name }));

describe('Spring and Spring Boot', () => {
  it('shows the four parts, the picture and the first step, with plain labels', () => {
    render(<SpringScreen {...props} />);
    expect(screen.getAllByRole('button', { pressed: false }).map((b) => b.textContent))
      .toEqual(['2. Spring Boot', '3. Data Flow: stream', '4. Data Flow: task']);
    expect(screen.getByRole('button', { name: '1. Spring', pressed: true })).toBeTruthy();
    expect(heading()).toBe('Step 1 of 10: The application context starts');
    expect(screen.getByRole('img').getAttribute('aria-label')).toContain('Moving now: bean definitions');
    expect(screen.getByText(/^In code: @Configuration/)).toBeTruthy();
    expect(screen.getByRole('button', { name: 'Back' })).toHaveProperty('disabled', true);
  });

  it('steps with Back, Next and Start again', () => {
    render(<SpringScreen {...props} />);
    click('Next');
    click('Next');
    click('Next');
    expect(heading()).toBe('Step 4 of 10: A request arrives');
    expect(screen.getByText(/DispatcherServlet receives every web request first/)).toBeTruthy();
    click('Back');
    expect(heading()).toBe('Step 3 of 10: Dependency injection');
    click('Start again');
    expect(heading()).toBe('Step 1 of 10: The application context starts');
  });

  it('keeps each part’s step when moving between them', () => {
    render(<SpringScreen {...props} />);
    click('Next');
    click('Next');
    click('3. Data Flow: stream');
    expect(heading()).toBe('Step 1 of 10: Register the apps');
    click('Next');
    click('4. Data Flow: task');
    expect(heading()).toBe('Step 1 of 8: Register the task app');
    click('1. Spring');
    expect(heading()).toBe('Step 3 of 10: Dependency injection');
    click('3. Data Flow: stream');
    expect(heading()).toBe('Step 2 of 10: Define the stream');
    expect(screen.getByRole('img').getAttribute('aria-label')).toContain('orders = http | transform | jdbc');
  });

  it('opens How it works, following the part, and closes it', () => {
    render(<SpringScreen {...props} />);
    click('How it works');
    const dialog = screen.getByRole('dialog', { name: 'How Spring, Spring Boot and Data Flow work' });
    expect(dialog.textContent).toContain('What Spring Cloud Data Flow adds');
    expect(dialog.textContent).toContain("1. The application context starts (you're here)");
    fireEvent.click(screen.getByRole('button', { name: 'Close' }));
    expect(screen.queryByRole('dialog')).toBeNull();
  });
});
