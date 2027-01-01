// Part 1: adding, as sets put together, as steps along a line, and as groups with brackets, as on the desktop (AddBoard in
// dframework-towers-core).

import { Fraction, NumberLine } from '../learning/fraction';
import type { Verdict } from '../learning/learning';
import { Rings } from '../learning/rings';
import type { Box, Line } from '../learning/shapes';
import { THICK, arrow, has, hop, label, ring, token } from '../learning/shapes';
import { strong, verdict } from '../learning/viewsBoard';
import type { Command, Key } from '../learning/board';
import type { Pen } from '../relativity/drawings';
import { TowersBoard, WORDS, count, within } from './towersBoard';

const PEOPLE = WORDS.say('people').split(', ');
/** The places a person can be, in the order that Move them goes through: A only, both, B only, and neither. */
const ROUND = [1, 3, 2, 0];
/** The most steps in either walk. */
export const MOST = 7;
const BIGGEST_GROUP = 5;
const ONE = new Fraction(1);

const after = (place: number) => ROUND[(ROUND.indexOf(place) + 1) % ROUND.length];
const list = (names: string[]) => (names.length < 2 ? names.join('') : `${names.slice(0, -1).join(', ')} and ${names[names.length - 1]}`);

/** A round bracket: one that opens if `way` is 1, and one that closes if it's −1. */
function bracket(pen: Pen, x: number, top: number, low: number, way: number) {
  const steps = Array.from({ length: 9 }, (_, i) => i);
  pen.polyline(steps.map((i) => x + way * (4 - 7 * Math.sin((Math.PI * i) / 8))), steps.map((i) => top + ((low - top) * i) / 8), THICK);
}

export class AddBoard extends TowersBoard {
  /** Where each person is: 1 for A and 2 for B, added up. */
  where: number[] = [];
  private person = 0;
  /** Where the keys would move them to, or -1 until they're used. */
  private at = -1;
  private first = 0;
  private then = 0;
  private both = false;
  private groups: number[] = [];
  private group = 0;
  /** Whether the brackets are round the last two. */
  private last = false;

  private rings: Rings | null = null;
  boxes: Box[] = [];
  private moved = false;
  private pointer = { x: 0, y: 0 };
  private pressed = { x: 0, y: 0 };
  /** What's being dragged: a person, or which end of which walk, or -1. */
  private held = -1;
  private line: NumberLine | null = null;
  private rowHeight = 0;
  private groupBoxes: Box[] = [];

  constructor() {
    super(1, ['sets', 'steps', 'groups']);
    this.reset();
  }

  protected start() {
    this.where = [1, 1, 1, 2, 2, 0];
    this.first = 3;
    this.then = 4;
    this.groups = [2, 3, 4];
    this.both = false;
    this.last = false;
    this.person = 0;
    this.at = -1;
    this.group = 0;
    this.held = -1;
  }

  protected set(what: string, given: string[]) {
    const numbers = given.map(Number);
    switch (what) {
      case 'people': this.where = numbers; break;
      case 'walk': [this.first, this.then] = numbers; break;
      case 'both': this.both = true; break;
      case 'groups': this.groups = numbers; break;
      default: throw new Error(what);
    }
  }

  // ---- what there is

  /** How many are in A if `which` is 1, in B if it's 2, and in either if it's 3. */
  private in(which: number): number {
    return this.where.filter((each) => each & which).length;
  }

  private who(place: (where: number) => boolean): string[] {
    return PEOPLE.filter((_, i) => place(this.where[i]));
  }

  put(who: number, place: number) {
    this.person = who;
    if (this.where[who] !== place) {
      this.where[who] = place;
      this.changed();
    }
  }

  walk(one: number, two: number) {
    this.first = within(0, one, MOST);
    this.then = within(0, two, MOST);
    this.changed();
  }

  private resize(by: number) {
    this.groups[this.group] = within(1, this.groups[this.group] + by, BIGGEST_GROUP);
    this.changed();
  }

  private brackets() {
    this.last = !this.last;
    this.changed();
  }

  private order() {
    this.both = !this.both;
    this.changed();
  }

  private moveTo(): number {
    return this.at < 0 ? after(this.where[this.person]) : this.at;
  }

  protected judgeView(kind: string, wanted: string): Verdict {
    const want = wanted.split(' ').map(Number);
    if (kind === 'people') {
      const now = [this.in(1), this.in(2), this.in(3)];
      return verdict(now.every((each, i) => each === want[i]), WORDS.say('your people', ...now));
    }
    return verdict(this.first === want[0] && this.then === want[1], WORDS.say('your steps', `${this.first} + ${this.then}`));
  }

  // ---- in words

  protected say(): Line[] {
    return this.view === 'sets' ? this.saySets() : this.view === 'steps' ? this.saySteps() : this.sayGroups();
  }

  private saySets(): Line[] {
    const a = this.in(1);
    const b = this.in(2);
    const altogether = this.in(3);
    const twice = this.who((place) => place === 3);
    const all = this.who((place) => place !== 0);
    const sum = `${a} + ${b}`;
    return [strong(`${sum}${twice.length ? ` − ${twice.length}` : ''} = ${altogether}`),
      ...(twice.length ? [this.plain('twice', sum, a + b, list(twice)), this.plain('take away', twice.length, altogether)] : [this.plain('nobody twice')]),
      all.length ? this.plain('together', list(all)) : this.plain('together none'),
      this.plain('person', PEOPLE[this.person], WORDS.say(`in ${this.where[this.person]}`), WORDS.say(`to ${this.moveTo()}`))];
  }

  private saySteps(): Line[] {
    const { first, then, both } = this;
    const sum = first + then;
    return [strong(`${first} + ${then} = ${sum}${both ? ` = ${then} + ${first}` : ''}`),
      sum === 0 ? this.plain('land none') : then === 0 ? this.plain('land first', first) : first === 0 ? this.plain('land then', then)
        : this.plain('land', count('steps', first), then, sum),
      ...(both ? [this.plain('land both', sum)] : [])];
  }

  private sayGroups(): Line[] {
    const [a, b, c] = this.groups;
    const sum = a + b + c;
    return [...(this.last
      ? [strong(`${a} + (${b} + ${c}) = ${sum}`), this.plain('first group', `${b} + ${c}`, b + c, `${a} + ${b + c}`, sum)]
      : [strong(`(${a} + ${b}) + ${c} = ${sum}`), this.plain('first group', `${a} + ${b}`, a + b, `${a + b} + ${c}`, sum)]),
    this.plain('dots stay'), this.plain('change', WORDS.say(`which ${this.group + 1}`))];
  }

  protected more(): Command[] {
    const { first, then } = this;
    switch (this.view) {
      case 'sets': return [
        this.button('next person', () => { this.person = (this.person + 1) % PEOPLE.length; }),
        this.button('move person', () => { this.put(this.person, this.moveTo()); this.at = -1; })];
      case 'steps': return [
        { ...this.button('both orders', () => this.order()), on: this.both },
        this.button('less first', () => this.walk(first - 1, then)), this.button('more first', () => this.walk(first + 1, then)),
        this.button('less then', () => this.walk(first, then - 1)), this.button('more then', () => this.walk(first, then + 1))];
      default: return [
        this.button('brackets', () => this.brackets()), this.button('next number', () => { this.group = (this.group + 1) % 3; }),
        this.button('fewer', () => this.resize(-1)), this.button('more', () => this.resize(1))];
    }
  }

  // ---- the picture

  protected draw(pen: Pen, width: number, height: number) {
    if (this.view === 'sets') {
      this.drawSets(pen, width, height);
    } else if (this.view === 'steps') {
      this.drawSteps(pen, width, height);
    } else {
      this.drawGroups(pen, width, height);
    }
  }

  private drawSets(pen: Pen, width: number, height: number) {
    if (!this.rings?.suits(pen, width, height, 2)) {
      // Room for the widest the names can be.
      this.rings = new Rings(pen, width, height, [WORDS.say('ring', 'A', PEOPLE.length), WORDS.say('ring', 'B', PEOPLE.length)], '', PEOPLE);
    }
    const rings = this.rings!;
    this.boxes = rings.places(this.where);
    rings.draw(pen, this.boxes, [WORDS.say('ring', 'A', this.in(1)), WORDS.say('ring', 'B', this.in(2))], '');
    if (this.focused && this.at >= 0) {
      rings.mark(pen, this.at);
    }
    const dragging = this.held >= 0 && this.moved;
    this.boxes.forEach((box, i) => {
      if (!(dragging && i === this.held)) {
        token(pen, box, PEOPLE[i], i === this.person);
      }
    });
    if (dragging) {
      token(pen, rings.held(this.pointer.x, this.pointer.y), PEOPLE[this.held], true);
    }
  }

  private drawSteps(pen: Pen, width: number, height: number) {
    this.line = new NumberLine(new Fraction(0), new Fraction(2 * MOST), 16, width - 20);
    this.rowHeight = height / (this.both ? 2 : 1);
    this.drawWalks(pen, width, this.rowHeight, 0, this.first, this.then);
    if (this.both) {
      this.drawWalks(pen, width, this.rowHeight, this.rowHeight, this.then, this.first);
    }
  }

  /** Two walks along a line: `one` steps, and then `two`. The first walk is always solid, and the second broken. */
  private drawWalks(pen: Pen, width: number, high: number, top: number, one: number, two: number) {
    const text = pen.lineHeight();
    const axis = top + high - text - 12;
    const named = high > text * 3.4;
    if (named) {
      pen.ink('muted');
      pen.text(WORDS.say('walk order', count('steps', one), two), 6, top + 2 + pen.ascent(), false);
    }
    pen.ink('text');
    pen.line(8, axis, width - 4, axis, THICK, false);
    arrow(pen, width - 2, axis, 1);
    const sum = one + two;
    const step = this.x(1) - this.x(0);
    for (let i = 0; i <= 2 * MOST; i++) {
      pen.line(this.x(i), axis - 6, this.x(i), axis + 6, 2.5, false);
      const marked = i === sum || i === one;
      if (marked || pen.textWidth('14', false) + 6 < step || (i % 2 === 0 && Math.abs(i - sum) > 1 && Math.abs(i - one) > 1)) {
        pen.text(String(i), this.x(i) - pen.textWidth(String(i), marked) / 2, axis + 9 + pen.ascent(), marked);
      }
    }
    const rise = Math.max(6, Math.min(step * 1.1, axis - top - 14 - (named ? text : 0)));
    for (let i = 0; i < sum; i++) {
      pen.ink(i < one ? 'accent' : 'text');
      hop(pen, this.x(i), this.x(i + 1), axis - 8, rise, i >= one);
    }
    pen.ink('accent');
    pen.oval(this.x(one) - 6, axis - 6, 12, 12, true);
    ring(pen, this.x(sum), axis, 9, 1, 0, []);
  }

  x(number: number): number {
    return this.line!.x(new Fraction(number));
  }

  private drawGroups(pen: Pen, width: number, height: number) {
    const { groups, last } = this;
    const all = groups.reduce((sum, each) => sum + each, 0);
    const gap = 26;
    // The same size whatever the numbers are, so nothing jumps.
    const size = Math.min((width - 2 * gap - 30) / (3 * BIGGEST_GROUP), Math.min(30, height * 0.25));
    const text = pen.lineHeight();
    let x = (width - all * size - 2 * gap) / 2;
    const y = height / 2 - size / 2;
    this.groupBoxes = groups.map((many) => {
      const box = { x, y: y - text - 6, width: many * size, height: size + text + 10 };
      x += many * size + gap;
      return box;
    });
    const from = this.groupBoxes[last ? 1 : 0];
    const to = this.groupBoxes[last ? 2 : 1];
    const left = from.x - 9;
    const right = to.x + to.width + 9;
    const top = from.y - 5;
    const low = from.y + from.height + 5;
    pen.ink('accentFill');
    pen.polygon([left, right, right, left], [top, top, low, low], true);
    pen.ink('text');
    bracket(pen, left, top, low, 1);
    bracket(pen, right, top, low, -1);
    this.groupBoxes.forEach((box, i) => {
      for (let j = 0; j < groups[i]; j++) {
        // The middle ones are square, so the three can be told apart.
        const dx = box.x + j * size + 2;
        pen.ink('accent');
        if (i === 1) {
          pen.polyline([dx, dx + size - 4, dx + size - 4, dx, dx], [y, y, y + size - 4, y + size - 4, y], THICK);
        } else {
          pen.oval(dx, y, size - 4, size - 4, i === 0);
        }
      }
      const name = String(groups[i]);
      const middle = box.x + box.width / 2;
      pen.ink('text');
      label(pen, name, middle, box.y + pen.ascent(), width, true);
      if (i === this.group) {
        const wide = pen.textWidth(name, true) / 2 + 4;
        pen.line(middle - wide, box.y + text, middle + wide, box.y + text, THICK, false);
      }
      if (i < 2) {
        label(pen, '+', box.x + box.width + gap / 2, y + (size - 4 - text) / 2 + pen.ascent(), width, true);
      }
    });
    const sum = last ? groups[1] + groups[2] : groups[0] + groups[1];
    if (low + text + 4 < height) {
      label(pen, String(sum), (left + right) / 2, low + 4 + pen.ascent(), width, true);
    }
  }

  // ---- the mouse and the keys

  protected down(x: number, y: number) {
    this.held = -1;
    this.moved = false;
    this.pressed = { x, y };
    if (this.view === 'sets') {
      // The last one drawn is on top.
      this.held = this.boxes.map((box) => has(box, x, y)).lastIndexOf(true);
      this.person = this.held >= 0 ? this.held : this.person;
    } else if (this.view === 'steps') {
      if (this.line) {
        const other = this.both && y > this.rowHeight;
        const one = other ? this.then : this.first;
        const toMiddle = Math.abs(x - this.x(one));
        const toEnd = Math.abs(x - this.x(this.first + this.then));
        // When the second walk has no steps, the two ends are in the same place. Going right makes the second one longer.
        const middle = toMiddle < toEnd || (toMiddle === toEnd && x < this.x(one));
        this.held = (other ? 3 : 1) + (middle ? 0 : 1);
        this.move(x, y);
      }
    } else {
      const pressed = this.groupBoxes.map((box) => has(box, x, y)).lastIndexOf(true);
      if (pressed < 0) {
        this.brackets();
      } else {
        this.group = pressed;
      }
    }
  }

  protected move(x: number, y: number) {
    if (this.view === 'sets') {
      this.moved ||= Math.hypot(x - this.pressed.x, y - this.pressed.y) > 5;
      this.pointer = { x, y };
    } else if (this.view === 'steps' && this.held > 0) {
      const to = Number(this.line!.nearest(x, ONE).top);
      switch (this.held) {
        case 1: this.walk(to, this.then); break;
        case 2: this.walk(this.first, to - this.first); break;
        case 3: this.walk(this.first, to); break;
        default: this.walk(to - this.then, this.then);
      }
    }
  }

  protected up() {
    if (this.view === 'sets' && this.held >= 0 && this.moved && this.rings) {
      this.put(this.held, this.rings.part(this.pointer.x, this.pointer.y));
    }
    this.held = -1;
    this.moved = false;
  }

  protected tap(key: Key) {
    if (this.view === 'sets') {
      switch (key) {
        case 'left': this.person = (this.person + PEOPLE.length - 1) % PEOPLE.length; break;
        case 'right': this.person = (this.person + 1) % PEOPLE.length; break;
        case 'down': this.at = (this.at + 1) % 4; break;
        case 'up': this.at = this.at <= 0 ? 3 : this.at - 1; break;
        default: this.put(this.person, this.moveTo());
      }
    } else if (this.view === 'steps') {
      switch (key) {
        case 'left': this.walk(this.first - 1, this.then); break;
        case 'right': this.walk(this.first + 1, this.then); break;
        case 'down': this.walk(this.first, this.then - 1); break;
        case 'up': this.walk(this.first, this.then + 1); break;
        default: this.order();
      }
    } else {
      switch (key) {
        case 'left': this.group = (this.group + 2) % 3; break;
        case 'right': this.group = (this.group + 1) % 3; break;
        case 'down': this.resize(-1); break;
        case 'up': this.resize(1); break;
        default: this.brackets();
      }
    }
  }
}
