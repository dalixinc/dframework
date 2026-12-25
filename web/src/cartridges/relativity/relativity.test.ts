// Special Relativity's engine in DFramework Web: the same numbers and words as the desktop's.

import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { describe, expect, it } from 'vitest';
import {
  TEXT, atYourSpeed, backgroundSections, curve, factor, fraction, lengthText, lorentzFactor, lorentzFactorText,
  markText, number, parseBackground, percent, readSpeed, relativity, speedText, timeText,
} from './relativity';

// The tests run in web/, beside the desktop's modules.
const JAVA = resolve(process.cwd(), '..', 'dframework-relativity-core/src/main/java/com/dframework/relativity');
const javaText = readFileSync(resolve(JAVA, 'RelativityText.java'), 'utf8');
const javaBackground = readFileSync(resolve(JAVA, 'RelativityBackground.java'), 'utf8');

/** A Java string constant, with its + joins undone. */
function javaConstant(source: string, name: string): string {
  const m = new RegExp(`String ${name} = ((?:"(?:[^"\\\\]|\\\\.)*"\\s*\\+?\\s*)+);`).exec(source);
  if (!m) {
    throw new Error(`${name} isn't in the Java`);
  }
  return [...m[1].matchAll(/"((?:[^"\\]|\\.)*)"/g)].map((s) => s[1].replaceAll('\\"', '"').replaceAll('%%', '%')).join('');
}

describe('the numbers', () => {
  it('change nothing at rest, and give 5/3 at 0.8', () => {
    expect(lorentzFactor(relativity(0))).toBe(1);
    expect(lorentzFactor(relativity(0.8))).toBeCloseTo(5 / 3, 12);
    expect(lorentzFactor(relativity(0.6))).toBeCloseTo(1.25, 12);
  });

  it('refuse speeds outside 0 up to 1', () => {
    expect(() => relativity(1)).toThrow();
    expect(() => relativity(-0.1)).toThrow();
    expect(() => relativity(Number.NaN)).toThrow();
  });

  it('run from rest to the speed of light, closer near the end', () => {
    const points = curve(160);
    expect(points[0]).toEqual([0, 1]);
    expect(points[159][0]).toBe(1);
    expect(points[159][1]).toBe(0);
    expect(points[158][0] - points[157][0]).toBeLessThan(points[1][0] - points[0][0]);
  });

  it('are written as the desktop writes them', () => {
    const at = relativity(0.8);
    expect(speedText(at)).toBe('0.8 of the speed of light: 239,833,966 metres a second');
    expect(lorentzFactorText(at)).toBe('Lorentz factor: 1.6667');
    expect(lengthText(at)).toBe('At rest, the rocket is 10 metres long. Moving, it measures 6.00 metres: 60.0% of its length at rest.');
    expect(timeText(at)).toBe('While 10 seconds pass on the clock at rest, the moving clock shows 6.00 seconds: 60.0% of the time at rest.');
    expect(markText(relativity(0.95))).toBe('0.95: 31.2%');
    expect(fraction(0)).toBe('0.0');
    expect(fraction(0.9999)).toBe('0.9999');
    expect(factor(707.1067)).toBe('707.11');
    expect(factor(1234.5)).toBe('1,234.50');
    expect(percent(0.005)).toBe('0.50%');
  });
});

describe('what is typed', () => {
  it('reads fractions, commas and percentages exactly', () => {
    for (const [typed, speed] of [['0.8', 0.8], ['.8', 0.8], ['0,8', 0.8], ['80%', 0.8], [' 99.99 % ', 0.9999], ['0', 0]] as const) {
      const result = readSpeed(typed);
      expect(result.ok && result.at.speed).toBe(speed);
    }
  });

  it('says why a speed is wrong, in the desktop words', () => {
    const problem = (typed: string) => {
      const result = readSpeed(typed);
      return result.ok ? '' : result.problem;
    };
    expect(problem('')).toBe('Type a speed, such as 0.8.');
    expect(problem('fast')).toBe('"fast" isn\'t a speed. Type a fraction such as 0.8, or a percentage such as 80%.');
    expect(problem('-0.1')).toBe("A speed can't be less than 0.");
    expect(problem('1')).toBe('Nothing with mass reaches the speed of light, so the speed must be less than 1, or 100%.');
    expect(problem('80')).toBe('Nothing with mass reaches the speed of light, so the speed must be less than 1, or 100%. '
      + 'For 80% of the speed of light, type 80%.');
    expect(problem('100%')).toBe(TEXT.TOO_FAST);
  });
});

describe('the words', () => {
  it('are the desktop words, every one', () => {
    for (const [name, text] of Object.entries(TEXT)) {
      if (name.startsWith('BACKGROUND_') || name === 'AT_YOUR_SPEED') {
        continue;
      }
      expect(javaConstant(javaText, name), name).toBe(text);
    }
    expect(javaConstant(javaBackground, 'TITLE')).toBe(TEXT.BACKGROUND_TITLE);
    expect(javaConstant(javaBackground, 'BUTTON')).toBe(TEXT.BACKGROUND_BUTTON);
    expect(javaConstant(javaBackground, 'AT_YOUR_SPEED')).toBe(TEXT.AT_YOUR_SPEED);
  });
});

describe('the background', () => {
  it("is the desktop's own file, then the equations at the speed chosen", () => {
    const sections = backgroundSections(relativity(0.8));
    expect(sections.map((s) => s.heading)).toEqual(['What special relativity says', 'Why a moving clock runs slow',
      'The Lorentz factor', 'Time slows down', 'Length shortens', 'It works both ways', 'Seen in real life',
      'At the speed you chose']);
    expect(sections[2].parts).toContainEqual({ kind: 'equation', text: 'γ = 1 ÷ √(1 − v² ÷ c²)' });
    expect(sections[2].parts.filter((p) => p.kind === 'item').map((p) => p.text.split(' ')[0]))
      .toEqual(['γ,', 'v', 'c', 'v']);
  });

  it('works the equations at the speed chosen, as the desktop does', () => {
    const equations = (speed: number) => atYourSpeed(relativity(speed)).parts.filter((p) => p.kind === 'equation').map((p) => p.text);
    expect(equations(0.8)).toEqual(['v ÷ c = 0.8', '1 − v² ÷ c² = 1 − 0.8² = 0.36', '√0.36 = 0.6', 'γ = 1 ÷ 0.6 = 1.6667']);
    expect(equations(0)).toContain('γ = 1 ÷ 1 = 1.0000');
    expect(equations(0.999999)).toEqual(['v ÷ c = 0.999999', '1 − v² ÷ c² = 1 − 0.999999² = 0.000002',
      '√0.000002 = 0.001414', 'γ = 1 ÷ 0.001414 = 707.11']);
    expect(number(0.4358898943540674)).toBe('0.4359');
  });

  it('reads a file line by line', () => {
    expect(parseBackground('# One\nA paragraph.\n\n= a = b\n- an item\n# Two\nMore.\n')).toEqual([
      { heading: 'One', parts: [{ kind: 'paragraph', text: 'A paragraph.' }, { kind: 'equation', text: 'a = b' },
        { kind: 'item', text: 'an item' }] },
      { heading: 'Two', parts: [{ kind: 'paragraph', text: 'More.' }] },
    ]);
    expect(() => parseBackground('No heading first.')).toThrow();
  });
});
