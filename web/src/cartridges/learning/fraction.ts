// Exact fractions, and where they go on a line, as on the desktop (Fraction and NumberLine in dframework-learning-core).

const WHOLE = '(\\d{1,200}|\\d{1,3}(?:,\\d{3}){1,60})';
const RATIO = new RegExp(`^([+-]?)${WHOLE}(?: ?/ ?([+-]?)${WHOLE})?$`);
/** Such as 0.75, .75, 0.(18) for 18 repeating, or 0.1818… */
const DECIMAL = /^([+-]?)(\d{0,200})\.(\d{0,200})(?:\((\d{1,200})\)|(…|\.\.\.))?$/;

const size = (n: bigint) => (n < 0n ? -n : n);

/** One whole number over another, always in its lowest terms, with the bottom more than 0. */
export class Fraction {
  readonly top: bigint;
  readonly bottom: bigint;

  constructor(top: bigint | number, bottom: bigint | number = 1n) {
    const over = BigInt(bottom);
    if (over === 0n) {
      throw new Error("The bottom of a fraction can't be 0");
    }
    let a = size(BigInt(top));
    let b = size(over);
    while (b) {
      [a, b] = [b, a % b];
    }
    const by = over < 0n ? -a : a;
    this.top = BigInt(top) / by;
    this.bottom = over / by;
  }

  /** Reads what somebody typed: a whole number, a fraction or a decimal. One that goes on for ever must show its repeating part twice. */
  static read(typed: string): Fraction | null {
    const text = typed.trim().replace(/\u2212/g, '-');
    const ratio = RATIO.exec(text);
    if (ratio) {
      const whole = (sign: string | undefined, digits: string) => BigInt(digits.replace(/,/g, '')) * (sign === '-' ? -1n : 1n);
      const bottom = ratio[4] === undefined ? 1n : whole(ratio[3], ratio[4]);
      return bottom === 0n ? null : new Fraction(whole(ratio[1], ratio[2]), bottom);
    }
    const decimal = DECIMAL.exec(text);
    if (!decimal || (!decimal[2] && !decimal[3] && !decimal[4])) {
      return null;
    }
    const digits = decimal[3];
    const block = decimal[5] ? repeating(digits) : decimal[4] ?? '';
    if (decimal[5] && !block) {
      return null;
    }
    const places = 10n ** BigInt(digits.length);
    let value = new Fraction(BigInt(`0${decimal[2]}${digits}`), places);
    if (block) {
      // The block, over as many nines, moved along past the digits before it.
      value = value.plus(new Fraction(BigInt(block), (10n ** BigInt(block.length) - 1n) * places));
    }
    return decimal[1] === '-' ? value.negate() : value;
  }

  plus(other: Fraction) {
    return new Fraction(this.top * other.bottom + other.top * this.bottom, this.bottom * other.bottom);
  }

  negate() {
    return new Fraction(-this.top, this.bottom);
  }

  minus(other: Fraction) {
    return this.plus(other.negate());
  }

  times(other: Fraction) {
    return new Fraction(this.top * other.top, this.bottom * other.bottom);
  }

  over(other: Fraction) {
    return new Fraction(this.top * other.bottom, this.bottom * other.top);
  }

  isWhole() {
    return this.bottom === 1n;
  }

  /** The biggest whole number that isn't more than this. */
  floor(): bigint {
    const down = this.top / this.bottom;
    return this.top % this.bottom < 0n ? down - 1n : down;
  }

  /** Only for drawing: never for deciding whether an answer is right. */
  roughly() {
    return Number(this.top) / Number(this.bottom);
  }

  /** Less than 0, 0 or more than 0, as this is less than, the same as or more than the other. */
  compare(other: Fraction): number {
    const by = this.top * other.bottom - other.top * this.bottom;
    return by < 0n ? -1 : by > 0n ? 1 : 0;
  }

  equals(other: Fraction) {
    return this.top === other.top && this.bottom === other.bottom;
  }

  /** Such as 3/4, or −2, with a proper minus sign. */
  toString() {
    return (this.isWhole() ? `${this.top}` : `${this.top}/${this.bottom}`).replace('-', '−');
  }
}

/** The block that these digits end by repeating: the one that explains the most of them, and the shortest if two do. */
function repeating(digits: string): string {
  let best = '';
  let most = 0;
  for (let length = 1; length * 2 <= digits.length; length++) {
    const block = digits.slice(-length);
    let times = 1;
    while (digits.length >= length * (times + 1) && digits.startsWith(block, digits.length - length * (times + 1))) {
      times++;
    }
    if (times > 1 && times * length > most) {
      most = times * length;
      best = block;
    }
  }
  return best;
}

export class NumberLine {
  constructor(readonly from: Fraction, readonly to: Fraction, readonly left: number, readonly right: number) {}

  x(number: Fraction): number {
    return this.left + (this.right - this.left) * number.minus(this.from).over(this.to.minus(this.from)).roughly();
  }

  /** The multiple of `step` that's nearest to a place on the line, kept between its ends. */
  nearest(x: number, step: Fraction): Fraction {
    const along = Math.max(0, Math.min(1, (x - this.left) / (this.right - this.left)));
    const first = this.first(step);
    const steps = this.to.minus(this.from).over(step).roughly() * along - first.minus(this.from).over(step).roughly();
    let near = first.plus(new Fraction(Math.round(steps)).times(step));
    while (near.compare(this.from) < 0) {
      near = near.plus(step);
    }
    while (near.compare(this.to) > 0) {
      near = near.minus(step);
    }
    return near;
  }

  /** Every multiple of `step` on the line. */
  ticks(step: Fraction): Fraction[] {
    const ticks: Fraction[] = [];
    for (let at = this.first(step); at.compare(this.to) <= 0; at = at.plus(step)) {
      ticks.push(at);
    }
    return ticks;
  }

  private first(step: Fraction) {
    return new Fraction(-this.from.over(step).negate().floor()).times(step);
  }
}
