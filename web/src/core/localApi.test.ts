import { describe, expect, it, vi } from 'vitest';
import { NO_BRIDGE, askBridge, askLocal, effectiveMode, saveMode, savedMode } from './localApi';

const json = (body: unknown, status = 200) =>
  new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json; charset=utf-8' } });

describe('the local bridge', () => {
  it('is not there on a plain static server: a 404, a page that is not JSON, or no answer', async () => {
    expect(await askBridge(vi.fn(async () => new Response('Not found', { status: 404 })))).toEqual(NO_BRIDGE);
    expect(await askBridge(vi.fn(async () => new Response('<!DOCTYPE html>', { headers: { 'Content-Type': 'text/html' } }))))
      .toEqual(NO_BRIDGE);
    expect(await askBridge(vi.fn(async () => {
      throw new TypeError('Failed to fetch');
    }))).toEqual(NO_BRIDGE);
  });

  it('says what a desktop demo offers, asking its own server with a relative address', async () => {
    const fetcher = vi.fn(async () => json({ localDig: true, digFound: true, certs: true, sigKeys: true, gpgFound: false, missingGpg: 'Install gpg' }));
    expect(await askBridge(fetcher)).toEqual({ here: true, localDig: true, digFound: true, certs: true, sigKeys: true,
      gpgFound: false, missingGpg: 'Install gpg' });
    expect(fetcher).toHaveBeenCalledWith('./dframework-api/status', expect.anything());
  });

  it("reads an older demo's answer, which only offers Local dig", async () => {
    expect(await askBridge(vi.fn(async () => json({ localDig: true, digFound: true })))).toMatchObject({ here: true, certs: false, sigKeys: false });
  });

  it('turns a failed request into an answer with the reason', async () => {
    expect(await askLocal('certs?address=x', undefined, vi.fn(async () => new Response('', { status: 502 }))))
      .toEqual({ ok: false, error: 'The local bridge answered 502 without JSON.' });
  });
});

describe('Local or In-browser', () => {
  it('starts with Local where the bridge is, and In-browser elsewhere', () => {
    expect(effectiveMode(null, true)).toBe('local');
    expect(effectiveMode(null, false)).toBe('online');
  });

  it('keeps the choice made, unless Local was chosen and is not there now', () => {
    expect(effectiveMode('online', true)).toBe('online');
    expect(effectiveMode('local', true)).toBe('local');
    expect(effectiveMode('local', false)).toBe('online');
  });

  it("remembers each Cartridge's choice on its own", () => {
    saveMode('com.dframework.certs', 'online');
    saveMode('com.dframework.sig', 'local');
    expect(savedMode('com.dframework.certs')).toBe('online');
    expect(savedMode('com.dframework.sig')).toBe('local');
    expect(savedMode('com.dframework.dig')).toBeNull();
  });
});
