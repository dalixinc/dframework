// A small X.509 certificate reader for Certificate Inspector in the browser. No React here.
//
// Why its own reader rather than a library: a certificate is a fixed DER structure, and the desktop shows a short
// list of its fields (CertInfo in dframework-certs-core). Reading those takes a few hundred lines with no dependency,
// works on any page (WebCrypto is missing on plain-http pages, so SHA-256 comes from @noble/hashes, which the hash
// check already uses), and is checked against Java's own reading of the same sample files (samples/expected.json,
// written by WebSamplesTest in dframework-certs-core). It reads; it doesn't check signatures or trust.

import { sha256 } from '@noble/hashes/sha2.js';

/** One certificate, with the desktop's fields (CertInfo). Dates are Java's Instant form: 2027-03-21T23:03:57Z. */
export interface CertInfo {
  subject: string;
  subjectName: string;
  issuer: string;
  issuerName: string;
  notBefore: string;
  notAfter: string;
  serial: string;
  signature: string;
  key: string;
  names: string[];
  sha256: string;
  authority: boolean;
  selfSigned: boolean;
  pem: string;
}

/** Thrown with a plain reason when something isn't a certificate this reader can read. */
export class NotACertificate extends Error {}

// ---- DER --------------------------------------------------------------------------------------------------------

interface Node {
  tag: number;
  /** The whole element: tag, length and content. */
  start: number;
  end: number;
  /** The content. */
  from: number;
}

function read(der: Uint8Array, at: number, limit = der.length): Node {
  if (at + 2 > limit) {
    throw new NotACertificate('The certificate ends too soon.');
  }
  const tag = der[at];
  if ((tag & 0x1f) === 0x1f) {
    throw new NotACertificate('The certificate uses a long tag, which certificates never do.');
  }
  let length = der[at + 1];
  let from = at + 2;
  if (length & 0x80) {
    const bytes = length & 0x7f;
    if (bytes === 0 || bytes > 4 || from + bytes > limit) {
      throw new NotACertificate('The certificate has a length it can\'t have.');
    }
    length = 0;
    for (let i = 0; i < bytes; i++) {
      length = length * 256 + der[from + i];
    }
    from += bytes;
  }
  const end = from + length;
  if (end > limit) {
    throw new NotACertificate('The certificate ends too soon.');
  }
  return { tag, start: at, end, from };
}

function children(der: Uint8Array, node: Node): Node[] {
  const out: Node[] = [];
  for (let at = node.from; at < node.end;) {
    const child = read(der, at, node.end);
    out.push(child);
    at = child.end;
  }
  return out;
}

const content = (der: Uint8Array, n: Node) => der.subarray(n.from, n.end);

function oid(bytes: Uint8Array): string {
  const parts: number[] = [];
  let value = 0;
  for (const b of bytes) {
    value = value * 128 + (b & 0x7f);
    if (!(b & 0x80)) {
      parts.push(value);
      value = 0;
    }
  }
  const first = parts.shift() ?? 0;
  const head = first < 40 ? [0, first] : first < 80 ? [1, first - 40] : [2, first - 80];
  return [...head, ...parts].join('.');
}

const hex = (bytes: Uint8Array, separator = '') => [...bytes].map((b) => b.toString(16).padStart(2, '0')).join(separator);

// ---- names (RFC 2253, as Java's X500Principal writes them) ---------------------------------------------------

const KEYWORDS: Record<string, string> = {
  '2.5.4.3': 'CN', '2.5.4.6': 'C', '2.5.4.7': 'L', '2.5.4.8': 'ST', '2.5.4.10': 'O', '2.5.4.11': 'OU',
  '2.5.4.9': 'STREET', '0.9.2342.19200300.100.1.25': 'DC', '0.9.2342.19200300.100.1.1': 'UID',
};

function text(der: Uint8Array, n: Node): string | null {
  const bytes = content(der, n);
  switch (n.tag) {
    case 0x0c: case 0x13: case 0x16: case 0x14: case 0x1a:   // UTF8, Printable, IA5, Teletex, Visible
      return new TextDecoder(n.tag === 0x0c ? 'utf-8' : 'latin1').decode(bytes);
    case 0x1e: {   // BMPString: UTF-16, big-endian
      let s = '';
      for (let i = 0; i + 1 < bytes.length; i += 2) {
        s += String.fromCharCode((bytes[i] << 8) | bytes[i + 1]);
      }
      return s;
    }
    default:
      return null;
  }
}

function escape(value: string): string {
  let s = value.replace(/[,+"\\<>;]/g, (c) => `\\${c}`);
  if (s.startsWith('#') || s.startsWith(' ')) {
    s = `\\${s}`;
  }
  if (s.endsWith(' ') && !s.endsWith('\\ ')) {
    s = `${s.slice(0, -1)}\\ `;
  }
  return s;
}

function name(der: Uint8Array, n: Node): string {
  const rdns = children(der, n).map((set) => children(der, set).map((ava) => {
    const [type, value] = children(der, ava);
    const id = oid(content(der, type));
    const keyword = KEYWORDS[id];
    const s = keyword ? text(der, value) : null;
    return s === null ? `${id}=#${hex(der.subarray(value.start, value.end))}` : `${keyword}=${escape(s)}`;
  }).join('+'));
  return rdns.reverse().join(',');
}

/** Splits an RFC 2253 name at its unescaped commas, and unescapes each part. */
function rdns(dn: string): string[] {
  const parts: string[] = [];
  let part = '';
  for (let i = 0; i < dn.length; i++) {
    const ch = dn[i];
    if (ch === '\\' && i + 1 < dn.length) {
      part += dn[++i];
    } else if (ch === ',') {
      parts.push(part.trim());
      part = '';
    } else {
      part += ch;
    }
  }
  if (part !== '') {
    parts.push(part.trim());
  }
  return parts;
}

/** The common name of a distinguished name, or its organisation, or its first part, as the desktop shows it. */
export function shortName(dn: string): string {
  const parts = rdns(dn);
  const cn = parts.find((p) => /^CN=/i.test(p));
  if (cn) {
    return cn.slice(3);
  }
  const o = parts.find((p) => /^O=/i.test(p));
  if (o) {
    return o.slice(2);
  }
  return parts.length === 0 ? dn : parts[0].replace(/^[A-Za-z0-9.]+=/, '');
}

// ---- the rest of a certificate -------------------------------------------------------------------------------

const SIGNATURES: Record<string, string> = {
  '1.2.840.113549.1.1.4': 'MD5withRSA', '1.2.840.113549.1.1.5': 'SHA1withRSA', '1.2.840.113549.1.1.14': 'SHA224withRSA',
  '1.2.840.113549.1.1.11': 'SHA256withRSA', '1.2.840.113549.1.1.12': 'SHA384withRSA', '1.2.840.113549.1.1.13': 'SHA512withRSA',
  '1.2.840.113549.1.1.10': 'RSASSA-PSS',
  '1.2.840.10045.4.1': 'SHA1withECDSA', '1.2.840.10045.4.3.1': 'SHA224withECDSA', '1.2.840.10045.4.3.2': 'SHA256withECDSA',
  '1.2.840.10045.4.3.3': 'SHA384withECDSA', '1.2.840.10045.4.3.4': 'SHA512withECDSA',
  '1.3.101.112': 'Ed25519', '1.3.101.113': 'Ed448',
  '1.2.840.10040.4.3': 'SHA1withDSA', '2.16.840.1.101.3.4.3.2': 'SHA256withDSA',
};

const CURVES: Record<string, number> = {
  '1.2.840.10045.3.1.7': 256, '1.3.132.0.34': 384, '1.3.132.0.35': 521, '1.3.132.0.10': 256,
  '1.3.36.3.3.2.8.1.1.7': 256, '1.3.36.3.3.2.8.1.1.11': 384, '1.3.36.3.3.2.8.1.1.13': 512,
};

function bitLength(bytes: Uint8Array): number {
  let i = 0;
  while (i < bytes.length && bytes[i] === 0) {
    i++;
  }
  return i === bytes.length ? 0 : (bytes.length - i - 1) * 8 + (32 - Math.clz32(bytes[i]));
}

function publicKey(der: Uint8Array, spki: Node): string {
  const [algorithm, bits] = children(der, spki);
  const [type, parameters] = children(der, algorithm);
  const id = oid(content(der, type));
  switch (id) {
    case '1.2.840.113549.1.1.1':
    case '1.2.840.113549.1.1.10': {
      const key = read(der, bits.from + 1, bits.end);   // past the BIT STRING's unused-bits byte
      const [modulus] = children(der, key);
      return `RSA ${bitLength(content(der, modulus))}`;
    }
    case '1.2.840.10045.2.1': {
      const size = parameters && parameters.tag === 0x06 ? CURVES[oid(content(der, parameters))] : undefined;
      return size ? `EC ${size}` : 'EC';
    }
    case '1.3.101.112': case '1.3.101.113': return 'EdDSA';
    case '1.3.101.110': case '1.3.101.111': return 'XDH';
    case '1.2.840.10040.4.1': return 'DSA';
    default: return id;
  }
}

function time(der: Uint8Array, n: Node): string {
  const s = new TextDecoder('latin1').decode(content(der, n));
  const m = n.tag === 0x17 ? /^(\d{2})(\d{2})(\d{2})(\d{2})(\d{2})(\d{2})?Z$/.exec(s)
    : /^(\d{4})(\d{2})(\d{2})(\d{2})(\d{2})(\d{2})?(?:\.\d+)?Z$/.exec(s);
  if (!m) {
    throw new NotACertificate(`The certificate has a date it can't have: ${s}`);
  }
  const year = n.tag === 0x17 ? (Number(m[1]) >= 50 ? 1900 : 2000) + Number(m[1]) : Number(m[1]);
  const date = new Date(Date.UTC(year, Number(m[2]) - 1, Number(m[3]), Number(m[4]), Number(m[5]), Number(m[6] ?? 0)));
  return date.toISOString().replace('.000Z', 'Z');
}

function serial(bytes: Uint8Array): string {
  let value = 0n;
  for (const b of bytes) {
    value = (value << 8n) | BigInt(b);
  }
  if (bytes.length > 0 && bytes[0] & 0x80) {
    value -= 1n << BigInt(bytes.length * 8);
  }
  return value.toString(16).toUpperCase();
}

function ip(bytes: Uint8Array): string | null {
  if (bytes.length === 4) {
    return [...bytes].join('.');
  }
  if (bytes.length === 16) {
    const groups: string[] = [];
    for (let i = 0; i < 16; i += 2) {
      groups.push(((bytes[i] << 8) | bytes[i + 1]).toString(16));
    }
    return groups.join(':');
  }
  return null;
}

function pem(der: Uint8Array): string {
  let binary = '';
  for (const b of der) {
    binary += String.fromCharCode(b);
  }
  const lines = btoa(binary).match(/.{1,64}/g) ?? [];
  return `-----BEGIN CERTIFICATE-----\n${lines.join('\n')}\n-----END CERTIFICATE-----\n`;
}

const sameName = (a: string, b: string) => a.toLowerCase().replace(/\s+/g, ' ') === b.toLowerCase().replace(/\s+/g, ' ');

/** Describes one DER-encoded certificate, as the desktop's CertInfo.of does. */
export function describe(der: Uint8Array): CertInfo {
  const certificate = read(der, 0);
  if (certificate.tag !== 0x30) {
    throw new NotACertificate("That isn't a certificate.");
  }
  const [tbs, signatureAlgorithm] = children(der, certificate);
  if (!tbs || tbs.tag !== 0x30 || !signatureAlgorithm) {
    throw new NotACertificate("That isn't a certificate.");
  }
  const fields = children(der, tbs);
  let i = fields[0]?.tag === 0xa0 ? 1 : 0;   // [0] version, if it's there
  const serialNumber = fields[i++];
  i++;   // the signature algorithm again, inside
  const issuer = fields[i++];
  const validity = fields[i++];
  const subject = fields[i++];
  const spki = fields[i++];
  if (!serialNumber || serialNumber.tag !== 0x02 || !issuer || !validity || !subject || !spki) {
    throw new NotACertificate("That isn't a certificate.");
  }
  const extensions = fields.slice(i).find((f) => f.tag === 0xa3);

  const names: string[] = [];
  let authority = false;
  if (extensions) {
    for (const extension of children(der, children(der, extensions)[0])) {
      const parts = children(der, extension);
      const id = oid(content(der, parts[0]));
      const value = parts[parts.length - 1];
      if (id === '2.5.29.17') {
        for (const general of children(der, read(der, value.from, value.end))) {
          if (general.tag === 0x82) {
            names.push(new TextDecoder('latin1').decode(content(der, general)));
          } else if (general.tag === 0x87) {
            const address = ip(content(der, general));
            if (address) {
              names.push(address);
            }
          }
        }
      } else if (id === '2.5.29.19') {
        const constraints = children(der, read(der, value.from, value.end));
        authority = constraints[0]?.tag === 0x01 && der[constraints[0].from] !== 0;
      }
    }
  }

  const [notBefore, notAfter] = children(der, validity);
  const subjectDn = name(der, subject);
  const issuerDn = name(der, issuer);
  const algorithm = oid(content(der, children(der, signatureAlgorithm)[0]));
  const whole = der.subarray(certificate.start, certificate.end);
  return {
    subject: subjectDn,
    subjectName: shortName(subjectDn),
    issuer: issuerDn,
    issuerName: shortName(issuerDn),
    notBefore: time(der, notBefore),
    notAfter: time(der, notAfter),
    serial: serial(content(der, serialNumber)),
    signature: SIGNATURES[algorithm] ?? algorithm,
    key: publicKey(der, spki),
    names,
    sha256: hex(sha256(whole), ':').toUpperCase(),
    authority,
    selfSigned: sameName(subjectDn, issuerDn),
    pem: pem(whole),
  };
}

// ---- reading what the person gives ---------------------------------------------------------------------------

const BLOCK = /-----BEGIN (?:X509 |TRUSTED )?CERTIFICATE-----([\s\S]*?)-----END (?:X509 |TRUSTED )?CERTIFICATE-----/g;

function base64(text: string): Uint8Array {
  const clean = text.replace(/\s+/g, '');
  if (!/^[A-Za-z0-9+/]*={0,2}$/.test(clean)) {
    throw new NotACertificate('A certificate block holds something that isn\'t base64.');
  }
  const binary = atob(clean);
  const out = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) {
    out[i] = binary.charCodeAt(i);
  }
  return out;
}

/**
 * Reads every certificate in pasted text or a file's bytes: PEM blocks (one or several, as in a chain or bundle),
 * or one DER certificate. Throws NotACertificate with the reason when there's none.
 */
export function readCertificates(input: string | Uint8Array): CertInfo[] {
  const bytes = typeof input === 'string' ? null : input;
  const asText = typeof input === 'string' ? input : new TextDecoder('latin1').decode(input);
  if (/-----BEGIN (?:X509 |TRUSTED )?CERTIFICATE-----/.test(asText)) {
    const certs: CertInfo[] = [];
    for (const match of asText.matchAll(BLOCK)) {
      certs.push(describe(base64(match[1])));
    }
    if (certs.length === 0) {
      throw new NotACertificate('A certificate block starts but never ends (-----END CERTIFICATE-----).');
    }
    return certs;
  }
  if (/-----BEGIN [A-Z ]*PRIVATE KEY-----/.test(asText)) {
    throw new NotACertificate("That's a private key, not a certificate. Keep it to yourself: nothing here needs it.");
  }
  if (/-----BEGIN PKCS7-----/.test(asText)) {
    throw new NotACertificate('That\'s a PKCS #7 bundle. In a terminal, openssl pkcs7 -print_certs -in FILE turns it into PEM certificates to paste here.');
  }
  if (/-----BEGIN /.test(asText)) {
    throw new NotACertificate(`That's a PEM block of another kind (${/-----BEGIN ([A-Z0-9 ]+)-----/.exec(asText)?.[1] ?? 'unknown'}), not a certificate.`);
  }
  if (bytes && bytes[0] === 0x30) {
    return [describe(bytes)];
  }
  throw new NotACertificate('No certificate found. Paste a PEM certificate (-----BEGIN CERTIFICATE-----…), or choose a .pem, .crt, .cer or .der file.');
}
