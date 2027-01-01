// One part of a lesson: where the person has got to, the picture they play with, and the exercises, as on the desktop
// (LessonBoard in dframework-learning-core).

import type { Pen } from '../relativity/drawings';
import type { Exercise, LessonFile, Level, Verdict } from './learning';
import { LEVELS, Practice, isTyped, judgeTyped } from './learning';
import type { Line } from './shapes';
import { column } from './shapes';

export type Key = 'left' | 'right' | 'up' | 'down' | 'move' | 'colour';

/** A button for this part. `on` is left out if it isn't one that stays on. */
export interface Command {
  label: string;
  help: string;
  on?: boolean;
  run: () => void;
}

export interface Words {
  title: string;
  text: string;
}

export abstract class LessonBoard {
  step = 1;
  focused = false;
  readonly steps: number;
  readonly practice: Practice;

  constructor(protected readonly file: LessonFile, readonly part: number) {
    let count = 0;
    while (file.has(`step ${part}.${count + 1}`)) {
      count++;
    }
    this.steps = count;
    this.practice = new Practice(file.exercises(part));
  }

  title(): string {
    return this.file.say(`part ${this.part}`);
  }

  canGoBack(): boolean {
    return this.step > 1 || this.practice.now !== null;
  }

  canGoOn(): boolean {
    return this.step < this.steps || this.practice.now !== null;
  }

  /** The idea before, or back to this one from an exercise. */
  back() {
    this.show(this.practice.now ? this.step : Math.max(1, this.step - 1));
  }

  next() {
    this.show(this.practice.now ? this.step : Math.min(this.steps, this.step + 1));
  }

  /** Shows an idea, with its picture as it starts. */
  show(which: number) {
    this.step = which;
    this.practice.stop();
    this.arrange(this.file.say(`step ${this.part}.${which} setup`));
  }

  reset() {
    this.show(1);
  }

  pick(level: Level) {
    this.arrange(this.practice.pick(level).setup);
  }

  check() {
    const { now, typed } = this.practice;
    if (now) {
      this.practice.check(isTyped(now) ? judgeTyped(now, typed) : this.judge(now));
    }
  }

  words(): Words {
    const { now, reply } = this.practice;
    if (!now) {
      return this.idea(this.step);
    }
    return { title: now.ask, text: reply || this.trying(now, this.practice.count()) };
  }

  private idea(step: number): Words {
    return { title: this.file.say(`step ${this.part}.${step} title`), text: this.file.say(`step ${this.part}.${step}`) };
  }

  /** Everything that could be shown above the picture, so the screen can leave room for the longest. */
  everyWords(): Words[] {
    const every: Words[] = [];
    for (let i = 1; i <= this.steps; i++) {
      every.push(this.idea(i));
    }
    for (const each of this.file.exercises(this.part)) {
      for (const text of [this.trying(each, '3 of 3'), each.yes, `Not yet. ${each.hint}`, each.why,
        ...Object.values(each.wrong).map((why) => `${why} ${each.why}`)]) {
        every.push({ title: each.ask, text });
      }
    }
    return every;
  }

  protected changed() {
    this.practice.moved();
  }

  keys(): string {
    return this.file.say(`keys ${this.part}`);
  }

  /** Every line of keys this part can have, so the screen can leave room for the longest. */
  everyKeys(): string[] {
    return [this.keys()];
  }

  /** The labels of every set of buttons this part can have, for the same reason. */
  everyCommands(): string[][] {
    return [this.commands().map(({ label }) => label)];
  }

  paintSide(pen: Pen, width: number, height: number): number {
    return column(pen, width, height, this.lines());
  }

  /** What's beside the picture, as one piece of text to be read aloud. */
  describe(): string {
    return this.lines().map((line) => line.text).join(' ');
  }

  /** Sets the picture up, such as "in apple pear | b apple plum". */
  abstract arrange(setup: string): void;
  protected abstract judge(exercise: Exercise): Verdict;
  abstract commands(): Command[];
  abstract paint(pen: Pen, width: number, height: number): void;
  abstract lines(): Line[];
  abstract press(x: number, y: number): void;
  abstract drag(x: number, y: number): void;
  abstract release(x: number, y: number): void;
  abstract key(key: Key): void;

  private trying(exercise: Exercise, count: string): string {
    const level = LEVELS.find((each) => each.id === exercise.level)!.label;
    return this.file.say(isTyped(exercise) ? 'try number' : 'try', level, count);
  }
}
