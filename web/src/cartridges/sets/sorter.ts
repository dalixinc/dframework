// Numbers to put where they belong on the map, as on the desktop (Sorter in dframework-sets-core). The numbers, and why each
// belongs where it does, are in the lesson's words.

import type { Pen } from '../relativity/drawings';
import type { Command, Key } from './board';
import { WORDS } from './board';
import type { Kind } from './numberMap';
import { KINDS, NumberMap, SIGNS } from './numberMap';
import type { Box, Line } from '../learning/shapes';
import { has, token, under } from '../learning/shapes';

const mod = (a: number, b: number) => ((a % b) + b) % b;

/** The smallest of these sets that a number is in. */
export function homeOf(number: string, kinds: Kind[]): Kind {
  const smallest = KINDS.indexOf(WORDS.say(`home of ${number}`) as Kind);
  return kinds.find((each) => KINDS.indexOf(each) >= smallest)!;
}

export class Sorter {
  readonly numbers: string[];
  private placed: boolean[];
  private readonly map = new NumberMap();
  tokens: Box[] = [];
  private number = 0;
  /** The box that's chosen, and the one that the number was last put in wrongly. */
  private chosen: Kind | null = null;
  private tried: Kind | null = null;
  private held = false;
  private moved = false;
  private at = [0, 0];
  private pressed = [0, 0];

  constructor(private readonly changed: () => void, part: number, readonly kinds: Kind[]) {
    this.numbers = WORDS.say(`sort ${part}`).split(', ');
    this.placed = this.numbers.map(() => false);
  }

  reset() {
    this.placed = this.numbers.map(() => false);
    this.number = 0;
    this.chosen = null;
    this.tried = null;
    this.held = false;
  }

  choose(which: number) {
    this.number = mod(which, this.numbers.length);
    this.tried = null;
  }

  point(kind: Kind) {
    this.chosen = kind;
  }

  isPlaced(name: string) {
    return this.placed[this.numbers.indexOf(name)];
  }

  /** Puts the number in a box. It only stays if that's the smallest set it's in. */
  put(kind: Kind | null) {
    if (!kind) {
      return;
    }
    const right = kind === homeOf(this.numbers[this.number], this.kinds);
    this.placed[this.number] = right;
    this.tried = right ? null : kind;
    this.chosen = null;
    this.changed();
  }

  commands(): Command[] {
    return [
      { label: WORDS.say('another'), help: WORDS.say('another help'), run: () => this.choose(this.number + 1) },
      { label: WORDS.say('put'), help: WORDS.say('put help'), run: () => this.put(this.chosen) },
    ];
  }

  lines(): Line[] {
    const name = this.numbers[this.number];
    const home = homeOf(name, this.kinds);
    const { tried, chosen } = this;
    const lines: Line[] = this.placed[this.number] ? [
      { text: `${name}: ${WORDS.say(`one of ${home}`)}`, strong: true },
      { text: WORDS.say(`because ${name}`), strong: false },
    ] : [
      { text: WORDS.say('where', name), strong: true },
      { text: tried ? WORDS.say(KINDS.indexOf(tried) < KINDS.indexOf(home) ? 'not there' : 'smaller', name, WORDS.say(`the ${tried}`)) : WORDS.say('where help'), strong: false },
    ];
    if (chosen) {
      lines.push({ text: WORDS.say(`about ${chosen}`, SIGNS[chosen]), strong: false });
    }
    lines.push({ text: WORDS.say('sorted', this.placed.filter(Boolean).length, this.numbers.length), strong: false });
    return lines;
  }

  paint(pen: Pen, width: number, height: number) {
    const high = pen.lineHeight() * 1.2;
    let x = 2;
    let y = 2;
    this.tokens = this.numbers.map((each) => {
      const wide = pen.textWidth(each, true) + high * 0.8;
      if (x + wide > width - 2) {
        x = 2;
        y += high + 5;
      }
      const box = { x, y, width: wide, height: high };
      x += wide + 7;
      return box;
    });
    const top = y + high + 8;
    const name = this.numbers[this.number];
    this.map.drawSets(pen, { x: 1, y: top, width: width - 2, height: height - top - 2 }, this.kinds,
      this.placed[this.number] ? homeOf(name, this.kinds) : null, name, this.chosen);
    this.tokens.forEach((box, i) => {
      const dragged = i === this.number && this.held && this.moved;
      token(pen, dragged ? under(this.at[0], this.at[1], box.width, box.height, width, height) : box, this.numbers[i], i === this.number);
    });
  }

  press(x: number, y: number) {
    this.held = false;
    const which = this.tokens.findIndex((box) => has(box, x, y));
    if (which >= 0) {
      this.choose(which);
      this.held = true;
      this.moved = false;
      this.pressed = [x, y];
      return;
    }
    const kind = this.map.at(x, y);
    this.chosen = kind === this.chosen ? null : kind;
  }

  drag(x: number, y: number) {
    if (this.held) {
      this.moved ||= Math.hypot(x - this.pressed[0], y - this.pressed[1]) > 4;
      this.at = [x, y];
    }
  }

  release(x: number, y: number) {
    if (this.held && this.moved) {
      this.put(this.map.at(x, y));
    }
    this.held = false;
  }

  key(key: Key) {
    if (key === 'left' || key === 'right') {
      this.choose(this.number + (key === 'left' ? -1 : 1));
    } else if (key === 'up' || key === 'down') {
      this.chosen = this.kinds[this.chosen ? mod(this.kinds.indexOf(this.chosen) + (key === 'up' ? 1 : -1), this.kinds.length) : 0];
    } else {
      this.put(this.chosen);
    }
  }
}
