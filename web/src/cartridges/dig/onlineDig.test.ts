import { describe, expect, it, vi } from 'vitest';
import type { DigOptions } from './digOptions';
import { expandIpv6, onlineLookup, onlineNameError, provider, requestUrl, reverseName } from './onlineDig';
import mx from './samples/cloudflare-mx.json';

const options = (change: Partial<DigOptions> = {}): DigOptions => ({ name: 'example.com', type: 'A', server: '', flags: [], timeout: 5, ...change });
const cloudflare = provider('cloudflare');
const google = provider('google');

describe('the online request', () => {
  it('asks each service at its own address', () => {
    expect(requestUrl(cloudflare, options({ type: 'MX' }))).toBe('https://cloudflare-dns.com/dns-query?name=example.com&type=MX');
    expect(requestUrl(google, options())).toBe('https://dns.google/resolve?name=example.com&type=A');
  });

  it('asks for the signature records with DNSSEC', () => {
    expect(requestUrl(google, options({ flags: ['dnssec'] }))).toBe('https://dns.google/resolve?name=example.com&type=A&do=true');
  });

  it('asks for the reversed name, type PTR, in a reverse lookup', () => {
    expect(requestUrl(cloudflare, options({ name: '8.8.8.8', type: 'MX', flags: ['reverse'] })))
      .toBe('https://cloudflare-dns.com/dns-query?name=8.8.8.8.in-addr.arpa&type=PTR');
  });

  it('builds ip6.arpa names one hex digit per label, reversed', () => {
    expect(reverseName('192.0.2.10')).toBe('10.2.0.192.in-addr.arpa');
    expect(reverseName('2001:db8::1')).toBe('1.0.0.0.0.0.0.0.0.0.0.0.0.0.0.0.0.0.0.0.0.0.0.0.8.b.d.0.1.0.0.2.ip6.arpa');
    expect(expandIpv6('::1')).toBe('0'.repeat(31) + '1');
    expect(expandIpv6('2001:4860:4860::8888')).toBe('20014860486000000000000000008888');
    expect(expandIpv6('::ffff:192.0.2.1')).toBe('00000000000000000000ffffc0000201');
    expect(() => expandIpv6('1:2:3')).toThrow();
  });

  it('says an IPv6 address that is still being typed is not one yet, rather than failing', () => {
    // The desktop's rule lets "2001:4860:" through; the ip6.arpa name needs the whole address.
    expect(onlineNameError(options({ name: '2001:4860:', flags: ['reverse'] }))).toBe('A reverse lookup needs an IP address, like 8.8.8.8');
    expect(onlineNameError(options({ name: '2001:4860::8888', flags: ['reverse'] }))).toBeNull();
    expect(onlineNameError(options({ name: '8.8.8.8', flags: ['reverse'] }))).toBeNull();
    expect(onlineNameError(options({ name: '2001:4860:' }))).toBeNull();   // only reverse lookups are built from it
  });

  it('asks Cloudflare for JSON, which it needs, and reads the answer', async () => {
    const fetcher = vi.fn(async () => new Response(JSON.stringify(mx), { status: 200 }));
    const answer = await onlineLookup(cloudflare, options({ type: 'MX' }), new AbortController().signal, fetcher);
    expect(answer.kind).toBe('answer');
    expect(fetcher).toHaveBeenCalledWith('https://cloudflare-dns.com/dns-query?name=example.com&type=MX',
      expect.objectContaining({ headers: { Accept: 'application/dns-json' } }));
  });

  it('says what went wrong when the service refuses', async () => {
    const fetcher = vi.fn(async () => new Response('no', { status: 400, statusText: 'Bad Request' }));
    const answer = await onlineLookup(cloudflare, options(), new AbortController().signal, fetcher);
    expect(answer).toMatchObject({ kind: 'failed', reason: 'Cloudflare answered 400 Bad Request' });
  });

  /** A fetch that waits until it's aborted, as a slow service would. */
  const hanging = vi.fn((_url: string | URL | Request, init?: RequestInit) => new Promise<Response>((_resolve, reject) => {
    init?.signal?.addEventListener('abort', () => reject(new DOMException('Aborted', 'AbortError')));
  }));

  it('stops when Stop is pressed', async () => {
    const stop = new AbortController();
    const pending = onlineLookup(google, options(), stop.signal, hanging as typeof fetch);
    stop.abort();
    expect((await pending).kind).toBe('cancelled');
  });

  it('gives up after the timeout', async () => {
    vi.useFakeTimers();
    try {
      const pending = onlineLookup(google, options({ timeout: 2 }), new AbortController().signal, hanging as typeof fetch);
      await vi.advanceTimersByTimeAsync(2_000);
      expect((await pending).kind).toBe('timeout');
    } finally {
      vi.useRealTimers();
    }
  });

  it('says so when the service cannot be reached', async () => {
    const fetcher = vi.fn(async () => {
      throw new TypeError('Failed to fetch');
    });
    const answer = await onlineLookup(google, options(), new AbortController().signal, fetcher);
    expect(answer).toMatchObject({ kind: 'failed', reason: "Couldn't reach Google: Failed to fetch" });
  });
});
