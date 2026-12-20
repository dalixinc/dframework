// Real answers from Cloudflare and Google, saved in samples/ on 20 December 2026, so no test needs the internet.
import { describe, expect, it } from 'vitest';
import type { DigOptions } from './digOptions';
import { onlineSummary, readDnsJson, toneFor, typeName, type DnsJson } from './dnsJson';
import any from './samples/cloudflare-any.json';
import dnssec from './samples/cloudflare-dnssec.json';
import mx from './samples/cloudflare-mx.json';
import nxdomain from './samples/cloudflare-nxdomain.json';
import googleA from './samples/google-a.json';
import ptr from './samples/google-ptr.json';

const options = (change: Partial<DigOptions> = {}): DigOptions => ({ name: 'example.com', type: 'A', server: '', flags: [], timeout: 5, ...change });

describe('reading DNS JSON', () => {
  it('reads a NOERROR answer into the desktop table columns', () => {
    const { records, summary } = readDnsJson(mx as DnsJson, options({ type: 'MX' }));
    expect(records).toEqual([{ section: 'Answer', name: 'example.com', ttl: 98, dnsClass: 'IN', type: 'MX', data: '0 .' }]);
    expect(summary).toEqual({ status: 'NOERROR', answers: 1, problems: [] });
    expect(toneFor(summary.status)).toBe('good');
  });

  it('reads NXDOMAIN, with the root zone named "." in the authority section', () => {
    const { records, summary } = readDnsJson(nxdomain as DnsJson, options({ name: 'no-such-name.invalid' }));
    expect(summary.status).toBe('NXDOMAIN');
    expect(summary.answers).toBe(0);
    expect(records).toHaveLength(1);
    expect(records[0]).toMatchObject({ section: 'Authority', name: '.', type: 'SOA' });
    expect(toneFor(summary.status)).toBe('warning');
  });

  it('names the signature records of a DNSSEC answer RRSIG', () => {
    const { records } = readDnsJson(dnssec as DnsJson, options({ flags: ['dnssec'] }));
    expect(records.map((r) => r.type)).toEqual(['A', 'A', 'RRSIG']);
  });

  it('shows what comes back for ANY: Cloudflare says NOTIMP, with its note', () => {
    const { records, summary } = readDnsJson(any as DnsJson, options({ type: 'ANY' }));
    expect(records).toEqual([]);
    expect(summary).toEqual({ status: 'NOTIMP', answers: 0, problems: ['EDE(21): Not Supported'] });
    expect(toneFor(summary.status)).toBe('bad');
  });

  it("trims Google's final dots, and reads a reverse lookup", () => {
    expect(readDnsJson(googleA as DnsJson, options()).records[0].name).toBe('example.com');
    const { records } = readDnsJson(ptr as DnsJson, options({ name: '8.8.8.8', flags: ['reverse'] }));
    expect(records).toEqual([{ section: 'Answer', name: '8.8.8.8.in-addr.arpa', ttl: 4200, dnsClass: 'IN', type: 'PTR', data: 'dns.google.' }]);
  });

  it('keeps only the answers for Answer only, and drops TTL and class for Short, as dig prints them', () => {
    const json = nxdomain as DnsJson;
    expect(readDnsJson(json, options({ flags: ['answer-only'] })).records).toEqual([]);
    const short = readDnsJson(mx as DnsJson, options({ flags: ['short'] })).records[0];
    expect(short.ttl).toBeNull();
    expect(short.dnsClass).toBeNull();
  });

  it('accepts a comment as one text, as Google sends it', () => {
    expect(readDnsJson({ Status: 0, Comment: 'Response from 1.2.3.4.' }, options()).summary.problems).toEqual(['Response from 1.2.3.4.']);
  });

  it('names types it knows, and writes the others as dig does', () => {
    expect(typeName(257)).toBe('CAA');
    expect(typeName(99)).toBe('TYPE99');
  });

  it('writes the status line in the desktop style, saying the time is the browser\'s', () => {
    expect(onlineSummary({ status: 'NOERROR', answers: 2, problems: [] }, 31, 'Cloudflare'))
      .toBe('NOERROR  ·  2 answers  ·  31 ms, timed in the browser  ·  asked Cloudflare over HTTPS');
    expect(onlineSummary({ status: 'NOTIMP', answers: 0, problems: ['x'] }, 5, 'Google'))
      .toBe('NOTIMP  ·  0 answers  ·  5 ms, timed in the browser  ·  asked Google over HTTPS  ·  1 note (see Raw output)');
  });
});
