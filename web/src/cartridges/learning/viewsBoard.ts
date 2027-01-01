// A part with a few views of its idea to choose from, as on the desktop (ViewsBoard in dframework-learning-core).

import type { Pen } from '../relativity/drawings';
import type { Command, Key } from './board';
import { LessonBoard } from './board';
import type { Exercise, LessonFile, Verdict } from './learning';
import { RIGHT, wrong } from './learning';
import type { Line } from './shapes';

export const strong = (text: string): Line => ({ text, strong: true });
export const verdict = (right: boolean, because: string): Verdict => (right ? RIGHT : wrong(because));

export abstract class ViewsBoard extends LessonBoard {
  view: string;

  constructor(file: LessonFile, part: number, readonly views: string[]) {
    super(file, part);
    [this.view] = views;
  }

  protected plain(name: string, ...parts: (string | number)[]): Line {
    return { text: this.file.say(name, ...parts), strong: false };
  }

  protected button(name: string, run: () => void): Command {
    return { label: this.file.say(name), help: this.file.say(`${name} help`), run };
  }

  arrange(setup: string) {
    [this.view] = this.views;
    this.start();
    for (const each of setup ? setup.split('|') : []) {
      const [what, ...rest] = each.trim().split(' ');
      if (what === 'view') {
        [this.view] = rest;
      } else {
        this.set(what, rest);
      }
    }
  }

  protected judge(exercise: Exercise): Verdict {
    return this.judgeView(exercise.kind, exercise.wanted);
  }

  keys(): string {
    return this.file.say(`keys ${this.part} ${this.view}`);
  }

  commands(): Command[] {
    const views: Command[] = this.keepsView() ? [] : this.views.map((each) => ({
      ...this.button(`view ${this.part} ${each}`, () => this.look(each)), on: this.view === each,
    }));
    return [...views, ...this.more()];
  }

  everyKeys(): string[] {
    return this.views.map((each) => this.file.say(`keys ${this.part} ${each}`));
  }

  everyCommands(): string[][] {
    const now = this.view;
    const every = this.views.map((each) => {
      this.view = each;
      return [...this.views.map((name) => this.file.say(`view ${this.part} ${name}`)), ...this.more().map(({ label }) => label)];
    });
    this.view = now;
    return every;
  }

  /** Whether the view can't be changed just now, such as in an exercise that only makes sense in the one it starts with. */
  protected keepsView(): boolean {
    return false;
  }

  private look(view: string) {
    this.view = view;
    this.changed();
  }

  lines(): Line[] {
    return this.say();
  }

  paint(pen: Pen, width: number, height: number) {
    this.draw(pen, width, height);
  }

  press(x: number, y: number) {
    this.down(x, y);
  }

  drag(x: number, y: number) {
    this.move(x, y);
  }

  release(_x: number, _y: number) {
    this.up();
  }

  key(key: Key) {
    if (key !== 'move') {
      this.tapped(key);
    } else if (!this.keepsView()) {
      this.look(this.views[(this.views.indexOf(this.view) + 1) % this.views.length]);
    }
  }

  /** Passes on a key other than the one that changes the view. */
  protected tapped(key: Key) {
    this.tap(key);
  }

  /** Puts everything of this part's own back to how it starts. */
  protected abstract start(): void;
  /** One piece of a setup that isn't about the view. */
  protected abstract set(what: string, given: string[]): void;
  protected abstract judgeView(kind: string, wanted: string): Verdict;
  /** The buttons for this view, after the ones that choose it. */
  protected abstract more(): Command[];
  /** What's beside this view. */
  protected abstract say(): Line[];
  protected abstract draw(pen: Pen, width: number, height: number): void;
  protected abstract down(x: number, y: number): void;
  protected abstract move(x: number, y: number): void;
  protected abstract up(): void;
  /** A key other than the one that changes the view. */
  protected abstract tap(key: Key): void;
}
