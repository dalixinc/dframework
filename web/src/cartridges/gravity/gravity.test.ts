// General Relativity's engine in DFramework Web: the same numbers and words as the desktop's.

import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { describe, expect, it } from 'vitest';
import {
  BODIES, TEXT, backgroundSections, body, clockRate, dropTime, earthMasses, everyChoice, explainText, fasterBy,
  microseconds, microsecondsADay, numbersText, partButton, parts, readDistance, slowAtSurface, startingPlace,
  sunBendArcseconds, whereYouAre,
} from './gravity';
import type { Place } from './gravity';

// The tests run in web/, beside the desktop's modules.
const JAVA = resolve(process.cwd(), '..', 'dframework-gravity-core/src/main/java/com/dframework/gravity');
const javaText = readFileSync(resolve(JAVA, 'GravityText.java'), 'utf8');
const javaBackground = readFileSync(resolve(JAVA, 'GravityBackground.java'), 'utf8');
const backgroundFile = readFileSync(resolve(process.cwd(), '..',
  'dframework-gravity-core/src/main/resources/com/dframework/gravity/background.txt'), 'utf8');

/** A Java string constant, with its + joins undone. */
function javaConstant(source: string, name: string): string {
  const m = new RegExp(`String ${name} = ((?:"(?:[^"\\\\]|\\\\.)*"\\s*\\+?\\s*)+);`).exec(source);
  if (!m) {
    throw new Error(`${name} isn't in the Java`);
  }
  return [...m[1].matchAll(/"((?:[^"\\]|\\.)*)"/g)].map((s) => s[1].replaceAll('\\"', '"')).join('');
}

const at = (change: Partial<Place>): Place => ({ ...startingPlace(), ...change });

describe('General Relativity, the words', () => {
  it('has every word the desktop has, the same', () => {
    const names = [...javaText.matchAll(/String ([A-Z_]+) =/g)].map((m) => m[1]);
    expect(names.length).toBeGreaterThan(40);
    for (const name of names) {
      expect(TEXT[name as keyof typeof TEXT], name).toBe(javaConstant(javaText, name));
    }
    expect(TEXT.BACKGROUND_TITLE).toBe(javaConstant(javaBackground, 'TITLE'));
    // The button is Special Relativity's own, as on the desktop.
    expect(javaBackground).toContain('String BUTTON = RelativityBackground.BUTTON;');
    expect(TEXT.BACKGROUND_BUTTON).toBe('How it works');
    expect(TEXT.WHERE_YOU_ARE).toBe(javaConstant(javaBackground, 'WHERE_YOU_ARE'));
  });

  it('gives the same numbers in words as the desktop', () => {
    expect(numbersText(at({}))).toBe('Let go 1.5 metres above the floor, the ball reaches it after 0.55 seconds, in both.');
    expect(numbersText(at({ part: 'CURVED_SPACETIME' })))
      .toBe('Earth: 5.972 × 10²⁴ kilograms. At its surface, clocks run slow by 0.70 parts in a billion.');
    expect(numbersText(at({ part: 'CURVED_SPACETIME', body: 'SUN' }))).toBe("The Sun: 1.988 × 10³⁰ kilograms, 333,000 "
      + "times Earth's mass. At its surface, clocks run slow by 2.1 parts in a million.");
    expect(numbersText(at({ part: 'CURVED_SPACETIME', body: 'MOON' }))).toContain("0.0123 of Earth's mass");
    expect(numbersText(at({ part: 'LIGHT_BENDING' })))
      .toBe("Passing 1 Sun radius from its centre, at the Sun's edge, starlight bends by 1.75 seconds of arc.");
    expect(numbersText(at({ part: 'LIGHT_BENDING', closest: 2.5 })))
      .toBe('Passing 2.50 Sun radii from its centre, starlight bends by 0.70 seconds of arc.');
    expect(numbersText(at({ part: 'TIME_DILATION' }))).toBe("At 20,200 kilometres up, a clock runs faster than one "
      + "at Earth's surface by 0.53 parts in a billion: 45.7 microseconds a day.");
    expect(numbersText(at({ part: 'TIME_DILATION', height: 0 }))).toContain('same rate');
    expect(parts(6.96e-10)).toBe('0.70 parts in a billion');
    expect(parts(2.12e-6)).toBe('2.1 parts in a million');
    expect(parts(2.0e-8)).toBe('20 parts in a billion');
    expect(microseconds(45.73)).toBe('45.7 microseconds');
    expect(microseconds(3.214)).toBe('3.21 microseconds');
    expect(partButton('EQUIVALENCE')).toBe('1. Equivalence principle');
    expect(partButton('TIME_DILATION')).toBe('4. Time dilation');
  });

  it('says the formulas with every letter in words, and 1919', () => {
    expect(TEXT.CLOCK_NOTE).toContain('√(1 − 2 × G × M ÷ (r × c × c))');
    for (const words of ['G is the gravitational constant', "M is Earth's mass", "r is the distance from Earth's "
      + 'centre', 'radius plus the height', 'c is the speed of light']) {
      expect(TEXT.CLOCK_NOTE).toContain(words);
    }
    expect(TEXT.LIGHT_NOTE).toContain('4 × G × M ÷ (c × c × b)');
    expect(TEXT.LIGHT_NOTE).toContain('1919');
    expect(explainText(at({ part: 'TIME_DILATION' }))).toContain('Satellite navigation');
  });

  it('reads how close the starlight passes as the desktop does', () => {
    expect(readDistance('1')).toEqual({ ok: true, sunRadii: 1 });
    expect(readDistance('2,5')).toEqual({ ok: true, sunRadii: 2.5 });
    expect(readDistance(' 3.25 Sun radii ')).toEqual({ ok: true, sunRadii: 3.25 });
    expect(readDistance('1 sun radius')).toEqual({ ok: true, sunRadii: 1 });
    expect(readDistance('')).toEqual({ ok: false, problem: TEXT.NO_DISTANCE });
    expect(readDistance('near'))
      .toEqual({ ok: false, problem: '"near" isn\'t a distance. Type a number of Sun radii, such as 1 or 2.5.' });
    expect(readDistance('0.5')).toEqual({ ok: false, problem: TEXT.TOO_CLOSE });
    expect(readDistance('11')).toEqual({ ok: false, problem: TEXT.TOO_FAR });
  });
});

describe('General Relativity, the numbers', () => {
  it('bends starlight 1.75 seconds of arc at the Sun’s edge, and half as much twice as far', () => {
    expect(sunBendArcseconds(1)).toBeCloseTo(1.751, 3);
    expect(sunBendArcseconds(2)).toBeCloseTo(sunBendArcseconds(1) / 2, 9);
  });

  it('runs a clock at satellite navigation’s height about 45.7 microseconds a day fast', () => {
    expect(microsecondsADay(20_200_000)).toBeGreaterThan(45);
    expect(microsecondsADay(20_200_000)).toBeLessThan(46.5);
    expect(fasterBy(body('EARTH'), 0)).toBe(0);
    expect(slowAtSurface(body('EARTH'))).toBeCloseTo(6.96e-10, 11);
    expect(slowAtSurface(body('SUN'))).toBeCloseTo(2.12e-6, 8);
    expect(clockRate(body('EARTH'), 1e30)).toBe(1);
  });

  it('drops the ball in the same time either way, and weighs the Sun at 333,000 Earths', () => {
    expect(dropTime()).toBeCloseTo(0.553, 3);
    expect(Math.round(earthMasses(body('SUN')) / 1000)).toBe(333);
    expect(BODIES.map((b) => b.id)).toEqual(['MOON', 'EARTH', 'JUPITER', 'SUN']);
    expect(everyChoice().length).toBeGreaterThan(10);
  });
});

describe('General Relativity, how it works', () => {
  it('reads the desktop’s own background, then says where you are', () => {
    const sections = backgroundSections(at({}), backgroundFile);
    expect(sections.map((s) => s.heading)).toEqual(['What general relativity adds to special relativity',
      'The equivalence principle', 'Why gravity is curved spacetime', 'Why light bends',
      'Why a clock lower down runs slower', 'What the tutorial leaves out', 'Where you are: the equivalence principle']);
    const all = sections.flatMap((s) => s.parts).map((p) => p.text).join(' ');
    for (const words of ['1.75 seconds of arc', '1919', '20,200 kilometres', 'c is the speed of light']) {
      expect(all).toContain(words);
    }
  });

  it('works the formulas for the part shown', () => {
    const light = whereYouAre(at({ part: 'LIGHT_BENDING' }));
    expect(light.heading).toBe('Where you are: light bending');
    expect(light.parts.some((p) => p.text.endsWith('radians = 1.75 seconds of arc'))).toBe(true);
    const clocks = whereYouAre(at({ part: 'TIME_DILATION' }));
    expect(clocks.parts[clocks.parts.length - 1].text).toContain('45.7 microseconds a day');
    expect(clocks.parts.some((p) => p.text.includes('26,571,000 metres'))).toBe(true);
    expect(whereYouAre(at({ part: 'CURVED_SPACETIME', body: 'JUPITER' })).parts[0].text).toMatch(/^Jupiter: /);
  });
});
