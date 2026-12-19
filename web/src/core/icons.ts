// Which of Erin's SVGs to show, as DIcons does on the desktop (dframework-core, com.dframework.core.icon).
// scripts/sync-assets.mjs copies them into public/icons/, so these addresses are relative to the page.

/**
 * The icon sets. As on the desktop, Spectrum Jewels puts jewels on the Outlook bar and flat icons everywhere else;
 * Spectrum Collection is flat everywhere. Classic, the original 2001 to 2007 GIFs, isn't in V1.
 */
export type IconSet = 'jewels' | 'spectrum';

export const ICON_SETS: { id: IconSet; name: string }[] = [
  { id: 'jewels', name: 'Spectrum Jewels' },
  { id: 'spectrum', name: 'Spectrum Collection' },
];

/** An icon's colour, as in IconColour. The usual one has no suffix in the file name. */
export type IconColour = 'default' | 'cyan' | 'amber' | 'emerald' | 'ruby';

export const ICON_COLOURS: { id: IconColour; name: string }[] = [
  { id: 'default', name: 'Default' },
  { id: 'cyan', name: 'Cyan' },
  { id: 'amber', name: 'Amber' },
  { id: 'emerald', name: 'Emerald' },
  { id: 'ruby', name: 'Ruby' },
];

/** One icon in a pack's manifest.json: its id, a label to show, and what it's for. */
export interface IconEntry {
  id: string;
  label: string;
  group: string;
}

/** What's in Erin's two packs, read from their manifests. Jewels and flat icons share ids, in separate folders. */
export interface IconCatalogue {
  jewels: IconEntry[];
  flat: IconEntry[];
}

/** An empty catalogue, for before the manifests have loaded: every icon is then flat. */
export const NO_ICONS: IconCatalogue = { jewels: [], flat: [] };

/**
 * Reads the two manifests. Their entries name the group differently ("category" for jewels, "group" for flat),
 * so both become {@link IconEntry}.
 */
export async function loadCatalogue(fetchText: (path: string) => Promise<string>): Promise<IconCatalogue> {
  const entries = (text: string): IconEntry[] => {
    const manifest = JSON.parse(text) as { icons: { id: string; label?: string; group?: string; category?: string }[] };
    return manifest.icons.map((icon) => ({
      id: icon.id,
      label: icon.label ?? icon.id,
      group: icon.group ?? icon.category ?? '',
    }));
  };
  const [jewels, flat] = await Promise.all([fetchText('icons/jewels.json'), fetchText('icons/flat.json')]);
  return { jewels: entries(jewels), flat: entries(flat) };
}

/** The file name of an icon in a colour: dns-dig.svg, dns-dig-ruby.svg. */
function fileName(id: string, colour: IconColour): string {
  return colour === 'default' ? `${id}.svg` : `${id}-${colour}.svg`;
}

/** A jewel, if Erin drew one for this id. */
export function jewelUrl(catalogue: IconCatalogue, id: string, colour: IconColour = 'default'): string | null {
  return catalogue.jewels.some((icon) => icon.id === id) ? `icons/jewels/${fileName(id, colour)}` : null;
}

/** A flat icon, drawn for a light or dark background. */
export function flatUrl(id: string, dark: boolean, colour: IconColour = 'default'): string {
  return `icons/${dark ? 'flat-dark' : 'flat-light'}/${fileName(id, colour)}`;
}

/**
 * The icon for the Outlook bar: a jewel in Spectrum Jewels, or the flat icon if there's no jewel of that id
 * (as DIcons.large does), and the flat icon in Spectrum Collection.
 */
export function barIconUrl(catalogue: IconCatalogue, set: IconSet, id: string, dark: boolean,
  colour: IconColour = 'default'): string {
  return (set === 'jewels' ? jewelUrl(catalogue, id, colour) : null) ?? flatUrl(id, dark, colour);
}

/** The size the Outlook bar draws its icons: 48 for jewels, which Erin drew for 48 and up, and 32 otherwise. */
export function barIconSize(set: IconSet): number {
  return set === 'jewels' ? 48 : 32;
}
