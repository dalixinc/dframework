// Copies what the web app needs from the rest of the repository into public/, so that the build
// stands on its own without a second copy being committed:
//
//   artwork/spectrum-v2/jewels/svg/      -> public/icons/jewels/
//   artwork/spectrum-v2/flat/svg/light/  -> public/icons/flat-light/
//   artwork/spectrum-v2/flat/svg/dark/   -> public/icons/flat-dark/
//   the two manifest.json files          -> public/icons/jewels.json and flat.json (ids, labels, groups)
//   applets/disk-doctor.json             -> public/applets/disk-doctor.json (comments and all)
//
// Erin's SVGs are copied byte for byte: never redrawn or edited. npm runs this before dev, build and test.
// public/icons/ and public/applets/ are in .gitignore.

import { cpSync, existsSync, mkdirSync, readdirSync, rmSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const web = join(dirname(fileURLToPath(import.meta.url)), '..');
const repo = join(web, '..');
const artwork = join(repo, 'artwork', 'spectrum-v2');

/** Copies every .svg in one folder to another, emptied first so a removed icon doesn't linger. */
function copyIcons(from, to) {
  if (!existsSync(from)) {
    throw new Error(`Can't find Erin's icons in ${from}. Run this from a whole copy of the repository.`);
  }
  rmSync(to, { recursive: true, force: true });
  mkdirSync(to, { recursive: true });
  const names = readdirSync(from).filter((name) => name.endsWith('.svg'));
  for (const name of names) {
    cpSync(join(from, name), join(to, name));
  }
  return names.length;
}

const icons = join(web, 'public', 'icons');
const counts = {
  jewels: copyIcons(join(artwork, 'jewels', 'svg'), join(icons, 'jewels')),
  'flat-light': copyIcons(join(artwork, 'flat', 'svg', 'light'), join(icons, 'flat-light')),
  'flat-dark': copyIcons(join(artwork, 'flat', 'svg', 'dark'), join(icons, 'flat-dark')),
};
cpSync(join(artwork, 'jewels', 'manifest.json'), join(icons, 'jewels.json'));
cpSync(join(artwork, 'flat', 'manifest.json'), join(icons, 'flat.json'));

const applets = join(web, 'public', 'applets');
mkdirSync(applets, { recursive: true });
cpSync(join(repo, 'applets', 'disk-doctor.json'), join(applets, 'disk-doctor.json'));

console.log(`Copied Erin's icons: ${Object.entries(counts).map(([folder, n]) => `${n} ${folder}`).join(', ')}; and Disk Doctor.`);
