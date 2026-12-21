// The hashes Signature Manager can work out, as HashAlgorithm in dframework-sig-core lists them: SHA-256 first, as
// the usual choice. The browser's own crypto can't hash a file piece by piece and has no MD5 or SHA-3, so the hashing
// is @noble/hashes, audited and with no dependencies of its own.

import { md5, sha1 } from '@noble/hashes/legacy.js';
import { sha224, sha256, sha384, sha512, sha512_256 } from '@noble/hashes/sha2.js';
import { sha3_224, sha3_256, sha3_384, sha3_512 } from '@noble/hashes/sha3.js';

export type AlgorithmId =
  | 'SHA-256' | 'SHA-512' | 'SHA-384' | 'SHA-224' | 'SHA-1' | 'SHA-512/256'
  | 'SHA3-256' | 'SHA3-512' | 'SHA3-384' | 'SHA3-224' | 'MD5';

/** A hash being worked out, a piece at a time. */
export interface Hasher {
  update(bytes: Uint8Array): unknown;
  digest(): Uint8Array;
}

export interface HashAlgorithm {
  id: AlgorithmId;
  bits: number;
  create: () => Hasher;
}

export const ALGORITHMS: HashAlgorithm[] = [
  { id: 'SHA-256', bits: 256, create: () => sha256.create() },
  { id: 'SHA-512', bits: 512, create: () => sha512.create() },
  { id: 'SHA-384', bits: 384, create: () => sha384.create() },
  { id: 'SHA-224', bits: 224, create: () => sha224.create() },
  { id: 'SHA-1', bits: 160, create: () => sha1.create() },
  { id: 'SHA-512/256', bits: 256, create: () => sha512_256.create() },
  { id: 'SHA3-256', bits: 256, create: () => sha3_256.create() },
  { id: 'SHA3-512', bits: 512, create: () => sha3_512.create() },
  { id: 'SHA3-384', bits: 384, create: () => sha3_384.create() },
  { id: 'SHA3-224', bits: 224, create: () => sha3_224.create() },
  { id: 'MD5', bits: 128, create: () => md5.create() },
];

/** Shown whenever MD5 is chosen or run. */
export const MD5_WARNING = 'MD5 is a weak, deprecated hash. Use it only for an older download '
  + 'that publishes nothing stronger, and never to prove who made a file.';

/** Shown when SHA-1 is chosen. */
export const SHA1_NOTE = "SHA-1 can be fooled on purpose, so it only shows a download wasn't "
  + 'damaged, not who made it.';

export function algorithm(id: AlgorithmId): HashAlgorithm {
  return ALGORITHMS.find((a) => a.id === id) ?? ALGORITHMS[0];
}

export function hexLength(id: AlgorithmId): number {
  return algorithm(id).bits / 4;
}

/** The warning or note to show when this one is chosen, if any. */
export function caution(id: AlgorithmId): string {
  return id === 'MD5' ? MD5_WARNING : id === 'SHA-1' ? SHA1_NOTE : '';
}

/** The algorithms whose hashes have this many hex digits, to say what a hash of the wrong length might be. */
export function withHexLength(length: number): AlgorithmId[] {
  return ALGORITHMS.filter((a) => a.bits / 4 === length).map((a) => a.id);
}

/**
 * Reads a name as checksum files and tools write it, as HashAlgorithm.fromName does: "SHA256", "sha256", "SHA-256",
 * "SHA2-256", "sha256sum", "SHA256SUMS", "SHA3-256", "MD5", "SHA512/256" or "SHA512-256".
 */
export function fromName(name: string | undefined | null): AlgorithmId | undefined {
  if (name == null) {
    return undefined;
  }
  let n = name.trim().toUpperCase();
  if (n.endsWith('SUMS')) {
    n = n.slice(0, -4);
  } else if (n.endsWith('SUM')) {
    n = n.slice(0, -3);
  }
  n = n.replace('SHA2-', 'SHA').replace('SHA-2-', 'SHA');
  // "SHA3-256" or "SHA3_256": never "SHA384", which also starts with SHA3.
  const sha3 = /^SHA-?3[-_]/.test(n);
  if (sha3) {
    n = 'SHA3' + n.slice(n.indexOf('3') + 1);
  }
  if (n === 'MD5') {
    return 'MD5';
  }
  if (!n.startsWith('SHA')) {
    return undefined;
  }
  const rest = (sha3 ? n.slice(4) : n.slice(3)).replaceAll('-', '').replaceAll('_', '');
  if (sha3) {
    return ({ 256: 'SHA3-256', 512: 'SHA3-512', 384: 'SHA3-384', 224: 'SHA3-224' } as Record<string, AlgorithmId>)[rest];
  }
  return ({
    1: 'SHA-1', 256: 'SHA-256', 512: 'SHA-512', 384: 'SHA-384', 224: 'SHA-224', '512/256': 'SHA-512/256', 512256: 'SHA-512/256',
  } as Record<string, AlgorithmId>)[rest];
}

/** The usual algorithm for a hash this long: SHA-256 for 64 hex digits, not SHA3-256. */
export function usual(length: number): AlgorithmId | undefined {
  return ({ 32: 'MD5', 40: 'SHA-1', 56: 'SHA-224', 64: 'SHA-256', 96: 'SHA-384', 128: 'SHA-512' } as Record<number, AlgorithmId>)[length];
}
