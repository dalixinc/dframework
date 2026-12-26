// General Relativity's engine in DFramework Web: the same numbers and words as the desktop's (dframework-gravity-core:
// Body, Lift, Spacetime, GravityPlace, GravityText, GravityRayInput and GravityBackground). Four parts, each keeping
// its place: the equivalence principle in a closed lift, curved spacetime as a dipped grid, starlight bending past
// the Sun, and clocks running slower lower down. Earth and the Moon are Escape Velocity's; the height is read as
// Orbits reads it.

import type { Part as SectionPart, Section } from '../relativity/relativity';
import { parseBackground } from '../relativity/relativity';
import { GRAVITATIONAL_CONSTANT, planet, scientific } from '../escape/escape';
import { MAX_HEIGHT as ORBITS_MAX_HEIGHT, kilometres } from '../orbits/orbits';

// ------------------------------------------------------------------ the masses

export type BodyId = 'MOON' | 'EARTH' | 'JUPITER' | 'SUN';

export interface Body {
  id: BodyId;
  /** As a list shows it. */
  label: string;
  /** In a sentence. */
  inSentence: string;
  /** In kilograms. */
  mass: number;
  /** From its centre to its surface, in metres. */
  radius: number;
}

export const BODIES: Body[] = [
  { id: 'MOON', label: 'The Moon', inSentence: 'the Moon', mass: planet('MOON').mass, radius: planet('MOON').radius },
  { id: 'EARTH', label: 'Earth', inSentence: 'Earth', mass: planet('EARTH').mass, radius: planet('EARTH').radius },
  { id: 'JUPITER', label: 'Jupiter', inSentence: 'Jupiter', mass: 1.89813e27, radius: 69_911_000 },
  { id: 'SUN', label: 'The Sun', inSentence: 'the Sun', mass: 1.98847e30, radius: 695_700_000 },
];

export const body = (id: BodyId): Body => BODIES.find((b) => b.id === id)!;
export const bodyGm = (b: Body) => GRAVITATIONAL_CONSTANT * b.mass;
export const earthMasses = (b: Body) => b.mass / body('EARTH').mass;

export type Lift = 'ON_EARTH' | 'IN_ROCKET';

// ------------------------------------------------------------------ the numbers

/** In metres a second. */
export const SPEED_OF_LIGHT = 299_792_458;
/** How fast a dropped ball speeds up at Earth's surface, and how fast the rocket speeds the lift up. */
export const FALL_RATE = 9.80665;
/** The height the ball is let go from in the lift, in metres. */
export const DROP_HEIGHT = 1.5;
export const DAY = 86_400;
export const ARCSECONDS = 180 / Math.PI * 3600;

const half = (b: Body, distance: number) => 2 * bodyGm(b) / (distance * SPEED_OF_LIGHT * SPEED_OF_LIGHT);

/** How fast a clock distance metres from the body's centre runs, compared with a clock far away. */
export function clockRate(b: Body, distance: number): number {
  if (!(distance > 0)) {
    throw new RangeError('A distance from the centre must be more than 0');
  }
  return Math.sqrt(1 - half(b, distance));
}

/** How much slower a clock at the body's surface runs than one far away, as a fraction. */
export const slowAtSurface = (b: Body) => -Math.expm1(0.5 * Math.log1p(-half(b, b.radius)));

/** How much faster a clock height metres above the surface runs than one at the surface, as a fraction. */
export function fasterBy(b: Body, height: number): number {
  if (height < 0) {
    throw new RangeError("A height can't be less than 0");
  }
  const high = 0.5 * Math.log1p(-half(b, b.radius + height));
  const low = 0.5 * Math.log1p(-half(b, b.radius));
  return Math.expm1(high - low);
}

export const microsecondsADay = (height: number) => fasterBy(body('EARTH'), height) * DAY * 1e6;

/** How far light bends passing closest metres from the body's centre, in radians: 4 × G × M ÷ (c × c × b). */
export function bend(b: Body, closest: number): number {
  if (!(closest > 0)) {
    throw new RangeError('A closest distance must be more than 0');
  }
  return 2 * half(b, closest);
}

export const sunBendArcseconds = (sunRadii: number) => bend(body('SUN'), sunRadii * body('SUN').radius) * ARCSECONDS;
export const dropTime = () => Math.sqrt(2 * DROP_HEIGHT / FALL_RATE);
export const ballHeight = (seconds: number) => Math.max(0, DROP_HEIGHT - 0.5 * FALL_RATE * seconds * seconds);

// ------------------------------------------------------------------ the place

export type Part = 'EQUIVALENCE' | 'CURVED_SPACETIME' | 'LIGHT_BENDING' | 'TIME_DILATION';
export const PARTS: Part[] = ['EQUIVALENCE', 'CURVED_SPACETIME', 'LIGHT_BENDING', 'TIME_DILATION'];

export const CLOSEST = 1;
export const FURTHEST = 10;
export const MAX_HEIGHT = ORBITS_MAX_HEIGHT;
export const SATNAV_HEIGHT = 20_200_000;

/** The part shown, and what was chosen in each part, which moving between parts keeps. */
export interface Place { part: Part; lift: Lift; body: BodyId; closest: number; height: number }

export const startingPlace = (): Place => ({
  part: 'EQUIVALENCE', lift: 'ON_EARTH', body: 'EARTH', closest: CLOSEST, height: SATNAV_HEIGHT,
});

/** A place for every choice the screen can show, to make room for the longest words any of them has. */
export function everyChoice(): Place[] {
  const start = startingPlace();
  return [
    ...(['ON_EARTH', 'IN_ROCKET'] as Lift[]).map((lift) => ({ ...start, lift })),
    ...BODIES.map((b) => ({ ...start, part: 'CURVED_SPACETIME' as Part, body: b.id })),
    ...[CLOSEST, 2.55, FURTHEST].map((closest) => ({ ...start, part: 'LIGHT_BENDING' as Part, closest })),
    ...[0, 100_000, SATNAV_HEIGHT, MAX_HEIGHT].map((height) => ({ ...start, part: 'TIME_DILATION' as Part, height })),
  ];
}

// ------------------------------------------------------------------ the words

export const TEXT = {
  TITLE: 'General Relativity',
  INTRO: 'Gravity is the curving of space and time by mass and energy. Anything falling freely, a dropped ball or a '
    + 'planet in orbit, follows the straightest path it can through that curved spacetime. Move between the four '
    + 'parts: each keeps its place.',
  PARTS_LABEL: 'Part',
  PARTS_HELP: 'Each part keeps what you chose in it, so you can come back to it',
  LIFT_LABEL: 'The lift is',
  ON_EARTH: 'Standing on Earth',
  IN_ROCKET: 'In a rocket, far from any planet',
  INSIDE_HEADING: 'Inside the lift',
  GRAVITY_PULLS: 'Gravity pulls down',
  ROCKET_PUSHES: 'The rocket speeds it up',
  EARTH: 'Earth',
  LIFT: 'Lift',
  LET_GO: 'Let go',
  FLOOR: 'Floor',
  INSIDE_CAPTION: "The same in both: the ball falls to the floor. It's drawn every tenth of a second.",
  EQUIVALENCE_NOTE: "The equivalence principle: inside a closed lift, nobody can tell whether it's standing on a "
    + 'planet or being sped up by a rocket. Einstein took this to mean that gravity and acceleration are the same '
    + 'thing.',
  MASS_LABEL: 'Mass',
  FLAT_HEADING: 'No mass: flat spacetime',
  FLAT_CAPTION: 'The object goes in a straight line.',
  CURVED_NOTE: 'The grids are a sketch. Real spacetime has four dimensions, and its dips are far too small to draw '
    + 'to scale, so a larger mass is drawn deeper, not in proportion.',
  CLOSEST_LABEL: "Closest distance from the Sun's centre, in Sun radii",
  CLOSEST_PROMPT: 'such as 1 or 2.5',
  CLOSEST_HELP: "Type how close the light passes, in Sun radii, from 1 at the Sun's edge to 10, or drag the slider.",
  TO_EDGE: "Set to the Sun's edge",
  TO_EDGE_HELP: "Make the light graze the Sun's edge, 1 Sun radius from its centre",
  RAY_HEADING: 'Starlight passing the Sun',
  TRUE_STAR: 'Where the star really is',
  SEEN_STAR: 'Where it appears',
  THE_SUN: 'The Sun',
  RAY_CAPTION: 'The bend is drawn far larger than it is.',
  BEND_HEADING: 'Bend against closest distance',
  BEND_AXIS: 'Bend, in seconds of arc',
  CLOSEST_AXIS: "Closest distance from the Sun's centre, in Sun radii",
  LIGHT_NOTE: "Bend = 4 × G × M ÷ (c × c × b), where G is the gravitational constant, M is the Sun's mass, c is the "
    + "speed of light, and b is how close the light passes to the Sun's centre. It was first measured during the "
    + 'total eclipse of the Sun on 29 May 1919.',
  NO_DISTANCE: 'Type a distance, such as 1 or 2.5.',
  NOT_A_DISTANCE: '"%s" isn\'t a distance. Type a number of Sun radii, such as 1 or 2.5.',
  TOO_CLOSE: 'Closer than 1 Sun radius, the light would hit the Sun. Type a number from 1 to 10.',
  TOO_FAR: 'The tutorial goes out to 10 Sun radii. Type a number from 1 to 10.',
  HEIGHT_LABEL: 'Height of the higher clock, in kilometres',
  HEIGHT_PROMPT: 'such as 20,200',
  HEIGHT_HELP: 'Type a height in kilometres, such as 400 or 20,200, or drag the slider.',
  TO_SATNAV: "Set to satellite navigation's height",
  TO_SATNAV_HELP: "Put the higher clock where satellite navigation's satellites orbit, about 20,200 kilometres up",
  CLOCKS_HEADING: 'Two clocks, one above the other',
  GAIN_HEADING: 'Time the higher clock gains in a day',
  GAIN_AXIS: 'Microseconds a day',
  HEIGHT_AXIS: "Height above Earth's surface, in kilometres",
  SATNAV: 'Satellite navigation',
  SURFACE_CLOCK: 'At the surface: slower',
  AT_SURFACE: 'At the surface',
  CLOCK_NOTE: 'Rate = √(1 − 2 × G × M ÷ (r × c × c)), where the rate is how fast a clock runs compared with a clock '
    + "far away, G is the gravitational constant, M is Earth's mass, r is the distance from Earth's centre, its "
    + 'radius plus the height, and c is the speed of light.',
  BACKGROUND_TITLE: 'How general relativity works',
  BACKGROUND_BUTTON: 'How it works',
  WHERE_YOU_ARE: 'Where you are',
};

const fixed = (n: number, places: number) => n.toLocaleString('en-GB', {
  minimumFractionDigits: places, maximumFractionDigits: places, useGrouping: false,
});
const grouped = (n: number, places: number) => n.toLocaleString('en-GB', {
  minimumFractionDigits: places, maximumFractionDigits: places,
});

export function partTitle(part: Part): string {
  switch (part) {
    case 'EQUIVALENCE': return 'The equivalence principle';
    case 'CURVED_SPACETIME': return 'Curved spacetime';
    case 'LIGHT_BENDING': return 'Light bending';
    case 'TIME_DILATION': return 'Gravitational time dilation';
  }
}

export function partButton(part: Part): string {
  const short = { EQUIVALENCE: 'Equivalence principle', CURVED_SPACETIME: 'Curved spacetime',
    LIGHT_BENDING: 'Light bending', TIME_DILATION: 'Time dilation' }[part];
  return `${PARTS.indexOf(part) + 1}. ${short}`;
}

/** The number to two significant figures: 0.70, 2.1, 45. */
export function twoFigures(value: number): string {
  if (value === 0) {
    return '0';
  }
  const decimals = Math.max(0, 1 - Math.floor(Math.log10(Math.abs(value))));
  return grouped(value, decimals);
}

export const parts = (fraction: number) => (fraction >= 1e-6 ? `${twoFigures(fraction * 1e6)} parts in a million`
  : `${twoFigures(fraction * 1e9)} parts in a billion`);
export const microsecondsNumber = (us: number) => fixed(us, us < 10 ? 2 : 1);
export const microseconds = (us: number) => `${microsecondsNumber(us)} microseconds`;
export const sunRadii = (radii: number) => (radii === 1 ? '1 Sun radius' : `${fixed(radii, 2)} Sun radii`);
export const arcseconds = (a: number) => `${fixed(a, 2)} seconds of arc`;

function round3(value: number): number {
  const scale = Math.pow(10, Math.floor(Math.log10(value)) - 2);
  return Math.round(value / scale) * scale;
}

export function massText(b: Body): string {
  const times = b.id === 'EARTH' ? ''
    : `, ${earthMasses(b) >= 1 ? `${grouped(round3(earthMasses(b)), 0)} times Earth's mass`
      : `${fixed(earthMasses(b), 4)} of Earth's mass`}`;
  return `${b.label}: ${scientific(b.mass)} kilograms${times}. At its surface, clocks run slow by `
    + `${parts(slowAtSurface(b))}.`;
}

export function clocksText(height: number): string {
  if (height === 0) {
    return "Both clocks are at Earth's surface, so they run at the same rate.";
  }
  return `At ${kilometres(height)} kilometres up, a clock runs faster than one at Earth's surface by `
    + `${parts(fasterBy(body('EARTH'), height))}: ${microseconds(microsecondsADay(height))} a day.`;
}

export function numbersText(place: Place): string {
  switch (place.part) {
    case 'EQUIVALENCE': return `Let go ${fixed(DROP_HEIGHT, 1)} metres above the floor, the ball reaches it after `
      + `${fixed(dropTime(), 2)} seconds, in both.`;
    case 'CURVED_SPACETIME': return massText(body(place.body));
    case 'LIGHT_BENDING': return `Passing ${sunRadii(place.closest)} from its centre`
      + `${place.closest === CLOSEST ? ", at the Sun's edge," : ','} starlight bends by `
      + `${arcseconds(sunBendArcseconds(place.closest))}.`;
    case 'TIME_DILATION': return clocksText(place.height);
  }
}

export function explainText(place: Place): string {
  switch (place.part) {
    case 'EQUIVALENCE': return place.lift === 'ON_EARTH'
      ? 'Standing on Earth, gravity pulls the ball down, and it falls to the floor. Switch to the rocket: inside the '
        + 'lift, everything looks the same.'
      : 'Far from any planet, the rocket speeds the lift up by 9.81 metres a second, every second. The ball, once let '
        + 'go, keeps the speed it had, and the floor rushes up to meet it, just as the ball fell on Earth.';
    case 'CURVED_SPACETIME': {
      const b = body(place.body);
      return `On the flat grid, with no mass, the object goes in a straight line. Around ${b.inSentence} the grid `
        + `dips, and the object's straightest path through it curves round ${b.inSentence}: that curving is gravity. `
        + 'More mass makes a deeper dip and a bigger curve.';
    }
    case 'LIGHT_BENDING': return 'Light follows curved spacetime too. Starlight passing close to the Sun bends '
      + 'towards it, so the star appears slightly further from the Sun than it really is. The closer the light '
      + 'passes, the more it bends.';
    case 'TIME_DILATION': return 'A clock deeper in a gravitational field runs slower than one higher up. Satellite '
      + 'navigation has to allow for this: the clocks on its satellites run faster than clocks on the ground, and '
      + "left alone they'd put you kilometres out within a day.";
  }
}

export function noteText(part: Part): string {
  switch (part) {
    case 'EQUIVALENCE': return TEXT.EQUIVALENCE_NOTE;
    case 'CURVED_SPACETIME': return TEXT.CURVED_NOTE;
    case 'LIGHT_BENDING': return TEXT.LIGHT_NOTE;
    case 'TIME_DILATION': return TEXT.CLOCK_NOTE;
  }
}

export const outsideHeading = (lift: Lift) => `Outside the lift: ${lift === 'ON_EARTH' ? 'standing on Earth'
  : 'in a rocket, far from any planet'}`;
export const outsideCaption = (lift: Lift) => (lift === 'ON_EARTH' ? 'Gravity pulls the ball down to the floor.'
  : 'The rocket speeds the floor up to meet the ball.');
export const curvedHeading = (b: Body) => `Around ${b.inSentence}: spacetime dipped`;
export const curvedCaption = (b: Body) => `The same start, curved round ${b.inSentence}.`;
export const atTheEdge = () => `${fixed(sunBendArcseconds(CLOSEST), 2)} at the Sun's edge`;
export const highClock = (height: number) => `${kilometres(height)} kilometres up: faster`;
export const clocksCaption = (height: number) => (height === 0 ? 'At the same height, they run at the same rate.'
  : `The higher clock is faster by ${microseconds(microsecondsADay(height))} a day.`);

// ------------------------------------------------------------------ what's typed

export type DistanceResult = { ok: true; sunRadii: number } | { ok: false; problem: string };

/** How close the starlight passes, as it's typed, in Sun radii: 1, 2.5 or 2,5, with or without "Sun radii". */
export function readDistance(typed: string | null | undefined): DistanceResult {
  let text = (typed ?? '').trim().toLowerCase();
  for (const words of ['sun radii', 'sun radius', 'radii', 'radius']) {
    if (text.endsWith(words)) {
      text = text.slice(0, -words.length).trim();
      break;
    }
  }
  text = text.replace(/[ \u00a0]/g, '').replace(',', '.');
  if (text === '') {
    return { ok: false, problem: TEXT.NO_DISTANCE };
  }
  if (!/^[+-]?(\d+\.?\d*|\.\d+)$/.test(text)) {
    return { ok: false, problem: TEXT.NOT_A_DISTANCE.replace('%s', (typed ?? '').trim()) };
  }
  const radii = Number(text);
  if (radii < CLOSEST) {
    return { ok: false, problem: TEXT.TOO_CLOSE };
  }
  if (radii > FURTHEST) {
    return { ok: false, problem: TEXT.TOO_FAR };
  }
  return { ok: true, sunRadii: radii };
}

// ------------------------------------------------------------------ how it works

export function whereYouAre(place: Place): Section {
  const heading = `${TEXT.WHERE_YOU_ARE}: ${partTitle(place.part).toLowerCase()}`;
  const g = scientific(GRAVITATIONAL_CONSTANT);
  const c = grouped(SPEED_OF_LIGHT, 0);
  let list: SectionPart[];
  switch (place.part) {
    case 'EQUIVALENCE':
      list = [
        { kind: 'paragraph', text: `You chose the lift ${place.lift === 'ON_EARTH' ? 'standing on Earth'
          : 'in a rocket, far from any planet'}. Either way, the ball let go ${fixed(DROP_HEIGHT, 1)} metres above the `
          + 'floor meets it after the same time:' },
        { kind: 'equation', text: `time = √(2 × ${fixed(DROP_HEIGHT, 1)} ÷ ${fixed(FALL_RATE, 2)}) = `
          + `${fixed(dropTime(), 2)} seconds` },
        { kind: 'paragraph', text: '9.81 metres a second, every second, is how fast a dropped ball speeds up at '
          + "Earth's surface, and how fast the rocket speeds the lift up." },
      ];
      break;
    case 'CURVED_SPACETIME': {
      const b = body(place.body);
      list = [
        { kind: 'paragraph', text: massText(b) },
        { kind: 'paragraph', text: 'How much slower a clock at its surface runs than one far away:' },
        { kind: 'equation', text: `1 − √(1 − 2 × ${g} × ${scientific(b.mass)} ÷ (${grouped(b.radius, 0)} × ${c} × `
          + `${c})) = ${scientific(slowAtSurface(b))}` },
        { kind: 'paragraph', text: 'The more mass, the deeper the dip in spacetime, and the more the path curves.' },
      ];
      break;
    }
    case 'LIGHT_BENDING': {
      const b = place.closest * body('SUN').radius;
      list = [
        { kind: 'paragraph', text: `The light passes ${sunRadii(place.closest)} from the Sun's centre: `
          + `${grouped(b, 0)} metres.` },
        { kind: 'equation', text: `bend = 4 × ${g} × ${scientific(body('SUN').mass)} ÷ (${c} × ${c} × `
          + `${grouped(b, 0)})` },
        { kind: 'equation', text: `= ${scientific(bend(body('SUN'), b))} radians = `
          + `${arcseconds(sunBendArcseconds(place.closest))}` },
        { kind: 'paragraph', text: 'Twice as far from the Sun, the light bends half as much.' },
      ];
      break;
    }
    case 'TIME_DILATION': {
      const earth = body('EARTH');
      const r = earth.radius + place.height;
      list = [
        { kind: 'paragraph', text: `The higher clock is ${kilometres(place.height)} kilometres up, so its distance `
          + `from Earth's centre is ${grouped(earth.radius, 0)} + ${grouped(place.height, 0)} = ${grouped(r, 0)} `
          + 'metres.' },
        { kind: 'equation', text: `rate up there = √(1 − 2 × ${g} × ${scientific(earth.mass)} ÷ (${grouped(r, 0)} × `
          + `${c} × ${c}))` },
        { kind: 'equation', text: `= 1 − ${scientific(-Math.expm1(0.5 * Math.log1p(
          -2 * bodyGm(earth) / (r * SPEED_OF_LIGHT * SPEED_OF_LIGHT))))}` },
        { kind: 'equation', text: `rate at the surface = 1 − ${scientific(slowAtSurface(earth))}` },
        { kind: 'paragraph', text: clocksText(place.height) },
      ];
      break;
    }
  }
  return { heading, parts: list };
}

/** The background: the desktop's own file, then the numbers for the part shown. */
export function backgroundSections(place: Place, file: string = __GRAVITY_BACKGROUND__): Section[] {
  return [...parseBackground(file), whereYouAre(place)];
}
