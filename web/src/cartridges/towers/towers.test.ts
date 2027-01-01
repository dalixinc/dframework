// Adding to Towers' parts, played with as a person would, as on the desktop (TowersTest in dframework-towers-core).

import { describe, expect, it } from 'vitest';
import type { LessonBoard } from '../learning/board';
import { Fraction } from '../learning/fraction';
import type { Pen } from '../relativity/drawings';
import { AddBoard } from './addBoard';
import { TOWERS_LESSON } from './all';
import { BeyondBoard, NUMBER, PIECES, TIMES } from './beyondBoard';
import { FIRST, LadderBoard, SECOND, STEPS, stepValue } from './ladderBoard';
import { MOST, MultiplyBoard } from './multiplyBoard';
import { BIGGEST, HIGHEST, PowerBoard } from './powerBoard';
import { TowerBoard } from './towerBoard';
import { WORDS } from './towersBoard';

/** A pen that keeps what was written, and checks that everything stays inside. */
function recorder(width: number, height: number) {
  const texts: string[] = [];
  let ovals = 0;
  let outside = 0;
  const check = (x: number, y: number) => {
    outside += Number(!(x >= -0.5 && x <= width + 0.5 && y >= -0.5 && y <= height + 0.5));
  };
  const many = (xs: ArrayLike<number>, ys: ArrayLike<number>) => Array.from(xs).forEach((x, i) => check(x, ys[i]));
  const pen: Pen = {
    ink: () => {},
    line: (a, b, c, d) => { check(a, b); check(c, d); },
    polyline: many,
    polygon: many,
    oval: (x, y, w, h) => { check(x, y); check(x + w, y + h); ovals++; },
    text: (text, x, y) => { check(x, y); texts.push(text); },
    textWidth: (text, bold) => text.length * (bold ? 9 : 8.4), lineHeight: () => 20, ascent: () => 15,
  };
  return { pen, texts, ovals: () => ovals, outside: () => outside };
}

function draw(board: LessonBoard, width = 510, height = 250) {
  const drawn = recorder(width, height);
  board.paint(drawn.pen, width, height);
  return drawn;
}

function drag(board: LessonBoard, from: [number, number], to: [number, number]) {
  board.press(...from);
  board.drag((from[0] + to[0]) / 2, (from[1] + to[1]) / 2);
  board.drag(...to);
  board.release(...to);
}

const command = (board: LessonBoard, label: string) => board.commands().find((each) => each.label === label)!.run();
const boards = () => TOWERS_LESSON.boards();

describe('Adding to Towers', () => {
  it('has six parts, with ideas and three exercises at each level', () => {
    expect(boards().map((board) => board.title())).toEqual(['Adding', 'Multiplying', 'Beyond counting', 'Powers', 'Tetration', 'The ladder']);
    for (const board of boards()) {
      for (const level of ['start', 'stretch', 'challenge'] as const) {
        const asked = new Set<string>();
        for (let i = 0; i < 3; i++) {
          board.pick(level);
          asked.add(board.words().text);
        }
        expect(asked.size).toBe(3);
      }
    }
  });

  it('stays inside its picture, and says something sensible, whatever is pressed', () => {
    let seed = 11;
    const next = (n: number) => { seed = (seed * 48271) % 2147483647; return seed % n; };
    for (const board of boards()) {
      for (const [w, h] of [[510, 250], [395, 112], [760, 420]]) {
        for (let i = 0; i < 400; i++) {
          const all = board.commands();
          switch (next(5)) {
            case 0: all[next(all.length)].run(); break;
            case 1: board.key((['left', 'right', 'up', 'down', 'move', 'colour'] as const)[next(6)]); break;
            case 2: drag(board, [next(w), next(h)], [next(w), next(h)]); break;
            case 3: board.next(); break;
            default: board.press(next(w), next(h)); board.release(next(w), next(h));
          }
          expect(draw(board, w, h).outside()).toBe(0);
          expect(board.describe()).not.toMatch(/\{|-|NaN|undefined/);
        }
      }
    }
  });

  it('counts people in both rings once', () => {
    const board = new AddBoard();
    for (let i = 0; i < 4096; i++) {
      const places = [0, 1, 2, 3, 4, 5].map((person) => (i >> (2 * person)) & 3);
      places.forEach((place, person) => board.put(person, place));
      const a = places.filter((each) => each & 1).length;
      const b = places.filter((each) => each & 2).length;
      const all = places.filter(Boolean).length;
      expect(board.describe().startsWith(`${a} + ${b}${a + b === all ? '' : ` − ${a + b - all}`} = ${all}`)).toBe(true);
    }
  });

  it('keeps the symbols for counting twice in How it works', () => {
    const symbols = '|A| + |B| − |A ∩ B| = |A ∪ B|';
    expect(JSON.stringify(TOWERS_LESSON.background())).toContain(symbols);
    expect(__TOWERS_LESSON__).not.toContain('|A|');
  });

  it('draws rows of dots that can be dragged, turned and cut', () => {
    const [, board] = boards() as [LessonBoard, MultiplyBoard];
    draw(board);
    let [down, across] = [3, 4];
    for (let rows = 0; rows <= MOST; rows++) {
      for (let columns = 0; columns <= MOST; columns++) {
        drag(board, board.corner(down, across), board.corner(rows, columns));
        expect(draw(board).ovals()).toBe(rows * columns + 1);
        expect(board.describe().startsWith(`${rows} × ${columns} = ${rows * columns}`)).toBe(true);
        command(board, WORDS.say('turn round'));
        draw(board);
        expect(board.describe().startsWith(`${columns} × ${rows} = ${rows * columns}`)).toBe(true);
        [down, across] = [columns, rows];
      }
    }
  });

  it('multiplies fractions as part of a part', () => {
    const board = new BeyondBoard();
    for (let i = 1; i <= PIECES; i++) {
      for (let j = 1; j <= PIECES; j++) {
        for (let a = 0; a <= 2 * i; a++) {
          for (let c = 0; c <= 2 * j; c++) {
            board.sides = [a, i, c, j];
            const product = new Fraction(a, i).times(new Fraction(c, j));
            expect(board.lines()[0].text.endsWith(`= ${product}`)).toBe(true);
          }
        }
      }
    }
  });

  it('turns round for a negative', () => {
    const board = new BeyondBoard();
    board.view = 'turn';
    for (let i = -TIMES; i <= TIMES; i++) {
      for (let j = -NUMBER; j <= NUMBER; j++) {
        board.multiply(i, j);
        let walked = 0;
        for (let step = 0; step < Math.abs(i); step++) {
          walked += j;
        }
        const product = i < 0 ? 0 - walked : walked;
        expect(board.lines()[0].text.endsWith(` = ${new Fraction(product)}`)).toBe(true);
        expect(board.describe()).toContain(product === 0 ? 'Anything times 0 is 0.' : `the answer is ${product > 0 ? 'positive' : 'negative'}`);
      }
    }
  });

  it('copies dots again and again for a power, and swaps it round', () => {
    const board = new PowerBoard();
    for (let number = 0; number <= BIGGEST; number++) {
      for (let up = number === 0 ? 1 : 0; up <= HIGHEST[number]; up++) {
        board.raise(number, up);
        draw(board);
        drag(board, board.stopAt(number === 0 ? 1 : 0), board.stopAt(up));
        expect(draw(board).ovals()).toBe(number ** up);
        expect(board.lines()[0].text.endsWith(`= ${number ** up}`)).toBe(true);
        command(board, 'Swap');
        expect([board.number, board.power]).toEqual([up, number]);
        command(board, 'Swap');
        expect([board.number, board.power]).toEqual([number, up]);
      }
    }
    board.raise(5, 0);
    board.raise(0, 0);
    expect(board.describe()).toMatch(/^5⁰ = 1 /);
  });

  it('has every digit of five 2s, and can show them all', () => {
    const board = new TowerBoard();
    board.show(4);
    let value = 2n;
    for (let i = 0; i < 16; i++) {
      value *= value;
    }
    expect(board.digits).toBe(String(value));
    expect(board.digits).toHaveLength(19729);
    command(board, 'First');
    let read = '';
    for (let i = 0; read.length < board.digits.length && i < 500; i++) {
      const from = Number(/digit ([\d,]+)\.$/.exec(board.describe())![1].replace(',', '')) - 1;
      const { texts } = draw(board);
      read = read.slice(0, from) + texts.join('').replaceAll(' ', '');
      command(board, 'On a page');
    }
    expect(read).toBe(board.digits);
  });

  it('works a tower out from the top', () => {
    const board = new TowerBoard();
    board.build(2, 4);
    for (let i = 0; i < 3; i++) {
      board.key('colour');
    }
    expect(board.describe()).toContain('From the top: 2² = 4, 2⁴ = 16, 2¹⁶ = 65,536.');
    board.build(3, 3);
    board.key('colour');
    board.key('colour');
    expect(board.lines()[0].text).toBe('A tower of 3s, 3 high = 7,625,597,484,987');
    board.build(2, 6);
    expect(board.digits).toBe('');
  });

  it('makes each step of the ladder from the one below', () => {
    const board = new LadderBoard();
    let big = 0;
    for (let one = 1; one <= FIRST; one++) {
      for (let two = 1; two <= SECOND; two++) {
        for (let step = 1; step <= STEPS; step++) {
          board.climb(one, two, step);
          const value = stepValue(step, one, BigInt(two));
          big += Number(value === null);
          expect(board.unfolding().at(-1)).toBe(`= ${value === null ? 'too big to write' : String(value).replace(/\B(?=(\d{3})+$)/g, ',')}`);
        }
      }
    }
    expect(big).toBe(4);
    for (let step = 1; step <= STEPS; step++) {
      expect(stepValue(step, 2, 2n)).toBe(4n);
    }
  });
});
