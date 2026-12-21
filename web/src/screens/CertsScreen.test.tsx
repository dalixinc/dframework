import { readFileSync } from 'node:fs';
import { join } from 'node:path';
import { act, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { BROWSER_CAPTION, LOCAL_CAPTION } from '../cartridges/certs/certReport';
import { NO_LOCAL, forgetBridge } from '../core/localApi';
import { ToastProvider } from '../shell/Toasts';
import { CertsScreen } from './CertsScreen';
import type { ScreenProps } from './screen';

const props: ScreenProps = {
  prefs: { theme: 'light', iconSet: 'spectrum', breadcrumbs: true },
  setPrefs: () => {},
  catalogue: { jewels: [], flat: [] },
  icons: { large: (id) => id, small: (id) => id, set: 'spectrum', dark: false },
};

const samples = join(__dirname, '..', 'cartridges', 'certs', 'samples');
const json = (body: unknown) => new Response(JSON.stringify(body), { headers: { 'Content-Type': 'application/json' } });

function open() {
  render(<ToastProvider><CertsScreen {...props} /></ToastProvider>);
}

const cells = () => [...screen.getByRole('table', { name: 'Certificate chain' }).querySelectorAll('tbody tr')]
  .map((r) => [...r.querySelectorAll('td')].map((td) => td.textContent));

describe('CertsScreen', () => {
  beforeEach(() => forgetBridge());
  afterEach(() => {
    vi.useRealTimers();
    localStorage.clear();
    vi.unstubAllGlobals();
  });

  it('reads a pasted chain in the browser, with each certificate\'s details', async () => {
    // The sample server certificate lasts 90 days from 21 Dec 2026; the test reads it as on 1 Jan 2027.
    vi.useFakeTimers({ toFake: ['Date'], now: new Date('2027-01-01T12:00:00Z') });
    vi.stubGlobal('fetch', vi.fn(async () => new Response('Not found', { status: 404 })));
    open();
    await waitFor(() => expect(screen.getByText(NO_LOCAL)).toBeTruthy());
    fireEvent.change(screen.getByLabelText('Certificates'), { target: { value: readFileSync(join(samples, 'bundle.pem'), 'utf8') } });
    fireEvent.click(screen.getByRole('button', { name: 'Read' }));
    expect(cells().map((r) => [r[0], r[1], r[2], r[4]])).toEqual([
      ['End certificate', 'shop.example.test', 'DFramework Test Intermediate', 'EC 256'],
      ['Intermediate', 'DFramework Test Intermediate', 'DFramework Test Root', 'EC 384'],
      ['Root', 'DFramework Test Root', 'DFramework Test Root', 'RSA 2048'],
    ]);
    expect(screen.getByRole('status').textContent).toMatch(/^Read 3 certificates\. The first to expire is shop\.example\.test, which expires in 79 days\./);
    const details = within(screen.getByRole('region', { name: 'Certificate details' }));
    expect(details.getByText('shop.example.test, *.shop.example.test, 127.0.0.1, 0:0:0:0:0:0:0:1')).toBeTruthy();
    fireEvent.click(screen.getAllByRole('row')[3]);
    expect(details.getByText('Yes (a certificate authority)')).toBeTruthy();
    expect(screen.getByText(BROWSER_CAPTION)).toBeTruthy();
    expect(screen.getByLabelText('Command').textContent).toBe('openssl x509 -in FILE.pem -noout -text -fingerprint -sha256');
  });

  it('reads chosen files, DER as well as PEM, and says when one has expired', async () => {
    open();
    await act(async () => {
      fireEvent.change(screen.getByLabelText('Choose certificate files'), {
        target: { files: [new File([readFileSync(join(samples, 'expired.der'))], 'expired.der')] },
      });
    });
    expect(cells()[0][3]).toMatch(/^Expired \d+ days ago$/);
    expect(screen.getByRole('status').textContent).toMatch(/^Read 1 certificate\. old\.example\.test: Expired/);
    expect(screen.getByRole('status').className).toContain('tone-bad');
  });

  it('says plainly what it was given instead of a certificate', () => {
    open();
    fireEvent.change(screen.getByLabelText('Certificates'), { target: { value: '-----BEGIN PRIVATE KEY-----\nabc\n-----END PRIVATE KEY-----' } });
    fireEvent.click(screen.getByRole('button', { name: 'Read' }));
    expect(screen.getByRole('status').textContent).toMatch(/private key, not a certificate/);
    expect(screen.queryByRole('table')).toBeNull();
  });

  it('inspects a server through the local bridge in Local mode', async () => {
    const fetcher = vi.fn(async (url: string) => url.endsWith('status')
      ? json({ localDig: true, digFound: true, certs: true, sigKeys: true, gpgFound: true })
      : json({ ok: true, command: 'openssl s_client -connect example.com:443 -servername example.com -showcerts',
        statusTone: 'good', statusText: 'Trusted. The chain is valid.', connection: 'TLSv1.3 with TLS_AES_256_GCM_SHA384, in 85 ms',
        chain: [{ role: 'Server', subjectName: 'example.com', issuerName: 'Some CA', expiry: '62 days left', expiryTone: 'neutral',
          key: 'EC 256', sha256: 'AB:CD', pem: '-----BEGIN CERTIFICATE-----', details: [['Role', 'Server']] }] }));
    vi.stubGlobal('fetch', fetcher);
    open();
    await waitFor(() => expect((screen.getByRole('radio', { name: 'Local' }) as HTMLInputElement).checked).toBe(true));
    fireEvent.change(screen.getByLabelText('Server'), { target: { value: 'https://example.com/page' } });
    await act(async () => {
      fireEvent.click(screen.getByRole('button', { name: 'Inspect' }));
    });
    expect(fetcher).toHaveBeenCalledWith('./dframework-api/certs?address=https%3A%2F%2Fexample.com%2Fpage', expect.anything());
    expect(screen.getByRole('status').textContent).toBe('Trusted. The chain is valid.');
    expect(cells()).toEqual([['Server', 'example.com', 'Some CA', '62 days left', 'EC 256']]);
    expect(screen.getByText(LOCAL_CAPTION)).toBeTruthy();
    expect(screen.getByLabelText('Command').textContent).toContain('openssl s_client -connect example.com:443');
    expect(localStorage.getItem('dframework-web.certs.address')).toBe('https://example.com/page');
  });

  it("passes on the bridge's refusal", async () => {
    vi.stubGlobal('fetch', vi.fn(async (url: string) => url.endsWith('status')
      ? json({ localDig: true, certs: true })
      : json({ ok: false, refused: true, error: 'That isn\'t a server address.' })));
    open();
    await waitFor(() => expect((screen.getByRole('radio', { name: 'Local' }) as HTMLInputElement).checked).toBe(true));
    await act(async () => {
      fireEvent.click(screen.getByRole('button', { name: 'Inspect' }));
    });
    expect(screen.getByRole('status').textContent).toBe('That isn\'t a server address.');
  });
});
