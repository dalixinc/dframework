// Icons: every icon in Erin's two packs, in any colour and size, on the theme or a light or dark backdrop, like
// the desktop's IconsScreen. Click one to copy its id.

import { useMemo, useState } from 'react';
import { ICON_COLOURS, flatUrl, jewelUrl, type IconColour, type IconEntry } from '../core/icons';
import { useToast } from '../shell/Toasts';
import type { ScreenProps } from './screen';

type Pack = 'jewels' | 'flat';
type Backdrop = 'theme' | 'light' | 'dark';

/** The sizes each pack is drawn for, as on the desktop (DIcons.JEWEL_SIZES and SPECTRUM_SIZES). */
const SIZES: Record<Pack, number[]> = { jewels: [48, 64, 96, 128], flat: [16, 24, 32, 48, 64] };

/** The icons whose id, label or group contains every word typed, as IconCatalogue.search does. */
export function searchIcons(entries: IconEntry[], text: string): IconEntry[] {
  const words = text.toLowerCase().split(/\s+/).filter((word) => word !== '');
  return entries.filter((icon) => {
    const all = `${icon.id} ${icon.label} ${icon.group}`.toLowerCase();
    return words.every((word) => all.includes(word));
  });
}

export function IconsScreen({ catalogue, icons }: ScreenProps) {
  const toast = useToast();
  const [pack, setPack] = useState<Pack>('jewels');
  const [colour, setColour] = useState<IconColour>('default');
  const [size, setSize] = useState(48);
  const [backdrop, setBackdrop] = useState<Backdrop>('theme');
  const [search, setSearch] = useState('');

  const entries = catalogue[pack];
  const found = useMemo(() => searchIcons(entries, search), [entries, search]);
  const dark = backdrop === 'theme' ? icons.dark : backdrop === 'dark';

  const choosePack = (next: Pack) => {
    setPack(next);
    // Keep the size if the other pack has it; otherwise its usual one.
    setSize((was) => (SIZES[next].includes(was) ? was : next === 'jewels' ? 48 : 32));
  };

  const copy = (id: string) => {
    // Browsers offer the clipboard only to pages served over https or from this computer.
    if (!navigator.clipboard) {
      toast.info(`The id is "${id}".`);
      return;
    }
    navigator.clipboard.writeText(id).then(
      () => toast.success(`Copied "${id}".`),
      () => toast.warning(`The browser wouldn't copy. The id is "${id}".`),
    );
  };

  const url = (id: string) => (pack === 'jewels' ? jewelUrl(catalogue, id, colour) : null) ?? flatUrl(id, dark, colour);

  return (
    <section className="screen icons-screen">
      <div className="choices">
        <label>Icons <select value={pack} onChange={(e) => choosePack(e.target.value as Pack)}>
          <option value="jewels">Jewels</option>
          <option value="flat">Flat icons</option>
        </select></label>
        <label>Colour <select value={colour} onChange={(e) => setColour(e.target.value as IconColour)}>
          {ICON_COLOURS.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
        </select></label>
        <label>Size <select value={size} onChange={(e) => setSize(Number(e.target.value))}>
          {SIZES[pack].map((s) => <option key={s} value={s}>{s}</option>)}
        </select></label>
        <label>On <select value={backdrop} onChange={(e) => setBackdrop(e.target.value as Backdrop)}>
          <option value="theme">Current theme</option>
          <option value="light">Light</option>
          <option value="dark">Dark</option>
        </select></label>
      </div>
      <div className="find">
        <input type="search" placeholder="Search icons" aria-label="Search icons" value={search}
          onChange={(e) => setSearch(e.target.value)} />
        <span className="count" aria-live="polite">{found.length} of {entries.length}</span>
      </div>
      <ul className={`icon-grid backdrop-${backdrop}`} aria-label="Icons">
        {found.map((icon) => (
          <li key={icon.id}>
            <button type="button" className="icon-tile" style={{ width: Math.max(150, size + 24) }}
              title={`${icon.label} · ${icon.group}`} onClick={() => copy(icon.id)}>
              <img src={url(icon.id)} width={size} height={size} alt="" loading="lazy" />
              <span>{icon.id}</span>
            </button>
          </li>
        ))}
      </ul>
      <p className="muted hint">Click an icon, or press Enter on it, to copy its id.</p>
    </section>
  );
}
