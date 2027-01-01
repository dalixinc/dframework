// "Same idea elsewhere": every place it offers is there, and a lesson that isn't here is never offered.

import { describe, expect, it } from 'vitest';
import { SETS_LESSON } from '../sets/all';
import { TOWERS_LESSON } from '../towers/all';
import { IDEAS, ideasFrom, placeLabel } from './sharedIdeas';

const SETS = 'com.dframework.sets';
const TOWERS = 'com.dframework.towers';

describe('Same idea elsewhere', () => {
  it('names parts as their lessons do, and has each idea once', () => {
    expect(new Set(IDEAS.map((idea) => idea.name)).size).toBe(IDEAS.length);
    for (const place of IDEAS.flatMap((idea) => idea.places)) {
      const lesson = [SETS_LESSON, TOWERS_LESSON].find((each) => each.id === place.lesson)!;
      expect(lesson.boards()[place.part - 1].title()).toBe(place.partName);
    }
  });

  it('offers only lessons that are here', () => {
    expect(ideasFrom(TOWERS, () => false)).toEqual([]);
    expect(ideasFrom(SETS, (id) => id === 'com.dframework.dig')).toEqual([]);
    expect(ideasFrom(TOWERS, (id) => id === SETS)).toHaveLength(3);
    expect(placeLabel(ideasFrom(SETS, (id) => id === TOWERS)[0].places[0])).toBe('Sets and Numbers: part 2, Venn diagrams');
  });
});
