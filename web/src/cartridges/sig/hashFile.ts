// Hashing a file in the browser, as FileHasher does on the desktop: in 1 MiB pieces, so a file of any size works, with
// progress and Stop. The file is read here, by the browser; nothing is uploaded.

import type { AlgorithmId } from './hashAlgorithms';
import { algorithm } from './hashAlgorithms';

export const CHUNK = 1 << 20;

/** Thrown when Stop is pressed; bytesRead is how far it got. */
export class Stopped extends Error {
  constructor(readonly bytesRead: number) {
    super('Stopped');
  }
}

export function toHex(bytes: Uint8Array): string {
  return Array.from(bytes, (b) => b.toString(16).padStart(2, '0')).join('');
}

/** The file's hash in lower-case hex. */
export async function hashBlob(file: Blob, id: AlgorithmId, onProgress: (read: number, size: number) => void,
  signal?: AbortSignal, chunk = CHUNK): Promise<string> {
  const hasher = algorithm(id).create();
  let read = 0;
  onProgress(0, file.size);
  while (read < file.size) {
    if (signal?.aborted) {
      throw new Stopped(read);
    }
    const end = Math.min(read + chunk, file.size);
    hasher.update(new Uint8Array(await file.slice(read, end).arrayBuffer()));
    read = end;
    onProgress(read, file.size);
  }
  if (signal?.aborted) {
    throw new Stopped(read);
  }
  return toHex(hasher.digest());
}
