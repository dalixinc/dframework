// Sets and Numbers in DFramework Web: every name for every colouring, and every exercise answered, as on the desktop.

import { describe, expect, it } from 'vitest';
import type { Pen } from '../relativity/drawings';
import type { Level } from '../learning/learning';
import { LEVELS, LessonFile, Practice, judgeNumber } from '../learning/learning';
import { WORDS, background } from './board';
import { all, nameOf, parts, read, termColours, terms } from './region';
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
    for (const board of [new SetBoard(), new VennBoard()]) {
      for (const { id } of LEVELS) {
        expect(WORDS.exercises(board.part).filter((each) => each.level === id)).toHaveLength(3);
        for (let i = 0; i < 3; i++) {
          board.pick(id);
          const now = board.practice.now!;
          if (now.kind === 'number') {
            board.practice.type(now.wanted);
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

  function answer(board: SetBoard | VennBoard, kind: string, wanted: string) {
    if (board instanceof SetBoard) {
      board.arrange(kind === 'size' ? 'in fig plum' : kind === 'inside' ? 'in pear fig | b pear plum fig' : `in ${wanted}`.trim());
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

  it('has a background with all its sections', () => {
    expect(background()).toHaveLength(5);
  });
});

describe('Practising', () => {
  const file = new LessonFile('hello: Hi {0}\nexercise: 1 start\nask: One?\nanswer: number 1\nyes: Yes.\nhint: Think.\nwhy: It is one.\nwrong 2: Too many.\n---\nafter: x');

  it('gives a hint, then the reason, and never counts what is not a number', () => {
    expect(file.say('hello', 'Ana')).toBe('Hi Ana');
    expect(file.say('after')).toBe('x');
    const practice = new Practice(file.exercises(1));
    const one = practice.pick('start' as Level);
    for (const [typed, reply] of [['two', '?'], ['2', 'Not yet. Think.'], ['2', 'Too many. It is one.'], [' 1', 'Yes.']]) {
      practice.check(judgeNumber(one, typed, '?'));
      expect(practice.reply).toBe(reply);
    }
  });

  it('compares numbers exactly', () => {
    const big = { ...file.exercises(1)[0], wanted: '9007199254740993' };
    expect(judgeNumber(big, '9,007,199,254,740,993', '').right).toBe(true);
    expect(judgeNumber(big, '9007199254740992', '').right).toBe(false);
  });
});
