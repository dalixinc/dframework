// How a Processor Works' engine in DFramework Web: the desktop's program, stages, words and How it works.

import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { describe, expect, it } from 'vitest';
import {
  TEXT, back, backgroundSections, choices, choose, hasBack, hasNext, next, pictureLabel, placeStep, program,
  startAgain, startingPlace, stepHeading, value,
} from './processor';

// The tests run in web/, beside the desktop's modules.
const CORE = resolve(process.cwd(), '..', 'dframework-processor-core/src/main');
const javaText = readFileSync(resolve(CORE, 'java/com/dframework/processor/ProcessorText.java'), 'utf8');
const javaBackground = readFileSync(resolve(CORE, 'java/com/dframework/processor/ProcessorBackground.java'), 'utf8');
const backgroundFile = readFileSync(resolve(CORE, 'resources/com/dframework/processor/background.txt'), 'utf8');

/** A Java string constant, with its + joins undone. */
function javaConstant(source: string, name: string): string {
  const m = new RegExp(`String ${name} = ((?:"(?:[^"\\\\]|\\\\.)*"\\s*\\+?\\s*)+);`).exec(source);
  if (!m) {
    throw new Error(`${name} isn't in the Java`);
  }
  return [...m[1].matchAll(/"((?:[^"\\]|\\.)*)"/g)].map((s) => s[1].replaceAll('\\"', '"')).join('');
}

const forward = (times: number, from = startingPlace()) => {
  let p = from;
  for (let i = 0; i < times; i++) {
    p = next(p);
  }
  return p;
};

describe('the words', () => {
  it("are the desktop's", () => {
    for (const name of ['INTRO', 'CHOICES_LABEL', 'CHOICES_HELP', 'BACK', 'NEXT', 'START_AGAIN', 'START_AGAIN_HELP',
      'PROCESSOR', 'PROGRAM_MEMORY', 'NUMBERS_MEMORY', 'EMPTY', 'NOT_IN_USE', 'AGAIN'] as const) {
      expect(TEXT[name], name).toBe(javaConstant(javaText, name));
    }
    expect(TEXT.BACKGROUND_TITLE).toBe(javaConstant(javaBackground, 'TITLE'));
    expect(TEXT.WHERE_YOU_ARE).toBe(javaConstant(javaBackground, 'WHERE_YOU_ARE'));
  });
});

describe('the program', () => {
  it('offers the whole program and each kind of instruction', () => {
    expect(choices().map((c) => c.name)).toEqual(['Whole program', 'Load', 'Add', 'Subtract', 'Store', 'Stop']);
  });

  it('adds and subtracts, then stops', () => {
    const steps = choices()[0].steps;
    expect(steps).toHaveLength(1 + 6 * 4 + 3);
    const last = steps[steps.length - 1];
    expect(last.instructionRegister?.op).toBe('STOP');
    expect([last.registerA, last.registerB, last.memory[12].number, last.memory[13].number]).toEqual([10, 7, 10, 7]);
    expect(last.programCounter).toBe(6);
    expect(program()[8].number).toBe(6);
  });

  it('goes through fetch, decode, execute and move on for every instruction', () => {
    const steps = choices()[0].steps;
    expect(steps[0].stage).toBe('READY');
    steps.slice(1).forEach((s, i) => expect(s.stage).toBe(['FETCH', 'DECODE', 'EXECUTE', 'MOVE_ON'][i % 4]));
  });

  it('says what happens at each stage', () => {
    const steps = choices()[0].steps;
    expect(steps[1].says).toBe('Fetch: the program counter holds 0, so the processor reads the instruction at '
      + 'address 0 from memory into the instruction register: “Load address 8 into register A”.');
    expect(steps[2].control).toBe('Decoded: load, with register A and address 8');
    expect(steps[3].says).toBe('Execute: the processor reads 6 from address 8 and puts it in register A.');
    expect(steps[4].says).toBe('Move on: the program counter goes up by one, from 0 to 1, the address of the next '
      + 'instruction. Next comes another fetch.');
    const add = choices()[2].steps[3];
    expect(add.arithmetic).toBe('6 + 4 = 10');
    expect(choices()[3].steps[3].arithmetic).toBe('9 − 2 = 7');
    expect(choices()[4].steps[3].says).toBe('Execute: the processor writes the 10 in register A into address 12, '
      + 'in place of the 0 there.');
    expect(choices()[5].steps.map((s) => s.stage)).toEqual(['READY', 'FETCH', 'DECODE', 'EXECUTE']);
  });
});

describe('the place', () => {
  it('steps forward and back, and each choice keeps its step', () => {
    let p = forward(2);
    expect(stepHeading(p)).toBe('Step 3 of 28: Decode, the instruction at address 0');
    expect(hasBack(p)).toBe(true);
    p = choose(p, 2);
    expect(stepHeading(p)).toBe('Step 1 of 5: Ready, the instruction at address 1');
    expect(value(placeStep(p), 'REGISTER_A')).toBe('6');
    p = forward(10, p);
    expect(hasNext(p)).toBe(false);
    p = choose(p, 0);
    expect(stepHeading(p)).toBe('Step 3 of 28: Decode, the instruction at address 0');
    p = back(p);
    expect(stepHeading(p)).toMatch(/^Step 2 of 28: Fetch/);
    expect(stepHeading(startAgain(p))).toMatch(/^Step 1 of 28: Ready/);
    expect(() => choose(p, 6)).toThrow();
  });

  it('tells a screen reader what the picture shows', () => {
    const p = forward(3, choose(startingPlace(), 2));
    expect(pictureLabel(p)).toContain('Arithmetic unit: 6 + 4 = 10.');
    expect(pictureLabel(p)).toContain('At work: memory at address 9,');
  });
});

describe('How it works', () => {
  it("is the desktop's file, then where you are", () => {
    const p = forward(1, choose(startingPlace(), 4));
    const sections = backgroundSections(p, backgroundFile);
    expect(sections.map((s) => s.heading)).toEqual(['Fetch, decode, execute', 'The program counter', 'Registers',
      'Memory holds the program and the numbers', 'Very fast, over and over', 'What the tutorial leaves out',
      'Where you are']);
    const where = sections[sections.length - 1].parts.map((part) => part.text);
    expect(where[0]).toMatch(/^You're stepping through one store instruction, at step 2 of 5: Fetch, the instruction at address 2\./);
    expect(where).toContain('Instruction register: Store register A in address 12');
  });
});
