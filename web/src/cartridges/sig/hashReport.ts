// The hash check in words, as HashReport in dframework-sig-core says it: the result, the sizes, and the terminal
// command that works out the same hash on this computer.

import { quote } from '../dig/digOptions';
import type { AlgorithmId } from './hashAlgorithms';

export type Outcome = 'pass' | 'mismatch' | 'computed' | 'cancelled' | 'unreadable';
export type Tone = 'neutral' | 'good' | 'warning' | 'bad';

export interface Status {
  tone: Tone;
  headline: string;
  text: string;
}

export const IDLE = 'Choose a file, then press Check. Paste the hash the publisher gives, or load '
  + 'their checksum file, to compare with it.';

export const CAPTION = 'This browser reads the file itself, in 1 MB pieces, and uploads nothing. In a terminal, '
  + 'this does the same:';

export const GPG_ON_DESKTOP = 'Checking a GPG signature, and the keys on your GPG keyring, need gpg on this computer, '
  + 'which a browser can\'t run. Use Signature Manager in the Swing or JavaFX demo for those.';

export function status(outcome: Outcome, name: string, id: AlgorithmId, bytes = 0, problem = ''): Status {
  switch (outcome) {
    case 'pass':
      return { tone: 'good', headline: 'Pass', text: `${name}'s ${id} hash matches. The download is the file the publisher hashed.` };
    case 'mismatch':
      return { tone: 'bad', headline: 'Mismatch', text: `${name}'s ${id} hash doesn't match. The download may be damaged or `
        + "changed, or the hash is for another file. Don't use it until you know why." };
    case 'computed':
      return { tone: 'neutral', headline: 'Computed', text: `This is ${name}'s ${id} hash. Paste the publisher's hash, or `
        + 'load their checksum file, to compare.' };
    case 'cancelled':
      return { tone: 'warning', headline: 'Cancelled', text: `Stopped after ${size(bytes)}. There's no hash: a part of a file `
        + 'has a different one.' };
    default:
      return { tone: 'bad', headline: "Couldn't read", text: problem };
  }
}

/** A size in words: "512 bytes", "3.4 MB", "4.0 GB". */
export function size(bytes: number): string {
  if (bytes < 1024) {
    return `${bytes} ${bytes === 1 ? 'byte' : 'bytes'}`;
  }
  const units = ['KB', 'MB', 'GB', 'TB'];
  let v = bytes;
  let u = -1;
  do {
    v /= 1024;
    u++;
  } while (v >= 1024 && u < units.length - 1);
  return `${v.toFixed(1)} ${units[u]}`;
}

export function progress(read: number, total: number): string {
  return `${size(read)} of ${size(total)}`;
}

export type HostSystem = 'linux' | 'macos' | 'windows';

/** The system this browser runs on, to show its command. */
export function hostSystem(platform = typeof navigator === 'undefined' ? '' : navigator.userAgent): HostSystem {
  return /Windows/i.test(platform) ? 'windows' : /Mac OS|Macintosh/i.test(platform) ? 'macos' : 'linux';
}

/** The command that works out the same hash in a terminal, as HashReport.command gives it. */
export function command(id: AlgorithmId, file: string, system: HostSystem): string[] {
  const openssl = (): string[] => ['openssl', 'dgst',
    id === 'SHA-512/256' ? '-sha512-256' : id === 'SHA-224' ? '-sha224' : '-' + id.toLowerCase(), file];
  if (system === 'linux') {
    const tool: Partial<Record<AlgorithmId, string>> = {
      'SHA-256': 'sha256sum', 'SHA-512': 'sha512sum', 'SHA-384': 'sha384sum', 'SHA-224': 'sha224sum', 'SHA-1': 'sha1sum', MD5: 'md5sum',
    };
    return tool[id] ? [tool[id], file] : openssl();
  }
  if (system === 'macos') {
    const bits: Partial<Record<AlgorithmId, string>> = {
      'SHA-256': '256', 'SHA-512': '512', 'SHA-384': '384', 'SHA-224': '224', 'SHA-1': '1', 'SHA-512/256': '512256',
    };
    return id === 'MD5' ? ['md5', file] : bits[id] ? ['shasum', '-a', bits[id], file] : openssl();
  }
  const name: Partial<Record<AlgorithmId, string>> = {
    'SHA-256': 'SHA256', 'SHA-512': 'SHA512', 'SHA-384': 'SHA384', 'SHA-1': 'SHA1', MD5: 'MD5',
  };
  return name[id] ? ['certutil', '-hashfile', file, name[id]] : openssl();
}

export function display(args: string[]): string {
  return args.map(quote).join(' ');
}
