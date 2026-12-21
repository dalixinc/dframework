import { act, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { MD5_WARNING } from '../cartridges/sig/hashAlgorithms';
import { KEYS_IN_BROWSER } from '../cartridges/sig/gpgVerify';
import { NO_LOCAL, forgetBridge } from '../core/localApi';
import { ToastProvider } from '../shell/Toasts';
import { SigScreen } from './SigScreen';
import { PRIVATE_NOT_SHOWN } from './SigTabs';
import type { ScreenProps } from './screen';

const props: ScreenProps = {
  prefs: { theme: 'light', iconSet: 'spectrum', breadcrumbs: true },
  setPrefs: () => {},
  catalogue: { jewels: [], flat: [] },
  icons: { large: (id) => id, small: (id) => id, set: 'spectrum', dark: false },
};

const ABC = 'ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad';

function open() {
  render(<ToastProvider><SigScreen {...props} /></ToastProvider>);
}

async function choose(label: string, file: File) {
  await act(async () => {
    fireEvent.change(screen.getByLabelText(label), { target: { files: [file] } });
  });
}

const expected = () => screen.getByLabelText('Expected hash') as HTMLTextAreaElement;
const algorithm = () => screen.getByLabelText('Algorithm') as HTMLSelectElement;

async function check() {
  await act(async () => {
    fireEvent.click(screen.getByRole('button', { name: 'Check' }));
  });
  await waitFor(() => expect((screen.getByRole('button', { name: 'Check' }) as HTMLButtonElement).disabled).toBe(false));
}

const json = (body: unknown) => new Response(JSON.stringify(body), { headers: { 'Content-Type': 'application/json' } });

/** A desktop demo's bridge, with one key pair on the keyring. */
function desktopBridge() {
  const row = (kind: 'public' | 'private') => ({
    kind, label: kind === 'public' ? 'Public key' : 'Private key', owner: 'Web Tester <web@example.test>',
    fingerprint: '7B9323437CA23E6E8CA36224FEF4962B2335FFC3', keyId: 'FEF4962B2335FFC3', algorithm: 'ed25519',
    state: 'Valid, no expiry', uses: 'Sign', details: [['Fingerprint', '7B93 2343 …']],
  });
  const fetcher = vi.fn(async (url: string) => {
    if (url.endsWith('status')) {
      return json({ localDig: true, digFound: true, certs: true, sigKeys: true, gpgFound: true });
    }
    if (url.endsWith('sig/keys')) {
      return json({ ok: true, statusText: '1 public key and 1 private key on your keyring.', keys: [row('public'), row('private')],
        commands: ['gpg --batch --no-tty --list-keys --with-colons'] });
    }
    return json({ ok: true, armour: '-----BEGIN PGP PUBLIC KEY BLOCK-----\nabc\n-----END PGP PUBLIC KEY BLOCK-----' });
  });
  vi.stubGlobal('fetch', fetcher);
  return fetcher;
}

describe('SigScreen', () => {
  beforeEach(() => forgetBridge());
  afterEach(() => {
    localStorage.clear();
    vi.unstubAllGlobals();
  });

  it('checks a chosen file in the browser: Pass, then Mismatch', async () => {
    open();
    await choose('Choose the file to check', new File(['abc'], 'abc download.txt'));
    expect(screen.getByLabelText('File to check').textContent).toBe('abc download.txt (3 bytes)');
    expect(screen.getByLabelText('Command').textContent).toMatch(/'abc download.txt'/);

    fireEvent.change(expected(), { target: { value: `${ABC.toUpperCase()}  abc download.txt` } });
    await check();
    expect(screen.getByRole('heading', { name: 'Pass' })).toBeTruthy();
    expect(screen.getByLabelText('Computed hash').textContent).toBe(ABC);

    fireEvent.change(expected(), { target: { value: '0'.repeat(64) } });
    await check();
    expect(screen.getByRole('heading', { name: 'Mismatch' })).toBeTruthy();
  });

  it('just works the hash out when nothing is pasted', async () => {
    open();
    await choose('Choose the file to check', new File(['abc'], 'abc.txt'));
    await check();
    expect(screen.getByRole('heading', { name: 'Computed' })).toBeTruthy();
  });

  it('warns about MD5, notes SHA-1, and remembers the choice', () => {
    open();
    fireEvent.change(algorithm(), { target: { value: 'MD5' } });
    expect(screen.getByRole('note').textContent).toBe(MD5_WARNING);
    fireEvent.change(algorithm(), { target: { value: 'SHA-1' } });
    expect(screen.getByRole('note').textContent).toMatch(/SHA-1 can be fooled on purpose/);
    fireEvent.change(algorithm(), { target: { value: 'SHA3-512' } });
    expect(screen.queryByRole('note')).toBeNull();
    expect(localStorage.getItem('dframework.sig.algorithm')).toBe('SHA3-512');
  });

  it('says what is wrong with a pasted hash, and chooses the algorithm a line names', () => {
    open();
    fireEvent.change(expected(), { target: { value: 'd41d8cd98f00b204e9800998ecf8427e' } });
    expect(screen.getByRole('alert').textContent).toMatch(/but a SHA-256 hash has 64. It looks like MD5./);
    fireEvent.change(expected(), { target: { value: 'MD5 (old.zip) = d41d8cd98f00b204e9800998ecf8427e' } });
    expect(algorithm().value).toBe('MD5');
  });

  it("loads a checksum file and picks the chosen file's line", async () => {
    open();
    await choose('Choose the file to check', new File(['abc'], 'abc.iso'));
    await choose('Choose the checksum file', new File([`${'1'.repeat(64)}  other.iso\n${ABC} *abc.iso\n`], 'SHA256SUMS'));
    expect(screen.getByLabelText('Checksum file lines').querySelectorAll('li')).toHaveLength(2);
    expect(expected().value).toBe(ABC);
    await check();
    expect(screen.getByRole('heading', { name: 'Pass' })).toBeTruthy();
  });

  it('checks a GPG signature in the browser, and asks for the key file first', async () => {
    open();
    fireEvent.click(screen.getByRole('tab', { name: 'GPG signature' }));
    await choose('Choose the file to check', new File(['abc'], 'abc.iso'));
    await act(async () => {
      fireEvent.click(screen.getByRole('button', { name: 'Verify' }));
    });
    expect(screen.getByRole('status').textContent).toBe('Choose its signature file (.asc, .sig or .gpg).');
    expect(screen.getByLabelText('Command').textContent).toContain('--verify FILE.asc abc.iso');
  });

  it("says In-browser that a browser can't read the keyring, and why Local is off", async () => {
    vi.stubGlobal('fetch', vi.fn(async () => new Response('Not found', { status: 404 })));
    open();
    fireEvent.click(screen.getByRole('tab', { name: 'Keys' }));
    expect(screen.getByText(KEYS_IN_BROWSER)).toBeTruthy();
    await waitFor(() => expect(screen.getByText(NO_LOCAL)).toBeTruthy());
    expect((screen.getByRole('radio', { name: 'Local' }) as HTMLInputElement).disabled).toBe(true);
  });

  it('lists the keyring in Local mode, with a key or a padlock, and shows only public keys', async () => {
    const fetcher = desktopBridge();
    open();
    fireEvent.click(screen.getByRole('tab', { name: 'Keys' }));
    const table = await screen.findByRole('table', { name: 'Keys on your GPG keyring' });
    expect((screen.getByRole('radio', { name: 'Local' }) as HTMLInputElement).checked).toBe(true);
    const icons = [...table.querySelectorAll('tbody img')].map((i) => i.getAttribute('src'));
    expect(icons).toEqual(['key', 'lock']);
    expect(screen.getByLabelText('Command').textContent).toBe('gpg --batch --no-tty --list-keys --with-colons');

    const [publicRow, privateRow] = table.querySelectorAll('tbody tr');
    await act(async () => {
      fireEvent.doubleClick(publicRow);
    });
    expect((await screen.findByText(/BEGIN PGP PUBLIC KEY BLOCK/)).tagName).toBe('PRE');
    expect(fetcher).toHaveBeenCalledWith('./dframework-api/sig/key?fingerprint=7B9323437CA23E6E8CA36224FEF4962B2335FFC3', expect.anything());

    const asked = fetcher.mock.calls.length;
    await act(async () => {
      fireEvent.doubleClick(privateRow);
    });
    expect(screen.getByText(PRIVATE_NOT_SHOWN)).toBeTruthy();
    expect(fetcher.mock.calls.length).toBe(asked);   // a private key isn't even asked for
  });
});
