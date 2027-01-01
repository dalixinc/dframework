// A part with a few views of its idea, as on the desktop (ViewBoard in dframework-sets-core). If one of them is the map, it has
// numbers to sort.

import type { Exercise, Verdict } from '../learning/learning';
import type { Line } from '../learning/shapes';
import { ViewsBoard, verdict } from '../learning/viewsBoard';
import type { Pen } from '../relativity/drawings';
import type { Command, Key } from './board';
import { WORDS } from './board';
import type { Kind } from './numberMap';
import { Sorter } from './sorter';

export { strong, verdict } from '../learning/viewsBoard';
export const plain = (name: string, ...parts: (string | number)[]): Line => ({ text: WORDS.say(name, ...parts), strong: false });
export const button = (name: string, run: () => void): Command => ({ label: WORDS.say(name), help: WORDS.say(`${name} help`), run });
/** A whole number with commas, and a proper minus sign. */
export const comma = (number: number) => String(number).replace(/\B(?=(\d{3})+$)/g, ',').replace('-', '−');

export abstract class ViewBoard extends ViewsBoard {
  readonly sorter: Sorter | null;

  constructor(part: number, views: string[], kinds: Kind[] | null) {
    super(WORDS, part, views);
    this.sorter = kinds && new Sorter(() => this.changed(), part, kinds);
  }

  private get sorting(): Sorter | null {
    return this.view === 'map' ? this.sorter : null;
  }

  arrange(setup: string) {
    this.sorter?.reset();
    super.arrange(setup);
  }

  protected set(what: string, given: string[]) {
    if (what === 'number' && this.sorter) {
      this.sorter.choose(this.sorter.numbers.indexOf(given.join(' ')));
    } else if (what === 'map' && this.sorter) {
      this.sorter.point(given[0] as Kind);
    } else {
      this.setOwn(what, given);
    }
  }

  protected judge(exercise: Exercise): Verdict {
    return exercise.kind === 'sort' ? verdict(this.sorter!.isPlaced(exercise.wanted), '') : super.judge(exercise);
  }

  protected more(): Command[] {
    return this.sorting?.commands() ?? this.moreOwn();
  }

  lines(): Line[] {
    return this.sorting?.lines() ?? super.lines();
  }

  paint(pen: Pen, width: number, height: number) {
    if (this.sorting) {
      this.sorting.paint(pen, width, height);
    } else {
      super.paint(pen, width, height);
    }
  }

  press(x: number, y: number) {
    if (this.sorting) {
      this.sorting.press(x, y);
    } else {
      super.press(x, y);
    }
  }

  drag(x: number, y: number) {
    if (this.sorting) {
      this.sorting.drag(x, y);
    } else {
      super.drag(x, y);
    }
  }

  release(x: number, y: number) {
    if (this.sorting) {
      this.sorting.release(x, y);
    } else {
      super.release(x, y);
    }
  }

  protected tapped(key: Key) {
    if (this.sorting) {
      this.sorting.key(key);
    } else {
      super.tapped(key);
    }
  }

  /** One piece of a setup that isn't about the view or the map. */
  protected abstract setOwn(what: string, given: string[]): void;
  /** The buttons for a view that isn't the map. */
  protected abstract moreOwn(): Command[];
}
