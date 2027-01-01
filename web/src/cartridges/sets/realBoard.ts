// Part 5: the diagonal of a unit square, the hunt for a fraction that's as long, and the real numbers, as on the desktop
// (RealBoard in dframework-sets-core).

import type { Verdict } from '../learning/learning';
import type { Pen } from '../relativity/drawings';
import type { Command, Key } from './board';
import { WORDS } from './board';
import type { Line } from '../learning/shapes';
import { THICK, label, ring } from '../learning/shapes';
import { ViewBoard, button, comma, plain, strong, verdict } from './viewBoard';

/** How many steps the diagonal takes to swing down to the line. */
export const DOWN = 9;
export const BIGGEST = 5741;

/** The biggest top whose square is less than twice the square of the bottom. */
function below(bottom: number): number {
  let top = Math.floor(Math.sqrt(2 * bottom * bottom));
  while (top * top > 2 * bottom * bottom) {
    top--;
  }
  while ((top + 1) * (top + 1) <= 2 * bottom * bottom) {
    top++;
  }
  return top;
}

export class RealBoard extends ViewBoard {
  private swing = 0;
  bottom = 5;
  /** Whether the fraction above the square root of 2 is chosen, rather than the one below. */
  private above = false;
  private held = false;
  private left = 0;
  private axis = 0;
  private ends = [0, 0];

  constructor() {
    super(5, ['square', 'hunt', 'map'], ['naturals', 'integers', 'rationals', 'reals']);
    this.reset();
  }

  protected start() {
    this.swing = 0;
    this.held = false;
    this.hunt(5);
  }

  protected setOwn(what: string, [given]: string[]) {
    if (what === 'swing') {
      this.swing = Number(given);
    } else if (what === 'bottom') {
      this.hunt(Number(given));
    } else {
      throw new Error(what);
    }
  }

  /** Uses this bottom, with the top that gets nearest. */
  hunt(bottom: number) {
    this.bottom = Math.max(1, Math.min(BIGGEST, bottom));
    this.above = (2 * below(this.bottom) + 1) ** 2 < 8 * this.bottom * this.bottom;
  }

  top() {
    return below(this.bottom) + (this.above ? 1 : 0);
  }

  /** How much the top's square is more than twice the bottom's. It's never 0. */
  miss() {
    return this.top() ** 2 - 2 * this.bottom * this.bottom;
  }

  /** The next bottom that misses by only 1. */
  closer() {
    let next = this.bottom;
    do {
      next++;
      if (next > BIGGEST) {
        return;
      }
      this.hunt(next);
    } while (Math.abs(this.miss()) !== 1);
    this.changed();
  }

  private use(bottom: number) {
    this.hunt(bottom);
    this.changed();
  }

  private swingTo(to: number) {
    this.swing = Math.max(0, Math.min(DOWN, to));
    this.changed();
  }

  protected judgeView(kind: string, wanted: string): Verdict {
    if (kind !== 'hunt') {
      throw new Error(kind);
    }
    const miss = Math.abs(this.miss());
    return verdict(miss === 1 && this.bottom > Number(wanted), WORDS.say('your hunt', `${this.top()}/${this.bottom}`, miss));
  }

  protected moreOwn(): Command[] {
    return this.view === 'square' ? [button('swing up', () => this.swingTo(this.swing - 1)), button('swing down', () => this.swingTo(this.swing + 1))]
      : [button('less bottom', () => this.use(this.bottom - 1)), button('more bottom', () => this.use(this.bottom + 1)), button('closer', () => this.closer())];
  }

  protected say(): Line[] {
    if (this.view === 'square') {
      const down = this.swing === DOWN;
      return [strong(WORDS.say(down ? 'swung title' : 'square title')), plain('square area'), plain(down ? 'swung' : 'square swing')];
    }
    const { bottom } = this;
    const top = this.top();
    const miss = this.miss();
    return [strong(`${top}/${bottom}${miss < 0 ? ' < √2' : ' > √2'}`),
      plain('hunt squares', comma(top), comma(top * top), comma(bottom), comma(2 * bottom * bottom)),
      plain(miss < 0 ? 'hunt under' : 'hunt over', comma(Math.abs(miss))),
      ...(Math.abs(miss) === 1 ? [plain('hunt best')] : [])];
  }

  protected draw(pen: Pen, width: number, height: number) {
    if (this.view === 'square') {
      this.drawSquare(pen, width, height);
    } else {
      this.drawHunt(pen, width, height);
    }
  }

  private drawSquare(pen: Pen, width: number, height: number) {
    const axis = height - pen.lineHeight() - 14;
    const unit = Math.min((axis - 6) / 2, (width - 60) / 3.8);
    const left = 12;
    this.axis = axis;
    this.left = left;
    const right = left + unit;
    const low = axis - unit;
    // The square of side 1, standing on the line.
    pen.ink('text');
    pen.line(2, axis, left + unit * 1.7, axis, THICK, false);
    pen.polyline([left, left, right, right], [axis, low, low, axis], 2.5);
    for (let i = 0; i <= 1; i++) {
      pen.line(left + unit * i, axis - 6, left + unit * i, axis + 6, 2.5, false);
      label(pen, String(i), left + unit * i, axis + 9 + pen.ascent(), width, false);
    }
    // The diagonal, and the way it swings.
    const angles = Array.from({ length: DOWN + 1 }, (_, i) => ((Math.PI / 4) * (DOWN - i)) / DOWN);
    const xs = angles.map((angle) => left + unit * Math.sqrt(2) * Math.cos(angle));
    const ys = angles.map((angle) => axis - unit * Math.sqrt(2) * Math.sin(angle));
    pen.ink('muted');
    for (let i = 0; i < DOWN; i++) {
      pen.line(xs[i], ys[i], xs[i + 1], ys[i + 1], 1.5, true);
    }
    pen.ink('accent');
    pen.line(left, axis, xs[this.swing], ys[this.swing], 4, false);
    pen.oval(xs[this.swing] - 7, ys[this.swing] - 7, 14, 14, true);
    if (this.swing === DOWN) {
      pen.ink('text');
      label(pen, '√2', xs[this.swing], axis + 9 + pen.ascent(), width, true);
    }
    // Four of the squares, and the one that their diagonals make.
    const x = left + unit * 1.8;
    const top = axis - 2 * unit;
    const tiltX = [x + unit, x + 2 * unit, x + unit, x, x + unit];
    const tiltY = [top, top + unit, axis, top + unit, top];
    pen.ink('accentFill');
    pen.polygon(tiltX, tiltY, true);
    pen.ink('text');
    for (let i = 0; i <= 2; i++) {
      pen.line(x + unit * i, top, x + unit * i, axis, 1.5, false);
      pen.line(x, top + unit * i, x + 2 * unit, top + unit * i, 1.5, false);
    }
    pen.ink('accent');
    pen.polyline(tiltX, tiltY, 4);
  }

  private drawHunt(pen: Pen, width: number, height: number) {
    const high = pen.lineHeight();
    const axis = height * 0.5;
    this.axis = axis;
    const { bottom } = this;
    const first = below(bottom);
    // Half a step past each of the two fractions, so they're always this far apart.
    const from = 16;
    const step = (width - 32) / 2;
    this.ends = [from + step / 2, from + step * 1.5];
    const root = this.ends[0] + step * (bottom * Math.sqrt(2) - first);
    pen.ink('text');
    pen.line(4, axis, width - 4, axis, THICK, false);
    this.ends.forEach((end, i) => {
      const chosen = this.above === (i === 1);
      pen.ink('accent');
      if (chosen) {
        pen.oval(end - 8, axis - 8, 16, 16, true);
      } else {
        ring(pen, end, axis, 8, 1, 0, []);
      }
      pen.ink('text');
      label(pen, `${first + i}/${bottom}`, end, axis + 14 + pen.ascent(), width, chosen);
    });
    pen.ink('text');
    pen.line(root, axis - high, root, axis + 9, 3, true);
    label(pen, '√2', root, axis - high - 8, width, true);
    pen.ink('muted');
    label(pen, WORDS.say('hunt marks', bottom), width / 2, height - 6, width, false);
  }

  protected down(x: number, y: number) {
    this.held = true;
    this.move(x, y);
  }

  protected move(x: number, y: number) {
    if (!this.held || !this.axis) {
      return;
    }
    if (this.view === 'square') {
      const angle = Math.atan2(Math.max(0, this.axis - y), Math.max(1, x - this.left));
      this.swingTo(DOWN - Math.round((angle / (Math.PI / 4)) * DOWN));
    } else {
      this.side(Math.abs(x - this.ends[1]) < Math.abs(x - this.ends[0]));
    }
  }

  private side(above: boolean) {
    if (above !== this.above) {
      this.above = above;
      this.changed();
    }
  }

  protected up() {
    this.held = false;
  }

  protected tap(key: Key) {
    if (this.view === 'square') {
      switch (key) {
        case 'left': case 'up': this.swingTo(this.swing - 1); break;
        case 'right': case 'down': this.swingTo(this.swing + 1); break;
        default: this.swingTo(this.swing === DOWN ? 0 : DOWN);
      }
    } else {
      switch (key) {
        case 'left': case 'right': this.side(key === 'right'); break;
        case 'up': this.use(this.bottom + 1); break;
        case 'down': this.use(this.bottom - 1); break;
        default: this.closer();
      }
    }
  }
}
