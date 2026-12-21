import { describe, expect, it } from 'vitest';
import { diskDoctorText } from '../testFiles';
import { readApplet } from './applet';
import { cartridgesOf, loadDeck, loadOff, saveOff, type FetchFile } from './deck';

/** A server with these files, and 404 for anything else. */
function server(files: Record<string, { status?: number; text: string }>): FetchFile {
  return async (path) => {
    const file = files[path];
    return file ? { status: file.status ?? 200, text: file.text } : { status: 404, text: '' };
  };
}

describe('loadDeck', () => {
  it("is the usual app when there's no app-deck.json", async () => {
    expect(await loadDeck(server({}))).toEqual({ kind: 'none' });
  });

  it('is the usual app when the server answers with index.html instead', async () => {
    expect(await loadDeck(server({ './app-deck.json': { text: '<!doctype html><html></html>' } }))).toEqual({ kind: 'none' });
  });

  it('is the usual app when nothing answers', async () => {
    expect(await loadDeck(async () => { throw new TypeError('Failed to fetch'); })).toEqual({ kind: 'none' });
  });

  it('opens the App Deck when app-deck.json is there, with every Admin screen if export.json is missing', async () => {
    const deck = await loadDeck(server({ './app-deck.json': { text: diskDoctorText } }));
    expect(deck.kind).toBe('deck');
    if (deck.kind === 'deck') {
      expect(deck.applet.name).toBe('Disk Doctor');
      expect(deck.applet.id).toBe('disk-doctor');
      expect(deck.settings.admin).toEqual(['settings', 'backups', 'about', 'plugins']);
    }
  });

  it("takes export.json's Admin choice, but always keeps Settings, About and the Plugin Manager", async () => {
    const deck = await loadDeck(server({
      './app-deck.json': { text: diskDoctorText },
      './export.json': { text: JSON.stringify({ format: 1, admin: ['about', 'nonsense'], madeWith: '4.3.0', exported: '2026-12-20' }) },
    }));
    expect(deck.kind === 'deck' && deck.settings).toEqual({
      admin: ['settings', 'about', 'plugins'], madeWith: '4.3.0', exported: '2026-12-20',
    });
  });

  it("says plainly what's wrong when app-deck.json can't be read", async () => {
    const deck = await loadDeck(server({ './app-deck.json': { text: '{"format": 1}' } }));
    expect(deck).toEqual({ kind: 'problem', message: 'app-deck.json can\'t be read. The file needs "name".' });
    const refused = await loadDeck(server({ './app-deck.json': { status: 403, text: '' } }));
    expect(refused.kind === 'problem' && refused.message).toContain('403');
  });
});

describe("an App Deck's switched-off Cartridges", () => {
  it('are kept under its id, and only ones it has', () => {
    const applet = readApplet(diskDoctorText);
    expect(cartridgesOf(applet)).toEqual(['com.dframework.os', 'com.dframework.apps']);
    saveOff(applet, ['com.dframework.apps', 'com.example.gone'], window.localStorage);
    expect(window.localStorage.getItem('dframework-web.deck.disk-doctor.off')).toContain('com.dframework.apps');
    expect(loadOff(applet, window.localStorage)).toEqual(['com.dframework.apps']);
  });
});
