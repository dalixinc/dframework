import { readFileSync } from 'node:fs';
import { join } from 'node:path';
import { act, fireEvent, render, screen, within } from '@testing-library/react';
import { describe, expect, it, vi } from 'vitest';
import { App, screenFromHash } from './App';
import { ToastProvider } from './shell/Toasts';

/** Erin's manifests, cut down to the icons the app's bar uses. */
const MANIFESTS: Record<string, string> = {
  'icons/jewels.json': JSON.stringify({ icons: ['dframework', 'toasts', 'showcase', 'os-commander'].map((id) => ({ id, label: id, category: 'DFramework' })) }),
  'icons/flat.json': JSON.stringify({ icons: [{ id: 'dframework', label: 'DFramework', group: 'Navigation' }] }),
};

async function renderApp() {
  render(<ToastProvider><App fetchText={async (path) => MANIFESTS[path]} /></ToastProvider>);
  await act(async () => {});   // the manifests arrive
}

function crumbs(): string {
  return screen.getByRole('navigation', { name: 'Breadcrumbs' }).textContent ?? '';
}

function bar() {
  return within(screen.getByRole('navigation', { name: 'Outlook bar' }));
}

describe('App', () => {
  it('starts on Welcome, and the breadcrumbs follow what is chosen', async () => {
    await renderApp();
    expect(crumbs()).toBe('DFramework›Showcase›Welcome');
    fireEvent.click(bar().getByRole('button', { name: 'Icons' }));
    expect(crumbs()).toBe('DFramework›Showcase›Icons');
    expect(window.location.hash).toBe('#/icons');
    expect(screen.getByText(/of \d+/).textContent).toBe('4 of 4');   // the gallery's count

    fireEvent.click(bar().getByRole('button', { name: 'App Decks' }));
    fireEvent.click(bar().getByRole('button', { name: 'Disk Doctor' }));
    expect(crumbs()).toBe('DFramework›App Decks›Disk Doctor');

    // Every crumb but the last is a link.
    fireEvent.click(within(screen.getByRole('navigation', { name: 'Breadcrumbs' })).getByRole('button', { name: 'DFramework' }));
    expect(crumbs()).toBe('DFramework›Showcase›Welcome');
  });

  it('has DNS Dig in a Cartridges group, at #/dig', async () => {
    vi.stubGlobal('fetch', vi.fn(async () => new Response('Not found', { status: 404 })));   // no Local dig here
    try {
      await renderApp();
      fireEvent.click(bar().getByRole('button', { name: 'Cartridges' }));
      fireEvent.click(bar().getByRole('button', { name: 'DNS Dig' }));
      await act(async () => {});
      expect(crumbs()).toBe('DFramework›Cartridges›DNS Dig');
      expect(window.location.hash).toBe('#/dig');
      expect(screen.getByRole('heading', { name: 'DNS Dig' })).toBeTruthy();
    } finally {
      vi.unstubAllGlobals();
    }
  });

  it("shows DFramework's version in the status bar, the one gradle.properties gives the desktop", async () => {
    await renderApp();
    // npm runs the tests in web/, so gradle.properties is one folder up.
    const properties = readFileSync(join(process.cwd(), '..', 'gradle.properties'), 'utf8');
    const version = /^version=(.+)$/m.exec(properties)![1].trim();
    expect(within(screen.getByRole('contentinfo')).getByText(`DFramework Web ${version}`)).toBeTruthy();
    // And on Welcome, DFramework Web's About box, which the right-click menu's About opens.
    expect(within(screen.getByRole('main')).getByText(`DFramework Web ${version}`)).toBeTruthy();
  });

  it('opens the screen in the address', async () => {
    window.location.hash = '#/toasts';
    await renderApp();
    expect(crumbs()).toBe('DFramework›Showcase›Toasts');
    expect(screenFromHash('#/nowhere')).toBe('welcome');
  });

  it('opens the palette with the desktop keys and the web ones', async () => {
    await renderApp();
    const keys = [
      { key: 'P', ctrlKey: true, shiftKey: true },
      { key: 'F1' },
      { key: 'k', ctrlKey: true },
      { key: 'k', metaKey: true },
    ];
    for (const key of keys) {
      const allowed = fireEvent.keyDown(window, key);
      expect(allowed, `the browser's own ${key.key} is stopped`).toBe(false);
      const palette = screen.getByRole('dialog', { name: 'Command palette' });
      fireEvent.keyDown(within(palette).getByRole('combobox', { name: 'Command' }), { key: 'Escape' });
      expect(screen.queryByRole('dialog')).toBeNull();
    }
    expect(fireEvent.keyDown(window, { key: 'p', ctrlKey: true }), 'Ctrl+P alone is left to the browser').toBe(true);
  });

  it('has the right-click menu: its About is the Welcome screen, and its Command palette the same palette', async () => {
    window.location.hash = '#/icons';
    await renderApp();
    fireEvent.contextMenu(screen.getByRole('main'));
    const menu = within(screen.getByRole('menu'));
    expect(menu.getAllByRole('menuitem').map((b) => b.textContent)).toEqual(
      ['Copy', 'Cut', 'Paste', 'Select all', 'Command palette', 'About DFramework']);
    fireEvent.click(menu.getByRole('menuitem', { name: 'About DFramework' }));
    await act(async () => new Promise((resolve) => setTimeout(resolve, 5)));
    expect(crumbs()).toBe('DFramework›Showcase›Welcome');

    fireEvent.contextMenu(screen.getByRole('main'));
    fireEvent.click(within(screen.getByRole('menu')).getByRole('menuitem', { name: 'Command palette' }));
    await act(async () => new Promise((resolve) => setTimeout(resolve, 5)));
    expect(screen.getByRole('dialog', { name: 'Command palette' })).toBeTruthy();
  });

  it('runs a command from the palette', async () => {
    await renderApp();
    fireEvent.keyDown(window, { key: 'F1' });
    const input = screen.getByRole('combobox', { name: 'Command' });
    expect(within(screen.getByRole('listbox')).getAllByRole('option').map((o) => o.textContent)).toContain('Go to › App Decks › Disk Doctor');
    fireEvent.change(input, { target: { value: 'go icons' } });
    fireEvent.keyDown(input, { key: 'Enter' });
    expect(crumbs()).toBe('DFramework›Showcase›Icons');
  });

  it('switches the theme, and remembers it', async () => {
    await renderApp();
    expect(document.documentElement.dataset.theme).toBe('light');
    fireEvent.keyDown(window, { key: 'F1' });
    fireEvent.change(screen.getByRole('combobox', { name: 'Command' }), { target: { value: 'dark' } });
    expect(within(screen.getByRole('listbox')).getAllByRole('option')[0].textContent).toBe('Theme › Dark');
    fireEvent.keyDown(screen.getByRole('combobox', { name: 'Command' }), { key: 'Enter' });
    expect(document.documentElement.dataset.theme).toBe('dark');
    expect(JSON.parse(window.localStorage.getItem('dframework-web.prefs')!).theme).toBe('dark');
    // Flat icons for a dark background now.
    expect(document.querySelector('.app-header img')?.getAttribute('src')).toBe('icons/flat-dark/dframework.svg');
  });

  it('switches between Spectrum Jewels and Spectrum Collection', async () => {
    await renderApp();
    const icon = () => bar().getByRole('button', { name: 'Toasts' }).querySelector('img')!;
    expect(icon().getAttribute('src')).toBe('icons/jewels/toasts.svg');
    expect(icon().getAttribute('width')).toBe('48');
    fireEvent.change(screen.getByRole('combobox', { name: 'Icons' }), { target: { value: 'spectrum' } });
    expect(icon().getAttribute('src')).toBe('icons/flat-light/toasts.svg');
    expect(icon().getAttribute('width')).toBe('32');
  });

  it('shows and hides the breadcrumbs', async () => {
    await renderApp();
    fireEvent.click(screen.getByRole('switch', { name: 'Breadcrumbs' }));
    expect(screen.queryByRole('navigation', { name: 'Breadcrumbs' })).toBeNull();
    fireEvent.keyDown(window, { key: 'F1' });
    fireEvent.change(screen.getByRole('combobox', { name: 'Command' }), { target: { value: 'show bread' } });
    fireEvent.keyDown(screen.getByRole('combobox', { name: 'Command' }), { key: 'Enter' });
    expect(crumbs()).toBe('DFramework›Showcase›Welcome');
  });
});
