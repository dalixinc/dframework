// Reading the hash a download should have, as ChecksumLine, ExpectedHash and ChecksumFile in dframework-sig-core do,
// with the same words: the hash alone, in upper or lower case; with spaces or colons between groups; a line from a
// checksum file, in the sha256sum or the BSD style; or several lines, from which the chosen file's line is taken.

import type { AlgorithmId } from './hashAlgorithms';
import { fromName, hexLength, usual, withHexLength } from './hashAlgorithms';

/** One hash as checksum files write it. */
export interface ChecksumLine {
  /** The hash, in lower case. */
  hex: string;
  /** The file name as written, or ''. */
  name: string;
  /** The algorithm the line names (only the BSD style does). */
  algorithm?: AlgorithmId;
}

const BSD = /^\\?([A-Za-z][A-Za-z0-9/_-]*)\s*\((.*)\)\s*=\s*([0-9A-Fa-f]+)$/;
const SUM = /^\\?([0-9A-Fa-f]{8,})[ \t]+\*?(.+)$/;
const ALONE = /^([0-9A-Fa-f]{8,})$/;

/** Reads one line, or nothing if it isn't one of the shapes checksum files use. */
export function parseLine(line: string): ChecksumLine | undefined {
  const s = line.trim();
  let m = BSD.exec(s);
  if (m) {
    return { hex: m[3].toLowerCase(), name: unescape(s, m[2]), algorithm: fromName(m[1]) };
  }
  m = ALONE.exec(s);
  if (m) {
    return { hex: m[1].toLowerCase(), name: '' };
  }
  m = SUM.exec(s);
  if (m) {
    return { hex: m[1].toLowerCase(), name: unescape(s, m[2].trim()) };
  }
  return undefined;
}

/** The name's last part, without a leading * or ./: what's compared with the chosen file's name. */
export function fileName(line: ChecksumLine): string {
  let n = line.name.trim();
  while (n.startsWith('*')) {
    n = n.slice(1);
  }
  const slash = Math.max(n.lastIndexOf('/'), n.lastIndexOf('\\'));
  return slash >= 0 ? n.slice(slash + 1) : n;
}

/** GNU tools start a line with a backslash when its name has a backslash or a newline, which they escape. */
function unescape(line: string, name: string): string {
  if (!line.startsWith('\\')) {
    return name;
  }
  return name.replace(/\\(.)/g, (_, c: string) => (c === 'n' ? '\n' : c === 'r' ? '\r' : c));
}

/** A checksum file: its name, which may say the algorithm, and its hashes in order. */
export interface ChecksumFile {
  name: string;
  entries: ChecksumLine[];
}

/** More than this isn't read: a checksum file is a small text file, not a download. */
export const MAX_CHECKSUM_BYTES = 1 << 20;

/** Reads a checksum file's text; throws, saying why, if it has no hashes. Clearsigned wrapping is skipped. */
export function parseChecksumFile(text: string, name: string): ChecksumFile {
  const entries: ChecksumLine[] = [];
  let inSignature = false;
  for (const raw of text.split(/\r?\n|\r/)) {
    const line = raw.trim();
    if (line.startsWith('-----BEGIN PGP SIGNATURE')) {
      inSignature = true;
    } else if (line.startsWith('-----END PGP SIGNATURE')) {
      inSignature = false;
      continue;
    }
    if (inSignature || line === '' || line.startsWith('#') || line.startsWith('-----') || line.startsWith('Hash:')) {
      continue;
    }
    const parsed = parseLine(line);
    if (parsed) {
      entries.push(parsed);
    }
  }
  if (entries.length === 0) {
    throw new Error(`${name === '' ? 'That' : name} isn't a checksum file: it has no lines like "<hash>  <file name>" or `
      + '"SHA256 (<file name>) = <hash>".');
  }
  return { name, entries };
}

/** The line for a file: by its name exactly, then ignoring case; or the only line, if it has no name. */
export function findLine(file: ChecksumFile, name: string): ChecksumLine | undefined {
  return file.entries.find((e) => fileName(e) === name)
    ?? file.entries.find((e) => fileName(e).toLowerCase() === name.toLowerCase())
    ?? (file.entries.length === 1 && file.entries[0].name === '' ? file.entries[0] : undefined);
}

/** The names it has hashes for. */
export function names(file: ChecksumFile): string[] {
  return [...new Set(file.entries.map(fileName).filter((n) => n !== ''))];
}

/** The algorithm a checksum file's name says, as in "SHA256SUMS", "x.iso.sha512" or "MD5SUMS.txt". */
export function fromFileName(name: string): AlgorithmId | undefined {
  let n = name.toUpperCase();
  if (n.endsWith('.TXT')) {
    n = n.slice(0, -4);
  }
  const dot = n.lastIndexOf('.');
  return (dot >= 0 ? fromName(n.slice(dot + 1)) : undefined) ?? fromName(n);
}

/** The algorithm it's most likely for: by its name, then what its lines say, then the usual one for the length. */
export function suggestedAlgorithm(file: ChecksumFile): AlgorithmId | undefined {
  const byName = fromFileName(file.name);
  if (byName) {
    return byName;
  }
  const named = [...new Set(file.entries.flatMap((e) => (e.algorithm ? [e.algorithm] : [])))];
  if (named.length === 1) {
    return named[0];
  }
  const lengths = [...new Set(file.entries.map((e) => e.hex.length))];
  return lengths.length === 1 ? usual(lengths[0]) : undefined;
}

/** The hash a download should have. */
export interface ExpectedHash {
  hex: string;
  fileName?: string;
  algorithm?: AlgorithmId;
}

export type Reading =
  | { kind: 'empty' }
  | { kind: 'found'; hash: ExpectedHash }
  | { kind: 'problem'; message: string };

export const NOT_A_HASH = "That isn't a hash. Paste the hash itself, or a line from a checksum "
  + 'file such as SHA256SUMS, or load the checksum file.';

/** Reads pasted text; chosenFile picks its line when several are pasted. */
export function readExpected(text: string, chosenFile?: string): Reading {
  if (text.trim() === '') {
    return { kind: 'empty' };
  }
  const lines = text.split(/\r?\n|\r/).map((l) => l.trim()).filter((l) => l !== '' && !l.startsWith('#'));
  if (lines.length > 1) {
    return several(text, chosenFile);
  }
  const line = lines.length === 0 ? text.trim() : lines[0];
  // Grouped: "E3:B0:C4:42 …" or "e3b0 c442 …". Only hex and separators, so it can't be a sum line.
  if (/^[0-9A-Fa-f]{2,}([\s:-][0-9A-Fa-f]{2,})+$/.test(line)) {
    return found({ hex: line.replace(/[\s:-]/g, '').toLowerCase() });
  }
  const parsed = parseLine(line);
  if (!parsed) {
    return { kind: 'problem', message: NOT_A_HASH };
  }
  const name = fileName(parsed);
  return found({ hex: parsed.hex, fileName: name === '' ? undefined : name, algorithm: parsed.algorithm });
}

function several(text: string, chosenFile?: string): Reading {
  let file: ChecksumFile;
  try {
    file = parseChecksumFile(text, '');
  } catch {
    return { kind: 'problem', message: NOT_A_HASH };
  }
  if (chosenFile === undefined) {
    return { kind: 'problem', message: "That's several lines. Choose the file to check first, so its line can be found." };
  }
  const mine = findLine(file, chosenFile);
  if (!mine) {
    return { kind: 'problem', message: `None of those lines is for ${chosenFile}. They're for: ${names(file).join(', ')}.` };
  }
  return found({ hex: mine.hex, fileName: fileName(mine), algorithm: mine.algorithm ?? suggestedAlgorithm(file) });
}

function found(hash: ExpectedHash): Reading {
  const n = hash.hex.length;
  if (withHexLength(n).length === 0) {
    return { kind: 'problem', message: `That's ${n} hex digits, which isn't the length of any hash here. `
      + 'MD5 has 32, SHA-1 40, SHA-224 56, SHA-256 64, SHA-384 96 and SHA-512 128.' };
  }
  return { kind: 'found', hash };
}

/** What's wrong with checking this hash with this algorithm, if anything. */
export function problemWith(hash: ExpectedHash, id: AlgorithmId): string | undefined {
  if (hash.algorithm !== undefined && hash.algorithm !== id) {
    return `The pasted line is ${article(hash.algorithm)} hash, not ${id}. Choose ${hash.algorithm}.`;
  }
  if (hash.hex.length !== hexLength(id)) {
    return `That hash has ${hash.hex.length} hex digits, but ${article(id)} hash has ${hexLength(id)}. `
      + `It looks like ${withHexLength(hash.hex.length).join(' or ')}.`;
  }
  return undefined;
}

/** "a SHA-256" but "an MD5", as it's said aloud. */
function article(id: AlgorithmId): string {
  return `${id === 'MD5' ? 'an' : 'a'} ${id}`;
}

/** A warning when the text named a file that isn't the one chosen. */
export function nameWarning(hash: ExpectedHash, chosenFile: string): string | undefined {
  return hash.fileName !== undefined && hash.fileName !== chosenFile
    ? `The pasted line is for ${hash.fileName}, but the file chosen is ${chosenFile}. Check it's the right hash.`
    : undefined;
}
