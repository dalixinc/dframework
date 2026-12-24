import { useState } from 'react';
import { act, fireEvent, render, screen, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { ContextMenu, addContextItems } from './ContextMenu';
import { ToastProvider } from './Toasts';

/** A stand-in for the browser's clipboard, which jsdom doesn't have. */
let clipboard = '';
const writeText = vi.fn(async (text: string) => {
  clipboard = text;
});
const readText = vi.fn(async () => clipboard);

beforeEach(() => {
  clipboard = '';
  writeText.mockClear();
  readText.mockClear();
  Object.defineProperty(navigator, 'clipboard', { configurable: true, value: { writeText, readText } });
});

afterEach(() => {
  Object.defineProperty(navigator, 'clipboard', { configurable: true, value: undefined });
});

/** A text box the page owns, as a screen's would be. */
function Controlled() {
  const [value, setValue] = useState('hello world');
  return <input aria-label="Name" value={value} onChange={(e) => setValue(e.target.value)} />;
}

function page(onPalette = vi.fn(), onAbout: (() => void) | null = vi.fn()) {
  render(
    <ToastProvider>
      <Controlled />
      <input aria-label="Read only" readOnly defaultValue="read only text" />
      <p data-testid="text">Some text on the page</p>
      <ContextMenu onPalette={onPalette} onAbout={onAbout ?? undefined} />
    </ToastProvider>,
  );
  return { onPalette, onAbout };
}

function items(): string[] {
  return within(screen.getByRole('menu')).getAllByRole('menuitem').map((b) => b.textContent ?? '');
}

function item(name: string): HTMLButtonElement {
  return within(screen.getByRole('menu')).getByRole('menuitem', { name }) as HTMLButtonElement;
}

/** The items run once the menu has closed, and the clipboard answers later still. */
async function settle() {
  await act(async () => {
    await new Promise((resolve) => setTimeout(resolve, 5));
  });
}

describe('ContextMenu', () => {
  it('has Copy, Cut, Paste, then Command palette and About, and says how to get the browser menu', () => {
    page();
    fireEvent.contextMenu(screen.getByTestId('text'));
    expect(items()).toEqual(['Copy', 'Cut', 'Paste', 'Select all', 'Command palette', 'About DFramework']);
    expect(screen.getByRole('menu').textContent).toContain("Shift+right-click for the browser's menu");
  });

  it("replaces the browser's menu, so there is one, except with Shift held", () => {
    page();
    const opened = fireEvent.contextMenu(screen.getByTestId('text'));
    expect(opened).toBe(false);   // the browser's menu was prevented
    expect(screen.getAllByRole('menu')).toHaveLength(1);
    fireEvent.keyDown(window, { key: 'Escape' });
    expect(screen.queryByRole('menu')).toBeNull();

    const browsers = fireEvent.contextMenu(screen.getByTestId('text'), { shiftKey: true });
    expect(browsers).toBe(true);
    expect(screen.queryByRole('menu')).toBeNull();
  });

  it('cuts, copies and pastes in a text box the page owns', async () => {
    page();
    const name = screen.getByLabelText('Name') as HTMLInputElement;
    name.setSelectionRange(0, 5);   // "hello"
    fireEvent.contextMenu(name);
    expect(item('Copy').disabled).toBe(false);
    expect(item('Cut').disabled).toBe(false);
    expect(item('Paste').disabled).toBe(false);
    fireEvent.click(item('Cut'));
    await settle();
    expect(writeText).toHaveBeenCalledWith('hello');
    expect(name.value).toBe(' world');
    expect(screen.queryByRole('menu')).toBeNull();

    name.setSelectionRange(name.value.length, name.value.length);
    fireEvent.contextMenu(name);
    fireEvent.click(item('Paste'));
    await settle();
    expect(name.value).toBe(' worldhello');

    name.setSelectionRange(1, 6);   // "world"
    fireEvent.contextMenu(name);
    fireEvent.click(item('Copy'));
    await settle();
    expect(clipboard).toBe('world');
    expect(name.value).toBe(' worldhello');
  });

  it("offers Cut and Paste only where the text can be edited", () => {
    page();
    const readOnly = screen.getByLabelText('Read only') as HTMLInputElement;
    readOnly.setSelectionRange(0, 4);
    fireEvent.contextMenu(readOnly);
    expect(item('Copy').disabled).toBe(false);
    expect(item('Cut').disabled).toBe(true);
    expect(item('Paste').disabled).toBe(true);
    fireEvent.keyDown(window, { key: 'Escape' });

    fireEvent.contextMenu(screen.getByTestId('text'));   // nothing selected on the page
    for (const name of ['Copy', 'Cut', 'Paste', 'Select all']) {
      expect(item(name).disabled).toBe(true);
    }
  });

  it("says to press Ctrl+V when the browser won't let the menu paste", async () => {
    readText.mockRejectedValueOnce(new Error('not allowed'));
    page();
    fireEvent.contextMenu(screen.getByLabelText('Name'));
    fireEvent.click(item('Paste'));
    await settle();
    expect(screen.getByText("The browser didn't let the menu paste. Press Ctrl+V instead.")).toBeTruthy();
    expect((screen.getByLabelText('Name') as HTMLInputElement).value).toBe('hello world');
  });

  it('opens the command palette and About', async () => {
    const { onPalette, onAbout } = page();
    fireEvent.contextMenu(screen.getByTestId('text'));
    fireEvent.click(item('Command palette'));
    await settle();
    expect(onPalette).toHaveBeenCalledOnce();
    fireEvent.contextMenu(screen.getByTestId('text'));
    fireEvent.click(item('About DFramework'));
    await settle();
    expect(onAbout!).toHaveBeenCalledOnce();
  });

  it('shows About disabled where there is no About box', () => {
    page(vi.fn(), null);
    fireEvent.contextMenu(screen.getByTestId('text'));
    expect(item('About DFramework').disabled).toBe(true);
  });

  it("adds a screen's own items for the place under the pointer, nearest first", () => {
    page();
    const text = screen.getByTestId('text');
    const takeBack = addContextItems(text, (target) => [{ label: `About ${target.textContent}`, run: vi.fn() }]);
    const takeBackPage = addContextItems(document.body, () => [{ label: 'Page item', run: vi.fn() }]);
    addContextItems(screen.getByLabelText('Name'), () => []);   // adds nothing, and no empty group

    fireEvent.contextMenu(text);
    expect(items()).toEqual(['Copy', 'Cut', 'Paste', 'Select all', 'About Some text on the page', 'Page item',
      'Command palette', 'About DFramework']);
    expect(screen.getAllByRole('group')).toHaveLength(4);
    fireEvent.keyDown(window, { key: 'Escape' });

    takeBack();
    fireEvent.contextMenu(screen.getByLabelText('Name'));
    expect(items()).toEqual(['Copy', 'Cut', 'Paste', 'Select all', 'Page item', 'Command palette', 'About DFramework']);
    takeBackPage();   // the page's body outlives the test
  });

  it('moves between items with the arrow keys, and closes on Escape', () => {
    page();
    fireEvent.contextMenu(screen.getByTestId('text'));
    // Copy, Cut, Paste and Select all are off here, so the first item ready is Command palette.
    expect(document.activeElement?.textContent).toBe('Command palette');
    fireEvent.keyDown(screen.getByRole('menu'), { key: 'ArrowDown' });
    expect(document.activeElement?.textContent).toBe('About DFramework');
    fireEvent.keyDown(screen.getByRole('menu'), { key: 'ArrowDown' });
    expect(document.activeElement?.textContent).toBe('Command palette');
    fireEvent.keyDown(window, { key: 'Escape' });
    expect(screen.queryByRole('menu')).toBeNull();
  });
});
