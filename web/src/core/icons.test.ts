import { describe, expect, it } from 'vitest';
import { barIconSize, barIconUrl, flatUrl, loadCatalogue, type IconCatalogue } from './icons';

const catalogue: IconCatalogue = {
  jewels: [{ id: 'dns-dig', label: 'DNS Dig', group: 'Plugins' }],
  flat: [{ id: 'dns-dig', label: 'DNS Dig', group: 'Navigation' }, { id: 'network', label: 'Network', group: 'Machine' }],
};

describe('icons', () => {
  it('names a colour last, and the usual colour not at all', () => {
    expect(flatUrl('dns-dig', false)).toBe('icons/flat-light/dns-dig.svg');
    expect(flatUrl('dns-dig', true, 'ruby')).toBe('icons/flat-dark/dns-dig-ruby.svg');
  });

  it('puts jewels on the bar in Spectrum Jewels, and flat icons in Spectrum Collection', () => {
    expect(barIconUrl(catalogue, 'jewels', 'dns-dig', false, 'amber')).toBe('icons/jewels/dns-dig-amber.svg');
    expect(barIconUrl(catalogue, 'spectrum', 'dns-dig', true, 'amber')).toBe('icons/flat-dark/dns-dig-amber.svg');
    expect(barIconSize('jewels')).toBe(48);
    expect(barIconSize('spectrum')).toBe(32);
  });

  it('uses the flat icon where there is no jewel, as DIcons.large does', () => {
    expect(barIconUrl(catalogue, 'jewels', 'network', false)).toBe('icons/flat-light/network.svg');
  });

  it("reads both manifests' ways of naming a group", async () => {
    const files: Record<string, string> = {
      'icons/jewels.json': '{"icons": [{"id": "a", "label": "A", "category": "DFramework"}]}',
      'icons/flat.json': '{"icons": [{"id": "b", "group": "Actions"}]}',
    };
    expect(await loadCatalogue(async (path) => files[path])).toEqual({
      jewels: [{ id: 'a', label: 'A', group: 'DFramework' }],
      flat: [{ id: 'b', label: 'b', group: 'Actions' }],
    });
  });
});
