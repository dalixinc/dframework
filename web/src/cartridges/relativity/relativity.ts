// Special Relativity's engine in DFramework Web: the same as the desktop's, in dframework-relativity-core
// (Relativity, SpeedInput, RelativityText and RelativityBackground), so both say and show the same. The words are
// checked against the desktop's own by relativity.test.ts, and the background is read from the desktop's own file.

/** The speed of light, in metres a second. */
export const SPEED_OF_LIGHT = 299_792_458;

/** Special relativity at one speed, as a fraction of the speed of light, from 0 up to but not including 1. */
export interface Relativity {
  speed: number;
}

export function relativity(speed: number): Relativity {
  if (!(speed >= 0 && speed < 1)) {
    throw new RangeError(`A speed must be from 0 up to but not including 1, not ${speed}`);
  }
  return { speed };
}

/** √(1 − speed²), the same for length and time, worked out so it stays accurate very close to 1. */
export function ratio(speed: number): number {
  return Math.sqrt((1 - speed) * (1 + speed));
}

export const lorentzFactor = (at: Relativity) => 1 / ratio(at.speed);
export const lengthRatio = (at: Relativity) => ratio(at.speed);
export const timeRatio = (at: Relativity) => ratio(at.speed);
export const metresPerSecond = (at: Relativity) => at.speed * SPEED_OF_LIGHT;

/** Points along the curve from speed 0 to 1, closer together near 1, where it falls steeply: [speed, ratio]. */
export function curve(points: number): [number, number][] {
  const found: [number, number][] = [];
  for (let i = 0; i < points; i++) {
    const t = i / (points - 1);
    const speed = 1 - (1 - t) * (1 - t);
    found.push([speed, ratio(speed)]);
  }
  return found;
}

// ------------------------------------------------------------------ the words, as RelativityText has them

export const TEXT = {
  INTRO: 'Choose a speed below the speed of light. Seen from rest, a moving object is '
    + 'shorter along its direction of motion, and a moving clock runs slower.',
  SPEED_LABEL: 'Speed, as a fraction of the speed of light',
  SPEED_PROMPT: 'such as 0.8 or 80%',
  SPEED_HELP: 'Type a fraction such as 0.8, or a percentage such as 80%, or drag the slider.',
  LENGTH_HEADING: 'Length',
  TIME_HEADING: 'Time',
  AT_REST: 'At rest',
  MOVING: 'Moving',
  CLOCK_AT_REST: 'Clock at rest',
  MOVING_CLOCK: 'Moving clock',
  DIRECTION: 'Direction of motion',
  RESTART_CLOCKS: 'Restart the clocks',
  LENGTH_GRAPH: 'Length compared with the length at rest',
  TIME_GRAPH: "Moving clock's time compared with the time at rest",
  GRAPH_SPEED_AXIS: 'Speed, as a fraction of the speed of light',
  GRAPHS_NOTE: 'Both graphs fall the same way: each is 1 divided by the Lorentz '
    + 'factor. They fall slowly at first, and steeply near the speed of light.',
  NO_SPEED: 'Type a speed, such as 0.8.',
  TOO_SLOW: "A speed can't be less than 0.",
  TOO_FAST: 'Nothing with mass reaches the speed of light, so the speed must be less than 1, or 100%.',
  BACKGROUND_TITLE: 'How special relativity works',
  BACKGROUND_BUTTON: 'How it works',
  AT_YOUR_SPEED: 'At the speed you chose',
} as const;

/** How long the rocket in the picture is, at rest, in metres. */
export const ROCKET_METRES = 10;

const notANumber = (typed: string) => `"${typed}" isn't a speed. Type a fraction such as 0.8, or a percentage such as 80%.`;
const meantPercent = (n: string) => `For ${n}% of the speed of light, type ${n}%.`;

const fixed = (n: number, places: number) => n.toLocaleString('en-GB', {
  minimumFractionDigits: places, maximumFractionDigits: places, useGrouping: false,
});
const grouped = (n: number, places: number) => n.toLocaleString('en-GB', {
  minimumFractionDigits: places, maximumFractionDigits: places, useGrouping: true,
});

/** The speed as typed would show it: 0.8, 0.95, 0.9999, never more than 6 decimal places. */
export function fraction(speed: number): string {
  const text = speed.toFixed(6).replace(/0+$/, '');
  return text.endsWith('.') ? `${text}0` : text;
}

/** A Lorentz factor: 4 decimal places under 10, then 2. */
export const factor = (f: number) => (f < 10 ? fixed(f, 4) : grouped(f, 2));

/** A ratio as a percentage: 1 decimal place, or 2 under 1%. */
export function percent(r: number): string {
  const p = r * 100;
  return `${fixed(p, p < 1 ? 2 : 1)}%`;
}

export const speedText = (at: Relativity) =>
  `${fraction(at.speed)} of the speed of light: ${grouped(metresPerSecond(at), 0)} metres a second`;
export const lorentzFactorText = (at: Relativity) => `Lorentz factor: ${factor(lorentzFactor(at))}`;
export const lengthText = (at: Relativity) =>
  `At rest, the rocket is ${ROCKET_METRES} metres long. Moving, it measures ${fixed(ROCKET_METRES * lengthRatio(at), 2)} `
  + `metres: ${percent(lengthRatio(at))} of its length at rest.`;
export const timeText = (at: Relativity) =>
  `While 10 seconds pass on the clock at rest, the moving clock shows ${fixed(10 * timeRatio(at), 2)} seconds: `
  + `${percent(timeRatio(at))} of the time at rest.`;
export const secondsText = (s: number) => `${fixed(s, 1)} seconds`;
export const markText = (at: Relativity) => `${fraction(at.speed)}: ${percent(lengthRatio(at))}`;

// ------------------------------------------------------------------ what's typed, as SpeedInput reads it

export type SpeedResult = { ok: true; at: Relativity } | { ok: false; problem: string };

export function readSpeed(typed: string | null | undefined): SpeedResult {
  const text = (typed ?? '').trim().replaceAll(' ', '');
  if (text === '') {
    return { ok: false, problem: TEXT.NO_SPEED };
  }
  const isPercent = text.endsWith('%');
  const number = (isPercent ? text.slice(0, -1) : text).replace(',', '.');
  if (!/^[+-]?(\d+\.?\d*|\.\d+)([eE][+-]?\d+)?$/.test(number)) {
    return { ok: false, problem: notANumber((typed ?? '').trim()) };
  }
  const value = Number(number);
  // Exactly as typed, so 99.99% is 0.9999: moving the decimal point in the text, not multiplying.
  const speed = isPercent ? Number(movePointLeft(number, 2)) : value;
  if (speed < 0) {
    return { ok: false, problem: TEXT.TOO_SLOW };
  }
  if (speed >= 1) {
    const meant = !isPercent && value > 1 && value < 100;
    return { ok: false, problem: meant ? `${TEXT.TOO_FAST} ${meantPercent(number)}` : TEXT.TOO_FAST };
  }
  return { ok: true, at: relativity(speed) };
}

/** "99.99" becomes 0.9999: the decimal point moved in the text, so it's read exactly as typed, as Java's BigDecimal does. */
function movePointLeft(number: string, places: number): string {
  const [mantissa, exponent = '0'] = number.split(/[eE]/);
  return `${mantissa}e${Number(exponent) - places}`;
}

// ------------------------------------------------------------------ the background, as RelativityBackground reads it

export type PartKind = 'paragraph' | 'equation' | 'item';
export interface Part { kind: PartKind; text: string }
export interface Section { heading: string; parts: Part[] }

/** The sections in a background file: "# " a heading, "= " an equation, "- " an item, anything else a paragraph. */
export function parseBackground(text: string): Section[] {
  const sections: Section[] = [];
  let current: Section | undefined;
  for (const raw of text.split(/\r?\n/)) {
    const line = raw.trim();
    if (line === '') {
      continue;
    }
    if (line.startsWith('# ')) {
      current = { heading: line.slice(2).trim(), parts: [] };
      sections.push(current);
    } else if (!current) {
      throw new Error(`The background must start with a heading, not: ${line}`);
    } else if (line.startsWith('= ')) {
      current.parts.push({ kind: 'equation', text: line.slice(2).trim() });
    } else if (line.startsWith('- ')) {
      current.parts.push({ kind: 'item', text: line.slice(2).trim() });
    } else {
      current.parts.push({ kind: 'paragraph', text: line });
    }
  }
  return sections;
}

/** A number to 4 significant figures, written out in full: 0.36, 0.6, 0.001414. */
export function number(value: number): string {
  if (value === 0) {
    return '0';
  }
  return String(Number(value.toPrecision(4)));
}

/** The equations worked through at the speed chosen. */
export function atYourSpeed(at: Relativity): Section {
  const speed = fraction(at.speed);
  const square = (1 - at.speed) * (1 + at.speed);
  const r = lengthRatio(at);
  return {
    heading: TEXT.AT_YOUR_SPEED,
    parts: [
      { kind: 'paragraph', text: `Here are the equations at ${speed} of the speed of light, the speed you chose. Change it, and these change too.` },
      { kind: 'equation', text: `v ÷ c = ${speed}` },
      { kind: 'equation', text: `1 − v² ÷ c² = 1 − ${speed}² = ${number(square)}` },
      { kind: 'equation', text: `√${number(square)} = ${number(r)}` },
      { kind: 'equation', text: `γ = 1 ÷ ${number(r)} = ${factor(lorentzFactor(at))}` },
      { kind: 'paragraph', text: lengthText(at) },
      { kind: 'paragraph', text: timeText(at) },
    ],
  };
}

/** The background the desktop's How it works shows: its file's sections, then the equations at {@code at}. */
export function backgroundSections(at: Relativity, file: string = __RELATIVITY_BACKGROUND__): Section[] {
  return [...parseBackground(file), atYourSpeed(at)];
}
