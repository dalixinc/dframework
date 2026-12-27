// Certificate Inspector's words in the browser, as the desktop's CertsReport says them. No React here.

import type { CertInfo } from './x509';

export type Tone = 'neutral' | 'good' | 'warning' | 'bad';

/** Fewer days than this left counts as soon: time to renew. */
export const SOON_DAYS = 30;

const DAY = 86_400_000;

/** One certificate as the chain table and the details show it: the same shape the local bridge sends. */
export interface CertRow {
  role: string;
  subjectName: string;
  issuerName: string;
  expiry: string;
  expiryTone: Tone;
  key: string;
  sha256: string;
  pem: string;
  details: [string, string][];
}

export const BROWSER_IDLE = 'Paste a certificate, or choose .pem, .crt, .cer or .der files, and press Read. Several '
  + 'certificates (a chain or a bundle) are fine. They\'re read in this browser and nothing is uploaded.';

export const LOCAL_IDLE = 'Type a server, such as example.com, and press Inspect.';

export const BROWSER_CAPTION = "Read in this browser by DFramework's own small X.509 reader (x509.ts), chosen because "
  + 'a certificate is a fixed structure that needs no library to read, and it works on any page. It reads the '
  + 'certificates; it doesn\'t check their signatures or whether they\'re trusted: choose Local for that. In a '
  + 'terminal, openssl does the same:';

export const LOCAL_CAPTION = 'The Master Studio that opened this page connects to the server and checks the chain '
  + 'against Java\'s trusted roots, as the desktop Certificate Inspector does. In a terminal, openssl does the same:';

/** Whole days from now until it expires; negative once it has. */
export function daysLeft(c: CertInfo, now: Date): number {
  return Math.floor((Date.parse(c.notAfter) - now.getTime()) / DAY);
}

export function inDays(days: number): string {
  if (days < 0) {
    return -days === 1 ? 'yesterday' : `${-days} days ago`;
  }
  return days === 0 ? 'today' : days === 1 ? 'tomorrow' : `in ${days} days`;
}

/** The Expires column: "62 days left", "Expired 3 days ago", "Not valid yet". */
export function expiry(c: CertInfo, now: Date): string {
  if (now.getTime() < Date.parse(c.notBefore)) {
    return 'Not valid yet';
  }
  const days = daysLeft(c, now);
  if (days < 0) {
    return `Expired ${inDays(days)}`;
  }
  return days === 0 ? 'Expires today' : days === 1 ? '1 day left' : `${days} days left`;
}

export function expiryTone(c: CertInfo, now: Date): Tone {
  const days = daysLeft(c, now);
  return now.getTime() < Date.parse(c.notBefore) || days < 0 ? 'bad' : days < SOON_DAYS ? 'warning' : 'neutral';
}

/** A pasted certificate's part: with no connection, its place is read from what it is. */
export function role(c: CertInfo): string {
  return c.authority ? (c.selfSigned ? 'Root' : 'Intermediate') : 'End certificate';
}

/** 21 Dec 2026, 14:05, as the desktop shows times. */
export function dateTime(iso: string): string {
  const d = new Date(iso);
  const months = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];
  const two = (n: number) => String(n).padStart(2, '0');
  return `${d.getDate()} ${months[d.getMonth()]} ${d.getFullYear()}, ${two(d.getHours())}:${two(d.getMinutes())}`;
}

/** The details pane for one certificate, in the desktop's order and words. */
export function details(c: CertInfo, now: Date): [string, string][] {
  const rows: [string, string][] = [
    ['Role', role(c)],
    ['Issued to', c.subject],
    ['Issued by', c.issuer],
    ['Valid from', dateTime(c.notBefore)],
    ['Expires', `${dateTime(c.notAfter)}  (${expiry(c, now)})`],
  ];
  if (c.names.length > 0) {
    rows.push(['For names', c.names.join(', ')]);
  }
  rows.push(['Key', c.key], ['Signed with', c.signature],
    ['Can sign others', c.authority ? 'Yes (a certificate authority)' : 'No'], ['Serial', c.serial], ['SHA-256', c.sha256]);
  return rows;
}

export function rows(certs: CertInfo[], now: Date): CertRow[] {
  return certs.map((c) => ({
    role: role(c), subjectName: c.subjectName, issuerName: c.issuerName, expiry: expiry(c, now),
    expiryTone: expiryTone(c, now), key: c.key, sha256: c.sha256, pem: c.pem, details: details(c, now),
  }));
}

/** What was read, in a line, and how it should look. */
export function summary(certs: CertInfo[], now: Date): { tone: Tone; text: string } {
  const count = certs.length === 1 ? '1 certificate' : `${certs.length} certificates`;
  const expired = certs.find((c) => daysLeft(c, now) < 0 || now.getTime() < Date.parse(c.notBefore));
  if (expired) {
    return { tone: 'bad', text: `Read ${count}. ${expired.subjectName}: ${expiry(expired, now)}.` };
  }
  const first = [...certs].sort((a, b) => Date.parse(a.notAfter) - Date.parse(b.notAfter))[0];
  const days = daysLeft(first, now);
  return {
    tone: days < SOON_DAYS ? 'warning' : 'neutral',   // not good: nothing was checked for trust
    text: `Read ${count}. ${certs.length === 1 ? 'It expires' : `The first to expire is ${first.subjectName}, which expires`} ${inDays(days)}.`
      + ' Read only: their signatures and trust aren\'t checked in a browser.',
  };
}

/** The openssl command that does the same in a terminal. */
export function browserCommand(file: string): string {
  return `openssl x509 -in ${/^[A-Za-z0-9._\/-]+$/.test(file) ? file : `'${file.replace(/'/g, `'\\''`)}'`} -noout -text -fingerprint -sha256`;
}
