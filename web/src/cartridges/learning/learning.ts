// What the lessons of the Image 7 Learning System share, as on the desktop (dframework-learning-core): the file that
// a lesson's words and exercises are in, and practising with them.

import { Fraction } from './fraction';

export type Level = 'start' | 'stretch' | 'challenge';
export const LEVELS: { id: Level; label: string }[] = [
  { id: 'start', label: 'Start' }, { id: 'stretch', label: 'Stretch' }, { id: 'challenge', label: 'Challenge' },
];

export interface Exercise {
  part: number;
  level: Level;
  setup: string;
  ask: string;
  /** The kind of answer, such as number, and the answer itself. */
  kind: string;
  wanted: string;
  yes: string;
  hint: string;
  why: string;
  /** Why some wrong answers are wrong, by what was given. */
  wrong: Record<string, string>;
}

export const isTyped = (exercise: Exercise) => TYPED.includes(exercise.kind);

/** A lesson's words and exercises. Each line is "name: words"; an exercise ends at the next one, or at a line of ---. */
export class LessonFile {
  private readonly words = new Map<string, string>();
  private readonly all: Exercise[] = [];

  constructor(text: string) {
    let exercise: Map<string, string> | null = null;
    for (const line of text.split(/\r?\n/)) {
      if (!line.trim() || line.startsWith('#')) {
        continue;
      }
      if (line === '---') {
        this.add(exercise);
        exercise = null;
        continue;
      }
      const colon = line.indexOf(': ');
      if (colon < 0) {
        throw new Error(`No name: ${line}`);
      }
      const name = line.slice(0, colon);
      if (name === 'exercise') {
        this.add(exercise);
        exercise = new Map();
      }
      const into: Map<string, string> = exercise ?? this.words;
      if (into.has(name)) {
        throw new Error(`Twice: ${line}`);
      }
      into.set(name, line.slice(colon + 2).trim());
    }
    this.add(exercise);
  }

  private add(lines: Map<string, string> | null) {
    if (!lines) {
      return;
    }
    const get = (name: string) => {
      const value = lines.get(name);
      if (value === undefined) {
        throw new Error(`An exercise has no ${name}`);
      }
      return value;
    };
    const [part, level] = get('exercise').split(' ');
    const [kind, ...wanted] = get('answer').split(' ');
    this.all.push({
      part: Number(part),
      level: level as Level,
      setup: lines.get('setup') ?? '',
      ask: get('ask'),
      kind,
      wanted: wanted.join(' '),
      yes: get('yes'),
      hint: get('hint'),
      why: get('why'),
      wrong: Object.fromEntries([...lines].filter(([name]) => name.startsWith('wrong ')).map(([name, why]) => [name.slice(6), why])),
    });
  }

  has(name: string): boolean {
    return this.words.has(name);
  }

  /** The words with this name, with {0}, {1} and so on filled in. */
  say(name: string, ...parts: (string | number)[]): string {
    const text = this.words.get(name);
    if (text === undefined) {
      throw new Error(`No words called ${name}`);
    }
    return parts.reduce<string>((so, part, i) => so.split(`{${i}}`).join(String(part)), text);
  }

  exercises(part: number): Exercise[] {
    return this.all.filter((each) => each.part === part);
  }
}

/** What a lesson makes of an answer. One that can't be read isn't counted as a try. */
export interface Verdict {
  right: boolean;
  because: string;
  counts: boolean;
}

export const RIGHT: Verdict = { right: true, because: '', counts: true };
export const wrong = (because: string): Verdict => ({ right: false, because, counts: true });

const TYPED = ['number', 'ratio', 'decimal', 'name', 'between'];
const unread = (because: string): Verdict => ({ right: false, because, counts: false });

/** What a typed answer is worth. Every number is compared exactly, however it was written, so 2/4 is 1/2, and 0.999… is 1. */
export function judgeTyped(exercise: Exercise, typed: string): Verdict {
  const given = Fraction.read(typed);
  if (!given) {
    return unread(/\d(…|\.\.\.)$/.test(typed.trim()) ? "Type the part that repeats twice, so it's clear what comes next, such as 0.1818…"
      : 'Type a number, such as 3, −3, 3/4 or 0.75.');
  }
  const { kind } = exercise;
  const wanted = exercise.wanted.split(' ');
  const [first, second] = wanted.map((each) => Fraction.read(each)!);
  if (kind === 'ratio' && !typed.includes('/')) {
    return unread('Type it as a fraction, such as 3/4.');
  }
  if (kind === 'decimal' && !/[.…]/.test(typed)) {
    return unread('Type it as a decimal, such as 0.75.');
  }
  const right = kind === 'between' ? given.compare(first) > 0 && given.compare(second) < 0
    : given.equals(first) && (kind !== 'name' || typed.replace(/ /g, '') !== wanted[0]);
  if (right) {
    return RIGHT;
  }
  const known = Object.entries(exercise.wrong).find(([each]) => Fraction.read(each)!.equals(given));
  const it = typed.trim();
  return wrong(known ? known[1] : kind === 'between' ? `${it} isn't between ${wanted[0]} and ${wanted[1]}.`
    : kind === 'name' ? (given.equals(first) ? "That's the name it has already." : `${it} is a different number.`) : `It isn't ${it}.`);
}

/** Practising one part's exercises: nothing is locked or scored. A hint comes first, then the reason. */
export class Practice {
  now: Exercise | null = null;
  typed = '';
  reply = '';
  private tries = 0;

  constructor(private readonly all: Exercise[]) {}

  private these(level: Level): Exercise[] {
    return this.all.filter((each) => each.level === level);
  }

  /** Starts this level's first exercise, or, if one of that level is shown, goes on to its next. */
  pick(level: Level): Exercise {
    const these = this.these(level);
    this.now = these[this.now?.level === level ? (these.indexOf(this.now) + 1) % these.length : 0];
    this.typed = '';
    this.reply = '';
    this.tries = 0;
    return this.now;
  }

  stop() {
    this.now = null;
    this.typed = '';
    this.reply = '';
    this.tries = 0;
  }

  count(): string {
    if (!this.now) {
      return '';
    }
    const these = this.these(this.now.level);
    return `${these.indexOf(this.now) + 1} of ${these.length}`;
  }

  type(text: string) {
    if (text !== this.typed) {
      this.typed = text;
      this.reply = '';
    }
  }

  moved() {
    this.reply = '';
  }

  check(verdict: Verdict) {
    if (!this.now) {
      return;
    }
    if (verdict.right) {
      this.reply = this.now.yes;
      this.tries = 0;
    } else if (!verdict.counts) {
      this.reply = verdict.because;
    } else {
      this.tries += 1;
      this.reply = this.tries === 1 ? `Not yet. ${this.now.hint}` : `${verdict.because} ${this.now.why}`.trim();
    }
  }
}
