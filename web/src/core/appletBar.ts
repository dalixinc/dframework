// An applet's Outlook bar, as the desktop builds it (DApplet, FxApplet): each item named by its "as", or else
// the plugin's own name, with the plugin's icon in the item's colour. A plugin this page doesn't know is shown
// with a warning icon, as the desktop shows a missing plugin.

import type { BarGroup } from '../shell/bar';
import type { Applet, AppletItem } from './applet';
import { knownPlugin } from './plugins';

/** An item's id on the bar: the plugin, and its settings name when it has one, as the desktop's instance() does. */
export function itemId(item: AppletItem): string {
  return item.with === '' ? item.plugin : `${item.plugin}#${item.with}`;
}

export function appletBar(applet: Applet): BarGroup[] {
  return applet.bar.map((group) => ({
    title: group.title,
    items: group.items.map((item) => {
      const plugin = knownPlugin(item.plugin);
      return {
        id: itemId(item),
        title: item.title || plugin?.name || item.plugin,
        iconId: plugin?.iconId ?? 'warning',
        colour: plugin ? item.colour : 'default',
      };
    }),
  }));
}
