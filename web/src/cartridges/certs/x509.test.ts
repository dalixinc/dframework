import { readFileSync } from 'node:fs';
import { join } from 'node:path';
import { describe, expect, it } from 'vitest';
import { NotACertificate, readCertificates, shortName } from './x509';

// Sample certificates made with openssl and keytool, and what Java's own CertInfo says of each (written by
// WebSamplesTest in dframework-certs-core). The browser must say the same.
const dir = join(__dirname, 'samples');
const expected = JSON.parse(readFileSync(join(dir, 'expected.json'), 'utf8')) as Record<string, unknown[]>;

describe('reading certificates in the browser', () => {
  for (const file of Object.keys(expected)) {
    it(`reads ${file} as Java does`, () => {
      const bytes = new Uint8Array(readFileSync(join(dir, file)));
      expect(readCertificates(bytes)).toEqual(expected[file]);
    });
  }

  it('reads pasted text as well as a file', () => {
    expect(readCertificates(readFileSync(join(dir, 'bundle.pem'), 'utf8'))).toEqual(expected['bundle.pem']);
  });

  it('says plainly what it was given instead of a certificate', () => {
    const reason = (input: string | Uint8Array) => {
      try {
        readCertificates(input);
        return 'read';
      } catch (e) {
        expect(e).toBeInstanceOf(NotACertificate);
        return (e as Error).message;
      }
    };
    expect(reason('hello')).toMatch(/^No certificate found/);
    expect(reason('-----BEGIN PRIVATE KEY-----\nabc\n-----END PRIVATE KEY-----')).toMatch(/private key/);
    expect(reason('-----BEGIN PKCS7-----\nabc\n-----END PKCS7-----')).toMatch(/openssl pkcs7 -print_certs/);
    expect(reason('-----BEGIN CERTIFICATE-----\nMIIB')).toMatch(/never ends/);
    expect(reason('-----BEGIN CERTIFICATE-----\nMIIBIjAN\n-----END CERTIFICATE-----')).toMatch(/ends too soon/);
    const der = new Uint8Array(readFileSync(join(dir, 'expired.der')));
    expect(reason(der.subarray(0, 200))).toMatch(/ends too soon/);
  });

  it('shortens names as the desktop does', () => {
    expect(shortName('CN=shop.example.test,O=Shop\\, Ltd,C=GB')).toBe('shop.example.test');
    expect(shortName('O=Shop\\, Ltd,C=GB')).toBe('Shop, Ltd');
    expect(shortName('C=GB')).toBe('GB');
  });
});
