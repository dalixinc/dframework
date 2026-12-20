// The same cases as the desktop's DigInputTest, with the same messages.
import { describe, expect, it } from 'vitest';
import { allowedName, allowedServer, nameError, serverError } from './digInput';

describe('the input rules', () => {
  it('accept real names', () => {
    for (const ok of ['example.com', 'example.com.', '_dmarc.example.com', '*.example.com', 'localhost', '.', 'xn--bcher-kva.example']) {
      expect(nameError(ok, false), ok).toBeNull();
    }
  });

  it('reject malformed names', () => {
    for (const bad of ['', '-example.com', 'exa mple.com', 'example..com', 'ex-.com', 'a'.repeat(64) + '.com']) {
      expect(nameError(bad, false), bad).not.toBeNull();
    }
    expect(nameError('', false)).toBe('This field is required');
    expect(nameError('a'.repeat(254), false)).toBe('Names are at most 253 characters');
  });

  it('need an IP address for a reverse lookup', () => {
    expect(nameError('8.8.8.8', true)).toBeNull();
    expect(nameError('2001:4860:4860::8888', true)).toBeNull();
    expect(nameError('example.com', true)).toBe('A reverse lookup needs an IP address, like 8.8.8.8');
    expect(nameError('999.1.1.1', true)).not.toBeNull();
  });

  it('block text that dig would read as one of its options', () => {
    // "-f /etc/passwd" would make dig read queries from a local file.
    for (const attempt of ['-f', '+trace', '@evil', '-f /etc/passwd', 'a b', 'x;rm', '$(id)']) {
      expect(allowedName(attempt), attempt).toBe(false);
    }
    for (const attempt of ['-f', '+trace', '@evil']) {
      expect(nameError(attempt, false)).toBe("A name can't start with -, + or @");
      expect(serverError(attempt)).toBe("A server can't start with -, + or @");
      expect(allowedServer(attempt)).toBe(false);
    }
    expect(allowedName('mail-01.example.com')).toBe(true);
  });

  it('let the server be blank, an address or a host', () => {
    expect(serverError('')).toBeNull();
    expect(serverError('1.1.1.1')).toBeNull();
    expect(serverError('dns.google')).toBeNull();
    expect(serverError('not a server')).toBe('Enter an IP address or host name, or leave blank for the system resolver');
  });
});
