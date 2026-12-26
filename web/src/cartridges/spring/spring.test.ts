// Spring and Spring Boot's engine in DFramework Web: the desktop's tour, words and How it works.

import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { describe, expect, it } from 'vitest';
import {
  TEXT, back, backgroundSections, choose, codeText, hasBack, hasNext, moving, next, parseTour, partButton, parts,
  pictureLabel, placeStep, startAgain, startingPlace, stepHeading, stepIndex,
} from './spring';

// The tests run in web/, beside the desktop's modules.
const JAVA = resolve(process.cwd(), '..', 'dframework-spring-core/src/main/java/com/dframework/spring');
const javaText = readFileSync(resolve(JAVA, 'SpringText.java'), 'utf8');
const javaBackground = readFileSync(resolve(JAVA, 'SpringBackground.java'), 'utf8');
const javaRelativityBackground = readFileSync(resolve(process.cwd(), '..',
  'dframework-relativity-core/src/main/java/com/dframework/relativity/RelativityBackground.java'), 'utf8');
const tourFile = readFileSync(resolve(process.cwd(), '..',
  'dframework-spring-core/src/main/resources/com/dframework/spring/tour.txt'), 'utf8');

/** A Java string constant, with its + joins undone. */
function javaConstant(source: string, name: string): string {
  const m = new RegExp(`String ${name} = ((?:"(?:[^"\\\\]|\\\\.)*"\\s*\\+?\\s*)+);`).exec(source);
  if (!m) {
    throw new Error(`${name} isn't in the Java`);
  }
  return [...m[1].matchAll(/"((?:[^"\\]|\\.)*)"/g)].map((s) => s[1].replaceAll('\\"', '"')).join('');
}

describe('the tour', () => {
  it("is the desktop's own file", () => {
    expect(parts().map((p) => p.id)).toEqual(['spring', 'boot', 'stream', 'task']);
    expect(parts(tourFile)).toEqual(parts());
    expect(parts().map((p) => p.steps.length)).toEqual([10, 8, 10, 8]);
  });

  it('keeps bars in what a move carries', () => {
    expect(parts()[2].steps[1].move?.what).toBe('orders = http | transform | jdbc');
  });

  it('names the line of a mistake', () => {
    const good = 'part p | A | About.\ngrid 2 1\nbox a 0 0 | A | a\nbox b 1 0 outside | B | b\nlink a b\n'
      + 'step First\nlit a\nmove a b | it\nsay Hi.\n';
    expect(parseTour(good)[0].boxes[1].outside).toBe(true);
    expect(() => parseTour(good.replace('move a b', 'move a a'))).toThrow(/line 8: there's no link between a and a/);
    expect(() => parseTour(good.replace('box b 1 0', 'box b 0 0'))).toThrow(/line 4: b is in the same cell as a/);
    expect(() => parseTour(good.replace('lit a', 'lit c'))).toThrow(/nothing called c/);
    expect(() => parseTour(good.replace('say Hi.\n', ''))).toThrow(/says nothing/);
  });
});

describe('the place', () => {
  it('keeps each part’s step', () => {
    let place = startingPlace();
    expect(hasBack(place)).toBe(false);
    place = next(next(next(place)));
    place = choose(place, 2);
    expect(stepIndex(place)).toBe(0);
    place = next(place);
    place = choose(place, 0);
    expect(placeStep(place).title).toBe('A request arrives');
    place = choose(place, 2);
    expect(stepIndex(place)).toBe(1);
  });

  it('stops at either end and starts again', () => {
    let place = choose(startingPlace(), 3);
    place = back(place);
    expect(stepIndex(place)).toBe(0);
    for (let i = 0; i < 20; i++) {
      place = next(place);
    }
    expect(stepIndex(place)).toBe(7);
    expect(hasNext(place)).toBe(false);
    expect(stepIndex(startAgain(place))).toBe(0);
  });
});

describe('the words', () => {
  it("are the desktop's", () => {
    for (const name of ['INTRO', 'PARTS_LABEL', 'PARTS_HELP', 'BACK', 'NEXT', 'START_AGAIN', 'START_AGAIN_HELP',
      'IN_CODE', 'MOVING'] as const) {
      expect(TEXT[name], name).toBe(javaConstant(javaText, name));
    }
    expect(TEXT.BACKGROUND_TITLE).toBe(javaConstant(javaBackground, 'TITLE'));
    expect(TEXT.WHERE_YOU_ARE).toBe(javaConstant(javaBackground, 'WHERE_YOU_ARE'));
    expect(TEXT.BACKGROUND_BUTTON).toBe(javaConstant(javaRelativityBackground, 'BUTTON'));
  });

  it('say where you are', () => {
    const place = next(next(next(startingPlace())));
    expect(stepHeading(place)).toBe('Step 4 of 10: A request arrives');
    expect(moving(placeStep(place))).toBe('Moving now: GET /orders/42');
    expect(codeText(placeStep(place))).toBe('In code: GET /orders/42');
    expect(partButton(1, parts()[1])).toBe('2. Spring Boot');
    expect(pictureLabel(place)).toMatch(/^Spring\. Step 4 of 10/);
  });

  it('give How it works, ending with where you are', () => {
    const sections = backgroundSections(next(choose(startingPlace(), 2)));
    expect(sections.map((s) => s.heading)).toEqual(['What Spring is', 'What Spring Boot adds',
      'What Spring Cloud Data Flow adds', 'Streams', 'Tasks', 'What the tutorial leaves out', 'Where you are']);
    const where = sections[sections.length - 1].parts;
    expect(where[0].text).toMatch(/^You're on part 3, Data Flow: stream/);
    expect(where.filter((p) => p.text.endsWith("(you're here)")).map((p) => p.text))
      .toEqual(["2. Define the stream (you're here)"]);
  });
});
