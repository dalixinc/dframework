// What an Outlook bar shows: groups of items, each with an icon. The same shape serves the app's own bar and
// the bar built from an applet file.

import type { IconColour } from '../core/icons';

export interface BarItem {
  /** Unique on its bar; also the screen's address after the #, such as #/icons. */
  id: string;
  /** The caption under the icon. */
  title: string;
  /** The icon's id in Erin's packs. */
  iconId: string;
  colour?: IconColour;
}

export interface BarGroup {
  title: string;
  items: BarItem[];
}

/** The group an item is in, or undefined if it isn't on the bar. */
export function groupOf(groups: BarGroup[], itemId: string): BarGroup | undefined {
  return groups.find((group) => group.items.some((item) => item.id === itemId));
}

export function findItem(groups: BarGroup[], itemId: string): BarItem | undefined {
  return groups.flatMap((group) => group.items).find((item) => item.id === itemId);
}
