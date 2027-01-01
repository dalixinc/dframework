// Part 7: complex numbers as points on a plane, and what adding and multiplying do to them, as on the desktop (PlaneBoard in
// dframework-sets-core).

import { Fraction } from '../learning/fraction';
import type { Verdict } from '../learning/learning';
import type { Pen } from '../relativity/drawings';
import type { Command, Key } from './board';
import { WORDS } from './board';
import { Equation } from './equation';
import type { Line } from '../learning/shapes';
import { THICK, label, ring } from '../learning/shapes';
import { ViewBoard, button, plain, strong, verdict } from './viewBoard';

const signed = (number: number) => String(new Fraction(number));

/** A complex number whose two parts are whole. */
export class Point {
  readonly re: number;
  readonly im: number;

  constructor(re: number, im: number) {
    // Never −0, which would be a different number to some comparisons.
    this.re = re + 0;
    this.im = im + 0;
  }

  plus(other: Point) {
    return new Point(this.re + other.re, this.im + other.im);
  }

  times(other: Point) {
    return new Point(this.re * other.re - this.im * other.im, this.re * other.im + this.im * other.re);
  }

  is(other: Point) {
    return this.re === other.re && this.im === other.im;
  }

  /** Such as 3 − 2i. */
  toString() {
    const { re, im } = this;
    const part = `${Math.abs(im) === 1 ? '' : Math.abs(im)}i`;
    return im === 0 ? signed(re) : re === 0 ? (im < 0 ? '−' : '') + part : `${signed(re)}${im < 0 ? ' − ' : ' + '}${part}`;
  }

  /** In brackets, if it needs them to be multiplied. */
  inside() {
    return (this.re && this.im) || this.re < 0 || (!this.re && this.im < 0) ? `(${this})` : String(this);
  }

  /** Its distance from 0, exactly. */
  length() {
    return new Equation(1, 0, -(this.re * this.re + this.im * this.im)).solutions().at(-1)!.name;
  }
}

export const EDGE = 4;
const I = new Point(0, 1);
const O = new Point(0, 0);
const keep = (number: number) => Math.max(-EDGE, Math.min(EDGE, number));
/** Halves go up, as in Java. */
const round = (number: number) => Math.floor(number + 0.5);

export class PlaneBoard extends ViewBoard {
  z = new Point(3, 2);
  w = I;
  private second = false;
  /** Where the point was before it was last turned, and how many quarter turns that was. */
  private before: Point | null = null;
  private quarters = 0;
  private held = false;
  private cx = 0;
  private cy = 0;
  private unit = 0;

  constructor() {
    super(7, ['point', 'add', 'times', 'map'], ['naturals', 'integers', 'rationals', 'reals', 'complex']);
    this.reset();
  }

  protected start() {
    this.z = new Point(3, 2);
    this.w = I;
    this.second = false;
    this.before = null;
    this.held = false;
  }

  protected setOwn(what: string, given: string[]) {
    const [a, b] = given.map(Number);
    if (what === 'z') {
      this.z = new Point(a, b);
    } else if (what === 'w') {
      this.w = new Point(a, b);
    } else if (what === 'turn') {
      this.turn(a);
    } else {
      throw new Error(what);
    }
  }

  private get two() {
    return this.view !== 'point';
  }

  private result() {
    return this.view === 'add' ? this.z.plus(this.w) : this.z.times(this.w);
  }

  turn(quarters: number) {
    this.before = this.z;
    this.quarters = quarters;
    for (let i = 0; i < quarters; i++) {
      this.z = this.z.times(I);
    }
    this.changed();
  }

  /** Moves the chosen point, as far as the edge. */
  go(re: number, im: number) {
    const to = new Point(keep(re), keep(im));
    const second = this.two && this.second;
    if (to.is(second ? this.w : this.z)) {
      return;
    }
    if (second) {
      this.w = to;
    } else {
      this.z = to;
    }
    this.before = null;
    this.changed();
  }

  choose(second: boolean) {
    this.second = second;
  }

  protected judgeView(kind: string, wanted: string): Verdict {
    const { z, w } = this;
    const [a, b] = wanted.split(' ').map(Number);
    switch (kind) {
      case 'at': return verdict(z.is(new Point(a, b)), WORDS.say('your z', String(z)));
      case 'square': return verdict(z.times(z).is(new Point(a, b)), WORDS.say('your square', String(z), String(z.times(z))));
      case 'product': return verdict(!!z.im && !!w.im && !z.times(w).im,
        !z.im || !w.im ? WORDS.say('your real', String(z.im ? w : z)) : WORDS.say('your product', String(z.times(w))));
      default: throw new Error(kind);
    }
  }

  protected moreOwn(): Command[] {
    return this.two ? [button('swap', () => this.choose(!this.second))]
      : [button('times i', () => this.turn(1)), button('times minus', () => this.turn(2))];
  }

  protected say(): Line[] {
    const { z, w, before } = this;
    if (!this.two) {
      return [strong(before ? `${before.inside()} × ${this.quarters === 1 ? 'i' : '(−1)'} = ${z}` : `z = ${z}`),
        ...(before ? [plain(before.is(z) ? 'turned none' : `turned ${this.quarters}`)] : []),
        !z.im ? plain('point real', String(z)) : !z.re ? plain('point imaginary', String(z)) : plain('point both', signed(z.re), signed(z.im)),
        plain('point length', z.length())];
    }
    const add = this.view === 'add';
    const result = this.result();
    const by = Math.abs(w.re) + Math.abs(w.im) === 1 ? plain(`by ${w.im === 1 ? 'i' : w.im === -1 ? 'minus i' : w.re === 1 ? 'one' : 'minus one'}`)
      : !w.re && !w.im ? plain('by nothing') : plain('by other', w.length());
    return [strong(`${add ? `(${z}) + (${w})` : `${z.inside()} × ${w.inside()}`} = ${result}`),
      { text: `z = ${z}, w = ${w}`, strong: false },
      add ? plain('adding') : by,
      ...(this.seen(result) ? [] : [plain('off the picture', String(result))])];
  }

  private seen(point: Point) {
    return Math.abs(point.im) <= EDGE && (!this.unit || Math.abs(point.re) * this.unit <= this.cx - 8);
  }

  private x(re: number) {
    return this.cx + this.unit * re;
  }

  private y(im: number) {
    return this.cy - this.unit * im;
  }

  at(re: number, im: number): [number, number] {
    return [this.x(re), this.y(im)];
  }

  protected draw(pen: Pen, width: number, height: number) {
    this.unit = Math.min(height / 9.2, width / 9.6);
    this.cx = width / 2;
    this.cy = height / 2;
    const { cx, cy, z, w, before } = this;
    const across = Math.trunc((cx - 8) / this.unit);
    pen.ink('grid');
    for (let i = -across; i <= across; i++) {
      pen.line(this.x(i), this.y(EDGE), this.x(i), this.y(-EDGE), 1, false);
    }
    for (let i = -EDGE; i <= EDGE; i++) {
      pen.line(this.x(-across), this.y(i), this.x(across), this.y(i), 1, false);
    }
    pen.ink('text');
    pen.line(4, cy, width - 4, cy, THICK, false);
    pen.line(cx, this.y(EDGE) - 4, cx, this.y(-EDGE) + 4, THICK, false);
    pen.ink('muted');
    for (let i = -EDGE; i <= EDGE; i += 2) {
      if (i) {
        label(pen, signed(i), this.x(i), cy + 3 + pen.ascent(), width, false);
        const name = String(new Point(0, i));
        pen.text(name, cx - pen.textWidth(name, false) - 6, Math.min(height - 3, Math.max(pen.ascent() + 1, this.y(i) + pen.ascent() / 2)), false);
      }
    }
    if (this.two) {
      const result = this.result();
      const add = this.view === 'add';
      if (add) {
        pen.ink('muted');
        this.shaft(pen, z, result, width, true);
        this.shaft(pen, w, result, width, true);
      }
      this.arrow(pen, result, width, false);
      this.arrow(pen, z, width, true);
      this.arrow(pen, w, width, true);
      this.name(pen, z.is(w) ? 'z, w' : 'z', z, width, height, !this.second);
      if (!z.is(w)) {
        this.name(pen, 'w', w, width, height, this.second);
      }
      if (this.seen(result) && !result.is(z) && !result.is(w)) {
        this.name(pen, add ? 'z + w' : 'z × w', result, width, height, true);
      }
      return;
    }
    if (before && !before.is(z)) {
      pen.ink('muted');
      this.shaft(pen, O, before, width, true);
      this.arc(pen, before);
    } else {
      // How far along, and how far up.
      pen.ink('accent');
      pen.line(cx, cy, this.x(z.re), cy, 4, false);
      pen.line(this.x(z.re), cy, this.x(z.re), this.y(z.im), 2.5, true);
    }
    this.arrow(pen, z, width, true);
    this.name(pen, String(z), z, width, height, true);
  }

  /** The quarter turns, from where the point was. */
  private arc(pen: Pen, before: Point) {
    const radius = Math.hypot(before.re, before.im);
    const start = Math.atan2(before.im, before.re);
    const steps = 12 * this.quarters;
    const at = (i: number) => {
      const angle = start + ((Math.PI / 2) * this.quarters * i) / steps;
      return this.at(radius * Math.cos(angle), radius * Math.sin(angle));
    };
    pen.ink('accent');
    for (let i = 0; i < steps; i++) {
      const [x1, y1] = at(i);
      const [x2, y2] = at(i + 1);
      // Not where a long one goes past the edge between two places inside it.
      if (Math.min(y1, y2) > 2 && Math.max(y1, y2) < 2 * this.cy - 2) {
        pen.line(x1, y1, x2, y2, 2.5, i % 2 === 0);
      }
    }
  }

  /** From one point to another, stopping at the edge of the picture. */
  private shaft(pen: Pen, from: Point, to: Point, width: number, dashed: boolean) {
    const [fx, fy] = this.at(from.re, from.im);
    const dx = this.x(to.re) - fx;
    const dy = this.y(to.im) - fy;
    let far = 1;
    if (dx) {
      far = Math.min(far, ((dx > 0 ? width - 4 : 4) - fx) / dx);
    }
    if (dy) {
      far = Math.min(far, ((dy > 0 ? 2 * this.cy - 4 : 4) - fy) / dy);
    }
    pen.line(fx, fy, fx + dx * far, fy + dy * far, dashed ? 2 : THICK, dashed);
  }

  private arrow(pen: Pen, to: Point, width: number, solid: boolean) {
    pen.ink('accent');
    this.shaft(pen, O, to, width, false);
    if (this.seen(to)) {
      const [x, y] = this.at(to.re, to.im);
      if (solid) {
        pen.oval(x - 7, y - 7, 14, 14, true);
      } else {
        ring(pen, x, y, 10, 1, 0, []);
      }
    }
  }

  private name(pen: Pen, name: string, where: Point, width: number, height: number, bold: boolean) {
    const wide = pen.textWidth(name, bold);
    const [x, y] = this.at(where.re, where.im);
    const px = where.re < 0 ? x - wide - 12 : x + 12;
    const py = where.im < 0 ? y + pen.ascent() + 6 : y - 8;
    pen.ink('text');
    pen.text(name, Math.max(2, Math.min(width - wide - 2, px)), Math.max(pen.ascent() + 1, Math.min(height - 4, py)), bold);
  }

  protected down(x: number, y: number) {
    if (!this.unit) {
      return;
    }
    this.held = true;
    if (this.two) {
      const far = (point: Point) => Math.hypot(x - this.x(point.re), y - this.y(point.im));
      this.second = far(this.w) < far(this.z);
    }
    this.move(x, y);
  }

  protected move(x: number, y: number) {
    if (this.held) {
      this.go(round((x - this.cx) / this.unit), round((this.cy - y) / this.unit));
    }
  }

  protected up() {
    this.held = false;
  }

  protected tap(key: Key) {
    const { re, im } = this.two && this.second ? this.w : this.z;
    switch (key) {
      case 'left': this.go(re - 1, im); break;
      case 'right': this.go(re + 1, im); break;
      case 'up': this.go(re, im + 1); break;
      case 'down': this.go(re, im - 1); break;
      default:
        if (this.two) {
          this.choose(!this.second);
        } else {
          this.turn(1);
        }
    }
  }
}
