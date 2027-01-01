// Part 1: fruit that goes in and out of a set, as on the desktop (SetBoard in dframework-sets-core).

import type { Exercise, Verdict } from '../learning/learning';
import { RIGHT, wrong } from '../learning/learning';
import type { Pen } from '../relativity/drawings';
import type { Command, Key } from './board';
import { Board, WORDS } from './board';
import type { Box, Line } from '../learning/shapes';
import { has, ring, token, under } from '../learning/shapes';

const FRUIT = WORDS.say('fruits').split(', ');

/** Which fruit this is. The second apple is apple2. */
const which = (name: string) => (name === 'apple2' ? FRUIT.lastIndexOf('apple') : FRUIT.indexOf(name));
const written = (names: string[]) => (names.length ? `{${names.join(', ')}}` : '{ }');

export class SetBoard extends Board {
  /** Which fruit are in, in the order they went in. */
  private in: number[] = [];
  /** The other set, or null if this idea doesn't have one. */
  private b: string[] | null = null;
  private chosen = 0;
  /** How many places round the list has been turned, to write it in another order. */
  private turned = 0;
  private held = -1;
  private moved = false;
  private at = { x: 0, y: 0 };
  private pressed = { x: 0, y: 0 };
  boxes: Box[] = [];
  circle = { x: 0, y: 0, radius: 0 };

  constructor() {
    super(1);
    this.reset();
  }

  arrange(setup: string) {
    this.in = [];
    this.b = null;
    this.chosen = 0;
    this.turned = 0;
    this.held = -1;
    for (const each of setup.split('|')) {
      const [what, ...names] = each.trim().split(/ +/);
      if (what === 'in') {
        this.in = names.map(which);
      } else if (what === 'b') {
        this.b = names;
      } else if (what === 'choose') {
        this.chosen = which(names[0]);
      } else {
        throw new Error(setup);
      }
    }
  }

  members(): string[] {
    return [...new Set(this.in.map((each) => FRUIT[each]))];
  }

  move(fruit: number) {
    this.chosen = fruit;
    this.in = this.in.includes(fruit) ? this.in.filter((each) => each !== fruit) : [...this.in, fruit];
    this.turned = 0;
    this.changed();
  }

  protected judge(exercise: Exercise): Verdict {
    const members = this.members();
    const same = (names: string[]) => names.length === members.length && names.every((each) => members.includes(each));
    let right: boolean;
    switch (exercise.kind) {
      case 'size': right = members.length === Number(exercise.wanted); break;
      case 'set': right = same(exercise.wanted ? exercise.wanted.split(' ') : []); break;
      case 'inside': right = members.length === Number(exercise.wanted) && members.every((each) => this.b!.includes(each)); break;
      default: throw new Error(exercise.kind);
    }
    return right ? RIGHT : wrong((this.in.length > members.length && exercise.wrong.repeat) || '');
  }

  commands(): Command[] {
    const many = this.members().length;
    return [
      { label: WORDS.say('order'), help: WORDS.say('order help'), run: () => { this.turned = many < 2 ? 0 : (this.turned % (many - 1)) + 1; } },
      { label: WORDS.say('empty'), help: WORDS.say('empty help'), run: () => { this.in = []; this.turned = 0; this.changed(); } },
    ];
  }

  lines(): Line[] {
    const members = this.members();
    const plain = (text: string): Line => ({ text, strong: false });
    const lines: Line[] = [{ text: `A = ${written(members)}`, strong: true }];
    lines.push(plain(members.length === 0 ? WORDS.say('members none') : members.length === 1 ? WORDS.say('members one') : WORDS.say('members', members.length)));
    if (this.in.length > members.length) {
      lines.push(plain(WORDS.say('same repeats', written(this.in.map((each) => FRUIT[each])))));
    }
    if (this.turned > 0) {
      const from = members.length - this.turned;
      lines.push(plain(WORDS.say('same order', written([...members.slice(from), ...members.slice(0, from)]))));
    }
    const name = FRUIT[this.chosen];
    lines.push(plain(WORDS.say(members.includes(name) ? 'is in' : 'not in', name)));
    if (this.b) {
      lines.push({ text: `B = ${written(this.b)}`, strong: true });
      const missing = this.b.find((each) => !members.includes(each));
      lines.push(plain(missing ? WORDS.say('not subset', missing) : WORDS.say(this.b.length === members.length ? 'equal' : 'subset')));
    }
    return lines;
  }

  paint(pen: Pen, width: number, height: number) {
    const line = pen.lineHeight();
    const tokenWidth = Math.max(...FRUIT.map((each) => pen.textWidth(each, true))) + line * 1.4;
    const tokenHeight = Math.min(line * 1.7, (height - line * 2) / 3 - 4);
    const radius = Math.min(height / 2 - 4, width * 0.29);
    const cx = width - radius - 4;
    const cy = height / 2;
    this.circle = { x: cx, y: cy, radius };

    pen.ink('muted');
    pen.text(WORDS.say('outside'), 2, pen.ascent(), false);
    pen.ink('text');
    ring(pen, cx, cy, radius, 1, 0, []);
    pen.text('A', cx - radius * 0.72 - pen.textWidth('A', true) - 8, cy - radius * 0.72, true);

    const trayWidth = width - 2 * radius - 24;
    const stepX = Math.min(tokenWidth + 10, Math.max(tokenWidth, trayWidth / 2));
    const stepY = Math.min(tokenHeight + 14, (height - line * 1.4) / 3);
    const ringStepX = Math.min(tokenWidth + 6, radius * 0.86);
    const many = this.in.length;
    this.boxes = FRUIT.map((_, i) => {
      const place = this.in.indexOf(i);
      let x = 2 + (i % 2) * stepX;
      let y = line * 1.4 + Math.floor(i / 2) * stepY;
      if (place >= 0) {
        // Its place outside stays marked, so it's plain where it goes back to.
        pen.ink('grid');
        pen.line(x + tokenWidth * 0.3, y + tokenHeight / 2, x + tokenWidth * 0.7, y + tokenHeight / 2, 2, true);
        x = cx - ringStepX / 2 + (place % 2) * ringStepX - tokenWidth / 2;
        y = cy + (Math.floor(place / 2) - (Math.max(1, Math.floor((many + 1) / 2)) - 1) / 2) * Math.min(stepY, radius * 0.55) - tokenHeight / 2;
        if (many % 2 === 1 && place === many - 1) {
          x = cx - tokenWidth / 2;
        }
      }
      return { x, y, width: tokenWidth, height: tokenHeight };
    });
    const dragging = this.held >= 0 && this.moved;
    this.boxes.forEach((box, i) => {
      if (!(dragging && i === this.held)) {
        token(pen, box, FRUIT[i], i === this.chosen);
      }
    });
    if (dragging) {
      token(pen, under(this.at.x, this.at.y, tokenWidth, tokenHeight, width, height), FRUIT[this.held], true);
    }
  }

  press(x: number, y: number) {
    this.moved = false;
    this.pressed = { x, y };
    this.held = this.boxes.findIndex((box) => has(box, x, y));
    if (this.held >= 0) {
      this.chosen = this.held;
    }
  }

  drag(x: number, y: number) {
    this.moved ||= Math.hypot(x - this.pressed.x, y - this.pressed.y) > 5;
    this.at = { x, y };
  }

  release(x: number, y: number) {
    const inside = Math.hypot(x - this.circle.x, y - this.circle.y) <= this.circle.radius;
    if (this.held >= 0 && (!this.moved || this.in.includes(this.held) !== inside)) {
      this.move(this.held);
    }
    this.held = -1;
    this.moved = false;
  }

  key(key: Key) {
    if (key === 'left' || key === 'up') {
      this.chosen = (this.chosen + FRUIT.length - 1) % FRUIT.length;
    } else if (key === 'right' || key === 'down') {
      this.chosen = (this.chosen + 1) % FRUIT.length;
    } else {
      this.move(this.chosen);
    }
  }
}
