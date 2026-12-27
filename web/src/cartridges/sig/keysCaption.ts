// What "Under the hood" says on the Keys tab, in each mode.

import type { Mode } from '../../core/localApi';

export function GpgKeyring(mode: Mode): string {
  return mode === 'local'
    ? "This lists your keyring's keys, read-only, run by the Master Studio that opened this page:"
    : "A browser can't run gpg or read your keyring, so nothing runs here.";
}
