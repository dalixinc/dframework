// Spring and Spring Boot's picture in DFramework Web, drawn the same way as the desktop's SpringDrawings: a part's
// boxes on its grid, its frames and links, the step's lit boxes and the dot moving along one link, and the line
// under the picture saying what the dot carries.

import type { Pen } from '../relativity/drawings';
import type { Part, Step } from './spring';
import { joins, lights, moving } from './spring';

/** Space between the picture and the line under it. */
const KEY_GAP = 4;
/** Space inside a box, either side of its words. */
const INSIDE = 4;
const CUT = '…';

interface Place { x: number; y: number; width: number; height: number }
const centreX = (p: Place) => p.x + p.width / 2;
const centreY = (p: Place) => p.y + p.height / 2;

/** Draws the part at the step. Returns how many of its words had to be cut short or left out, 0 if none. */
export function drawPicture(pen: Pen, width: number, height: number, part: Part, step: Step): number {
  const cuts = { count: 0 };
  const line = pen.lineHeight();
  const area = Math.max(0, height - line - KEY_GAP);
  const cellWidth = width / part.columns;
  const cellHeight = area / part.rows;
  // A line's room at the top of each cell, for the title of a frame around it; the box sits under it.
  const titleRoom = Math.min(line + 4, cellHeight / 3);
  // Boxes a little narrower than their cells leave the links room to show the dot moving. If that wraps the words
  // onto more lines than the boxes can hold, they take all but a small gap instead.
  let boxWidth = 0;
  let labels = new Map<string, { names: string[]; notes: string[] }>();
  let needed = 0;
  let tried = { count: 0 };
  for (const width of [Math.min(cellWidth - 14, Math.max(cellWidth * 0.8, 124)), cellWidth - 14]) {
    boxWidth = Math.max(16, width);
    const words = boxWidth - 2 * INSIDE;
    labels = new Map();
    needed = 0;
    tried = { count: 0 };
    for (const box of part.boxes) {
      const label = { names: wrap(pen, box.name, words, true, tried), notes: wrap(pen, box.note, words, false, tried) };
      labels.set(box.id, label);
      needed = Math.max(needed, (label.names.length + label.notes.length) * line + 2 * INSIDE);
    }
    if (needed <= cellHeight - titleRoom - 2 && tried.count === 0) {
      break;
    }
  }
  cuts.count += tried.count;
  const boxHeight = Math.max(Math.min(line + 2 * INSIDE, cellHeight - 2), Math.min(needed, cellHeight - titleRoom - 2));

  const places = new Map<string, Place>();
  for (const box of part.boxes) {
    const top = box.row * cellHeight + titleRoom;
    places.set(box.id, {
      x: (box.column + 0.5) * cellWidth - boxWidth / 2,
      y: Math.min(top + (cellHeight - titleRoom - boxHeight) / 2, (box.row + 1) * cellHeight - boxHeight - 1),
      width: boxWidth,
      height: boxHeight,
    });
  }

  for (const frame of part.frames) {
    const lit = lights(step, frame.id);
    const x1 = frame.firstColumn * cellWidth + 3;
    const y1 = frame.firstRow * cellHeight + 2;
    const x2 = (frame.lastColumn + 1) * cellWidth - 3;
    const y2 = (frame.lastRow + 1) * cellHeight - 2;
    pen.ink(lit ? 'accent' : 'grid');
    outline(pen, x1, y1, x2 - x1, y2 - y1, lit ? 2 : 1, true);
    pen.ink(lit ? 'text' : 'muted');
    pen.text(fit(pen, frame.title, x2 - x1 - 12, lit, cuts), x1 + 6, y1 + pen.ascent() + 1, lit);
  }

  const move = step.move;
  const active = move ? part.links.find((l) => joins(l, move.from, move.to)) : undefined;
  for (const link of part.links) {
    if (link !== active) {
      const e = ends(places.get(link.from)!, places.get(link.to)!);
      if (e) {
        pen.ink('grid');
        pen.line(e[0], e[1], e[2], e[3], 1.5, false);
      }
    }
  }

  for (const box of part.boxes) {
    const at = places.get(box.id)!;
    const lit = lights(step, box.id);
    if (lit) {
      pen.ink('accentFill');
      pen.polygon([at.x, at.x + at.width, at.x + at.width, at.x], [at.y, at.y, at.y + at.height, at.y + at.height], true);
    }
    pen.ink(lit ? 'accent' : 'muted');
    outline(pen, at.x, at.y, at.width, at.height, lit ? 2 : 1, box.outside);
    label(pen, labels.get(box.id)!, at, lit, cuts);
  }

  if (move) {
    const e = ends(places.get(move.from)!, places.get(move.to)!);
    if (e) {
      pen.ink('accent');
      pen.line(e[0], e[1], e[2], e[3], 2.5, false);
      arrowHead(pen, e);
      const r = 5;
      pen.oval((e[0] + e[2]) / 2 - r, (e[1] + e[3]) / 2 - r, 2 * r, 2 * r, true);
    }
    const baseline = height - (line - pen.ascent()) - 1;
    const r = Math.min(4, line / 4);
    pen.ink('accent');
    pen.oval(2, baseline - pen.ascent() / 2 - r, 2 * r, 2 * r, true);
    pen.ink('text');
    pen.text(fit(pen, moving(step), width - 4 * r - 6, false, cuts), 4 * r + 4, baseline, false);
  }
  return cuts.count;
}

/** A box's words, centred in it: its name, then its note, leaving out what doesn't fit. */
function label(pen: Pen, label: { names: string[]; notes: string[] }, at: Place, lit: boolean, cuts: { count: number }) {
  const line = pen.lineHeight();
  const fits = Math.max(0, Math.floor((at.height - INSIDE) / line));
  const shownNames = Math.min(label.names.length, Math.max(1, fits));
  const shownNotes = Math.max(0, Math.min(label.notes.length, fits - shownNames));
  cuts.count += (label.names.length - shownNames) + (label.notes.length - shownNotes);
  let baseline = centreY(at) - ((shownNames + shownNotes) * line) / 2 + pen.ascent();
  pen.ink('text');
  for (let i = 0; i < shownNames; i++, baseline += line) {
    const text = label.names[i];
    pen.text(text, centreX(at) - pen.textWidth(text, true) / 2, baseline, true);
  }
  pen.ink(lit ? 'text' : 'muted');
  for (let i = 0; i < shownNotes; i++, baseline += line) {
    const text = label.notes[i];
    pen.text(text, centreX(at) - pen.textWidth(text, false) / 2, baseline, false);
  }
}

function outline(pen: Pen, x: number, y: number, w: number, h: number, width: number, dashed: boolean) {
  pen.line(x, y, x + w, y, width, dashed);
  pen.line(x + w, y, x + w, y + h, width, dashed);
  pen.line(x + w, y + h, x, y + h, width, dashed);
  pen.line(x, y + h, x, y, width, dashed);
}

/** Where a link between two boxes starts and ends: at their edges, a little outside. Undefined if they touch. */
function ends(from: Place, to: Place): [number, number, number, number] | undefined {
  const dx = centreX(to) - centreX(from);
  const dy = centreY(to) - centreY(from);
  const leave = edge(from, dx, dy);
  const arrive = edge(to, dx, dy);
  if (leave + arrive >= 1) {
    return undefined;
  }
  return [centreX(from) + dx * leave, centreY(from) + dy * leave, centreX(to) - dx * arrive, centreY(to) - dy * arrive];
}

/** How far along (dx, dy), as a fraction, a line from the box's centre leaves it, with 3 to spare. */
function edge(box: Place, dx: number, dy: number): number {
  const across = dx === 0 ? Infinity : (box.width / 2 + 3) / Math.abs(dx);
  const down = dy === 0 ? Infinity : (box.height / 2 + 3) / Math.abs(dy);
  return Math.min(across, down);
}

function arrowHead(pen: Pen, e: [number, number, number, number]) {
  const dx = e[2] - e[0];
  const dy = e[3] - e[1];
  const length = Math.hypot(dx, dy);
  if (length < 12) {
    return;
  }
  const ux = dx / length;
  const uy = dy / length;
  const back = 9;
  const side = 4.5;
  pen.polygon([e[2], e[2] - ux * back - uy * side, e[2] - ux * back + uy * side],
    [e[3], e[3] - uy * back + ux * side, e[3] - uy * back - ux * side], true);
}

/** The words of the text, a word too wide split after its hyphens; a piece glued on starts with \0. */
function pieces(pen: Pen, text: string, width: number, bold: boolean): string[] {
  const found: string[] = [];
  for (const word of text.split(' ')) {
    if (pen.textWidth(word, bold) <= width || !word.includes('-')) {
      found.push(word);
      continue;
    }
    let from = 0;
    for (let at = word.indexOf('-'); at >= 0 && at < word.length - 1; at = word.indexOf('-', at + 1)) {
      found.push((from === 0 ? '' : '\0') + word.slice(from, at + 1));
      from = at + 1;
    }
    found.push((from === 0 ? '' : '\0') + word.slice(from));
  }
  return found;
}

/** The text broken into lines no wider than width, at spaces or after a hyphen; a piece still too wide is cut short. */
export function wrap(pen: Pen, text: string, width: number, bold: boolean, cuts: { count: number }): string[] {
  const lines: string[] = [];
  let line = '';
  for (const piece of pieces(pen, text, width, bold)) {
    const glued = piece.startsWith('\0');
    const fitted = fit(pen, glued ? piece.slice(1) : piece, width, bold, cuts);
    const tried = line === '' ? fitted : line + (glued ? '' : ' ') + fitted;
    if (line === '' || pen.textWidth(tried, bold) <= width) {
      line = tried;
    } else {
      lines.push(line);
      line = fitted;
    }
  }
  if (line !== '') {
    lines.push(line);
  }
  return lines;
}

/** The text, or as much of it as fits in width followed by …, counting a cut. */
export function fit(pen: Pen, text: string, width: number, bold: boolean, cuts: { count: number }): string {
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
