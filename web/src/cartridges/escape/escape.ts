// Escape Velocity's engine in DFramework Web: the same planets, numbers and words as the desktop's
// (dframework-escape-core: Planet, Launch, EscapeText, SpeedInput and EscapeBackground). A rocket goes straight up
// from a planet's surface; once its engines stop only gravity acts on it, and there's no air. Its path is worked out
// exactly, the same way as on the desktop, so both draw the same curve.

import type { Section } from '../relativity/relativity';
import { parseBackground } from '../relativity/relativity';

/** The gravitational constant, in metres cubed per kilogram per second squared. */
export const GRAVITATIONAL_CONSTANT = 6.6743e-11;

export interface Planet {
  id: 'EARTH' | 'MOON' | 'MARS';
  /** As a list shows it. */
  label: string;
  /** In a sentence. */
  inSentence: string;
  possessive: string;
  /** In kilograms. */
  mass: number;
  /** From its centre to its surface, in metres. */
  radius: number;
}

export const PLANETS: Planet[] = [
  { id: 'EARTH', label: 'Earth', inSentence: 'Earth', possessive: "Earth's", mass: 5.9722e24, radius: 6_371_000 },
  { id: 'MOON', label: 'The Moon', inSentence: 'the Moon', possessive: "the Moon's", mass: 7.342e22, radius: 1_737_400 },
  { id: 'MARS', label: 'Mars', inSentence: 'Mars', possessive: "Mars's", mass: 6.4171e23, radius: 3_389_500 },
];

export const planet = (id: Planet['id']): Planet => PLANETS.find((p) => p.id === id)!;
export const gm = (p: Planet) => GRAVITATIONAL_CONSTANT * p.mass;
/** From its surface: √(2 × G × M ÷ r), in metres a second. */
export const escapeVelocity = (p: Planet) => Math.sqrt(2 * gm(p) / p.radius);

/** The fastest speed the tutorial takes: 100 kilometres a second. */
export const MAX_SPEED = 100_000;
/** How close to escape velocity counts as at it, in metres a second. */
export const SAME = 5;
/** How high the graph goes at or above escape velocity: 10 times the planet's radius. */
export const GRAPH_RADII = 10;

export type Verdict = 'below' | 'at' | 'above';

/** The rocket when its engines stop: the planet, and its speed in metres a second. */
export interface Launch { planet: Planet; speed: number }

export function launch(p: Planet, speed: number): Launch {
  if (!(speed >= 0 && speed <= MAX_SPEED)) {
    throw new RangeError(`A speed must be from 0 to ${MAX_SPEED} metres a second, not ${speed}`);
  }
  return { planet: p, speed };
}

export function verdict(at: Launch): Verdict {
  const difference = at.speed - escapeVelocity(at.planet);
  return Math.abs(difference) < SAME ? 'at' : difference < 0 ? 'below' : 'above';
}

export const escapes = (at: Launch) => verdict(at) !== 'below';

/** Below escape velocity, how high above the surface it rises, in metres; at or above, Infinity. */
export function highestPoint(at: Launch): number {
  if (escapes(at)) {
    return Infinity;
  }
  const ratio = at.speed / escapeVelocity(at.planet);
  return at.planet.radius / ((1 - ratio) * (1 + ratio)) - at.planet.radius;
}

function startAnomaly(at: Launch, a: number): number {
  return Math.acos(Math.max(-1, Math.min(1, 1 - at.planet.radius / a)));
}

/** Below escape velocity, how long after the engines stop it's highest, in seconds. */
export function timeToTop(at: Launch): number {
  if (escapes(at)) {
    return Infinity;
  }
  if (at.speed === 0) {
    return 0;
  }
  const a = (at.planet.radius + highestPoint(at)) / 2;
  const start = startAnomaly(at, a);
  return Math.sqrt(a * a * a / gm(at.planet)) * (Math.PI - (start - Math.sin(start)));
}

export const timeToLand = (at: Launch) => 2 * timeToTop(at);

/** Above escape velocity, the speed it keeps far away, in metres a second. */
export function speedFarAway(at: Launch): number {
  if (verdict(at) !== 'above') {
    return 0;
  }
  const e = escapeVelocity(at.planet);
  return Math.sqrt((at.speed - e) * (at.speed + e));
}

/** At exactly escape velocity from p, the height t seconds after the engines stop, in metres. */
export function escapeHeightAt(p: Planet, seconds: number): number {
  const start = Math.pow(p.radius, 1.5);
  return Math.pow(start + 1.5 * Math.sqrt(2 * gm(p)) * Math.max(0, seconds), 2 / 3) - p.radius;
}

/** At exactly escape velocity, how long it takes to rise height metres, in seconds. */
export function escapeTimeToRise(p: Planet, height: number): number {
  return (Math.pow(p.radius + height, 1.5) - Math.pow(p.radius, 1.5)) / (1.5 * Math.sqrt(2 * gm(p)));
}

/** Its height above the surface t seconds after the engines stop, in metres; 0 once it has landed. */
export function heightAt(at: Launch, seconds: number): number {
  const { radius } = at.planet;
  const mu = gm(at.planet);
  if (seconds <= 0) {
    return 0;
  }
  switch (verdict(at)) {
    case 'at':
      return escapeHeightAt(at.planet, seconds);
    case 'below': {
      if (at.speed === 0 || seconds >= timeToLand(at)) {
        return 0;
      }
      const a = (radius + highestPoint(at)) / 2;
      const start = startAnomaly(at, a);
      const mean = start - Math.sin(start) + seconds * Math.sqrt(mu / (a * a * a));
      let low = 0;
      let high = 2 * Math.PI;
      for (let i = 0; i < 100; i++) {
        const mid = (low + high) / 2;
        if (mid - Math.sin(mid) < mean) {
          low = mid;
        } else {
          high = mid;
        }
      }
      return Math.max(0, a * (1 - Math.cos((low + high) / 2)) - radius);
    }
    default: {
      const far = speedFarAway(at);
      const a = mu / (far * far);
      const start = Math.acosh(1 + radius / a);
      const mean = Math.sinh(start) - start + seconds * Math.sqrt(mu / (a * a * a));
      let low = start;
      let high = Math.max(1, 2 * start);
      while (Math.sinh(high) - high < mean) {
        high *= 2;
      }
      for (let i = 0; i < 100; i++) {
        const mid = (low + high) / 2;
        if (Math.sinh(mid) - mid < mean) {
          low = mid;
        } else {
          high = mid;
        }
      }
      return a * (Math.cosh((low + high) / 2) - 1) - radius;
    }
  }
}

/** How long the graph shows, in seconds: at least a minute. */
export function graphSeconds(at: Launch): number {
  const span = escapes(at) ? escapeTimeToRise(at.planet, GRAPH_RADII * at.planet.radius) : timeToLand(at);
  return Math.max(60, span);
}

function curveOf(at: Launch, points: number, height: (t: number) => number): [number, number][] {
  const span = graphSeconds(at);
  return Array.from({ length: points }, (_, i) => {
    const t = span * i / (points - 1);
    return [t, height(t)];
  });
}

/** points of [time in seconds, height in metres], evenly in time over graphSeconds. */
export const curve = (at: Launch, points: number) => curveOf(at, points, (t) => heightAt(at, t));
/** The same times, at exactly escape velocity: the graph's mark for escape velocity. */
export const escapeCurve = (at: Launch, points: number) => curveOf(at, points, (t) => escapeHeightAt(at.planet, t));

// ------------------------------------------------------------------ words

export const TEXT = {
  TITLE: 'Escape Velocity',
  INTRO: 'Leaving a planet is about the speed a rocket reaches, not about keeping its engines running. Choose a '
    + 'planet, and the speed the rocket has when its engines stop, going straight up.',
  PLANET_LABEL: 'Planet',
  SPEED_LABEL: 'Speed when the engines stop, in kilometres a second',
  SPEED_PROMPT: 'such as 8 or 11.2',
  SPEED_HELP: 'Type a speed in kilometres a second, such as 8 or 11.2, or drag the slider.',
  TO_ESCAPE_VELOCITY: 'Set to escape velocity',
  TO_ESCAPE_VELOCITY_HELP: "Make the speed exactly the planet's escape velocity",
  PATH_HEADING: "The rocket's path after its engines stop",
  GRAPH_HEADING: 'Height against time, after the engines stop',
  HEIGHT_AXIS: 'Height above the surface, in kilometres',
  YOUR_SPEED: 'Your speed',
  AT_ESCAPE_VELOCITY: 'At escape velocity',
  KEEPS_GOING: 'Keeps going away',
  HIGHER: 'Goes higher, then back',
  FORMULA: "Escape velocity = √(2 × G × M ÷ r), where G is the gravitational constant, M is the planet's mass, and r "
    + "is the distance from the planet's centre: from the surface, its radius. This ignores air resistance.",
  NO_SPEED: 'Type a speed, such as 8.',
  NOT_A_NUMBER: '"%s" isn\'t a speed. Type a number of kilometres a second, such as 8 or 11.2.',
  TOO_SLOW: "A speed can't be less than 0.",
  TOO_FAST: 'The tutorial goes up to 100 kilometres a second. Type a speed from 0 to 100.',
  BACKGROUND_TITLE: 'How escape velocity works',
  BACKGROUND_BUTTON: 'How it works',
  FOR_YOUR_LAUNCH: 'For the planet and speed you chose',
} as const;

const fixed = (n: number, places: number) => n.toLocaleString('en-GB', {
  minimumFractionDigits: places, maximumFractionDigits: places, useGrouping: false,
});
const grouped = (n: number, places: number) => n.toLocaleString('en-GB', {
  minimumFractionDigits: places, maximumFractionDigits: places, useGrouping: true,
});
const capitalise = (s: string) => (s === '' ? s : s[0].toUpperCase() + s.slice(1));
const plural = (n: number, unit: string) => `${grouped(n, 0)} ${unit}${n === 1 ? '' : 's'}`;

/** "11.19", from metres a second: as the speed box shows it. */
export const kilometresPerSecond = (metresPerSecond: number) => fixed(metresPerSecond / 1000, 2);
/** "11.19 kilometres a second". */
export const speedText = (metresPerSecond: number) => `${kilometresPerSecond(metresPerSecond)} kilometres a second`;

/** "13,245 kilometres"; under 10 kilometres, "850 metres". */
export function distance(metres: number): string {
  if (metres < 10_000) {
    return `${grouped(metres, 0)} ${Math.round(metres) === 1 ? 'metre' : 'metres'}`;
  }
  return `${grouped(metres / 1000, 0)} kilometres`;
}

/** "45 seconds", "12 minutes", "2 hours 41 minutes", "3.4 days", "1.7 years". */
export function duration(seconds: number): string {
  if (seconds < 120) {
    return plural(Math.round(seconds), 'second');
  }
  if (seconds < 7200) {
    return plural(Math.round(seconds / 60), 'minute');
  }
  if (seconds < 48 * 3600) {
    const minutes = Math.round(seconds / 60);
    const hours = Math.floor(minutes / 60);
    const left = minutes % 60;
    return plural(hours, 'hour') + (left === 0 ? '' : ` ${plural(left, 'minute')}`);
  }
  if (seconds < 365.25 * 86_400) {
    return `${grouped(seconds / 86_400, 1)} days`;
  }
  return `${grouped(seconds / (365.25 * 86_400), 1)} years`;
}

export const escapeVelocityText = (p: Planet) =>
  `Escape velocity from ${p.inSentence}: ${speedText(escapeVelocity(p))}`;

export function verdictText(at: Launch): string {
  const speed = capitalise(speedText(at.speed));
  switch (verdict(at)) {
    case 'below': return `${speed} is below escape velocity, so gravity brings the rocket back.`;
    case 'at': return `${speed} is escape velocity: the rocket just escapes. It slows down for ever, but never stops, `
      + 'and never falls back.';
    default: return `${speed} is above escape velocity: the rocket escapes, and keeps going away for ever.`;
  }
}

export function pathText(at: Launch): string {
  switch (verdict(at)) {
    case 'below': return at.speed === 0 ? "With no speed, the rocket doesn't leave the ground."
      : `It rises ${distance(highestPoint(at))}, stops, and falls back, landing ${duration(timeToLand(at))} after its `
        + 'engines stopped.';
    case 'at': return 'It keeps going away, slower and slower, and never falls back.';
    default: return `It keeps going away, and never falls back. Far away, it's still moving at ${speedText(speedFarAway(at))}.`;
  }
}

export const yourSpeedText = (at: Launch) => `${TEXT.YOUR_SPEED}: ${speedText(at.speed)}`;
export const atEscapeVelocityText = (p: Planet) => `${TEXT.AT_ESCAPE_VELOCITY}: ${speedText(escapeVelocity(p))}`;
export const highestText = (at: Launch) => `Highest: ${distance(highestPoint(at))}`;

export interface TimeUnit { words: string; seconds: number }
const UNITS: TimeUnit[] = [
  { words: 'seconds', seconds: 1 }, { words: 'minutes', seconds: 60 }, { words: 'hours', seconds: 3600 },
  { words: 'days', seconds: 86_400 }, { words: 'years', seconds: 365.25 * 86_400 },
];

/** The unit a graph lasting span seconds is labelled in. */
export function timeUnitFor(span: number): TimeUnit {
  if (span < 200) {
    return UNITS[0];
  }
  if (span < 200 * 60) {
    return UNITS[1];
  }
  if (span < 200 * 3600) {
    return UNITS[2];
  }
  return span < 2 * 365.25 * 86_400 ? UNITS[3] : UNITS[4];
}

export const timeAxis = (unit: TimeUnit) => `Time since the engines stopped, in ${unit.words}`;

/** A number on an axis: "12,000", "2.5". */
export function tick(value: number): string {
  if (value === Math.round(value)) {
    return grouped(value, 0);
  }
  const text = grouped(value, 2).replace(/0+$/, '');
  return text.endsWith('.') ? text.slice(0, -1) : text;
}

/** A step between ticks for an axis from 0 to max: 1, 2 or 5 times a power of ten, about 4 steps. */
export function step(max: number): number {
  if (!(max > 0)) {
    return 1;
  }
  const rough = max / 4;
  const power = Math.pow(10, Math.floor(Math.log10(rough)));
  const scaled = rough / power;
  return (scaled < 1.5 ? 1 : scaled < 3.5 ? 2 : scaled < 7.5 ? 5 : 10) * power;
}

/** value to 4 significant figures in scientific notation: "5.972 × 10²⁴". */
export function scientific(value: number): string {
  let exponent = Math.floor(Math.log10(Math.abs(value)));
  let mantissa = value / Math.pow(10, exponent);
  if (Math.abs(mantissa) >= 9.9995) {
    mantissa /= 10;
    exponent++;
  }
  const digits = '⁰¹²³⁴⁵⁶⁷⁸⁹';
  const sup = (exponent < 0 ? '⁻' : '') + String(Math.abs(exponent)).split('').map((c) => digits[Number(c)]).join('');
  return `${mantissa.toFixed(3)} × 10${sup}`;
}

// ------------------------------------------------------------------ what's typed

export type SpeedResult = { ok: true; metresPerSecond: number } | { ok: false; problem: string };

/** A speed as it's typed, in kilometres a second: 8, 11.2, 11,2, 8 km/s or 8 kilometres a second. */
export function readSpeed(typed: string | null | undefined): SpeedResult {
  let text = (typed ?? '').trim().toLowerCase();
  for (const words of ['kilometres a second', 'kilometers a second', 'kilometres per second', 'kilometers per second',
    'km/s']) {
    if (text.endsWith(words)) {
      text = text.slice(0, -words.length).trim();
      break;
    }
  }
  text = text.replace(/ /g, '');
  if (text === '') {
    return { ok: false, problem: TEXT.NO_SPEED };
  }
  const number = text.replace(',', '.');
  if (!/^[+-]?(\d+\.?\d*|\.\d+)$/.test(number)) {
    return { ok: false, problem: TEXT.NOT_A_NUMBER.replace('%s', (typed ?? '').trim()) };
  }
  if (number.startsWith('-') && /[1-9]/.test(number)) {
    return { ok: false, problem: TEXT.TOO_SLOW };
  }
  // As typed, so 11.19 is 11,190 metres a second and not 11,189.999…
  const metres = Math.abs(Math.round(Number(number) * 1e6) / 1e3);
  if (metres > MAX_SPEED) {
    return { ok: false, problem: TEXT.TOO_FAST };
  }
  return { ok: true, metresPerSecond: metres };
}

// ------------------------------------------------------------------ how it works

/** The formula with the planet's numbers in it, and what happens at the speed chosen. */
export function forYourLaunch(at: Launch): Section {
  const p = at.planet;
  const inside = 2 * gm(p) / p.radius;
  return {
    heading: TEXT.FOR_YOUR_LAUNCH,
    parts: [
      { kind: 'paragraph', text: `Here is the formula for ${p.inSentence}, with ${p.possessive} mass, ${scientific(p.mass)} `
        + `kilograms, and its radius, ${grouped(p.radius, 0)} metres. Change the planet or the speed, and this changes too.` },
      { kind: 'equation', text: `escape velocity = √(2 × ${scientific(GRAVITATIONAL_CONSTANT)} × ${scientific(p.mass)} ÷ `
        + `${grouped(p.radius, 0)})` },
      { kind: 'equation', text: `= √${grouped(inside, 0)} = ${grouped(escapeVelocity(p), 0)} metres a second` },
      { kind: 'paragraph', text: `That's ${speedText(escapeVelocity(p))}. ${verdictText(at)} ${pathText(at)}` },
    ],
  };
}

/** The background: the desktop's own file, then the formula for the planet and speed chosen. */
export function backgroundSections(at: Launch, file: string = __ESCAPE_BACKGROUND__): Section[] {
  return [...parseBackground(file), forYourLaunch(at)];
}
