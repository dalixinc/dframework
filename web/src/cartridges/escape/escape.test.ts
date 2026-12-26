// Escape Velocity's engine in DFramework Web: the same numbers and words as the desktop's.

import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { describe, expect, it } from 'vitest';
import {
  PLANETS, TEXT, backgroundSections, curve, distance, duration, escapeCurve, escapeVelocity, escapeVelocityText,
  escapes, gm, graphSeconds, heightAt, highestPoint, kilometresPerSecond, launch, pathText, planet, readSpeed,
  scientific, speedFarAway, step, tick, timeToLand, timeToTop, verdict, verdictText,
} from './escape';

// The tests run in web/, beside the desktop's modules.
const JAVA = resolve(process.cwd(), '..', 'dframework-escape-core/src/main/java/com/dframework/escape');
const javaText = readFileSync(resolve(JAVA, 'EscapeText.java'), 'utf8');
const javaBackground = readFileSync(resolve(JAVA, 'EscapeBackground.java'), 'utf8');
const javaPlanet = readFileSync(resolve(JAVA, 'Planet.java'), 'utf8');

/** A Java string constant, with its + joins undone. */
function javaConstant(source: string, name: string): string {
  const m = new RegExp(`String ${name} = ((?:"(?:[^"\\\\]|\\\\.)*"\\s*\\+?\\s*)+);`).exec(source);
  if (!m) {
    throw new Error(`${name} isn't in the Java`);
  }
  return [...m[1].matchAll(/"((?:[^"\\]|\\.)*)"/g)].map((s) => s[1].replaceAll('\\"', '"')).join('');
}

const earth = planet('EARTH');
const moon = planet('MOON');
const mars = planet('MARS');

describe('the numbers', () => {
  it('give each planet its escape velocity', () => {
    expect(escapeVelocity(earth)).toBeCloseTo(11_186, -1);
    expect(escapeVelocity(moon)).toBeCloseTo(2_375, -1);
    expect(escapeVelocity(mars)).toBeCloseTo(5_027, -1);
  });

  it("are the desktop's planets", () => {
    for (const p of PLANETS) {
      const m = new RegExp(`${p.id}\\("${p.label}", "${p.possessive}", ([\\d.e]+), ([\\d_]+)\\)`).exec(javaPlanet);
      expect(m, p.id).not.toBeNull();
      expect(Number(m![1]), p.id).toBe(p.mass);
      expect(Number(m![2].replaceAll('_', '')), p.id).toBe(p.radius);
    }
    expect(javaPlanet).toContain('GRAVITATIONAL_CONSTANT = 6.6743e-11;');
  });

  it('say below, at or above', () => {
    expect(verdict(launch(earth, 8_000))).toBe('below');
    expect(verdict(launch(earth, escapeVelocity(earth) + 4))).toBe('at');
    expect(verdict(launch(earth, 15_000))).toBe('above');
    expect(escapes(launch(moon, 3_000))).toBe(true);
    expect(escapes(launch(earth, 3_000))).toBe(false);
    expect(() => launch(earth, -1)).toThrow();
    expect(() => launch(earth, 100_001)).toThrow();
  });

  it('stop the rocket where its speed runs out, and bring it back', () => {
    const at = launch(earth, 8_000);
    const top = earth.radius + highestPoint(at);
    expect(0.5 * 8_000 * 8_000 - gm(earth) / earth.radius).toBeCloseTo(-gm(earth) / top, 3);
    expect(heightAt(at, timeToTop(at))).toBeCloseTo(highestPoint(at), 0);
    expect(heightAt(at, timeToLand(at))).toBe(0);
    expect(heightAt(at, timeToTop(at) - 600)).toBeCloseTo(heightAt(at, timeToTop(at) + 600), 0);
  });

  it('keep a faster rocket going away', () => {
    const at = launch(earth, 15_000);
    let before = -1;
    for (let t = 0; t < 1e7; t += 50_000) {
      expect(heightAt(at, t)).toBeGreaterThan(before);
      before = heightAt(at, t);
    }
    expect((heightAt(at, 1e9 + 1000) - heightAt(at, 1e9)) / 1000).toBeCloseTo(speedFarAway(at), -1);
    expect(heightAt(at, 0.01) / 0.01).toBeCloseTo(15_000, -1);
  });

  it('cover the graph', () => {
    const below = launch(mars, 4_000);
    const points = curve(below, 50);
    expect(points[49][0]).toBeCloseTo(timeToLand(below), 6);
    expect(escapeCurve(launch(earth, 12_000), 50)[49][1]).toBeCloseTo(10 * earth.radius, 0);
    expect(graphSeconds(launch(earth, 0))).toBe(60);
  });
});

describe('the words', () => {
  it('are the desktop words, every one', () => {
    for (const [name, text] of Object.entries(TEXT)) {
      if (name.startsWith('BACKGROUND_') || name === 'FOR_YOUR_LAUNCH') {
        continue;
      }
      expect(javaConstant(javaText, name), name).toBe(text);
    }
    expect(javaConstant(javaBackground, 'TITLE')).toBe(TEXT.BACKGROUND_TITLE);
    expect(javaConstant(javaBackground, 'FOR_YOUR_LAUNCH')).toBe(TEXT.FOR_YOUR_LAUNCH);
  });

  it('are written as the desktop writes them', () => {
    expect(escapeVelocityText(earth)).toBe('Escape velocity from Earth: 11.19 kilometres a second');
    expect(escapeVelocityText(moon)).toBe('Escape velocity from the Moon: 2.38 kilometres a second');
    expect(verdictText(launch(earth, 8_000)))
      .toBe('8.00 kilometres a second is below escape velocity, so gravity brings the rocket back.');
    expect(pathText(launch(earth, 8_000))).toMatch(/^It rises 6,670 kilometres, stops, and falls back/);
    expect(pathText(launch(earth, 0))).toContain("doesn't leave the ground");
    expect(kilometresPerSecond(5_027.4)).toBe('5.03');
    expect(distance(850)).toBe('850 metres');
    expect(distance(13_245_000)).toBe('13,245 kilometres');
    expect(duration(2 * 3600 + 41 * 60)).toBe('2 hours 41 minutes');
    expect(duration(3.4 * 86_400)).toBe('3.4 days');
    expect(scientific(5.9722e24)).toBe('5.972 × 10²⁴');
    expect(scientific(6.6743e-11)).toBe('6.674 × 10⁻¹¹');
    expect(tick(12_000)).toBe('12,000');
    expect(tick(2.5)).toBe('2.5');
    expect(step(100)).toBe(20);
  });

  it('read speeds as the desktop reads them', () => {
    expect(readSpeed('8')).toEqual({ ok: true, metresPerSecond: 8_000 });
    expect(readSpeed('11,19')).toEqual({ ok: true, metresPerSecond: 11_190 });
    expect(readSpeed('2.4 km/s')).toEqual({ ok: true, metresPerSecond: 2_400 });
    expect(readSpeed('5 kilometres a second')).toEqual({ ok: true, metresPerSecond: 5_000 });
    expect(readSpeed('')).toEqual({ ok: false, problem: 'Type a speed, such as 8.' });
    expect(readSpeed('fast')).toEqual({ ok: false, problem: TEXT.NOT_A_NUMBER.replace('%s', 'fast') });
    expect(readSpeed('-3')).toEqual({ ok: false, problem: TEXT.TOO_SLOW });
    expect(readSpeed('100.1')).toEqual({ ok: false, problem: TEXT.TOO_FAST });
  });

  it("are the desktop's own background, then the formula for the planet chosen", () => {
    const sections = backgroundSections(launch(moon, 3_000));
    expect(sections.map((s) => s.heading)).toEqual(['Speed, not engines', 'What escape velocity is',
      'Why a slower rocket falls back', "Why it's lower from the Moon", 'What the tutorial leaves out',
      TEXT.FOR_YOUR_LAUNCH]);
    const last = sections[5].parts.map((p) => p.text);
    expect(last[1]).toBe('escape velocity = √(2 × 6.674 × 10⁻¹¹ × 7.342 × 10²² ÷ 1,737,400)');
    expect(last[2]).toBe('= √5,640,924 = 2,375 metres a second');
  });
});
