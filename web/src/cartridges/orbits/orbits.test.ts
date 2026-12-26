// Orbits' engine in DFramework Web: the same numbers and words as the desktop's.

import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { describe, expect, it } from 'vitest';
import { planet } from '../escape/escape';
import {
  TEXT, backgroundSections, circularPeriod, circularSpeed, curve, escapeCurve, escapeVelocity, graphSeconds,
  heightAt, highestPoint, kilometres, kind, landingAngle, lowestPoint, orbit, path, pathText, period, readHeight,
  speedFarAway, speedsText, timeToLand, verdictText, withSpeed,
} from './orbits';

// The tests run in web/, beside the desktop's modules.
const JAVA = resolve(process.cwd(), '..', 'dframework-orbits-core/src/main/java/com/dframework/orbits');
const javaText = readFileSync(resolve(JAVA, 'OrbitText.java'), 'utf8');
const javaBackground = readFileSync(resolve(JAVA, 'OrbitBackground.java'), 'utf8');
const backgroundFile = readFileSync(resolve(process.cwd(), '..',
  'dframework-orbits-core/src/main/resources/com/dframework/orbits/background.txt'), 'utf8');

/** A Java string constant, with its + joins undone. */
function javaConstant(source: string, name: string): string {
  const m = new RegExp(`String ${name} = ((?:"(?:[^"\\\\]|\\\\.)*"\\s*\\+?\\s*)+);`).exec(source);
  if (!m) {
    throw new Error(`${name} isn't in the Java`);
  }
  return [...m[1].matchAll(/"((?:[^"\\]|\\.)*)"/g)].map((s) => s[1].replaceAll('\\"', '"')).join('');
}

const earth = planet('EARTH');
const at400 = orbit(earth, 400_000, 0);

describe("Orbits' numbers", () => {
  it('are about 7.8 and 11.0 kilometres a second from low Earth orbit', () => {
    const low = orbit(earth, 200_000, 0);
    expect(circularSpeed(low)).toBeCloseTo(7_788, -1);
    expect(escapeVelocity(low)).toBeCloseTo(11_015, -1);
    expect(escapeVelocity(low) / circularSpeed(low)).toBeCloseTo(Math.SQRT2, 12);
    expect(circularPeriod(low) / 60).toBeCloseTo(88.3, 0);
  });

  it('give each speed its path', () => {
    expect(kind(withSpeed(at400, 7_000))).toBe('fallsBack');
    expect(kind(withSpeed(at400, circularSpeed(at400)))).toBe('circle');
    expect(kind(withSpeed(at400, 9_000))).toBe('ellipse');
    expect(kind(withSpeed(at400, escapeVelocity(at400)))).toBe('parabola');
    expect(kind(withSpeed(at400, 12_000))).toBe('hyperbola');
    expect(kind(orbit(earth, 35_786_000, 2_900))).toBe('lowEllipse');
  });

  it('are the desktop numbers', () => {
    const falls = withSpeed(at400, 7_000);
    expect(timeToLand(falls)).toBeGreaterThan(60);
    expect(landingAngle(falls)).toBeGreaterThan(1);
    expect(heightAt(falls, timeToLand(falls) + 1)).toBe(0);
    const ellipse = withSpeed(at400, 9_000);
    expect(heightAt(ellipse, period(ellipse) / 2)).toBeCloseTo(highestPoint(ellipse), 0);
    expect(lowestPoint(orbit(earth, 35_786_000, 2_900))).toBeGreaterThan(0);
    expect(speedFarAway(withSpeed(at400, 12_000))).toBeCloseTo(Math.sqrt(12_000 ** 2 - escapeVelocity(at400) ** 2), 6);
    expect(curve(ellipse, 10)).toHaveLength(10);
    expect(escapeCurve(ellipse, 10)[9][1]).toBeGreaterThan(400_000);
    expect(graphSeconds(ellipse)).toBe(period(ellipse));
    const out = path(withSpeed(at400, 12_000), 20, 3 * 6_771_000);
    expect(Math.hypot(...out[19])).toBeCloseTo(3 * 6_771_000, -1);
  });
});

describe("Orbits' words", () => {
  it('are the desktop words, every one', () => {
    for (const [name, value] of Object.entries(TEXT)) {
      if (name === 'BACKGROUND_TITLE') {
        expect(value).toBe(javaConstant(javaBackground, 'TITLE'));
      } else if (name === 'FOR_YOUR_ORBIT') {
        expect(value).toBe(javaConstant(javaBackground, 'FOR_YOUR_ORBIT'));
      } else if (name !== 'BACKGROUND_BUTTON') {
        expect(value, name).toBe(javaConstant(javaText, name));
      }
    }
  });

  it('are written as the desktop writes them', () => {
    expect(speedsText(withSpeed(at400, 7_000))).toBe('400 kilometres above Earth: circular orbital speed 7.67, '
      + 'escape velocity 10.85 kilometres a second');
    expect(speedsText(orbit(planet('MOON'), 0, 0))).toMatch(/^At the Moon's surface: /);
    expect(verdictText(withSpeed(at400, 7_000))).toContain('falls back');
    expect(verdictText(withSpeed(at400, 12_000))).toContain('hyperbola');
    expect(pathText(withSpeed(at400, 9_000))).toMatch(/^Its highest point, on the far side, is /);
    expect(pathText(orbit(earth, 0, 0))).toBe("With no speed, the rocket doesn't leave the ground.");
    expect(kilometres(35_786_000)).toBe('35,786');
  });

  it('read heights as the desktop reads them', () => {
    expect(readHeight('400')).toEqual({ ok: true, metres: 400_000 });
    expect(readHeight(' 35,786 km')).toEqual({ ok: true, metres: 35_786_000 });
    expect(readHeight('35 786 kilometres')).toEqual({ ok: true, metres: 35_786_000 });
    expect(readHeight('0,5')).toEqual({ ok: true, metres: 500 });
    expect(readHeight('')).toEqual({ ok: false, problem: 'Type a height, such as 400.' });
    expect(readHeight('high')).toEqual({ ok: false,
      problem: '"high" isn\'t a height. Type a number of kilometres, such as 400 or 35,786.' });
    expect(readHeight('-3')).toEqual({ ok: false, problem: "A height can't be less than 0." });
    expect(readHeight('100001').ok).toBe(false);
  });

  it("are the desktop's own background, then the formulas for what was chosen", () => {
    const sections = backgroundSections(withSpeed(at400, 7_000), backgroundFile);
    expect(sections.map((s) => s.heading)).toEqual(['An orbit is falling', 'What circular orbital speed is',
      'Why a slower rocket falls back', "Why a faster rocket's path is an ellipse",
      'Why escape velocity is about 1.414 times circular orbital speed', 'What the tutorial leaves out',
      'For the planet, height and speed you chose']);
    const last = sections[sections.length - 1].parts.map((p) => p.text);
    expect(last).toContain('= √58,869,081 = 7,673 metres a second');
    expect(last).toContain('escape velocity = √2 × 7,673 = 10,851 metres a second');
  });
});
