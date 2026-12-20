// The same cases as the desktop's DigCommandTest, so both build the same commands.
import { describe, expect, it } from 'vitest';
import { commandArguments, display, preview, type DigOptions } from './digOptions';

const options = (change: Partial<DigOptions>): DigOptions => ({ name: 'example.com', type: 'A', server: '', flags: [], timeout: 5, ...change });

describe('the dig command', () => {
  it('is the name and type, with nothing else by default', () => {
    expect(display(commandArguments(options({})))).toBe('dig example.com A');
  });

  it('puts the server first, then the flags in the desktop order, then the timeout if it is not 5', () => {
    const args = commandArguments(options({ name: 'gmail.com', type: 'MX', server: '1.1.1.1', flags: ['tcp', 'dnssec', 'trace'], timeout: 10 }));
    expect(display(args)).toBe('dig @1.1.1.1 gmail.com MX +trace +dnssec +tcp +time=10');
  });

  it('uses -x for a reverse lookup and drops the type', () => {
    expect(commandArguments(options({ name: '8.8.8.8', type: 'MX', flags: ['reverse'] }))).toEqual(['dig', '-x', '8.8.8.8']);
  });

  it('drops Answer only when Short is on, and otherwise adds both of its arguments', () => {
    expect(commandArguments(options({ flags: ['short', 'answer-only'] }))).toEqual(['dig', 'example.com', 'A', '+short']);
    expect(commandArguments(options({ flags: ['answer-only'] }))).toEqual(['dig', 'example.com', 'A', '+noall', '+answer']);
  });

  it('quotes anything a shell would interpret', () => {
    expect(display(['dig', 'a b', "it's", '$(rm)', '*'])).toBe("dig 'a b' 'it'\\''s' '$(rm)' '*'");
  });

  it('shows NAME in the preview until a name is typed', () => {
    expect(preview(options({ name: '' }))).toBe('dig NAME A');
  });
});
