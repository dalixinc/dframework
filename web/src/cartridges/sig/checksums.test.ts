import { describe, expect, it } from 'vitest';
import {
  NOT_A_HASH, findLine, nameWarning, names, parseChecksumFile, parseLine, problemWith, readExpected, suggestedAlgorithm,
} from './checksums';
import { fromName } from './hashAlgorithms';

const A = 'e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855';

describe('reading hashes, as the Java engine does', () => {
  it('reads algorithm names as tools write them, never taking SHA-384 for SHA-3', () => {
    expect(fromName('sha256sum')).toBe('SHA-256');
    expect(fromName('SHA256SUMS')).toBe('SHA-256');
    expect(fromName('SHA2-384')).toBe('SHA-384');
    expect(fromName('SHA384')).toBe('SHA-384');
    expect(fromName('SHA3_384')).toBe('SHA3-384');
    expect(fromName('SHA-3-512')).toBe('SHA3-512');
    expect(fromName('SHA512/256')).toBe('SHA-512/256');
    expect(fromName('md5')).toBe('MD5');
    expect(fromName('CRC32')).toBeUndefined();
  });

  it('reads each line shape', () => {
    expect(parseLine(`${A.toUpperCase()}  my disk.iso`)).toEqual({ hex: A, name: 'my disk.iso' });
    expect(parseLine(`${A} *./dist/x.zip`)).toEqual({ hex: A, name: './dist/x.zip' });
    expect(parseLine(`SHA256 (x.zip) = ${A}`)).toEqual({ hex: A, name: 'x.zip', algorithm: 'SHA-256' });
    expect(parseLine(`\\${A}  a\\nb`)).toEqual({ hex: A, name: 'a\nb' });
    expect(parseLine('hello')).toBeUndefined();
  });

  it('cleans up a pasted hash, and says plainly what is wrong with one', () => {
    expect(readExpected('')).toEqual({ kind: 'empty' });
    expect(readExpected(A.toUpperCase().match(/.{4}/g)!.join(' '))).toEqual({ kind: 'found', hash: { hex: A } });
    expect(readExpected('E3:B0:C4:42:98:FC:1C:14:9A:FB:F4:C8:99:6F:B9:24:27:AE:41:E4:64:9B:93:4C:A4:95:99:1B:78:52:B8:55'))
      .toEqual({ kind: 'found', hash: { hex: A } });
    expect(readExpected('not a hash')).toEqual({ kind: 'problem', message: NOT_A_HASH });
    expect(readExpected('abcdef0123')).toMatchObject({ kind: 'problem', message: expect.stringContaining("That's 10 hex digits") });
  });

  it('says when a hash is for another algorithm or another file', () => {
    const md5 = readExpected('d41d8cd98f00b204e9800998ecf8427e');
    expect(md5.kind === 'found' && problemWith(md5.hash, 'SHA-256'))
      .toBe('That hash has 32 hex digits, but a SHA-256 hash has 64. It looks like MD5.');
    const bsd = readExpected(`SHA512 (x.zip) = ${A}${A}`);
    expect(bsd.kind === 'found' && problemWith(bsd.hash, 'SHA-256'))
      .toBe('The pasted line is a SHA-512 hash, not SHA-256. Choose SHA-512.');
    const sha = readExpected(A);
    expect(sha.kind === 'found' && problemWith(sha.hash, 'MD5')).toMatch(/^That hash has 64 hex digits, but an MD5 hash has 32\./);
    const sum = readExpected(`${A}  other.iso`);
    expect(sum.kind === 'found' && nameWarning(sum.hash, 'mine.iso'))
      .toBe("The pasted line is for other.iso, but the file chosen is mine.iso. Check it's the right hash.");
  });

  it("takes the chosen file's line from several pasted lines", () => {
    const text = `${'1'.repeat(64)}  a.iso\n${A}  b.iso\n`;
    expect(readExpected(text, 'b.iso')).toEqual({ kind: 'found', hash: { hex: A, fileName: 'b.iso', algorithm: 'SHA-256' } });
    expect(readExpected(text)).toMatchObject({ kind: 'problem', message: expect.stringContaining('Choose the file to check first') });
    expect(readExpected(text, 'c.iso')).toEqual({ kind: 'problem', message: "None of those lines is for c.iso. They're for: a.iso, b.iso." });
  });

  it('reads checksum files, skipping a clearsigned wrapping, and suggests the algorithm', () => {
    const signed = `-----BEGIN PGP SIGNED MESSAGE-----\nHash: SHA512\n\n${A}  x.iso\n# a comment\n`
      + '-----BEGIN PGP SIGNATURE-----\n\niQIzBAEBCgAdFiEE\n-----END PGP SIGNATURE-----\n';
    const sums = parseChecksumFile(signed, 'SHA256SUMS');
    expect(sums.entries).toEqual([{ hex: A, name: 'x.iso' }]);
    expect(findLine(sums, 'X.ISO')?.hex).toBe(A);
    expect(names(sums)).toEqual(['x.iso']);
    expect(suggestedAlgorithm(parseChecksumFile(`${A}${A}  x`, 'x.iso.sha512'))).toBe('SHA-512');
    expect(suggestedAlgorithm(parseChecksumFile(`${A}  x`, 'SHASUMS256.txt'))).toBe('SHA-256');
    expect(() => parseChecksumFile('hello\n', 'notes.txt')).toThrow("notes.txt isn't a checksum file");
  });
});
