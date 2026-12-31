// Part 6: equations with whole numbers in them, the numbers that solve them, and the numbers that never do, as on the desktop
// (EquationBoard in dframework-sets-core).

import { Fraction, NumberLine } from '../learning/fraction';
import type { Verdict } from '../learning/learning';
import type { Pen } from '../relativity/drawings';
import type { Command, Key } from './board';
import { WORDS } from './board';
import { divide } from './division';
import { Equation } from './equation';
import { arrow } from './numberMap';
import type { Line } from './shapes';
import { THICK, label, ring } from './shapes';
import { ViewBoard, button, plain, strong, verdict } from './viewBoard';

const MOST = 30;
const EDGE = 5;
const TENTH = new Fraction(1, 10);
const keep = (number: number) => Math.max(-MOST, Math.min(MOST, number));
/** Tenths and hundredths always stop. */
const decimal = (number: Fraction) => divide(Number(number.top), Number(number.bottom)).decimal;

export class EquationBoard extends ViewBoard {
  equation = new Equation(1, 0, -2);
  /** Where the point is: a number of tenths, unless it's on a solution. */
  private x = new Fraction(1);
  private solution = -1;
  line: NumberLine | null = null;
  private axis = 0;
  private held = false;
  /** Where a ring was pressed, until it's dragged away from. */
  private pressed: number | null = null;

  constructor() {
    super(6, ['equation', 'map'], ['naturals', 'integers', 'rationals', 'algebraic', 'reals']);
    this.reset();
  }

  protected start() {
    this.equation = new Equation(1, 0, -2);
    this.x = new Fraction(1);
    this.solution = -1;
    this.held = false;
  }

  protected set(what: string, given: string[]) {
    if (what === 'equation') {
      const [a, b, c] = given.map(Number);
      this.equation = new Equation(a, b, c);
    } else if (what === 'at') {
      this.x = Fraction.read(given[0])!;
    } else if (what === 'solution') {
      this.solution = Number(given[0]) - 1;
    } else {
      throw new Error(what);
    }
  }

  use(a: number, b: number, c: number) {
    this.equation = new Equation(keep(a), keep(b), keep(c));
    this.solution = -1;
    this.changed();
  }

  private go(to: Fraction) {
    this.solution = -1;
    const edge = new Fraction(EDGE);
    this.x = to.compare(edge.negate()) < 0 ? edge.negate() : to.compare(edge) > 0 ? edge : to;
    this.changed();
  }

  protected judgeView(kind: string, wanted: string): Verdict {
    const names = this.equation.solutions().map((each) => each.name);
    let right: boolean;
    switch (kind) {
      case 'solve': right = names.includes(wanted); break;
      case 'both': right = names.length === 2 && wanted.split(' ').every((each) => names.includes(each)); break;
      case 'none': right = this.equation.a !== 0 && !names.length; break;
      default: throw new Error(kind);
    }
    return verdict(right, WORDS.say('your equation', String(this.equation), this.solved()));
  }

  protected more(): Command[] {
    const { a, b, c } = this.equation;
    return [button('a less', () => this.use(a - 1, b, c)), button('a more', () => this.use(a + 1, b, c)),
      button('b less', () => this.use(a, b - 1, c)), button('b more', () => this.use(a, b + 1, c)),
      button('c less', () => this.use(a, b, c - 1)), button('c more', () => this.use(a, b, c + 1))];
  }

  private solved(): string {
    const names = this.equation.solutions().map((each) => each.name);
    return names.length ? WORDS.say(names.length === 1 ? 'solved one' : 'solved two', ...names)
      : WORDS.say(this.equation.always() ? 'solved always' : this.equation.a ? 'solved none' : 'solved never');
  }

  protected say(): Line[] {
    const solutions = this.equation.solutions();
    const on = solutions[this.solution];
    const value = this.equation.at(this.x);
    const { a, b, c } = this.equation;
    return [strong(String(this.equation)), { text: this.solved(), strong: false },
      on ? plain('value nothing', on.name) : plain(value.top === 0n ? 'value nothing' : 'value', decimal(this.x), decimal(value)),
      ...(solutions.length ? [plain(!solutions[0].rational ? 'algebraic irrational' : solutions.length === 1 ? 'algebraic rational' : 'algebraic rationals')] : []),
      ...(a === 0 && b === 7 && c === -22 ? [plain('near pi')] : [])];
  }

  at(number: number): number {
    const { left, right } = this.line!;
    return left + ((right - left) * (number + EDGE)) / (2 * EDGE);
  }

  protected draw(pen: Pen, width: number, height: number) {
    const { equation } = this;
    const axis = height * 0.5;
    this.axis = axis;
    const tall = height / 17;
    this.line = new NumberLine(new Fraction(-EDGE), new Fraction(EDGE), 16, width - 16);
    const unit = (width - 32) / (2 * EDGE);
    const middle = width / 2;
    pen.ink('text');
    pen.line(4, axis, width - 4, axis, THICK, false);
    arrow(pen, width - 2, axis, 1);
    arrow(pen, 2, axis, -1);
    pen.ink('muted');
    pen.line(middle, 4, middle, height - 4, 1.5, false);
    for (let i = -EDGE; i <= EDGE; i++) {
      pen.ink('text');
      pen.line(middle + unit * i, axis - 5, middle + unit * i, axis + 5, 2, false);
      // Not where the curve would run through it.
      const y = axis - equation.roughlyAt(i) * tall;
      if (i !== 0 && (y < axis + 4 || y > axis + 14 + pen.lineHeight())) {
        label(pen, String(new Fraction(i)), middle + unit * i, axis + 8 + pen.ascent(), width, false);
      }
    }
    // The solutions' names go on the side of the line that the curve isn't on, and the two famous numbers, for seeing how near an
    // equation gets, on the other.
    const below = equation.a > 0 || (equation.a === 0 && equation.b > 0);
    const under = axis + 8 + pen.lineHeight() + pen.ascent();
    const over = axis - 12;
    for (const [name, number] of [['e', Math.E], ['π', Math.PI]] as const) {
      const at = middle + unit * number;
      pen.ink('text');
      pen.line(at, axis, at, below ? axis - 11 : axis + 8 + pen.lineHeight(), 1.5, true);
      label(pen, name, at, below ? over : under, width, true);
    }
    this.curve(pen, middle, unit, axis, tall, height);

    const solutions = equation.solutions();
    const on = solutions[this.solution];
    const at = on ? on.roughly : this.x.roughly();
    const y = axis - (on ? 0 : equation.roughlyAt(at)) * tall;
    pen.ink('accent');
    if (Math.abs(at) <= EDGE) {
      const seen = y >= 10 && y <= height - 10;
      if (seen) {
        pen.line(middle + unit * at, axis, middle + unit * at, y, 2, true);
      }
      pen.oval(middle + unit * at - 7, (seen ? y : axis) - 7, 14, 14, true);
    }
    solutions.forEach((each, i) => {
      if (Math.abs(each.roughly) > EDGE) {
        return;
      }
      const px = middle + unit * each.roughly;
      pen.ink('accent');
      ring(pen, px, axis, 9, 1, 0, []);
      pen.ink('text');
      // Each on its own side, so two that are close don't run together.
      const wide = pen.textWidth(each.name, true);
      label(pen, each.name, i === 0 && solutions.length === 2 ? px - 12 - wide / 2 : px + 12 + wide / 2, below ? under : over, width, true);
    });
  }

  /** What the left side comes to, for every number on the line. */
  private curve(pen: Pen, middle: number, unit: number, line: number, tall: number, height: number) {
    const steps = 400;
    let xs: number[] = [];
    let ys: number[] = [];
    pen.ink('accent');
    for (let i = 0; i <= steps; i++) {
      const at = (2 * EDGE * i) / steps - EDGE;
      const y = line - this.equation.roughlyAt(at) * tall;
      const seen = y >= 3 && y <= height - 3;
      if (seen) {
        xs.push(middle + unit * at);
        ys.push(y);
      }
      if (!seen || i === steps) {
        if (xs.length > 1) {
          pen.polyline(xs, ys, THICK);
        }
        xs = [];
        ys = [];
      }
    }
  }

  protected down(x: number, y: number) {
    this.held = true;
    this.pressed = null;
    const ringed = this.line ? this.equation.solutions().findIndex((each) => Math.abs(each.roughly) <= EDGE
      && Math.hypot(this.at(each.roughly) - x, this.axis - y) < 13) : -1;
    if (ringed >= 0) {
      this.solution = ringed;
      this.pressed = x;
      this.changed();
    } else {
      this.move(x);
    }
  }

  protected move(x: number) {
    if (!this.held || !this.line || (this.pressed !== null && Math.abs(x - this.pressed) < 5)) {
      return;
    }
    this.pressed = null;
    this.go(this.line.nearest(x, TENTH));
  }

  protected up() {
    this.held = false;
  }

  protected tap(key: Key) {
    const { a, b, c } = this.equation;
    const solutions = this.equation.solutions();
    const on = solutions[this.solution];
    // The point, or the tenth nearest to the solution it's on.
    const near = on ? new Fraction(Math.round(on.roughly * 10), 10) : this.x;
    switch (key) {
      case 'left': this.go(near.minus(TENTH)); break;
      case 'right': this.go(near.plus(TENTH)); break;
      case 'up': this.use(a, b, c + 1); break;
      case 'down': this.use(a, b, c - 1); break;
      default:
        if (solutions.length) {
          this.solution = (this.solution + 1) % solutions.length;
          this.changed();
        }
    }
  }
}
