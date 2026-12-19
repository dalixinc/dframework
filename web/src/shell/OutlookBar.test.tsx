import { fireEvent, render, screen } from '@testing-library/react';
import { useState } from 'react';
import { describe, expect, it } from 'vitest';
import { OutlookBar } from './OutlookBar';
import type { BarGroup } from './bar';

const GROUPS: BarGroup[] = [
  { title: 'Showcase', items: [{ id: 'welcome', title: 'Welcome', iconId: 'dframework' }, { id: 'toasts', title: 'Toasts', iconId: 'toasts' }] },
  { title: 'Tracker', items: [{ id: 'calls', title: 'My Calls', iconId: 'my-calls' }] },
  { title: 'Admin', items: [{ id: 'users', title: 'Users', iconId: 'users', colour: 'ruby' }] },
];

/** A bar that keeps its own state, as the app does. */
function Bar() {
  const [open, setOpen] = useState('Showcase');
  const [selected, setSelected] = useState<string | null>('welcome');
  return (
    <OutlookBar groups={GROUPS} openGroup={open} selected={selected} onOpenGroup={setOpen}
      onSelect={(item) => setSelected(item.id)} iconUrl={(item) => `${item.iconId}-${item.colour ?? 'default'}.svg`} iconSize={48} />
  );
}

/** The bar's buttons from top to bottom: headers as [Title], items as their captions. */
function order(): string[] {
  return screen.getAllByRole('button').map((b) => (b.classList.contains('bar-header') ? `[${b.textContent}]` : b.textContent ?? ''));
}

describe('OutlookBar', () => {
  it("shows the open group's items, with the later headers below them", () => {
    render(<Bar />);
    expect(order()).toEqual(['[Showcase]', 'Welcome', 'Toasts', '[Tracker]', '[Admin]']);
  });

  it('opens another group, moving the headers after it to the bottom', () => {
    render(<Bar />);
    fireEvent.click(screen.getByRole('button', { name: 'Tracker' }));
    expect(order()).toEqual(['[Showcase]', '[Tracker]', 'My Calls', '[Admin]']);
    expect(screen.getByRole('button', { name: 'Tracker' }).getAttribute('aria-expanded')).toBe('true');
    fireEvent.click(screen.getByRole('button', { name: 'Admin' }));
    expect(order()).toEqual(['[Showcase]', '[Tracker]', '[Admin]', 'Users']);
  });

  it('marks the chosen item, and draws icons in their colours', () => {
    render(<Bar />);
    expect(screen.getByRole('button', { name: 'Welcome' }).getAttribute('aria-current')).toBe('page');
    fireEvent.click(screen.getByRole('button', { name: 'Toasts' }));
    expect(screen.getByRole('button', { name: 'Toasts' }).getAttribute('aria-current')).toBe('page');
    expect(screen.getByRole('button', { name: 'Welcome' }).getAttribute('aria-current')).toBeNull();
    fireEvent.click(screen.getByRole('button', { name: 'Admin' }));
    expect(screen.getByRole('button', { name: 'Users' }).querySelector('img')?.getAttribute('src')).toBe('users-ruby.svg');
  });

  it('moves between items with the arrow keys', () => {
    render(<Bar />);
    const welcome = screen.getByRole('button', { name: 'Welcome' });
    welcome.focus();
    fireEvent.keyDown(welcome, { key: 'ArrowDown' });
    expect(document.activeElement).toBe(screen.getByRole('button', { name: 'Toasts' }));
    fireEvent.keyDown(document.activeElement!, { key: 'ArrowDown' });   // the last stays put
    expect(document.activeElement).toBe(screen.getByRole('button', { name: 'Toasts' }));
    fireEvent.keyDown(document.activeElement!, { key: 'ArrowUp' });
    expect(document.activeElement).toBe(welcome);
  });
});
