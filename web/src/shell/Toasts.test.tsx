import { act, fireEvent, render, screen } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { ToastProvider, useToast, type ToastOptions } from './Toasts';

/** A button that shows the given toast. */
function Show({ options }: { options: ToastOptions }) {
  const toast = useToast();
  return <button type="button" onClick={() => toast.show(options)}>show</button>;
}

function show(options: ToastOptions) {
  render(<ToastProvider><Show options={options} /></ToastProvider>);
  fireEvent.click(screen.getByRole('button', { name: 'show' }));
}

describe('toasts', () => {
  beforeEach(() => {
    vi.useFakeTimers();
  });

  afterEach(() => {
    vi.useRealTimers();
  });

  it('come in four kinds, each with its own colour', () => {
    function All() {
      const toast = useToast();
      return <button type="button" onClick={() => { toast.info('i'); toast.success('s'); toast.warning('w'); toast.error('e'); }}>all</button>;
    }
    render(<ToastProvider><All /></ToastProvider>);
    fireEvent.click(screen.getByRole('button', { name: 'all' }));
    expect(screen.getAllByTestId('toast').map((t) => t.className))
      .toEqual(['toast toast-type-info', 'toast toast-type-success', 'toast toast-type-warning', 'toast toast-type-error']);
  });

  it('fade after four seconds, but not while the mouse is over them', () => {
    show({ type: 'success', title: 'Saved', message: 'Your changes have been saved.' });
    const toast = screen.getByTestId('toast');
    expect(toast.textContent).toContain('Saved');
    act(() => vi.advanceTimersByTime(3000));
    fireEvent.mouseEnter(toast);
    act(() => vi.advanceTimersByTime(10_000));
    expect(screen.queryByTestId('toast')).not.toBeNull();
    fireEvent.mouseLeave(toast);
    act(() => vi.advanceTimersByTime(1100));   // the second it had left
    expect(screen.queryByTestId('toast')).toBeNull();
  });

  it('stay until closed if asked, and close when clicked', () => {
    show({ type: 'error', message: 'Not responding.', duration: null });
    act(() => vi.advanceTimersByTime(60_000));
    fireEvent.click(screen.getByTestId('toast'));
    expect(screen.queryByTestId('toast')).toBeNull();
  });

  it('run their action and close', () => {
    const undo = vi.fn();
    show({ message: 'Deleted 3 calls', action: { label: 'Undo', run: undo } });
    fireEvent.click(screen.getByRole('button', { name: 'Undo' }));
    expect(undo).toHaveBeenCalledOnce();
    expect(screen.queryByTestId('toast')).toBeNull();
  });
});
