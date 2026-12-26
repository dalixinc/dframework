// Spring and Spring Boot's engine in DFramework Web: the same tour, place and words as the desktop's
// (dframework-spring-core: SpringTour, SpringPlace, SpringText and SpringBackground). The tour itself is the
// desktop's tour.txt, which Vite writes in when it builds, so all three show the same.

import type { Part as BackgroundPart, Section } from '../relativity/relativity';
import { parseBackground } from '../relativity/relativity';

export interface Box { id: string; column: number; row: number; outside: boolean; name: string; note: string }
export interface Frame {
  id: string; firstColumn: number; firstRow: number; lastColumn: number; lastRow: number; title: string;
}
export interface Link { from: string; to: string }
export interface Move { from: string; to: string; what: string }
export interface Step { title: string; lit: string[]; move?: Move; code?: string; text: string }
export interface Part {
  id: string; title: string; summary: string; columns: number; rows: number;
  boxes: Box[]; frames: Frame[]; links: Link[]; steps: Step[];
}

export const joins = (link: Link, a: string, b: string) =>
  (link.from === a && link.to === b) || (link.from === b && link.to === a);
export const lights = (step: Step, id: string) => step.lit.includes(id);

function fields(text: string, count: number): string[] {
  const parts = text.split(' | ');
  if (parts.length < count) {
    throw new Error(`needs ${count} parts between |s`);
  }
  // As Java's split with a limit: the last field keeps any further bars.
  return [...parts.slice(0, count - 1), parts.slice(count - 1).join(' | ')].map((f) => f.trim());
}

const integer = (text: string | undefined) => {
  const n = Number(text);
  if (!Number.isInteger(n)) {
    throw new Error(`${text} isn't a whole number`);
  }
  return n;
};

/** The parts in a tour file, checked as the desktop checks them. A mistake throws, naming its line. */
export function parseTour(text: string): Part[] {
  const found: Part[] = [];
  let part: Part | undefined;
  let step: Step | undefined;
  const finishStep = () => {
    if (part && step) {
      if (step.text === '') {
        throw new Error(`step "${step.title}" in ${part.id} says nothing`);
      }
      part.steps.push(step);
    }
    step = undefined;
  };
  const finishPart = () => {
    finishStep();
    if (part) {
      if (part.columns <= 0 || part.rows <= 0) {
        throw new Error(`part ${part.id} has no grid`);
      }
      if (part.steps.length === 0) {
        throw new Error(`part ${part.id} has no steps`);
      }
      found.push(part);
    }
  };
  const known = (id: string) => {
    if (!part!.boxes.some((b) => b.id === id)) {
      throw new Error(`there's no box ${id}`);
    }
    return id;
  };
  const named = (id: string) => part!.boxes.some((b) => b.id === id) || part!.frames.some((f) => f.id === id);

  text.split(/\r?\n/).forEach((raw, n) => {
    const line = raw.trim();
    if (line === '' || line.startsWith('//')) {
      return;
    }
    const space = line.indexOf(' ');
    const word = space < 0 ? line : line.slice(0, space);
    const rest = space < 0 ? '' : line.slice(space + 1).trim();
    try {
      if (word === 'part') {
        finishPart();
        const [id, title, summary] = fields(rest, 3);
        part = { id, title, summary, columns: 0, rows: 0, boxes: [], frames: [], links: [], steps: [] };
        return;
      }
      if (!part) {
        throw new Error('comes before the first part');
      }
      switch (word) {
        case 'grid': {
          const [columns, rows] = rest.split(/ +/);
          part.columns = integer(columns);
          part.rows = integer(rows);
          break;
        }
        case 'box': {
          const [where, name, note] = fields(rest, 3);
          const [id, c, r, outside] = where.split(/ +/);
          const column = integer(c);
          const row = integer(r);
          if (column < 0 || column >= part.columns || row < 0 || row >= part.rows) {
            throw new Error(`${id} is off the grid`);
          }
          const other = part.boxes.find((b) => b.column === column && b.row === row);
          if (other) {
            throw new Error(`${id} is in the same cell as ${other.id}`);
          }
          if (named(id)) {
            throw new Error(`${id} is named twice`);
          }
          part.boxes.push({ id, column, row, outside: outside === 'outside', name, note });
          break;
        }
        case 'frame': {
          const [where, title] = fields(rest, 2);
          const [id, c1, r1, c2, r2] = where.split(/ +/);
          const frame = {
            id, firstColumn: integer(c1), firstRow: integer(r1), lastColumn: integer(c2), lastRow: integer(r2), title,
          };
          if (frame.firstColumn < 0 || frame.lastColumn >= part.columns || frame.firstRow < 0
            || frame.lastRow >= part.rows || frame.firstColumn > frame.lastColumn || frame.firstRow > frame.lastRow) {
            throw new Error(`${id} is off the grid`);
          }
          if (named(id)) {
            throw new Error(`${id} is named twice`);
          }
          part.frames.push(frame);
          break;
        }
        case 'link': {
          const ends = rest.split(/ +/);
          if (ends.length !== 2) {
            throw new Error('a link joins two boxes');
          }
          part.links.push({ from: known(ends[0]), to: known(ends[1]) });
          break;
        }
        case 'step':
          finishStep();
          if (rest === '') {
            throw new Error('a step needs a title');
          }
          step = { title: rest, lit: [], text: '' };
          break;
        case 'lit':
        case 'move':
        case 'code':
        case 'say': {
          if (!step) {
            throw new Error("comes before the part's first step");
          }
          if (word === 'lit') {
            for (const id of rest.split(/ +/)) {
              if (!named(id)) {
                throw new Error(`there's nothing called ${id} to light`);
              }
              if (!step.lit.includes(id)) {
                step.lit.push(id);
              }
            }
          } else if (word === 'move') {
            const bar = rest.indexOf(' | ');
            const ends = (bar < 0 ? rest : rest.slice(0, bar)).trim().split(/ +/);
            if (bar < 0 || ends.length !== 2) {
              throw new Error('a move is from a box to a box | what it carries');
            }
            const from = known(ends[0]);
            const to = known(ends[1]);
            if (!part.links.some((l) => joins(l, from, to))) {
              throw new Error(`there's no link between ${from} and ${to}`);
            }
            step.move = { from, to, what: rest.slice(bar + 3).trim() };
          } else if (word === 'code') {
            step.code = rest;
          } else {
            step.text = step.text === '' ? rest : `${step.text} ${rest}`;
          }
          break;
        }
        default:
          throw new Error(`isn't a word the tour knows: ${word}`);
      }
    } catch (e) {
      throw new Error(`tour.txt, line ${n + 1}: ${(e as Error).message}`);
    }
  });
  finishPart();
  if (found.length === 0) {
    throw new Error('tour.txt has no parts');
  }
  return found;
}

let tour: Part[] | undefined;

/** The tour's parts, in order: Spring, Spring Boot, a stream and a task. */
export function parts(file: string = __SPRING_TOUR__): Part[] {
  if (file !== __SPRING_TOUR__) {
    return parseTour(file);
  }
  tour ??= parseTour(file);
  return tour;
}

// ------------------------------------------------------------------ where the user is

/** The part shown, and the step reached in each part, so moving between parts never loses the place. */
export interface Place { part: number; steps: number[] }

export const startingPlace = (all: Part[] = parts()): Place => ({ part: 0, steps: all.map(() => 0) });
export const placePart = (place: Place, all: Part[] = parts()) => all[place.part];
export const stepIndex = (place: Place) => place.steps[place.part];
export const placeStep = (place: Place, all: Part[] = parts()) => placePart(place, all).steps[stepIndex(place)];
export const hasBack = (place: Place) => stepIndex(place) > 0;
export const hasNext = (place: Place, all: Part[] = parts()) =>
  stepIndex(place) < placePart(place, all).steps.length - 1;

const withStep = (place: Place, step: number): Place =>
  ({ part: place.part, steps: place.steps.map((s, i) => (i === place.part ? step : s)) });

/** Part {@code index}, at the step it was left at. */
export function choose(place: Place, index: number, all: Part[] = parts()): Place {
  if (index < 0 || index >= all.length) {
    throw new RangeError(`No part ${index}`);
  }
  return { part: index, steps: place.steps };
}
export const next = (place: Place, all: Part[] = parts()) =>
  (hasNext(place, all) ? withStep(place, stepIndex(place) + 1) : place);
export const back = (place: Place) => (hasBack(place) ? withStep(place, stepIndex(place) - 1) : place);
export const startAgain = (place: Place) => withStep(place, 0);

// ------------------------------------------------------------------ words

/** Every word the screen shows, the same as the desktop's SpringText and SpringBackground. */
export const TEXT = {
  INTRO: "Spring makes and wires an application's objects, Spring Boot starts and packages it, and Spring Cloud "
    + 'Data Flow runs Spring Boot apps as streams and tasks. Choose a part, then step through its picture.',
  PARTS_LABEL: 'Part',
  PARTS_HELP: 'Each part keeps its step, so you can move between them and come back to where you were.',
  BACK: 'Back',
  NEXT: 'Next',
  START_AGAIN: 'Start again',
  START_AGAIN_HELP: "Back to this part's first step",
  IN_CODE: 'In code',
  MOVING: 'Moving now',
  BACKGROUND_TITLE: 'How Spring, Spring Boot and Data Flow work',
  BACKGROUND_BUTTON: 'How it works',
  WHERE_YOU_ARE: 'Where you are',
};

export const partButton = (index: number, part: Part) => `${index + 1}. ${part.title}`;

export const stepHeading = (place: Place, all: Part[] = parts()) =>
  `Step ${stepIndex(place) + 1} of ${placePart(place, all).steps.length}: ${placeStep(place, all).title}`;

export const moving = (step: Step) => (step.move ? `${TEXT.MOVING}: ${step.move.what}` : '');

export const pictureLabel = (place: Place, all: Part[] = parts()) =>
  `${placePart(place, all).title}. ${stepHeading(place, all)}. ${moving(placeStep(place, all))}`;

export const codeText = (step: Step) => (step.code ? `${TEXT.IN_CODE}: ${step.code}` : '');

/** The part shown, its steps, and the step reached. */
export function whereYouAre(place: Place, all: Part[] = parts()): Section {
  const part = placePart(place, all);
  const shown: BackgroundPart[] = [{
    kind: 'paragraph',
    text: `You're on part ${place.part + 1}, ${part.title}: ${part.summary} Its steps are:`,
  }];
  part.steps.forEach((s, i) => shown.push({
    kind: 'item', text: `${i + 1}. ${s.title}${i === stepIndex(place) ? " (you're here)" : ''}`,
  }));
  return { heading: TEXT.WHERE_YOU_ARE, parts: shown };
}

/** How it works: the desktop's own background file, then where the user is. */
export function backgroundSections(place: Place, file: string = __SPRING_BACKGROUND__, all: Part[] = parts()): Section[] {
  return [...parseBackground(file), whereYouAre(place, all)];
}
