// A part with a few views of its idea to choose from, as on the desktop (ViewBoard in dframework-sets-core). If one of them is
// the map, it has numbers to sort.

import type { Exercise, Verdict } from '../learning/learning';
import { RIGHT, wrong } from '../learning/learning';
import type { Pen } from '../relativity/drawings';
import type { Command, Key } from './board';
import { Board, WORDS } from './board';
import type { Kind } from './numberMap';
import { Sorter } from './sorter';
import type { Line } from './shapes';

export const strong = (text: string): Line => ({ text, strong: true });
export const plain = (name: string, ...parts: (string | number)[]): Line => ({ text: WORDS.say(name, ...parts), strong: false });
export const button = (name: string, run: () => void): Command => ({ label: WORDS.say(name), help: WORDS.say(`${name} help`), run });
export const verdict = (right: boolean, because: string): Verdict => (right ? RIGHT : wrong(because));
/** A whole number with commas, and a proper minus sign. */
export const comma = (number: number) => String(number).replace(/\B(?=(\d{3})+$)/g, ',').replace('-', '−');

export abstract class ViewBoard extends Board {
  view: string;
  readonly sorter: Sorter | null;

  constructor(part: number, readonly views: string[], kinds: Kind[] | null) {
    super(part);
    [this.view] = views;
    this.sorter = kinds && new Sorter(() => this.changed(), part, kinds);
  }

  private get sorting(): Sorter | null {
    return this.view === 'map' ? this.sorter : null;
  }

  arrange(setup: string) {
    [this.view] = this.views;
    this.sorter?.reset();
    this.start();
    for (const each of setup ? setup.split('|') : []) {
      const [what, ...rest] = each.trim().split(' ');
      if (what === 'view') {
        [this.view] = rest;
      } else if (what === 'number') {
        this.sorter!.choose(this.sorter!.numbers.indexOf(rest.join(' ')));
      } else if (what === 'map') {
        this.sorter!.point(rest[0] as Kind);
      } else {
        this.set(what, rest);
      }
    }
  }

  protected judge(exercise: Exercise): Verdict {
    return exercise.kind === 'sort' ? verdict(this.sorter!.isPlaced(exercise.wanted), '')
      : this.judgeView(exercise.kind, exercise.wanted);
  }

  keys(): string {
    return WORDS.say(`keys ${this.part} ${this.view}`);
  }

  commands(): Command[] {
    const views: Command[] = this.views.map((each) => ({
      ...button(`view ${this.part} ${each}`, () => this.look(each)), on: this.view === each,
    }));
    return [...views, ...(this.sorting?.commands() ?? this.more())];
  }

  private look(view: string) {
    this.view = view;
    this.changed();
  }

  lines(): Line[] {
    return this.sorting?.lines() ?? this.say();
  }

  paint(pen: Pen, width: number, height: number) {
    if (this.sorting) {
      this.sorting.paint(pen, width, height);
    } else {
      this.draw(pen, width, height);
    }
  }

  press(x: number, y: number) {
    if (this.sorting) {
      this.sorting.press(x, y);
    } else {
      this.down(x, y);
    }
  }

  drag(x: number, y: number) {
    if (this.sorting) {
      this.sorting.drag(x, y);
    } else {
      this.move(x, y);
    }
  }

  release(x: number, y: number) {
    if (this.sorting) {
      this.sorting.release(x, y);
    } else {
      this.up();
    }
  }

  key(key: Key) {
    if (key === 'move') {
      this.look(this.views[(this.views.indexOf(this.view) + 1) % this.views.length]);
    } else if (this.sorting) {
      this.sorting.key(key);
    } else {
      this.tap(key);
    }
  }

  /** Puts everything of this part's own back to how it starts. */
  protected abstract start(): void;
  /** One piece of a setup that isn't about the view or the map. */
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
