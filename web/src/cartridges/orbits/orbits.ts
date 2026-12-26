// Orbits' engine in DFramework Web: the same numbers and words as the desktop's (dframework-orbits-core: Orbit,
// OrbitText, OrbitHeightInput and OrbitBackground). A rocket's engines stop while it moves sideways, parallel to the
// ground; from there only gravity acts on it, and there's no air. Its path is worked out exactly, as a circle,
// ellipse, parabola or hyperbola, the same way as on the desktop, so both draw the same curve. The planets, the speed
// read from what's typed and the words for numbers are Escape Velocity's.

import type { Section } from '../relativity/relativity';
import { parseBackground } from '../relativity/relativity';
import type { Planet } from '../escape/escape';
import { GRAVITATIONAL_CONSTANT, distance, duration, gm, kilometresPerSecond, scientific, speedText } from '../escape/escape';

/** The highest the tutorial takes: 100,000 kilometres. */
export const MAX_HEIGHT = 100_000_000;
/** The fastest the tutorial takes: 100 kilometres a second. */
export const MAX_SPEED = 100_000;
/** How close to the circular orbital speed or escape velocity counts as at it, in metres a second. */
export const SAME = 5;

export type Kind = 'fallsBack' | 'lowEllipse' | 'circle' | 'ellipse' | 'parabola' | 'hyperbola';

export const goesRound = (kind: Kind) => kind === 'lowEllipse' || kind === 'circle' || kind === 'ellipse';
export const leaves = (kind: Kind) => kind === 'parabola' || kind === 'hyperbola';

/** The rocket when its engines stop: the planet, its height in metres, and its sideways speed in metres a second. */
export interface Orbit { planet: Planet; height: number; speed: number }

export function orbit(p: Planet, height: number, speed: number): Orbit {
  if (!(height >= 0 && height <= MAX_HEIGHT)) {
    throw new RangeError(`A height must be from 0 to ${MAX_HEIGHT} metres, not ${height}`);
  }
  if (!(speed >= 0 && speed <= MAX_SPEED)) {
    throw new RangeError(`A speed must be from 0 to ${MAX_SPEED} metres a second, not ${speed}`);
  }
  return { planet: p, height, speed };
}

export const withSpeed = (at: Orbit, speed: number) => orbit(at.planet, at.height, speed);
/** From the planet's centre: the radius plus the height, in metres. */
export const startDistance = (at: Orbit) => at.planet.radius + at.height;
/** √(G × M ÷ r), in metres a second. */
export const circularSpeed = (at: Orbit) => Math.sqrt(gm(at.planet) / startDistance(at));
/** √(2 × G × M ÷ r), in metres a second. */
export const escapeVelocity = (at: Orbit) => Math.sqrt(2 * gm(at.planet) / startDistance(at));

const rawK = (at: Orbit) => at.speed * at.speed * startDistance(at) / gm(at.planet);

function closest(at: Orbit): number {
  const k = rawK(at);
  return k < 1 ? startDistance(at) * k / (2 - k) : startDistance(at);
}

export function kind(at: Orbit): Kind {
  if (Math.abs(at.speed - escapeVelocity(at)) < SAME) {
    return 'parabola';
  }
  if (Math.abs(at.speed - circularSpeed(at)) < SAME) {
    return 'circle';
  }
  if (at.speed < circularSpeed(at)) {
    return at.speed === 0 || closest(at) < at.planet.radius ? 'fallsBack' : 'lowEllipse';
  }
  return at.speed < escapeVelocity(at) ? 'ellipse' : 'hyperbola';
}

function k(at: Orbit): number {
  const which = kind(at);
  return which === 'circle' ? 1 : which === 'parabola' ? 2 : rawK(at);
}

export const eccentricity = (at: Orbit) => Math.abs(k(at) - 1);
const semiMajorAxis = (at: Orbit) => startDistance(at) / Math.abs(2 - k(at));

export function lowestPoint(at: Orbit): number {
  switch (kind(at)) {
    case 'fallsBack': return 0;
    case 'lowEllipse': return closest(at) - at.planet.radius;
    default: return at.height;
  }
}

export function highestPoint(at: Orbit): number {
  switch (kind(at)) {
    case 'ellipse': return semiMajorAxis(at) * (1 + eccentricity(at)) - at.planet.radius;
    case 'parabola':
    case 'hyperbola': return Infinity;
    default: return at.height;
  }
}

export function period(at: Orbit): number {
  if (!goesRound(kind(at))) {
    return Infinity;
  }
  const a = semiMajorAxis(at);
  return 2 * Math.PI * Math.sqrt(a * a * a / gm(at.planet));
}

export function circularPeriod(at: Orbit): number {
  const r = startDistance(at);
  return 2 * Math.PI * Math.sqrt(r * r * r / gm(at.planet));
}

function motion(at: Orbit): number {
  const a = semiMajorAxis(at);
  return Math.sqrt(gm(at.planet) / (a * a * a));
}

function landingAnomaly(at: Orbit): number {
  const a = semiMajorAxis(at);
  const cos = Math.max(-1, Math.min(1, (1 - at.planet.radius / a) / eccentricity(at)));
  return 2 * Math.PI - Math.acos(cos);
}

export function timeToLand(at: Orbit): number {
  if (kind(at) !== 'fallsBack') {
    return Infinity;
  }
  if (at.height === 0) {
    return 0;
  }
  const e = eccentricity(at);
  const landing = landingAnomaly(at);
  return (landing - e * Math.sin(landing) - Math.PI) / motion(at);
}

/** Where the rocket is, from the planet's centre, in metres, [x, y] with y up; see the desktop's Orbit.position. */
export function position(at: Orbit, along: number): [number, number] {
  const r0 = startDistance(at);
  const e = eccentricity(at);
  switch (kind(at)) {
    case 'parabola': return [2 * r0 * along, r0 * (1 - along * along)];
    case 'hyperbola': {
      const a = semiMajorAxis(at);
      const b = a * Math.sqrt((e - 1) * (e + 1));
      return [b * Math.sinh(along), a * (e - Math.cosh(along))];
    }
    default: {
      const a = semiMajorAxis(at);
      const b = a * Math.sqrt(Math.max(0, (1 - e) * (1 + e)));
      if (k(at) < 1) {
        return [-b * Math.sin(along), -a * (Math.cos(along) - e)];
      }
      return [b * Math.sin(along), a * (Math.cos(along) - e)];
    }
  }
}

export function landingAngle(at: Orbit): number {
  if (kind(at) !== 'fallsBack') {
    return NaN;
  }
  if (at.speed === 0 || at.height === 0) {
    return 0;
  }
  const [x, y] = position(at, landingAnomaly(at));
  return Math.atan2(x, y) * 180 / Math.PI;
}

export const distanceOverGround = (at: Orbit) => at.planet.radius * landingAngle(at) * Math.PI / 180;

export function speedFarAway(at: Orbit): number {
  if (kind(at) !== 'hyperbola') {
    return 0;
  }
  const escape = escapeVelocity(at);
  return Math.sqrt((at.speed - escape) * (at.speed + escape));
}

function grow(f: (x: number) => number, target: number): number {
  let high = 1;
  while (f(high) < target) {
    high *= 2;
  }
  let low = 0;
  for (let i = 0; i < 100; i++) {
    const mid = (low + high) / 2;
    if (f(mid) < target) {
      low = mid;
    } else {
      high = mid;
    }
  }
  return (low + high) / 2;
}

function alongAt(at: Orbit, seconds: number): number {
  const t = Math.max(0, seconds);
  const e = eccentricity(at);
  switch (kind(at)) {
    case 'parabola': {
      const r0 = startDistance(at);
      const scale = Math.sqrt(2 * r0 * r0 * r0 / gm(at.planet));
      return grow((d) => scale * (d + d * d * d / 3), t);
    }
    case 'hyperbola': {
      const mean = motion(at) * t;
      return grow((h) => e * Math.sinh(h) - h, mean);
    }
    default: {
      const mean = (k(at) < 1 ? Math.PI : 0) + motion(at) * t;
      let low = mean - 1;
      let high = mean + 1;
      for (let i = 0; i < 100; i++) {
        const mid = (low + high) / 2;
        if (mid - e * Math.sin(mid) < mean) {
          low = mid;
        } else {
          high = mid;
        }
      }
      return (low + high) / 2;
    }
  }
}

/** Its height above the surface t seconds after the engines stop, in metres; 0 once it has landed. */
export function heightAt(at: Orbit, seconds: number): number {
  if (seconds <= 0) {
    return at.height;
  }
  const which = kind(at);
  if (which === 'circle') {
    return at.height;
  }
  if (which === 'fallsBack' && seconds >= timeToLand(at)) {
    return 0;
  }
  const [x, y] = position(at, alongAt(at, seconds));
  return Math.max(0, Math.hypot(x, y) - at.planet.radius);
}

/** Its path from where the engines stop: to the ground, once round, or out to reach metres from the centre. */
export function path(at: Orbit, points: number, reach: number): [number, number][] {
  let from = 0;
  let to: number;
  switch (kind(at)) {
    case 'fallsBack':
      from = Math.PI;
      to = at.speed === 0 || at.height === 0 ? Math.PI : landingAnomaly(at);
      break;
    case 'lowEllipse':
      from = Math.PI;
      to = 3 * Math.PI;
      break;
    case 'circle':
    case 'ellipse':
      to = 2 * Math.PI;
      break;
    case 'parabola':
      to = Math.sqrt(Math.max(0, reach / startDistance(at) - 1));
      break;
    default:
      to = Math.acosh(Math.max(1, (reach / semiMajorAxis(at) + 1) / eccentricity(at)));
  }
  return Array.from({ length: points }, (_, i) => position(at, from + (to - from) * i / (points - 1)));
}

export function graphSeconds(at: Orbit): number {
  const which = kind(at);
  const span = which === 'fallsBack' ? timeToLand(at) : goesRound(which) ? period(at) : circularPeriod(at);
  return Math.max(60, span);
}

function curveOf(at: Orbit, points: number, height: (t: number) => number): [number, number][] {
  const span = graphSeconds(at);
  return Array.from({ length: points }, (_, i) => {
    const t = span * i / (points - 1);
    return [t, height(t)];
  });
}

export const curve = (at: Orbit, points: number) => curveOf(at, points, (t) => heightAt(at, t));
/** The same times at exactly escape velocity from this height. */
export function escapeCurve(at: Orbit, points: number): [number, number][] {
  const escape = withSpeed(at, Math.min(MAX_SPEED, escapeVelocity(at)));
  return curveOf(at, points, (t) => heightAt(escape, t));
}

// ------------------------------------------------------------------ words

export const TEXT = {
  TITLE: 'Orbits',
  INTRO: 'An orbit is falling around a planet: the rocket is always falling, but it moves sideways so fast that the '
    + 'ground curves away beneath it, and it keeps missing. Choose a planet, a height, and the sideways speed the '
    + 'rocket has when its engines stop.',
  PLANET_LABEL: 'Planet',
  HEIGHT_LABEL: 'Height above the surface, in kilometres',
  HEIGHT_PROMPT: 'such as 400',
  HEIGHT_HELP: 'Type a height in kilometres, such as 400 or 35,786, or drag the slider.',
  SPEED_LABEL: 'Sideways speed when the engines stop, in kilometres a second',
  SPEED_PROMPT: 'such as 7.7',
  SPEED_HELP: 'Type a speed in kilometres a second, such as 7 or 7.7, or drag the slider.',
  TO_CIRCULAR: 'Set to circular orbital speed',
  TO_CIRCULAR_HELP: 'Make the speed exactly the circular orbital speed at this height',
  TO_ESCAPE: 'Set to escape velocity',
  TO_ESCAPE_HELP: 'Make the speed exactly the escape velocity at this height',
  PATH_HEADING: "The rocket's path after its engines stop",
  GRAPH_HEADING: 'Height against time, after the engines stop',
  HEIGHT_AXIS: 'Height above the surface, in kilometres',
  YOUR_SPEED: 'Your speed',
  AT_CIRCULAR: 'At circular orbital speed',
  AT_ESCAPE: 'At escape velocity',
  ENGINES_STOP: 'Engines stop here',
  CIRCULAR_ORBIT: 'Circular orbit at this height',
  LANDS: 'Lands',
  LEAVES: 'Leaves, never comes back',
  FORMULA: 'Circular orbital speed = √(G × M ÷ r), and escape velocity = √(2 × G × M ÷ r), √2, about 1.414, times as '
    + "fast. G is the gravitational constant, M is the planet's mass, and r is the distance from the planet's centre: "
    + 'its radius plus the height. This ignores air resistance.',
  NO_HEIGHT: 'Type a height, such as 400.',
  NOT_A_HEIGHT: '"%s" isn\'t a height. Type a number of kilometres, such as 400 or 35,786.',
  TOO_LOW: "A height can't be less than 0.",
  TOO_HIGH: 'The tutorial goes up to 100,000 kilometres. Type a height from 0 to 100,000.',
  BACKGROUND_TITLE: 'How orbits work',
  BACKGROUND_BUTTON: 'How it works',
  FOR_YOUR_ORBIT: 'For the planet, height and speed you chose',
} as const;

const grouped = (n: number, places: number) => n.toLocaleString('en-GB', {
  minimumFractionDigits: places, maximumFractionDigits: places, useGrouping: true,
});
const capitalise = (s: string) => (s === '' ? s : s[0].toUpperCase() + s.slice(1));

/** "400", from metres: as the height box shows it. */
export const kilometres = (metres: number) => grouped(metres / 1000, 0);

export const whereText = (at: Orbit) => (at.height === 0 ? `At ${at.planet.possessive} surface`
  : `${capitalise(distance(at.height))} above ${at.planet.inSentence}`);

export const speedsText = (at: Orbit) => `${whereText(at)}: circular orbital speed `
  + `${kilometresPerSecond(circularSpeed(at))}, escape velocity ${speedText(escapeVelocity(at))}`;

export function verdictText(at: Orbit): string {
  const speed = capitalise(speedText(at.speed));
  switch (kind(at)) {
    case 'fallsBack': return `${speed} is below the circular orbital speed. The ground doesn't curve away fast enough, `
      + 'so the rocket falls back.';
    case 'lowEllipse': return `${speed} is below the circular orbital speed, but the rocket is high enough to miss the `
      + 'ground: its path is an ellipse, lower on the far side, and it comes back.';
    case 'circle': return `${speed} is the circular orbital speed: the path is a circle, at the same height all the `
      + 'way round.';
    case 'ellipse': return `${speed} is between the circular orbital speed and escape velocity: the path is an `
      + 'ellipse, higher on the far side, and the rocket comes back to where it started.';
    case 'parabola': return `${speed} is escape velocity: the path is a parabola. The rocket leaves, and never comes `
      + 'back.';
    default: return `${speed} is above escape velocity: the path is a hyperbola. The rocket leaves faster, and never `
      + 'comes back.';
  }
}

export function pathText(at: Orbit): string {
  switch (kind(at)) {
    case 'fallsBack':
      if (at.speed === 0) {
        return at.height === 0 ? "With no speed, the rocket doesn't leave the ground."
          : `With no sideways speed, it falls straight down, landing ${duration(timeToLand(at))} after its engines `
            + 'stopped.';
      }
      return timeToLand(at) < 1 ? "It's at the surface already, so it touches down straight away."
        : `It lands ${distance(distanceOverGround(at))} round the planet, ${duration(timeToLand(at))} after its `
          + 'engines stopped.';
    case 'lowEllipse': return `Its lowest point, on the far side, is ${distance(lowestPoint(at))} up. One orbit takes `
      + `${duration(period(at))}.`;
    case 'circle': return `It stays ${distance(at.height)} up. One orbit takes ${duration(period(at))}.`;
    case 'ellipse': return `Its highest point, on the far side, is ${distance(highestPoint(at))} up. One orbit takes `
      + `${duration(period(at))}.`;
    case 'parabola': return 'It goes away, slower and slower, and never comes back.';
    default: return `It goes away, and never comes back. Far away, it's still moving at ${speedText(speedFarAway(at))}.`;
  }
}

export const yourSpeedText = (at: Orbit) => `${TEXT.YOUR_SPEED}: ${speedText(at.speed)}`;
export const atCircularText = (at: Orbit) => `${TEXT.AT_CIRCULAR}: ${speedText(circularSpeed(at))}`;
export const atEscapeText = (at: Orbit) => `${TEXT.AT_ESCAPE}: ${speedText(escapeVelocity(at))}`;
export const farSideText = (at: Orbit) => (kind(at) === 'lowEllipse' ? `Lowest: ${distance(lowestPoint(at))}`
  : `Highest: ${distance(highestPoint(at))}`);

// ------------------------------------------------------------------ what's typed

export type HeightResult = { ok: true; metres: number } | { ok: false; problem: string };

/** A height as it's typed, in kilometres: 400, 35,786, 35 786, 0,5, 400 km or 400 kilometres. */
export function readHeight(typed: string | null | undefined): HeightResult {
  let text = (typed ?? '').trim().toLowerCase();
  for (const words of ['kilometres', 'kilometers', 'km']) {
    if (text.endsWith(words)) {
      text = text.slice(0, -words.length).trim();
      break;
    }
  }
  text = text.replace(/[ \u00a0]/g, '');
  if (text === '') {
    return { ok: false, problem: TEXT.NO_HEIGHT };
  }
  const number = /^[+-]?\d{1,3}(,\d{3})+$/.test(text) ? text.replace(/,/g, '') : text.replace(',', '.');
  if (!/^[+-]?(\d+\.?\d*|\.\d+)$/.test(number)) {
    return { ok: false, problem: TEXT.NOT_A_HEIGHT.replace('%s', (typed ?? '').trim()) };
  }
  if (number.startsWith('-') && /[1-9]/.test(number)) {
    return { ok: false, problem: TEXT.TOO_LOW };
  }
  const metres = Math.abs(Math.round(Number(number) * 1e6) / 1e3);
  if (metres > MAX_HEIGHT) {
    return { ok: false, problem: TEXT.TOO_HIGH };
  }
  return { ok: true, metres };
}

// ------------------------------------------------------------------ how it works

export function forYourOrbit(at: Orbit): Section {
  const p = at.planet;
  const r = grouped(startDistance(at), 0);
  const inside = gm(p) / startDistance(at);
  return {
    heading: TEXT.FOR_YOUR_ORBIT,
    parts: [
      { kind: 'paragraph', text: `Here are the formulas for ${p.inSentence}, with ${p.possessive} mass, `
        + `${scientific(p.mass)} kilograms. The distance from its centre is its radius, ${grouped(p.radius, 0)} metres, `
        + `plus the height, ${grouped(at.height, 0)} metres: ${r} metres. Change the planet, the height or the speed, `
        + 'and this changes too.' },
      { kind: 'equation', text: `circular orbital speed = √(${scientific(GRAVITATIONAL_CONSTANT)} × ${scientific(p.mass)} `
        + `÷ ${r})` },
      { kind: 'equation', text: `= √${grouped(inside, 0)} = ${grouped(circularSpeed(at), 0)} metres a second` },
      { kind: 'equation', text: `escape velocity = √2 × ${grouped(circularSpeed(at), 0)} = `
        + `${grouped(escapeVelocity(at), 0)} metres a second` },
      { kind: 'paragraph', text: `${verdictText(at)} ${pathText(at)}` },
    ],
  };
}

/** The background: the desktop's own file, then the formulas for the planet, height and speed chosen. */
export function backgroundSections(at: Orbit, file: string = __ORBITS_BACKGROUND__): Section[] {
  return [...parseBackground(file), forYourOrbit(at)];
}
