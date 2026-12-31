// ax² + bx + c = 0, with whole numbers, and its exact solutions, as on the desktop (Equation in dframework-sets-core).

import { Fraction } from '../learning/fraction';

/** A solution that's a real number. Its name is in its simplest form, so two that are equal have the same name. */
export interface Solution {
  name: string;
  /** Only for drawing. */
  roughly: number;
  rational: boolean;
}

const rational = (value: Fraction): Solution => ({ name: String(value), roughly: value.roughly(), rational: true });
const gcd = (x: number, y: number): number => (y === 0 ? x : gcd(y, x % y));

/** (whole + times √root) / under, such as (1 + √5)/2. */
function nameOf(whole: number, times: number, root: number, under: number): string {
  const part = `${Math.abs(times) === 1 ? '' : Math.abs(times)}√${root}`;
  const text = whole === 0 ? (times < 0 ? '−' : '') + part : `${new Fraction(whole)}${times < 0 ? ' − ' : ' + '}${part}`;
  return under === 1 ? text : `${whole === 0 ? text : `(${text})`}/${under}`;
}

export class Equation {
  constructor(readonly a: number, readonly b: number, readonly c: number) {}

  always() {
    return !this.a && !this.b && !this.c;
  }

  /** From the smallest. There are none if no real number solves it, or if every number does. */
  solutions(): Solution[] {
    const { a, b, c } = this;
    if (!a) {
      return b ? [rational(new Fraction(-c, b))] : [];
    }
    let inside = b * b - 4 * a * c;
    if (inside < 0) {
      return [];
    }
    if (inside === 0) {
      return [rational(new Fraction(-b, 2 * a))];
    }
    // Take every square out of the root: √12 is 2√3.
    let out = 1;
    for (let i = 2; i * i <= inside; i++) {
      while (inside % (i * i) === 0) {
        inside /= i * i;
        out *= i;
      }
    }
    return [this.solution(-out, inside), this.solution(out, inside)].sort((x, y) => x.roughly - y.roughly);
  }

  /** (−b + times √root) / 2a. */
  private solution(times: number, root: number): Solution {
    const under = 2 * this.a;
    if (root === 1) {
      return rational(new Fraction(times - this.b, under));
    }
    const by = gcd(gcd(Math.abs(this.b), Math.abs(times)), Math.abs(under)) * (under < 0 ? -1 : 1);
    return { name: nameOf(-this.b / by, times / by, root, under / by), roughly: (times * Math.sqrt(root) - this.b) / under, rational: false };
  }

  /** What the left side comes to. */
  at(x: Fraction): Fraction {
    return new Fraction(this.a).times(x).plus(new Fraction(this.b)).times(x).plus(new Fraction(this.c));
  }

  roughlyAt(x: number): number {
    return (this.a * x + this.b) * x + this.c;
  }

  toString() {
    let text = '';
    for (const [many, of] of [[this.a, 'x²'], [this.b, 'x'], [this.c, '']] as const) {
      if (many) {
        text += (text ? (many < 0 ? ' − ' : ' + ') : many < 0 ? '−' : '') + (Math.abs(many) === 1 && of ? '' : Math.abs(many)) + of;
      }
    }
    return `${text || '0'} = 0`;
  }
}
