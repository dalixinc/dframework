// @vitest-environment node
// OpenPGP.js checks its data is a Uint8Array of this realm; jsdom has its own, so this file runs in plain Node.
import { readFileSync } from 'node:fs';
import { join } from 'node:path';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { CLEARSIGNED, PRIVATE_KEY_FILE, grouped, insecurePage, verifyDetached } from './gpgVerify';

// Real files made with gpg 2.4: see samples/gpg/README.md.
const dir = join(__dirname, 'samples', 'gpg');
const blob = (name: string) => new Blob([readFileSync(join(dir, name))]);
const fingerprints = Object.fromEntries(readFileSync(join(dir, 'FINGERPRINTS.txt'), 'utf8').trim().split('\n')
  .map((line) => line.split(' ') as [string, string]));

const verify = (file: string, signature: string, key: string, more: Partial<Parameters<typeof verifyDetached>[0]> = {}) =>
  verifyDetached({ file: blob(file), fileName: file, signature: blob(signature), key: blob(key), ...more });

describe('checking a detached GPG signature in the browser', () => {
  afterEach(() => vi.unstubAllGlobals());

  it('finds a good signature from the chosen key, armoured or binary, and says who and when', async () => {
    for (const [signature, key] of [['download.txt.asc', 'publisher.asc'], ['download.txt.sig', 'publisher.gpg'],
      ['download.txt.sig', 'publisher.asc'], ['download.txt.asc', 'publisher.gpg']]) {
      const r = await verify('download.txt', signature, key);
      expect(r.outcome, `${signature} with ${key}`).toBe('good');
      expect(r.headline).toBe('Good signature from the chosen key');
      expect(r.text).toContain('by Sample Publisher <publisher@example.test>');
      expect(r.text).toContain("Check the key's fingerprint with the publisher");
      expect(r.fingerprint).toBe(fingerprints.publisher);
      expect(r.details.map(([label]) => label)).toEqual(['Signed by', 'Fingerprint', 'Signed on', 'Checked against']);
    }
  });

  it('checks RSA keys too', async () => {
    const r = await verify('download.txt', 'download.txt.rsa.asc', 'rsa-publisher.asc');
    expect(r.outcome).toBe('good');
    expect(r.fingerprint).toBe(fingerprints.rsa);
  });

  it('says a changed file has a bad signature', async () => {
    const r = await verify('download-changed.txt', 'download.txt.asc', 'publisher.asc');
    expect(r.outcome).toBe('bad');
    expect(r.headline).toBe('Bad signature');
    expect(r.tone).toBe('bad');
  });

  it("says when the chosen key didn't make the signature", async () => {
    const r = await verify('download.txt', 'download.txt.asc', 'somebody-else.asc');
    expect(r.outcome).toBe('no-key');
    expect(r.headline).toBe('Signing key not found');
    expect(r.text).toContain("The chosen key file didn't make this signature (key ");
  });

  it('says when the key has expired, or been revoked, even though the signature matches', async () => {
    const expired = await verify('download.txt', 'download.txt.expired.asc', 'expired-publisher.asc');
    expect(expired.outcome).toBe('expired-or-revoked');
    expect(expired.text).toMatch(/The signature matches by Expired Publisher .*, but the key expired on /);
    const revoked = await verify('download.txt', 'download.txt.revoked.asc', 'revoked-publisher.asc');
    expect(revoked.outcome).toBe('expired-or-revoked');
    expect(revoked.text).toContain('the key has been revoked by its owner.');
  });

  it("can't check what isn't a signature or a public key, and says why", async () => {
    expect((await verify('download.txt', 'download.txt', 'publisher.asc')).text).toContain("isn't a GPG signature file");
    expect((await verify('download.txt', 'download.txt.asc', 'download.txt')).text).toContain("isn't a GPG public key file");
    const clearsigned = new Blob(['-----BEGIN PGP SIGNED MESSAGE-----\nHash: SHA256\n\nhello\n']);
    expect((await verifyDetached({ file: blob('download.txt'), fileName: 'download.txt', signature: clearsigned,
      key: blob('publisher.asc') })).text).toBe(CLEARSIGNED);
    const privateKey = new Blob(['-----BEGIN PGP PRIVATE KEY BLOCK-----\n\nxyz\n-----END PGP PRIVATE KEY BLOCK-----\n']);
    expect((await verifyDetached({ file: blob('download.txt'), fileName: 'download.txt', signature: blob('download.txt.asc'),
      key: privateKey })).text).toBe(PRIVATE_KEY_FILE);
  });

  it('reads the file in pieces, says how far it has got, and stops when asked', async () => {
    const big = new Blob([new Uint8Array(3 * 1024 * 1024)]);
    const seen: number[] = [];
    const r = await verifyDetached({ file: big, fileName: 'big.bin', signature: blob('download.txt.asc'), key: blob('publisher.asc'),
      onProgress: (read) => seen.push(read) });
    expect(r.outcome).toBe('bad');
    expect(seen.at(-1)).toBe(big.size);
    const stop = new AbortController();
    stop.abort();
    const stopped = await verifyDetached({ file: big, fileName: 'big.bin', signature: blob('download.txt.asc'),
      key: blob('publisher.asc'), signal: stop.signal });
    expect(stopped.outcome).toBe('cancelled');
  });

  it("says plainly when the page isn't secure, so the browser won't check signatures", async () => {
    vi.stubGlobal('crypto', { getRandomValues: globalThis.crypto.getRandomValues.bind(globalThis.crypto) });
    const r = await verify('download.txt', 'download.txt.asc', 'publisher.asc');
    expect(r.outcome).toBe('unreadable');
    expect(r.text).toBe(insecurePage('this address'));
  });

  it('groups a fingerprint as gpg does', () => {
    expect(grouped('7B9323437CA23E6E8CA36224FEF4962B2335FFC3')).toBe('7B93 2343 7CA2 3E6E 8CA3  6224 FEF4 962B 2335 FFC3');
  });
});
