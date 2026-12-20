// Online dig: asks a public DNS-over-HTTPS service straight from the browser, so it needs no server of our
// own and works wherever web/dist is served. It isn't dig, and the screen says so:
//
//   - the service always asks its own resolvers, so the choice is the provider, not a server;
//   - there's no +trace, no choice of TCP, and no way to switch off recursion (rd=0 is ignored);
//   - the answer has no query time, so the time is measured in the browser.
//
// Both services were checked on 19 December 2026: they answer with the same JSON, and allow any website to
// read it (access-control-allow-origin: *). No React here.

import type { DigOptions, FlagKey } from './digOptions';
import { has } from './digOptions';
import { isIpv4 } from './digInput';
import type { DnsJson } from './dnsJson';

/** A DNS-over-HTTPS service. */
export interface Provider {
  id: 'cloudflare' | 'google';
  label: string;
  address: string;
  /** Cloudflare answers 400 without asking for JSON. */
  headers: Record<string, string>;
}

export const PROVIDERS: Provider[] = [
  { id: 'cloudflare', label: 'Cloudflare', address: 'https://cloudflare-dns.com/dns-query', headers: { Accept: 'application/dns-json' } },
  { id: 'google', label: 'Google', address: 'https://dns.google/resolve', headers: {} },
];

export function provider(id: string): Provider {
  return PROVIDERS.find((p) => p.id === id) ?? PROVIDERS[0];
}

/** Switches DNS-over-HTTPS can't honour. They're switched off, with a note, for Online dig. */
export const LOCAL_ONLY_FLAGS: FlagKey[] = ['trace', 'tcp', 'no-recursion'];

/**
 * The name to ask for in a reverse lookup: 8.8.8.8 becomes 8.8.8.8.in-addr.arpa, and an IPv6 address one hex
 * digit per label, reversed, under ip6.arpa. Asking for the plain address with type PTR gets NXDOMAIN.
 */
export function reverseName(address: string): string {
  const ip = address.trim();
  if (isIpv4(ip)) {
    return ip.split('.').reverse().join('.') + '.in-addr.arpa';
  }
  return expandIpv6(ip).split('').reverse().join('.') + '.ip6.arpa';
}

/**
 * What's wrong with the name for an online reverse lookup, beyond the desktop's rules, or null. The desktop
 * lets dig judge an IPv6 address; here it must expand to 32 hex digits to make the ip6.arpa name, so text
 * that's still being typed, such as 2001:4860:, gets the desktop's own message instead.
 */
export function onlineNameError(options: DigOptions): string | null {
  if (!has(options, 'reverse') || isIpv4(options.name.trim())) {
    return null;
  }
  try {
    expandIpv6(options.name.trim());
    return null;
  } catch {
    return 'A reverse lookup needs an IP address, like 8.8.8.8';
  }
}

/** An IPv6 address as its 32 hex digits, with :: filled in and a final IPv4 part (::ffff:1.2.3.4) converted. */
export function expandIpv6(address: string): string {
  let text = address.toLowerCase();
  const lastColon = text.lastIndexOf(':');
  const tail = text.slice(lastColon + 1);
  if (isIpv4(tail)) {
    const [a, b, c, d] = tail.split('.').map(Number);
    const hex = (n: number) => n.toString(16).padStart(2, '0');
    text = text.slice(0, lastColon + 1) + hex(a) + hex(b) + ':' + hex(c) + hex(d);
  }
  const [head, rest] = text.includes('::') ? text.split('::') : [text, null];
  const before = head === '' ? [] : head.split(':');
  const after = rest === null || rest === '' ? [] : rest.split(':');
  const missing = 8 - before.length - after.length;
  const groups = rest === null ? before : [...before, ...Array(Math.max(missing, 0)).fill('0'), ...after];
  if (groups.length !== 8 || groups.some((g) => !/^[0-9a-f]{1,4}$/.test(g))) {
    throw new Error(`Not an IPv6 address: ${address}`);
  }
  return groups.map((g) => g.padStart(4, '0')).join('');
}

/** The exact address asked for, as "Under the hood" shows it. Check {@link onlineNameError} first: it throws for a reverse lookup of something that isn't an address. */
export function requestUrl(p: Provider, options: DigOptions): string {
  const reverse = has(options, 'reverse');
  const params = new URLSearchParams({
    name: reverse ? reverseName(options.name) : options.name.trim(),
    type: reverse ? 'PTR' : options.type,
  });
  if (has(options, 'dnssec')) {
    params.set('do', 'true');   // adds the signature records (RRSIG), on both services
  }
  return `${p.address}?${params.toString()}`;
}

/** How an online lookup ended. */
export type OnlineResult =
  | { kind: 'answer'; url: string; json: DnsJson; ms: number }
  | { kind: 'cancelled'; url: string; ms: number }
  | { kind: 'timeout'; url: string; ms: number }
  | { kind: 'failed'; url: string; ms: number; reason: string };

/**
 * Asks {@code p}, giving up after the form's timeout. {@code stop} cancels it, as the Stop button does.
 * Never throws: every ending is a result.
 */
export async function onlineLookup(
  p: Provider,
  options: DigOptions,
  stop: AbortSignal,
  fetcher: typeof fetch = fetch,
): Promise<OnlineResult> {
  const url = requestUrl(p, options);
  const started = performance.now();
  const ms = () => Math.round(performance.now() - started);
  const controller = new AbortController();
  let timedOut = false;
  const timer = setTimeout(() => {
    timedOut = true;
    controller.abort();
  }, options.timeout * 1000);
  const onStop = () => controller.abort();
  stop.addEventListener('abort', onStop);
  try {
    const response = await fetcher(url, { headers: p.headers, signal: controller.signal, cache: 'no-store' });
    if (!response.ok) {
      return { kind: 'failed', url, ms: ms(), reason: `${p.label} answered ${response.status} ${response.statusText}`.trim() };
    }
    const json = (await response.json()) as DnsJson;
    return { kind: 'answer', url, json, ms: ms() };
  } catch (error) {
    if (timedOut) {
      return { kind: 'timeout', url, ms: ms() };
    }
    if (stop.aborted) {
      return { kind: 'cancelled', url, ms: ms() };
    }
    return { kind: 'failed', url, ms: ms(), reason: `Couldn't reach ${p.label}: ${(error as Error).message}` };
  } finally {
    clearTimeout(timer);
    stop.removeEventListener('abort', onStop);
  }
}
