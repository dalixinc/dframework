import { describe, expect, it } from 'vitest';
import { command, display, hostSystem, size, status } from './hashReport';

describe('hashReport', () => {
  it('gives the command that does the same on each system, as HashReport.command does', () => {
    expect(display(command('SHA-256', 'my disk.iso', 'linux'))).toBe("sha256sum 'my disk.iso'");
    expect(display(command('SHA3-256', 'x.iso', 'linux'))).toBe('openssl dgst -sha3-256 x.iso');
    expect(display(command('SHA-512/256', 'x.iso', 'macos'))).toBe('shasum -a 512256 x.iso');
    expect(display(command('MD5', 'x.iso', 'macos'))).toBe('md5 x.iso');
    expect(display(command('SHA-256', 'x.iso', 'windows'))).toBe('certutil -hashfile x.iso SHA256');
    expect(display(command('SHA-224', 'x.iso', 'windows'))).toBe('openssl dgst -sha224 x.iso');
  });

  it('tells systems apart from the browser', () => {
    expect(hostSystem('Mozilla/5.0 (Windows NT 10.0; Win64; x64)')).toBe('windows');
    expect(hostSystem('Mozilla/5.0 (Macintosh; Intel Mac OS X 14_0)')).toBe('macos');
    expect(hostSystem('Mozilla/5.0 (X11; Linux x86_64)')).toBe('linux');
  });

  it('says sizes and results in the same words as the desktop', () => {
    expect(size(1)).toBe('1 byte');
    expect(size(1536)).toBe('1.5 KB');
    expect(size(4 * 1024 ** 3)).toBe('4.0 GB');
    expect(status('pass', 'x.iso', 'SHA-256').text).toBe("x.iso's SHA-256 hash matches. The download is the file the publisher hashed.");
    expect(status('cancelled', 'x.iso', 'SHA-256', 2048)).toMatchObject({ tone: 'warning', headline: 'Cancelled' });
  });
});
