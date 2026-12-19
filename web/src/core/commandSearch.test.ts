// The same cases as FuzzyMatcherTest and CommandSearchTest in dframework-core, so the two ports agree.

import { describe, expect, it } from 'vitest';
import { CommandSearch, MAX_RECENT, fuzzyMatch } from './commandSearch';

describe('fuzzyMatch', () => {
  it("needs the query's letters in order", () => {
    expect(fuzzyMatch('fdark', 'FlatLaf Dark')).not.toBeNull();
    expect(fuzzyMatch('kraD', 'FlatLaf Dark')).toBeNull();
    expect(fuzzyMatch('xyz', 'FlatLaf Dark')).toBeNull();
  });

  it('ignores case and spaces', () => {
    expect(fuzzyMatch('FLAT DARK', 'flatlaf dark')).not.toBeNull();
  });

  it('finds a later match when the first is a dead end', () => {
    expect(fuzzyMatch('ka', 'abc kab')).not.toBeNull();
    expect(fuzzyMatch('aa', 'aa')).not.toBeNull();
  });

  it('matches everything with an empty query', () => {
    expect(fuzzyMatch('', 'anything')?.score).toBe(0);
  });

  it('prefers the starts of words', () => {
    expect(fuzzyMatch('fd', 'FlatLaf Dark')?.positions).toEqual([0, 8]);
  });

  it('prefers a whole word to scattered letters', () => {
    expect(fuzzyMatch('dark', 'Dialogs and FlatLaf Dark')?.positions).toEqual([20, 21, 22, 23]);
    expect(fuzzyMatch('dark', 'FlatLaf Dark')!.score).toBeGreaterThan(fuzzyMatch('dark', 'Dialogs and Rocket Kit')!.score);
  });

  it('counts a camelCase hump as a word start', () => {
    expect(fuzzyMatch('ld', 'FlatLafDark')!.score).toBeGreaterThan(fuzzyMatch('ld', 'Foldable')!.score);
  });
});

describe('CommandSearch', () => {
  const commands = ['Theme › Light', 'Theme › Dark', 'Go to › Showcase › Icons', 'Icons › Spectrum Jewels'];
  const search = () => new CommandSearch<string>((c) => c);

  it('lists everything alphabetically for a blank query', () => {
    expect(search().search('', commands).map((hit) => hit.command))
      .toEqual(['Go to › Showcase › Icons', 'Icons › Spectrum Jewels', 'Theme › Dark', 'Theme › Light']);
  });

  it('puts recent commands first, most recent at the top', () => {
    const s = search();
    s.remember('Theme › Light');
    s.remember('Theme › Dark');
    const hits = s.search(' ', commands);
    expect(hits.slice(0, 2).map((hit) => [hit.command, hit.recent]))
      .toEqual([['Theme › Dark', true], ['Theme › Light', true]]);
  });

  it('ranks the best match first', () => {
    expect(search().search('dark', commands)[0].command).toBe('Theme › Dark');
    expect(search().search('go icons', commands)[0].command).toBe('Go to › Showcase › Icons');
  });

  it('remembers only the last few', () => {
    const s = search();
    for (let i = 0; i < MAX_RECENT + 2; i++) {
      s.remember(`command ${i}`);
    }
    expect(s.recent()).toHaveLength(MAX_RECENT);
    expect(s.recent()[0]).toBe(`command ${MAX_RECENT + 1}`);
  });
});
