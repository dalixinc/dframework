// How a Processor Works' picture in DFramework Web, drawn the same way as the desktop's ProcessorDrawings. Along the
// top, the stages of the cycle, the one shown lit. Under them, memory's program on the left, the processor in the
// middle and memory's numbers on the right, so everything that moves between memory and the processor crosses the
// open space between them. The parts at work are lit, with arrows for what moved, and the line under the picture
// says what moved.

import type { Pen } from '../relativity/drawings';
import { wrap } from '../relativity/drawings';
import type { Arrow, Cell, Step, Unit } from './processor';
import { CYCLE, NUMBERS_FROM, TEXT, UNITS, cellWords, lights, stageTitle, unitTitle, value } from './processor';

/** Space between the picture and the line under it. */
const KEY_GAP = 4;
/** Space inside a box, around its words. */
const INSIDE = 4;
/** Space between the boxes in a column of the processor. */
const BOX_GAP = 6;
/** Space between the instruction register and the control unit, for the arrow between them. */
const DECODE_GAP = 22;
/** Space between the processor's two columns, for the arrow from the arithmetic unit to a register. */
const COLUMN_GAP = 20;
const CUT = '…';

/** Where something is drawn. */
export interface Box { x: number; y: number; width: number; height: number }
const right = (b: Box) => b.x + b.width;
const bottom = (b: Box) => b.y + b.height;
const centreX = (b: Box) => b.x + b.width / 2;
const centreY = (b: Box) => b.y + b.height / 2;

/** Where everything goes in a picture. */
export interface Layout {
  stages: Box[];
  processor: Box;
  units: Map<Unit, Box>;
  cells: Box[];
  programTitle: Box;
  numbersTitle: Box;
}

interface Cuts { count: number }

/** Draws the step. Returns how many of its words had to be cut short or left out, 0 if none. */
export function drawPicture(pen: Pen, width: number, height: number, step: Step): number {
  const cuts = { count: 0 };
  const layout = layoutOf(pen, width, height, step.memory, cuts);
  const line = pen.lineHeight();

  stages(pen, layout, step);

  const frame = layout.processor;
  pen.ink('grid');
  outline(pen, frame, 1, true);
  pen.ink('muted');
  pen.text(fit(pen, TEXT.PROCESSOR, frame.width - 12, false, cuts), frame.x + 6, frame.y + pen.ascent() + 2, false);

  title(pen, TEXT.PROGRAM_MEMORY, layout.programTitle, cuts);
  title(pen, TEXT.NUMBERS_MEMORY, layout.numbersTitle, cuts);
  layout.cells.forEach((at, address) => drawCell(pen, at, address, step, cuts));

  for (const [unit, at] of layout.units) {
    drawUnit(pen, at, unit, step, cuts);
  }

  for (const arrow of step.arrows) {
    const points = path(layout, arrow, step.address);
    if (points) {
      drawArrow(pen, points);
    }
  }

  const baseline = height - (line - pen.ascent()) - 1;
  const r = Math.min(4, line / 4);
  if (step.arrows.length > 0) {
    pen.ink('accent');
    pen.oval(2, baseline - pen.ascent() / 2 - r, 2 * r, 2 * r, true);
  }
  pen.ink('text');
  pen.text(fit(pen, step.moving, width - 4 * r - 6, false, cuts), 4 * r + 4, baseline, false);
  return cuts.count;
}

/** Where everything goes, for the memory in a width by height picture. */
export function layout(pen: Pen, width: number, height: number, memory: Cell[]): Layout {
  return layoutOf(pen, width, height, memory, { count: 0 });
}

function layoutOf(pen: Pen, width: number, height: number, memory: Cell[], cuts: Cuts): Layout {
  const line = pen.lineHeight();
  const stripHeight = line + 6;
  const stageBoxList = stageBoxes(pen, width, stripHeight, cuts);
  const top = stripHeight + 6;
  const bottomY = Math.max(top, height - line - KEY_GAP - 2);

  const gap = Math.max(24, Math.min(60, width * 0.05));
  const available = Math.max(0, width - 2 * gap);
  const addressWidth = pen.textWidth('15', false) + 2 * INSIDE;
  let widest = 0;
  for (const c of memory.slice(0, NUMBERS_FROM)) {
    widest = Math.max(widest, pen.textWidth(cellWords(c), false));
  }
  const programWidth = Math.max(available * 0.3, Math.min(available * 0.46, widest + addressWidth + 3 * INSIDE));
  const numbersWidth = Math.min(available * 0.22, Math.max(available * 0.15,
    pen.textWidth(TEXT.NUMBERS_MEMORY, false) + 4));
  const processorWidth = Math.max(0, available - programWidth - numbersWidth);
  const processorX = programWidth + gap;
  const numbersX = processorX + processorWidth + gap;

  const cells = [
    ...column(0, programWidth, top, bottomY, line, NUMBERS_FROM),
    ...column(numbersX, numbersWidth, top, bottomY, line, memory.length - NUMBERS_FROM),
  ];

  const frame = { x: processorX, y: top, width: processorWidth, height: bottomY - top };
  const innerX = processorX + 8;
  const innerY = top + line + 2;
  const innerWidth = Math.max(0, processorWidth - 16);
  const innerHeight = Math.max(0, bottomY - 6 - innerY);
  const rightUnits: Unit[] = ['PROGRAM_COUNTER', 'REGISTER_A', 'ARITHMETIC_UNIT', 'REGISTER_B'];
  // The right-hand parts hold only short words, so their column is just wide enough for them, and the instruction
  // register and control unit, which hold sentences, have the rest.
  let shortWords = pen.textWidth(TEXT.NOT_IN_USE, false);
  for (const unit of rightUnits) {
    shortWords = Math.max(shortWords, pen.textWidth(unitTitle(unit), true));
  }
  const rightWidth = Math.max(0, Math.min((innerWidth - COLUMN_GAP) / 2, shortWords + 2 * INSIDE + 6));
  const columnWidth = Math.max(0, innerWidth - COLUMN_GAP - rightWidth);
  const rightX = innerX + columnWidth + COLUMN_GAP;
  const half = Math.max(0, (innerHeight - DECODE_GAP) / 2);
  const row = Math.max(0, (innerHeight - 3 * BOX_GAP) / 4);
  const placed = new Map<Unit, Box>();
  placed.set('INSTRUCTION_REGISTER', { x: innerX, y: innerY, width: columnWidth, height: half });
  placed.set('CONTROL_UNIT', { x: innerX, y: innerY + half + DECODE_GAP, width: columnWidth, height: half });
  rightUnits.forEach((unit, i) => placed.set(unit, { x: rightX, y: innerY + i * (row + BOX_GAP), width: rightWidth,
    height: row }));
  // In the desktop's order, so both draw the same things in the same order.
  const units = new Map<Unit, Box>();
  for (const unit of UNITS) {
    const at = placed.get(unit);
    if (at) {
      units.set(unit, at);
    }
  }
  return {
    stages: stageBoxList, processor: frame, units, cells,
    programTitle: { x: 0, y: top, width: programWidth, height: line },
    numbersTitle: { x: numbersX, y: top, width: numbersWidth, height: line },
  };
}

/** One side of memory: count addresses under a title. */
function column(x: number, width: number, top: number, bottomY: number, line: number, count: number): Box[] {
  const rowsTop = top + line + 2;
  const row = Math.max(0, (bottomY - rowsTop) / count);
  return Array.from({ length: count }, (_, i) => ({ x, y: rowsTop + i * row + 1, width, height: Math.max(0, row - 2) }));
}

/** The stages along the top, centred: Fetch → Decode → Execute → Move on → then again. */
function stageBoxes(pen: Pen, width: number, height: number, cuts: Cuts): Box[] {
  const arrow = pen.textWidth(' → ', false);
  let total = arrow + pen.textWidth(TEXT.AGAIN, false);
  for (const stage of CYCLE) {
    total += pen.textWidth(stageTitle(stage), true) + 16;
  }
  total += arrow * (CYCLE.length - 1);
  if (total > width) {
    cuts.count++;
  }
  let x = Math.max(0, (width - total) / 2);
  return CYCLE.map((stage) => {
    const w = pen.textWidth(stageTitle(stage), true) + 16;
    const box = { x, y: 1, width: w, height: height - 2 };
    x += w + arrow;
    return box;
  });
}

function stages(pen: Pen, layout: Layout, step: Step): void {
  CYCLE.forEach((stage, i) => {
    const box = layout.stages[i];
    const lit = step.stage === stage;
    if (lit) {
      pen.ink('accentFill');
      fill(pen, box);
    }
    pen.ink(lit ? 'accent' : 'grid');
    outline(pen, box, lit ? 2 : 1, false);
    pen.ink(lit ? 'text' : 'muted');
    const baseline = box.y + (box.height - pen.lineHeight()) / 2 + pen.ascent();
    const words = stageTitle(stage);
    pen.text(words, centreX(box) - pen.textWidth(words, true) / 2, baseline, true);
    pen.ink('muted');
    pen.text(i < CYCLE.length - 1 ? ' → ' : ` → ${TEXT.AGAIN}`, right(box), baseline, false);
  });
}

function title(pen: Pen, words: string, at: Box, cuts: Cuts): void {
  pen.ink('muted');
  pen.text(fit(pen, words, at.width, false, cuts), at.x, at.y + pen.ascent(), false);
}

/** One address in memory: its number, then what it holds. */
function drawCell(pen: Pen, at: Box, address: number, step: Step, cuts: Cuts): void {
  const lit = lights(step, 'MEMORY') && step.address === address;
  const changed = step.changedAddress === address;
  if (lit) {
    pen.ink('accentFill');
    fill(pen, at);
  }
  pen.ink(lit ? 'accent' : 'grid');
  outline(pen, at, lit ? 2 : 1, false);
  const addressWidth = pen.textWidth('15', false) + 2 * INSIDE;
  pen.ink('grid');
  pen.line(at.x + addressWidth, at.y, at.x + addressWidth, bottom(at), 1, false);
  if (at.height < pen.lineHeight()) {
    cuts.count++;
    return;
  }
  const baseline = at.y + (at.height - pen.lineHeight()) / 2 + pen.ascent();
  const number = String(address);
  pen.ink('muted');
  pen.text(number, at.x + addressWidth - INSIDE - pen.textWidth(number, false), baseline, false);
  // A changed number is bold, in the text's colour, which reads on a lit box in every theme.
  pen.ink(changed && !lit ? 'accent' : 'text');
  pen.text(fit(pen, cellWords(step.memory[address]), at.width - addressWidth - 2 * INSIDE, changed, cuts),
    at.x + addressWidth + INSIDE, baseline, changed);
}

/** One part of the processor: its name, then what it holds. */
function drawUnit(pen: Pen, at: Box, unit: Unit, step: Step, cuts: Cuts): void {
  const lit = lights(step, unit);
  const changed = step.changed.includes(unit);
  if (lit) {
    pen.ink('accentFill');
    fill(pen, at);
  }
  pen.ink(lit ? 'accent' : 'muted');
  outline(pen, at, lit ? 2 : 1, false);
  const line = pen.lineHeight();
  const words = at.width - 2 * INSIDE;
  const names = wrap(pen, unitTitle(unit), words, true);
  const lines = wrap(pen, value(step, unit), words, changed);
  const fits = Math.floor(Math.max(0, (at.height - 2) / line));
  const shownNames = Math.min(names.length, fits);
  const shown = Math.max(0, Math.min(lines.length, fits - shownNames));
  cuts.count += names.length - shownNames + lines.length - shown;
  let baseline = centreY(at) - (shownNames + shown) * line / 2 + pen.ascent();
  pen.ink('text');
  for (let i = 0; i < shownNames; i++, baseline += line) {
    const name = fit(pen, names[i], words, true, cuts);
    pen.text(name, centreX(at) - pen.textWidth(name, true) / 2, baseline, true);
  }
  // A changed value is bold, in the text's colour, which reads on a lit box in every theme.
  pen.ink(changed && !lit ? 'accent' : lit ? 'text' : 'muted');
  for (let i = 0; i < shown; i++, baseline += line) {
    const text = fit(pen, lines[i], words, changed, cuts);
    pen.text(text, centreX(at) - pen.textWidth(text, changed) / 2, baseline, changed);
  }
}

/**
 * The points an arrow goes through: from memory to the processor and back, across the space between them; from the
 * instruction register down to the control unit; and from the arithmetic unit round into a register.
 */
export function path(layout: Layout, arrow: Arrow, address: number): number[] | null {
  const units = layout.units;
  if (arrow.from === 'MEMORY' || arrow.to === 'MEMORY') {
    if (address < 0 || address >= layout.cells.length) {
      return null;
    }
    const c = layout.cells[address];
    const unit = units.get(arrow.from === 'MEMORY' ? arrow.to : arrow.from)!;
    const program = c.x < unit.x;
    const cellX = program ? right(c) + 3 : c.x - 3;
    const unitX = program ? unit.x - 3 : right(unit) + 3;
    return arrow.from === 'MEMORY'
      ? [cellX, centreY(c), unitX, centreY(unit)]
      : [unitX, centreY(unit), cellX, centreY(c)];
  }
  const from = units.get(arrow.from)!;
  const to = units.get(arrow.to)!;
  if (arrow.from === 'ARITHMETIC_UNIT') {
    // Out into the space between the columns, far enough that the way back in has room for its head.
    const side = from.x - COLUMN_GAP + 4;
    return [from.x - 2, centreY(from), side, centreY(from), side, centreY(to), to.x - 2, centreY(to)];
  }
  const down = to.y > from.y;
  return [centreX(from), down ? bottom(from) + 2 : from.y - 2, centreX(to), down ? to.y - 2 : bottom(to) + 2];
}

/** An arrow along the path, a list of x, y pairs, with a dot on a straight one. */
function drawArrow(pen: Pen, points: number[]): void {
  const count = points.length / 2;
  const xs = Array.from({ length: count }, (_, i) => points[2 * i]);
  const ys = Array.from({ length: count }, (_, i) => points[2 * i + 1]);
  pen.ink('accent');
  pen.polyline(xs, ys, 2.5);
  const x1 = xs[count - 2];
  const y1 = ys[count - 2];
  const x2 = xs[count - 1];
  const y2 = ys[count - 1];
  const dx = x2 - x1;
  const dy = y2 - y1;
  const length = Math.hypot(dx, dy);
  if (length >= 10) {
    const ux = dx / length;
    const uy = dy / length;
    const back = Math.min(9, length * 0.7);
    const side = 4.5;
    pen.polygon([x2, x2 - ux * back - uy * side, x2 - ux * back + uy * side],
      [y2, y2 - uy * back + ux * side, y2 - uy * back - ux * side], true);
  }
  if (count === 2 && length >= 40) {
    const r = 5;
    pen.oval((x1 + x2) / 2 - r, (y1 + y2) / 2 - r, 2 * r, 2 * r, true);
  }
}

function fill(pen: Pen, at: Box): void {
  pen.polygon([at.x, right(at), right(at), at.x], [at.y, at.y, bottom(at), bottom(at)], true);
}

function outline(pen: Pen, at: Box, width: number, dashed: boolean): void {
  pen.line(at.x, at.y, right(at), at.y, width, dashed);
  pen.line(right(at), at.y, right(at), bottom(at), width, dashed);
  pen.line(right(at), bottom(at), at.x, bottom(at), width, dashed);
  pen.line(at.x, bottom(at), at.x, at.y, width, dashed);
}

/** The text, or as much of it as fits in width followed by …, counting a cut. */
function fit(pen: Pen, text: string, width: number, bold: boolean, cuts: Cuts): string {
  if (pen.textWidth(text, bold) <= width) {
    return text;
  }
  cuts.count++;
  let keep = text.length;
  while (keep > 0 && pen.textWidth(text.slice(0, keep) + CUT, bold) > width) {
    keep--;
  }
  return keep === 0 ? '' : text.slice(0, keep) + CUT;
}
