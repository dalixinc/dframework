import { createHash } from 'node:crypto';
import { describe, expect, it } from 'vitest';
import type { AlgorithmId } from './hashAlgorithms';
import { ALGORITHMS } from './hashAlgorithms';
import { Stopped, hashBlob } from './hashFile';

// The published "abc" test vectors (FIPS 180-4 and FIPS 202, RFC 1321), as FileHasherTest checks them in Java.
const ABC: Record<AlgorithmId, string> = {
  'SHA-256': 'ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad',
  'SHA-512': 'ddaf35a193617abacc417349ae20413112e6fa4e89a97ea20a9eeee64b55d39a'
    + '2192992a274fc1a836ba3c23a3feebbd454d4423643ce80e2a9ac94fa54ca49f',
  'SHA-384': 'cb00753f45a35e8bb5a03d699ac65007272c32ab0eded1631a8b605a43ff5bed8086072ba1e7cc2358baeca134c825a7',
  'SHA-224': '23097d223405d8228642a477bda255b32aadbce4bda0b3f7e36c9da7',
  'SHA-1': 'a9993e364706816aba3e25717850c26c9cd0d89d',
  'SHA-512/256': '53048e2681941ef99b2e29b76b4c7dabe4c2d0c634fc6d46e0e2f13107e7af23',
  'SHA3-256': '3a985da74fe225b2045c172d6bd390bd855f086e3e9d525b46bfe24511431532',
  'SHA3-512': 'b751850b1a57168a5693cd924b6b096e08f621827444f70d884f5d0240d2712e'
    + '10e116e9192af3c91a7ec57647e3934057340b4cf408d5a56592f8274eec53f0',
  'SHA3-384': 'ec01498288516fc926459f58e2c6ad8df9b473cb0fc08c2596da7cf0e49be4b298d88cea927ac7f539f1edf228376d25',
  'SHA3-224': 'e642824c3f8cf24ad09234ee7d3c766fc9a3a5168d0c94ad73b46fdf',
  MD5: '900150983cd24fb0d6963f7d28e17f72',
};

describe('hashBlob', () => {
  it('gives the published hash of "abc" for every algorithm', async () => {
    for (const a of ALGORITHMS) {
      expect(await hashBlob(new Blob(['abc']), a.id, () => {}), a.id).toBe(ABC[a.id]);
    }
  });

  it('gives the same hash in pieces as Node does in one go, and reports progress to the end', async () => {
    const bytes = new Uint8Array(10_000).map((_, i) => (i * 31) % 251);
    const seen: number[] = [];
    const hex = await hashBlob(new Blob([bytes]), 'SHA-512', (read) => seen.push(read), undefined, 4096);
    expect(hex).toBe(createHash('sha512').update(bytes).digest('hex'));
    expect(seen).toEqual([0, 4096, 8192, 10_000]);
  });

  it('hashes an empty file', async () => {
    expect(await hashBlob(new Blob([]), 'SHA-256', () => {}))
      .toBe('e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855');
  });

  it('stops when asked, saying how far it got', async () => {
    const stop = new AbortController();
    const done = hashBlob(new Blob([new Uint8Array(10_000)]), 'SHA-256', (read) => {
      if (read >= 2048) {
        stop.abort();
      }
    }, stop.signal, 1024);
    await expect(done).rejects.toBeInstanceOf(Stopped);
    await done.catch((e: Stopped) => expect(e.bytesRead).toBe(2048));
  });
});
