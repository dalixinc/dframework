import { act, fireEvent, render, screen, within } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { NO_ENDPOINT } from '../cartridges/dig/localDig';
import mx from '../cartridges/dig/samples/cloudflare-mx.json';
import { ToastProvider } from '../shell/Toasts';
import { DigScreen } from './DigScreen';
import type { ScreenProps } from './screen';

const props: ScreenProps = {
  prefs: { theme: 'light', iconSet: 'spectrum', breadcrumbs: true },
  setPrefs: () => {},
  catalogue: { jewels: [], flat: [] },
  icons: { large: (id) => id, small: (id) => id, set: 'spectrum', dark: false },
};

const json = (body: unknown, status = 200) =>
  new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } });

/** A pretend network: what ./dframework-api/status answers, and what each lookup gets. */
function serve(status: Response | null, answers: Record<string, () => Response> = {}) {
  const fetcher = vi.fn(async (url: string) => {
    if (url === './dframework-api/status') {
      return status ?? new Response('Not found', { status: 404 });
    }
    for (const [start, answer] of Object.entries(answers)) {
      if (url.startsWith(start)) {
        return answer();
      }
    }
    return new Response('Not found', { status: 404 });
  });
  vi.stubGlobal('fetch', fetcher);
  return fetcher;
}

async function open() {
  render(<ToastProvider><DigScreen {...props} /></ToastProvider>);
  await act(async () => {});
}

const source = (name: string) => screen.getByRole('radio', { name }) as HTMLInputElement;
const flag = (name: string) => screen.getByRole('switch', { name }) as HTMLButtonElement;

describe('DigScreen', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('uses Online dig where there is no local endpoint, and says why Local dig is off', async () => {
    serve(null);
    await open();
    expect(source('Online dig').checked).toBe(true);
    expect(source('Local dig').disabled).toBe(true);
    expect(screen.getByText(NO_ENDPOINT)).toBeTruthy();
    expect(screen.getByText(/sends the name you look up to Cloudflare over HTTPS/)).toBeTruthy();
    // No server to choose, and the switches DNS-over-HTTPS can't honour are off.
    expect(screen.queryByLabelText('Server')).toBeNull();
    expect(screen.getByLabelText('Service')).toBeTruthy();
    for (const name of ['Trace', 'TCP', 'No recursion']) {
      expect(flag(name).disabled, name).toBe(true);
    }
    expect(flag('DNSSEC').disabled).toBe(false);
  });

  it("gives the server's install hints when dig isn't installed", async () => {
    serve(json({ localDig: true, digFound: false, missingDig: "dig was not found on this computer's PATH. Install it with winget install ISC.Bind" }));
    await open();
    expect(source('Local dig').disabled).toBe(true);
    expect(screen.getByText(/winget install ISC.Bind/)).toBeTruthy();
  });

  it('starts with Local dig when a demo serves it and dig is installed, and remembers a change', async () => {
    serve(json({ localDig: true, digFound: true }));
    await open();
    expect(source('Local dig').checked).toBe(true);
    expect(screen.getByLabelText('Server')).toBeTruthy();
    expect(flag('Trace').disabled).toBe(false);

    fireEvent.click(source('Online dig'));
    expect(source('Online dig').checked).toBe(true);
    expect(JSON.parse(window.localStorage.getItem('dframework-web.dig')!).source).toBe('online');
  });

  it('looks up online and shows the answers, the status and the address asked', async () => {
    const fetcher = serve(null, { 'https://cloudflare-dns.com/': () => json(mx) });
    await open();
    fireEvent.change(screen.getByLabelText('Name'), { target: { value: 'example.com' } });
    fireEvent.change(screen.getByLabelText('Type'), { target: { value: 'MX' } });
    await act(async () => {
      fireEvent.keyDown(screen.getByLabelText('Name'), { key: 'Enter' });
    });
    expect(fetcher).toHaveBeenCalledWith('https://cloudflare-dns.com/dns-query?name=example.com&type=MX', expect.anything());
    const rows = within(screen.getByRole('table', { name: 'Answers' })).getAllByRole('row');
    expect(rows[1].textContent).toBe('Answerexample.com98INMX0 .');
    expect(screen.getByRole('status').textContent).toMatch(/^NOERROR {2}· {2}1 answer {2}· {2}\d+ ms, timed in the browser {2}· {2}asked Cloudflare over HTTPS$/);
    expect(screen.getByLabelText('Online request').textContent).toBe('https://cloudflare-dns.com/dns-query?name=example.com&type=MX');
    fireEvent.click(screen.getByRole('tab', { name: 'Raw output' }));
    expect(screen.getByLabelText('Raw output').textContent).toContain('"Status": 0');
  });

  it("runs Local dig and shows DNS Dig's own reading of it", async () => {
    const fetcher = serve(json({ localDig: true, digFound: true }), {
      './dframework-api/dig?': () => json({
        ok: true, command: 'dig example.com A', exitCode: 0, cancelled: false, durationMs: 20,
        lines: [';; ANSWER SECTION:', 'example.com.  300  IN  A  192.0.2.1'],
        records: [{ section: 'Answer', name: 'example.com.', ttl: 300, dnsClass: 'IN', type: 'A', data: '192.0.2.1' }],
        statusTone: 'good', statusText: 'NOERROR  ·  1 answer  ·  14 ms  ·  asked 127.0.0.53 over UDP',
      }),
    });
    await open();
    fireEvent.change(screen.getByLabelText('Name'), { target: { value: 'example.com' } });
    expect(screen.getByLabelText('dig command').textContent).toBe('dig example.com A');
    await act(async () => {
      fireEvent.click(screen.getByRole('button', { name: 'Dig' }));
    });
    expect(fetcher.mock.calls.some(([url]) => /^\.\/dframework-api\/dig\?name=example\.com&type=A&timeout=5&run=run-/.test(url))).toBe(true);
    expect(screen.getByRole('status').textContent).toBe('NOERROR  ·  1 answer  ·  14 ms  ·  asked 127.0.0.53 over UDP');
    expect(screen.getByRole('status').className).toContain('tone-good');
    expect(within(screen.getByRole('table', { name: 'Answers' })).getAllByRole('row')).toHaveLength(2);
  });

  it('keeps working while an IPv6 address is typed for an online reverse lookup', async () => {
    serve(null);
    await open();
    fireEvent.click(flag('Reverse (-x)'));
    const dig = screen.getByRole('button', { name: 'Dig' }) as HTMLButtonElement;
    for (const typed of ['2', '2001', '2001:', '2001:4860:', '2001:4860::', '2001:4860::8888']) {
      fireEvent.change(screen.getByLabelText('Name'), { target: { value: typed } });
    }
    expect(dig.disabled).toBe(false);
    expect(screen.getByLabelText('Online request').textContent).toContain('.ip6.arpa&type=PTR');
    fireEvent.change(screen.getByLabelText('Name'), { target: { value: '2001:4860:' } });
    expect(dig.disabled).toBe(true);
  });

  it('keeps Dig off until the name is a real one, and keeps out text dig would read as an option', async () => {
    serve(null);
    await open();
    const dig = screen.getByRole('button', { name: 'Dig' }) as HTMLButtonElement;
    expect(dig.disabled).toBe(true);
    fireEvent.change(screen.getByLabelText('Name'), { target: { value: '-f' } });
    expect((screen.getByLabelText('Name') as HTMLInputElement).value).toBe('');
    fireEvent.change(screen.getByLabelText('Name'), { target: { value: 'example.com' } });
    expect(dig.disabled).toBe(false);
  });
});
