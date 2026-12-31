// Sets and Numbers in DFramework Web: every name for every colouring, and every exercise answered, as on the desktop.

import { describe, expect, it } from 'vitest';
import type { Pen } from '../relativity/drawings';
import type { Level } from '../learning/learning';
import { LEVELS, LessonFile, Practice, isTyped, judgeTyped } from '../learning/learning';
import { WORDS, background } from './board';
import { all, nameOf, parts, read, termColours, terms } from './region';
import { Fraction, NumberLine } from '../learning/fraction';
import { CountBoard, LEAST, MOST } from './countBoard';
import { divide } from './division';
import { FURTHEST, FractionBoard } from './fractionBoard';
import { SetBoard } from './setBoard';
import { VennBoard } from './vennBoard';

function pen(): Pen {
  return {
    ink: () => {}, line: () => {}, polyline: () => {}, polygon: () => {}, oval: () => {}, text: () => {},
    textWidth: (text, bold) => text.length * (bold ? 9 : 8.4), lineHeight: () => 20, ascent: () => 15,
  };
}

describe('Names for a coloured Venn diagram', () => {
  it('mean exactly what is coloured, for all 272 ways', () => {
    for (const circles of [2, 3]) {
      const names = new Set<string>();
      for (let colours = 0; colours <= all(circles); colours++) {
        const name = nameOf(colours, circles);
        names.add(name);
        expect(read(name, circles), name).toBe(colours);
        expect(terms(colours, circles).reduce((so, term) => so | termColours(term, circles), 0)).toBe(colours);
      }
      expect(names.size).toBe(1 << parts(circles));
    }
  });

  it('follow the rules in the lesson', () => {
    expect(nameOf(read('A′ ∩ B′', 2), 2)).toBe('(A ∪ B)′');
    expect(nameOf(read('(A ∩ B) ∪ (A ∩ C)', 3), 3)).toBe('A ∩ (B ∪ C)');
    for (const bad of ['', 'A ∪', '(A', 'A B', 'C', 'A)']) {
      expect(() => read(bad, 2), bad).toThrow();
    }
  });
});

describe('The lesson', () => {
  it('has three exercises at each level of each part, and each can be answered', () => {
    for (const board of [new SetBoard(), new VennBoard(), new CountBoard(), new FractionBoard()]) {
      for (const { id } of LEVELS) {
        expect(WORDS.exercises(board.part).filter((each) => each.level === id)).toHaveLength(3);
        for (let i = 0; i < 3; i++) {
          board.pick(id);
          const now = board.practice.now!;
          if (isTyped(now)) {
            board.practice.type({ decimal: '0.625', name: '4/6', between: '0.4' }[now.kind] ?? now.wanted);
          } else {
            board.check();
            expect(board.words().text, now.ask).toBe(`Not yet. ${now.hint}`);
            answer(board, now.kind, now.wanted);
          }
          board.check();
          expect(board.words().text, now.ask).toBe(now.yes);
        }
      }
    }
  });

  function answer(board: SetBoard | VennBoard | CountBoard | FractionBoard, kind: string, wanted: string) {
    if (board instanceof SetBoard) {
      board.arrange(kind === 'size' ? 'in fig plum' : kind === 'inside' ? 'in pear fig | b pear plum fig' : `in ${wanted}`.trim());
    } else if (board instanceof CountBoard) {
      const [from, by] = kind === 'zero' ? [5, -5] : wanted.split(' ').map(Number);
      board.walk(from, from + by);
    } else if (board instanceof FractionBoard) {
      board.set(3, 2);
    } else if (kind === 'put') {
      board.put(4, 2);
    } else {
      board.colours = read(wanted, board.circles);
    }
  }

  it('moves fruit by dragging, pressing and keys', () => {
    const board = new SetBoard();
    board.paint(pen(), 490, 260);
    const fig = board.boxes[4];
    board.press(fig.x + 5, fig.y + 5);
    board.drag(300, 130);
    board.release(board.circle.x, board.circle.y);
    expect(board.members()).toEqual(['apple', 'pear', 'fig']);
    board.key('right');
    board.key('move');
    expect(board.describe()).toContain('A = {apple, pear, fig, kiwi}');
    board.commands()[0].run();
    expect(board.describe()).toContain('{kiwi, apple, pear, fig} is the same set too');
  });

  it('colours a part when it is pressed, and moves people between them', () => {
    const board = new VennBoard();
    board.paint(pen(), 490, 260);
    const { shape } = board;
    for (let part = 0; part < 4; part++) {
      const slot = shape!.slots(part, 1)[0];
      const ana = board.boxes[0];
      board.press(ana.x + 5, ana.y + 5);
      board.drag(250, 5);
      board.release(slot.x + slot.width / 2, slot.y + slot.height / 2);
      expect(board.where[0]).toBe(part);
      board.paint(pen(), 490, 260);
    }
    board.press(shape!.cx[0], 40);
    board.release(shape!.cx[0], 40);
    expect(nameOf(board.colours, 2)).toBe('A ∖ B');
  });

  it('keeps the rings an exercise starts with', () => {
    const board = new VennBoard();
    const labels = () => board.commands().map((each) => each.label);
    for (const { id } of LEVELS) {
      for (let i = 0; i < 3; i++) {
        board.pick(id);
        const { circles } = board;
        expect(labels()).not.toContain('Two rings');
        expect(labels()).not.toContain('Three rings');
        board.commands().forEach((each) => each.run());
        expect(board.circles).toBe(circles);
      }
    }
    board.back();
    expect(labels().slice(0, 2)).toEqual(['Two rings', 'Three rings']);
    board.commands()[1].run();
    expect(board.circles).toBe(3);
    board.commands()[0].run();
    expect(board.circles).toBe(2);
  });

  it('has a background with all its sections', () => {
    expect(background()).toHaveLength(8);
  });
});

describe('Practising', () => {
  const file = new LessonFile('hello: Hi {0}\nexercise: 1 start\nask: One?\nanswer: number 1\nyes: Yes.\nhint: Think.\nwhy: It is one.\nwrong 2: Too many.\n---\nafter: x');

  it('gives a hint, then the reason, and never counts what is not a number', () => {
    expect(file.say('hello', 'Ana')).toBe('Hi Ana');
    expect(file.say('after')).toBe('x');
    const practice = new Practice(file.exercises(1));
    const one = practice.pick('start' as Level);
    for (const [typed, reply] of [['two', expect.stringMatching(/^Type a number/)], ['2', 'Not yet. Think.'], ['2', 'Too many. It is one.'], [' 1', 'Yes.']]) {
      practice.check(judgeTyped(one, typed));
      expect(practice.reply).toEqual(reply);
    }
  });

  it('compares numbers exactly', () => {
    const big = { ...file.exercises(1)[0], wanted: '9007199254740993' };
    expect(judgeTyped(big, '9,007,199,254,740,993').right).toBe(true);
    expect(judgeTyped(big, '9007199254740992').right).toBe(false);
  });
});

describe('Exact numbers', () => {
  it('are the same however they are written', () => {
    for (const [first, ...rest] of [['1/2', '2/4', '0.5', '.5', '-1/-2', '0.4(9)', '0.4999…'], ['1', '0.999...', '0.(9)', '7/7', '1.'], ['-3', '−3', '-6/2', '3/-1'],
      ['2/11', '0.1818...', '0.(18)'], ['1/6', '0.1666...'], ['100/999', '0.100100...'], ['1234567', '1,234,567']]) {
      for (const each of rest) {
        expect(Fraction.read(each)!.equals(Fraction.read(first)!), each).toBe(true);
      }
    }
    for (const bad of ['', 'x', '1/0', '1/2/3', '0.3...', '.', '1,5', '1.2.3', '--1', '1 2', '…']) {
      expect(Fraction.read(bad), bad).toBeNull();
    }
  });

  it('are judged by the kind of answer wanted', () => {
    const judge = (kind: string, wanted: string, typed: string) => judgeTyped({ kind, wanted, wrong: { 0.4: 'Small.' } } as never, typed);
    expect(judge('number', '1', '0.999...').right).toBe(true);
    expect(judge('number', '1', '2/5').because).toBe('Small.');
    expect(judge('ratio', '3/4', '0.75').counts).toBe(false);
    expect(judge('decimal', '5/8', '5/8').counts).toBe(false);
    expect(judge('name', '2/3', '4/6').right).toBe(true);
    expect(judge('name', '2/3', '2/3').because).toContain('already');
    expect(['5/12', '0.4', '0.3334'].map((each) => judge('between', '1/3 1/2', each).right)).toEqual([true, true, true]);
    expect(['1/3', '0.333...', '0.4999...', '0.33'].map((each) => judge('between', '1/3 1/2', each).right)).toEqual([false, false, false, false]);
  });

  it('stay exact on a line that is zoomed right in', () => {
    const tiny = new Fraction(1n, 10n ** 30n);
    const third = new Fraction(1, 3);
    const near = new NumberLine(third, third.plus(tiny), 0, 100).nearest(50, tiny.times(new Fraction(1, 10)));
    expect(near.minus(third).over(tiny).roughly()).toBeCloseTo(0.5, 1);
  });
});

describe('Counting to integers', () => {
  it('says where every walk lands, or that there is no number there', () => {
    const board = new CountBoard();
    for (const [i, least] of [1, 0, LEAST].entries()) {
      for (let start = least; start <= MOST; start++) {
        for (let end = LEAST; end <= MOST; end++) {
          board.arrange(`numbers ${i + 1} | walk ${start} ${end - start}`);
          board.paint(pen(), 490, 260);
          expect(board.describe().includes('no answer yet')).toBe(end < least);
        }
      }
    }
  });

  it('is walked by dragging and by keys', () => {
    const board = new CountBoard();
    board.arrange('numbers 3 | walk 3 -5');
    board.paint(pen(), 490, 260);
    board.press(board.x(3), 60);
    board.drag(board.x(5), 60);
    board.release(0, 0);
    board.press(board.x(8), 60);
    board.release(0, 0);
    expect([board.start, board.end]).toEqual([5, 8]);
    board.key('left');
    board.key('down');
    expect(board.describe()).toContain('4 + 3 = 7');
    board.press(20, 200);
    expect(board.describe()).toContain('ℤ, the integers');
  });
});

describe('Rational numbers', () => {
  it('have decimals that stop or repeat, and are exactly the fraction', () => {
    for (let bottom = 1; bottom <= 60; bottom++) {
      for (let top = -bottom; top <= 2 * bottom; top++) {
        const { decimal, block } = divide(top, bottom);
        expect(Fraction.read(decimal)!.equals(new Fraction(top, bottom)), `${top}/${bottom} = ${decimal}`).toBe(true);
        expect(block.length).toBeLessThan(Math.max(2, bottom));
      }
    }
    expect(divide(1, 17).block).toHaveLength(16);
  });

  it('always have another between', () => {
    const board = new FractionBoard();
    board.arrange('view between');
    const all = new Set<string>();
    for (let i = 0; i <= FURTHEST; i++) {
      board.find();
      expect(board.left.compare(board.middle!)).toBe(-1);
      expect(board.middle!.compare(board.right)).toBe(-1);
      all.add(String(board.middle));
      board.paint(pen(), 490, 260);
    }
    expect(all.size).toBe(FURTHEST + 1);
    expect(board.describe()).toContain('the numbers never stop');
  });

  it('move by dragging, buttons and keys', () => {
    const board = new FractionBoard();
    board.paint(pen(), 490, 260);
    board.press(board.line!.x(new Fraction(7, 4)), 60);
    board.release(0, 0);
    expect(board.describe()).toMatch(/^7\/4 /);
    board.key('up');
    board.commands()[3].run();
    expect(board.describe()).toMatch(/^6\/5 /);
    board.key('move');
    board.key('move');
    expect(board.describe()).toContain('6/5 = 1.2');
  });
});
