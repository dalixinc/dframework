import { describe, expect, it, vi } from 'vitest';
import { loadPrefs, savePrefs } from './prefs';

describe('prefs', () => {
  it("starts from the browser's light or dark setting", () => {
    vi.stubGlobal('matchMedia', (query: string) => ({ matches: query.includes('dark') }));
    try {
      expect(loadPrefs()).toEqual({ theme: 'dark', iconSet: 'jewels', breadcrumbs: true });
    } finally {
      vi.unstubAllGlobals();
    }
  });

  it('remembers what was chosen', () => {
    savePrefs({ theme: 'dark', iconSet: 'spectrum', breadcrumbs: false });
    expect(loadPrefs()).toEqual({ theme: 'dark', iconSet: 'spectrum', breadcrumbs: false });
  });

  it('ignores what it does not understand', () => {
    window.localStorage.setItem('dframework-web.prefs', '{"theme": "purple", "iconSet": "classic"');
    expect(loadPrefs().iconSet).toBe('jewels');
    window.localStorage.setItem('dframework-web.prefs', '{"theme": "purple", "iconSet": "classic"}');
    expect(loadPrefs()).toMatchObject({ iconSet: 'jewels', breadcrumbs: true });
  });
});
