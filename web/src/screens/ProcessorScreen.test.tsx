// How a Processor Works' web screen: the choices, the steps, each choice keeping its place, and the background.

import { fireEvent, render, screen } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { ProcessorScreen } from './ProcessorScreen';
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

describe('How a Processor Works', () => {
  it('shows the choices, the picture and the first step, with plain labels', () => {
    render(<ProcessorScreen {...props} />);
    expect(screen.getByRole('button', { name: 'Whole program', pressed: true })).toBeTruthy();
    expect(screen.getAllByRole('button', { pressed: false }).map((b) => b.textContent))
      .toEqual(['Load', 'Add', 'Subtract', 'Store', 'Stop']);
    expect(heading()).toBe('Step 1 of 28: Ready, the instruction at address 0');
    expect(screen.getByRole('img').getAttribute('aria-label')).toContain('Instruction register: Empty.');
    expect(screen.getByRole('button', { name: 'Back' })).toHaveProperty('disabled', true);
  });

  it('steps with Back, Next and Start again, saying what happened', () => {
    render(<ProcessorScreen {...props} />);
    click('Next');
    expect(heading()).toBe('Step 2 of 28: Fetch, the instruction at address 0');
    expect(screen.getByText(/^Fetch: the program counter holds 0/)).toBeTruthy();
    click('Next');
    click('Next');
    expect(screen.getByText('Execute: the processor reads 6 from address 8 and puts it in register A.')).toBeTruthy();
    click('Back');
    expect(heading()).toBe('Step 3 of 28: Decode, the instruction at address 0');
    click('Start again');
    expect(heading()).toBe('Step 1 of 28: Ready, the instruction at address 0');
  });

  it('starts one instruction where the program reaches it, and keeps each choice’s step', () => {
    render(<ProcessorScreen {...props} />);
    click('Next');
    click('Next');
    click('Add');
    expect(heading()).toBe('Step 1 of 5: Ready, the instruction at address 1');
    expect(screen.getByRole('img').getAttribute('aria-label')).toContain('Register A: 6.');
    click('Next');
    click('Next');
    click('Next');
    expect(screen.getByRole('img').getAttribute('aria-label')).toContain('Arithmetic unit: 6 + 4 = 10.');
    click('Whole program');
    expect(heading()).toBe('Step 3 of 28: Decode, the instruction at address 0');
    click('Stop');
    click('Next');
    click('Next');
    click('Next');
    expect(screen.getByRole('button', { name: 'Next' })).toHaveProperty('disabled', true);
    expect(screen.getByText(/^Execute: the processor stops/)).toBeTruthy();
  });

  it('opens How it works, following where you are, and closes it', () => {
    render(<ProcessorScreen {...props} />);
    click('Store');
    click('How it works');
    const dialog = screen.getByRole('dialog');
    expect(dialog.textContent).toContain('Fetch, decode, execute');
    expect(dialog.textContent).toContain('millions or billions of times a second');
    expect(dialog.textContent).toContain("You're stepping through one store instruction, at step 1 of 5");
    fireEvent.click(screen.getByRole('button', { name: 'Close' }));
    expect(screen.queryByRole('dialog')).toBeNull();
  });
});
