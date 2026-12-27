// Draws what the server worked out, laid out as the desktop's Graph.draw and Ticks do: the grid, the axes, the curves,
// then the numbers.

import type { Axis, Drawing, Ends } from './api';

/** The page's colours for the graph itself. */
export interface Inks { text: string; muted: string; grid: string; paper: string; font: string; dark: boolean }

/** The smallest round step, 1, 2 or 5 times a power of ten, that divides `span` into no more than `most` parts. */
export function roundStep(span: number, most: number): number {
  const least = span / Math.max(1, most);
  const power = 10 ** Math.floor(Math.log10(least));
  return ([1, 2, 5].find((times) => times * power >= least * (1 - 1e-9)) ?? 10) * power;
}

export function ticks({ from, to }: { from: number; to: number }, step: number): number[] {
  const found: number[] = [];
  for (let i = Math.ceil(from / step - 1e-9); i * step <= to + step * 1e-9; i++) {
    found.push(i * step);
  }
  return found;
}

/** A number on an axis whose numbers are `step` apart, with only the decimals it needs. */
export function label(value: number, step: number): string {
  if (Math.abs(value) < step / 1000) {
    return '0';
  }
  const places = Math.max(0, -Math.floor(Math.log10(step) + 1e-9));
  if (places > 5 || Math.abs(value) >= 1e6) {
    const [digits, power] = value.toExponential(5).split('e');
    return `${Number(digits)}e${Number(power)}`;
  }
  return value.toFixed(places);
}

/** Where an arrow takes the ends: as Bounds.press does on the desktop. An empty end starts from the graph's. */
export function press(ends: Ends, low: boolean, up: boolean, axis: Axis): Ends {
  const { step } = axis;
  const tidy = (places: number) => String(Number((places * step).toPrecision(12)));
  const typed = low ? ends.from : ends.to;
  const places = (typed === '' ? (low ? axis.from : axis.to) : Number(typed)) / step;
  const moved = tidy(up ? Math.floor(places + 1e-9) + 1 : Math.ceil(places - 1e-9) - 1);
  return low
    ? { from: moved, to: ends.to === '' ? tidy(Math.ceil(axis.to / step - 1e-9)) : ends.to }
    : { from: ends.from === '' ? tidy(Math.floor(axis.from / step + 1e-9)) : ends.from, to: moved };
}

const MARGIN = 10;
const ASCENT = 11;
const LINE = 16;

const clamp = (value: number, low: number, high: number) => Math.min(Math.max(value, low), high);

export function drawGraph(g: CanvasRenderingContext2D, answer: Drawing, width: number, height: number, inks: Inks): void {
  g.clearRect(0, 0, width, height);
  const { x, y } = answer;
  const left = MARGIN;
  const top = MARGIN;
  const w = width - 2 * MARGIN;
  const h = height - 2 * MARGIN;
  if (w < 40 || h < 40) {
    return;
  }
  const atX = (value: number) => left + (value - x.from) / (x.to - x.from) * w;
  const atY = (value: number) => top + (y.to - value) / (y.to - y.from) * h;
  const line = (x1: number, y1: number, x2: number, y2: number) => {
    g.beginPath();
    g.moveTo(x1, y1);
    g.lineTo(x2, y2);
    g.stroke();
  };
  const xStep = roundStep(x.to - x.from, Math.floor(w / 45));
  const yStep = roundStep(y.to - y.from, Math.floor(h / 40));
  const alongX = ticks(x, xStep);
  const alongY = ticks(y, yStep);

  g.lineWidth = 1;
  g.strokeStyle = inks.grid;
  alongX.forEach((at) => line(atX(at), top, atX(at), top + h));
  alongY.forEach((at) => line(left, atY(at), left + w, atY(at)));
  // An axis that's out of the range is drawn along the nearest edge, so its numbers can still be read.
  const axisY = atY(clamp(0, y.from, y.to));
  const axisX = atX(clamp(0, x.from, x.to));
  g.lineWidth = 1.5;
  g.strokeStyle = inks.text;
  line(left, axisY, left + w, axisY);
  line(axisX, top, axisX, top + h);

  g.save();
  g.beginPath();
  g.rect(left, top, w, h);
  g.clip();
  g.lineJoin = 'round';
  for (const curve of answer.curves) {
    g.lineWidth = curve.width;
    g.strokeStyle = inks.dark ? curve.dark : curve.light;
    for (const { xs, ys } of curve.pieces) {
      g.beginPath();
      xs.forEach((at, i) => {
        const down = clamp(atY(ys[i]), top - 20 * h, top + 21 * h);
        if (i === 0) {
          g.moveTo(atX(at), down);
        } else {
          g.lineTo(atX(at), down);
        }
      });
      g.stroke();
    }
  }
  g.restore();

  // Each number and letter has a rim of the paper's colour, so that it can be read where a curve crosses it.
  const write = (text: string, at: number, base: number) => {
    g.strokeText(text, at, base);
    g.fillText(text, at, base);
  };
  g.lineWidth = 3;
  g.strokeStyle = inks.paper;
  g.font = inks.font;
  g.textBaseline = 'alphabetic';
  g.fillStyle = inks.muted;
  const below = axisY + LINE + 4 <= top + h;
  const baseline = below ? axisY + ASCENT + 3 : axisY - 5;
  for (const at of alongX) {
    const text = label(at, xStep);
    const wide = g.measureText(text).width;
    const origin = Math.abs(atX(at) - axisX) < 1;
    let start = origin ? axisX - wide - 4 : atX(at) - wide / 2;
    if (origin && start < left) {
      start = axisX + 4;
    }
    write(text, clamp(start, left, left + w - wide), baseline);
  }
  const widest = Math.max(0, ...alongY.map((at) => g.measureText(label(at, yStep)).width));
  const before = axisX - widest - 5 >= left;
  for (const at of alongY) {
    const middle = atY(at) + ASCENT / 2 - 1;
    // The one where the axes cross is on the x axis already.
    if (Math.abs(atY(at) - axisY) < LINE || middle - ASCENT < top || middle > top + h) {
      continue;
    }
    const text = label(at, yStep);
    write(text, before ? axisX - g.measureText(text).width - 5 : axisX + 5, middle);
  }
  g.fillStyle = inks.text;
  write('x', left + w - g.measureText('x').width - 2, below ? axisY - 6 : axisY - LINE - 6);
  write('y', before || axisX + 20 < left + w ? axisX + 6 : axisX - 12, top + ASCENT);
}
