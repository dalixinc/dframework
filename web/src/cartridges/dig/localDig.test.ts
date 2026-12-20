import { describe, expect, it, vi } from 'vitest';
import { localLookup, lookupUrl, probe } from './localDig';

const json = (body: unknown, status = 200) =>
  new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json; charset=utf-8' } });

describe('finding Local dig', () => {
  it('treats a 404, a page that is not JSON, or no network as no local endpoint', async () => {
    expect(await probe(vi.fn(async () => new Response('Not found', { status: 404 })))).toEqual({ kind: 'none' });
    expect(await probe(vi.fn(async () => new Response('<!DOCTYPE html>', { status: 200, headers: { 'Content-Type': 'text/html' } }))))
      .toEqual({ kind: 'none' });
    expect(await probe(vi.fn(async () => json({ something: 'else' })))).toEqual({ kind: 'none' });
    expect(await probe(vi.fn(async () => {
      throw new TypeError('Failed to fetch');
    }))).toEqual({ kind: 'none' });
  });

  it('asks with a relative address, so it works when the app is in a folder', async () => {
    const fetcher = vi.fn(async () => json({ localDig: true, digFound: true }));
    expect(await probe(fetcher)).toEqual({ kind: 'ready' });
    expect(fetcher).toHaveBeenCalledWith('./dframework-api/status', expect.anything());
  });

  it("passes on the server's words when dig isn't installed", async () => {
    const fetcher = vi.fn(async () => json({ localDig: true, digFound: false, missingDig: "dig was not found on this computer's PATH. Install it" }));
    expect(await probe(fetcher)).toEqual({ kind: 'no-dig', missingDig: "dig was not found on this computer's PATH. Install it" });
  });
});

describe('a local lookup', () => {
  it('sends the options by the names the server knows', () => {
    const url = lookupUrl({ name: 'example.com', type: 'MX', server: '1.1.1.1', flags: ['short', 'dnssec'], timeout: 5 }, 'run-1');
    expect(url).toBe('./dframework-api/dig?name=example.com&type=MX&timeout=5&run=run-1&server=1.1.1.1&flags=short%2Cdnssec');
  });

  it('returns what the server answers, refusals included', async () => {
    const fetcher = vi.fn(async () => json({ ok: false, refused: true, error: "A name can't start with -, + or @" }, 400));
    const answer = await localLookup({ name: '-f', type: 'A', server: '', flags: [], timeout: 5 }, 'run-2', fetcher);
    expect(answer).toMatchObject({ ok: false, error: "A name can't start with -, + or @" });
  });
});
