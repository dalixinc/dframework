import { act, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it } from 'vitest';
import { MD5_WARNING } from '../cartridges/sig/hashAlgorithms';
import { GPG_ON_DESKTOP } from '../cartridges/sig/hashReport';
import { ToastProvider } from '../shell/Toasts';
import { SigScreen } from './SigScreen';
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

describe('SigScreen', () => {
  afterEach(() => localStorage.clear());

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

  it('says GPG and the keyring need the desktop', () => {
    open();
    fireEvent.click(screen.getByRole('tab', { name: 'GPG signature' }));
    expect(screen.getByText(GPG_ON_DESKTOP)).toBeTruthy();
    fireEvent.click(screen.getByRole('tab', { name: 'Keys' }));
    expect(screen.getByText(GPG_ON_DESKTOP)).toBeTruthy();
  });
});
