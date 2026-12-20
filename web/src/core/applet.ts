// Reading an applet file, such as applets/disk-doctor.json, for the read-only preview. The desktop's reader
// (AppletReader in dframework-core) is strict and checks every setting against the plugins; this one only reads
// what the preview shows, and says plainly what's wrong if the file isn't an applet.

import type { IconColour, IconSet } from './icons';

/** One plugin on the bar: what it is, what it's called here, its icon's colour, and its settings. */
export interface AppletItem {
  plugin: string;
  /** The name on the bar, from "as"; empty for the plugin's own name. */
  title: string;
  colour: IconColour;
  /** The name its settings are kept under, from "with"; empty if it has none. */
  with: string;
  /** Its settings from the file, in the file's order. */
  values: Record<string, unknown>;
  /** The settings people can't change. */
  fixed: string[];
}

export interface AppletGroup {
  title: string;
  items: AppletItem[];
}

export interface Applet {
  /** Its id, which its settings are kept under: the file's, or one made from its name, as the desktop makes it. */
  id: string;
  name: string;
  breadcrumbs: boolean;
  iconSet: IconSet | null;
  bar: AppletGroup[];
}

/**
 * Applet files allow // comments and a comma after the last item, which JSON.parse doesn't. This removes both,
 * leaving anything inside quoted text alone, so "http://..." in a value survives.
 */
export function relaxedJson(text: string): string {
  let out = '';
  let inString = false;
  for (let i = 0; i < text.length; i++) {
    const c = text[i];
    if (inString) {
      out += c;
      if (c === '\\') {
        out += text[++i] ?? '';   // an escaped character, such as \", doesn't end the text
      } else if (c === '"') {
        inString = false;
      }
    } else if (c === '"') {
      inString = true;
      out += c;
    } else if (c === '/' && text[i + 1] === '/') {
      while (i < text.length && text[i] !== '\n') {
        i++;
      }
      out += '\n';
    } else {
      out += c;
    }
  }
  return removeTrailingCommas(out);
}

/** Drops a comma that has only spaces between it and a closing ] or }, outside quoted text. */
function removeTrailingCommas(text: string): string {
  let out = '';
  let inString = false;
  for (let i = 0; i < text.length; i++) {
    const c = text[i];
    if (inString) {
      out += c;
      if (c === '\\') {
        out += text[++i] ?? '';
      } else if (c === '"') {
        inString = false;
      }
      continue;
    }
    if (c === '"') {
      inString = true;
    } else if (c === ',') {
      let j = i + 1;
      while (j < text.length && /\s/.test(text[j])) {
        j++;
      }
      if (text[j] === ']' || text[j] === '}') {
        continue;   // drop it
      }
    }
    out += c;
  }
  return out;
}

const COLOURS: IconColour[] = ['cyan', 'amber', 'emerald', 'ruby'];

type Json = Record<string, unknown>;

function isObject(value: unknown): value is Json {
  return typeof value === 'object' && value !== null && !Array.isArray(value);
}

/** Reads an applet file's text. Throws an Error saying what's wrong if it isn't one. */
export function readApplet(text: string): Applet {
  let root: unknown;
  try {
    root = JSON.parse(relaxedJson(text));
  } catch (e) {
    throw new Error(`This isn't an applet file: ${(e as Error).message}`);
  }
  if (!isObject(root)) {
    throw new Error('An applet file is an object, in { and }.');
  }
  if (root.format !== 1) {
    throw new Error('This reads applet files of format 1 only.');
  }
  if (typeof root.name !== 'string' || root.name.trim() === '') {
    throw new Error('The file needs "name".');
  }
  if (!Array.isArray(root.bar)) {
    throw new Error('The file needs "bar", a list of groups.');
  }
  const global = isObject(root.global) ? root.global : {};
  const plugins = isObject(root.plugins) ? root.plugins : {};

  const bar = root.bar.map((group: unknown, g): AppletGroup => {
    if (!isObject(group) || typeof group.group !== 'string' || !Array.isArray(group.items)) {
      throw new Error(`Group ${g + 1} needs "group", its title, and "items".`);
    }
    return {
      title: group.group,
      items: group.items.map((item: unknown, i): AppletItem => {
        if (!isObject(item) || typeof item.plugin !== 'string') {
          throw new Error(`Item ${i + 1} in "${group.group}" needs "plugin", a plugin's id.`);
        }
        const colour = typeof item.colour === 'string' ? item.colour : 'default';
        if (colour !== 'default' && !COLOURS.includes(colour as IconColour)) {
          throw new Error(`"${colour}" isn't a colour: use cyan, amber, emerald or ruby.`);
        }
        const withName = typeof item.with === 'string' ? item.with : '';
        const forPlugin = isObject(plugins[item.plugin]) ? plugins[item.plugin] as Json : {};
        const settings = withName !== '' && isObject(forPlugin[withName]) ? forPlugin[withName] as Json : {};
        const { fixed, ...values } = settings;
        return {
          plugin: item.plugin,
          title: typeof item.as === 'string' ? item.as : '',
          colour: colour as IconColour,
          with: withName,
          values,
          fixed: Array.isArray(fixed) ? fixed.filter((name): name is string => typeof name === 'string') : [],
        };
      }),
    };
  });

  const iconSet = global.iconSet === 'jewels' || global.iconSet === 'spectrum' ? global.iconSet : null;
  const id = typeof root.id === 'string' && root.id !== '' ? root.id : idFrom(root.name);
  return { id, name: root.name, breadcrumbs: global.breadcrumbs !== false, iconSet, bar };
}

/** The id an applet gets when its file gives none, as AppletReader.idFrom makes it: "Disk Doctor" is disk-doctor. */
export function idFrom(name: string): string {
  return name.toLowerCase().replace(/[^a-z0-9]+/g, '-').replace(/^-|-$/g, '');
}
