// How a Processor Works in DFramework Web: the same small processor and program as the desktop's engine
// (Processor, ProcessorPlace, ProcessorText and ProcessorBackground in dframework-processor-core), worked through one
// stage at a time: fetch, decode, execute, and then the program counter moving on. Every stage is a Step: what every
// part holds after it, which parts were at work, what moved, and what happened, in words.
//
// Memory has 16 addresses. The program is at 0 to 6, and the numbers it works on are at 8 to 15. It adds 6 and 4 in
// register A and stores the answer, then takes 2 away from 9 in register B and stores that, then stops.

import type { Part as BackgroundPart, Section } from '../relativity/relativity';
import { parseBackground } from '../relativity/relativity';

/** How many addresses memory has. */
export const MEMORY_SIZE = 16;
/** The first address of the numbers; the program is below it. */
export const NUMBERS_FROM = 8;

export type Op = 'LOAD' | 'ADD' | 'SUBTRACT' | 'STORE' | 'STOP';
export const OPS: Op[] = ['LOAD', 'ADD', 'SUBTRACT', 'STORE', 'STOP'];
const OP_WORD: Record<Op, string> = { LOAD: 'Load', ADD: 'Add', SUBTRACT: 'Subtract', STORE: 'Store', STOP: 'Stop' };
export const opWord = (op: Op) => OP_WORD[op];

export type Register = 'A' | 'B';
export const registerWords = (r: Register) => `register ${r}`;

/** One instruction: what to do, with which register and which address. Stop has neither. */
export interface Instruction { op: Op; register: Register | null; address: number }

/** The instruction in plain words, as memory holds it: "Add address 9 to register A". */
export function instructionWords(i: Instruction): string {
  const r = i.register ? registerWords(i.register) : '';
  switch (i.op) {
    case 'LOAD': return `Load address ${i.address} into ${r}`;
    case 'ADD': return `Add address ${i.address} to ${r}`;
    case 'SUBTRACT': return `Subtract address ${i.address} from ${r}`;
    case 'STORE': return `Store ${r} in address ${i.address}`;
    case 'STOP': return 'Stop';
  }
}

/** What the control unit makes of it, in pieces: "add, with register A and address 9". */
export function decoded(i: Instruction): string {
  return i.op === 'STOP' ? 'stop'
    : `${opWord(i.op).toLowerCase()}, with ${registerWords(i.register!)} and address ${i.address}`;
}

/** What it means, in a sentence. */
export function meaning(i: Instruction): string {
  const r = i.register ? registerWords(i.register) : '';
  switch (i.op) {
    case 'LOAD': return `copy the number at address ${i.address} into ${r}.`;
    case 'ADD': return `add the number at address ${i.address} to the number in ${r}, using the arithmetic unit.`;
    case 'SUBTRACT':
      return `take the number at address ${i.address} away from the number in ${r}, using the arithmetic unit.`;
    case 'STORE': return `copy the number in ${r} into memory, at address ${i.address}.`;
    case 'STOP': return 'stop, because the program is finished.';
  }
}

/** What one address in memory holds: an instruction, or a number. */
export interface Cell { instruction: Instruction | null; number: number }
export const cellWords = (c: Cell) => (c.instruction ? instructionWords(c.instruction) : String(c.number));

/** The stages of the cycle, with Ready before the first. */
export type Stage = 'READY' | 'FETCH' | 'DECODE' | 'EXECUTE' | 'MOVE_ON';
const STAGE_TITLE: Record<Stage, string> = {
  READY: 'Ready', FETCH: 'Fetch', DECODE: 'Decode', EXECUTE: 'Execute', MOVE_ON: 'Move on',
};
export const stageTitle = (s: Stage) => STAGE_TITLE[s];
/** The stages along the top of the picture. */
export const CYCLE: Stage[] = ['FETCH', 'DECODE', 'EXECUTE', 'MOVE_ON'];

/** The parts of the processor, and memory, in the desktop's order. */
export type Unit = 'MEMORY' | 'PROGRAM_COUNTER' | 'INSTRUCTION_REGISTER' | 'CONTROL_UNIT' | 'REGISTER_A' | 'REGISTER_B'
  | 'ARITHMETIC_UNIT';
export const UNITS: Unit[] = ['MEMORY', 'PROGRAM_COUNTER', 'INSTRUCTION_REGISTER', 'CONTROL_UNIT', 'REGISTER_A',
  'REGISTER_B', 'ARITHMETIC_UNIT'];
const UNIT_TITLE: Record<Unit, string> = {
  MEMORY: 'Memory', PROGRAM_COUNTER: 'Program counter', INSTRUCTION_REGISTER: 'Instruction register',
  CONTROL_UNIT: 'Control unit', REGISTER_A: 'Register A', REGISTER_B: 'Register B', ARITHMETIC_UNIT: 'Arithmetic unit',
};
export const unitTitle = (u: Unit) => UNIT_TITLE[u];
const unitOf = (r: Register): Unit => (r === 'A' ? 'REGISTER_A' : 'REGISTER_B');

/** Something moving from one part to another, drawn as an arrow. Memory's end is the step's address. */
export interface Arrow { from: Unit; to: Unit }

/** One stage, and everything after it. */
export interface Step {
  stage: Stage;
  /** The address of the instruction this stage belongs to. */
  at: number;
  memory: Cell[];
  programCounter: number;
  /** The instruction register, or null while it's empty. */
  instructionRegister: Instruction | null;
  registerA: number;
  registerB: number;
  /** What the control unit is doing, in words. */
  control: string;
  /** The arithmetic unit's sum, or '' when it isn't in use. */
  arithmetic: string;
  lit: Unit[];
  /** The address in memory at work, or -1 when memory isn't. */
  address: number;
  arrows: Arrow[];
  changed: Unit[];
  /** The address whose number this stage changed, or -1. */
  changedAddress: number;
  says: string;
  moving: string;
}

export const lights = (step: Step, unit: Unit) => step.lit.includes(unit);

/** Something to step through: the whole program, or one instruction. */
export interface Choice { name: string; help: string; steps: Step[] }

const cell = (instruction: Instruction | null, number = 0): Cell => ({ instruction, number });
const load = (address: number, register: Register): Instruction => ({ op: 'LOAD', register, address });
const add = (address: number, register: Register): Instruction => ({ op: 'ADD', register, address });
const subtract = (address: number, register: Register): Instruction => ({ op: 'SUBTRACT', register, address });
const store = (register: Register, address: number): Instruction => ({ op: 'STORE', register, address });
const stop = (): Instruction => ({ op: 'STOP', register: null, address: -1 });

/** Memory before the program runs. */
export function program(): Cell[] {
  const memory: Cell[] = [
    cell(load(8, 'A')), cell(add(9, 'A')), cell(store('A', 12)), cell(load(10, 'B')), cell(subtract(11, 'B')),
    cell(store('B', 13)), cell(stop()), cell(null, 0), cell(null, 6), cell(null, 4), cell(null, 9), cell(null, 2),
  ];
  while (memory.length < MEMORY_SIZE) {
    memory.push(cell(null, 0));
  }
  return memory;
}

let cachedChoices: Choice[] | null = null;

/** The whole program, then one choice for each kind of instruction, at its first place in the program. */
export function choices(): Choice[] {
  if (cachedChoices) {
    return cachedChoices;
  }
  const ran = run();
  const whole: Step[] = [];
  for (const one of ran) {
    whole.push(...(whole.length === 0 ? one : one.slice(1)));
  }
  const all: Choice[] = [{ name: 'Whole program', help: 'Step through the whole program, one stage at a time', steps: whole }];
  for (const op of OPS) {
    const at = ran.findIndex((one, address) => one[0].memory[address].instruction!.op === op);
    if (at >= 0) {
      all.push({
        name: opWord(op),
        help: `Step through one ${opWord(op).toLowerCase()} instruction, at address ${at}, as the program reaches it`,
        steps: ran[at],
      });
    }
  }
  cachedChoices = all;
  return all;
}

interface Snapshot { memory: Cell[]; counter: number; registers: [number, number]; held: Instruction | null }

function step(s: Snapshot, fields: Omit<Step, 'memory' | 'programCounter' | 'instructionRegister' | 'registerA'
  | 'registerB'>): Step {
  return {
    ...fields, memory: [...s.memory], programCounter: s.counter, instructionRegister: s.held,
    registerA: s.registers[0], registerB: s.registers[1],
  };
}

/** Each instruction's steps, in order, each starting with Ready: as the program reaches it. */
export function run(): Step[][] {
  const ran: Step[][] = [];
  const s: Snapshot = { memory: program(), counter: 0, registers: [0, 0], held: null };
  let control = 'Waiting for the first instruction';
  for (;;) {
    const at = s.counter;
    const instruction = s.memory[at].instruction!;
    const steps: Step[] = [];
    steps.push(step(s, {
      stage: 'READY', at, control, arithmetic: '', lit: [], address: -1, arrows: [], changed: [], changedAddress: -1,
      says: ready(at, s.registers, s.memory),
      moving: `Nothing has moved yet. Press Next to fetch the instruction at address ${at}.`,
    }));

    s.held = instruction;
    control = `Fetching the instruction at address ${at}`;
    steps.push(step(s, {
      stage: 'FETCH', at, control, arithmetic: '', lit: ['PROGRAM_COUNTER', 'MEMORY', 'INSTRUCTION_REGISTER'],
      address: at, arrows: [{ from: 'MEMORY', to: 'INSTRUCTION_REGISTER' }], changed: ['INSTRUCTION_REGISTER'],
      changedAddress: -1,
      says: `Fetch: the program counter holds ${at}, so the processor reads the instruction at address ${at} from `
        + `memory into the instruction register: “${instructionWords(instruction)}”.`,
      moving: `Moving now: the instruction at address ${at}, from memory into the instruction register.`,
    }));

    control = `Decoded: ${decoded(instruction)}`;
    steps.push(step(s, {
      stage: 'DECODE', at, control, arithmetic: '', lit: ['INSTRUCTION_REGISTER', 'CONTROL_UNIT'], address: -1,
      arrows: [{ from: 'INSTRUCTION_REGISTER', to: 'CONTROL_UNIT' }], changed: [], changedAddress: -1,
      says: `Decode: the control unit works out what the instruction asks it to do. It means: ${meaning(instruction)}`,
      moving: 'Moving now: the instruction, from the instruction register into the control unit, which decodes it.',
    }));

    const executed = execute(at, instruction, s);
    steps.push(executed);
    if (instruction.op === 'STOP') {
      ran.push(steps);
      return ran;
    }

    const from = s.counter;
    s.counter++;
    control = 'Moving the program counter on';
    steps.push(step(s, {
      stage: 'MOVE_ON', at, control, arithmetic: '', lit: ['PROGRAM_COUNTER'], address: -1, arrows: [],
      changed: ['PROGRAM_COUNTER'], changedAddress: -1,
      says: `Move on: the program counter goes up by one, from ${from} to ${s.counter}, the address of the next `
        + 'instruction. Next comes another fetch.',
      moving: `Moving on: the program counter goes from ${from} to ${s.counter}.`,
    }));
    control = 'Waiting for the next instruction';
    ran.push(steps);
  }
}

/** Carries out the instruction, changing memory and the registers, and says what happened. */
function execute(at: number, instruction: Instruction, s: Snapshot): Step {
  const register = instruction.register!;
  const index = register === 'A' ? 0 : 1;
  const address = instruction.address;
  const words = instruction.register ? registerWords(register) : '';
  switch (instruction.op) {
    case 'LOAD': {
      const number = s.memory[address].number;
      s.registers[index] = number;
      return step(s, {
        stage: 'EXECUTE', at, control: 'Carrying out: load', arithmetic: '',
        lit: ['CONTROL_UNIT', 'MEMORY', unitOf(register)], address, arrows: [{ from: 'MEMORY', to: unitOf(register) }],
        changed: [unitOf(register)], changedAddress: -1,
        says: `Execute: the processor reads ${number} from address ${address} and puts it in ${words}.`,
        moving: `Moving now: ${number}, from address ${address} into ${words}.`,
      });
    }
    case 'ADD':
    case 'SUBTRACT': {
      const adding = instruction.op === 'ADD';
      const number = s.memory[address].number;
      const was = s.registers[index];
      const answer = adding ? was + number : was - number;
      s.registers[index] = answer;
      const sum = `${was}${adding ? ' + ' : ' − '}${number} = ${answer}`;
      const says = adding
        ? `Execute: the arithmetic unit adds ${number}, from address ${address}, to the ${was} in ${words}, and puts `
          + `the answer, ${answer}, back in ${words}.`
        : `Execute: the arithmetic unit takes ${number}, from address ${address}, away from the ${was} in ${words}, `
          + `and puts the answer, ${answer}, back in ${words}.`;
      return step(s, {
        stage: 'EXECUTE', at, control: `Carrying out: ${opWord(instruction.op).toLowerCase()}`, arithmetic: sum,
        lit: ['CONTROL_UNIT', 'MEMORY', 'ARITHMETIC_UNIT', unitOf(register)], address,
        arrows: [{ from: 'MEMORY', to: 'ARITHMETIC_UNIT' }, { from: 'ARITHMETIC_UNIT', to: unitOf(register) }],
        changed: [unitOf(register)], changedAddress: -1, says,
        moving: `Moving now: ${number}, from address ${address} into the arithmetic unit, and the answer, ${answer}, `
          + `into ${words}.`,
      });
    }
    case 'STORE': {
      const number = s.registers[index];
      const was = s.memory[address].number;
      s.memory = s.memory.map((c, i) => (i === address ? cell(null, number) : c));
      return step(s, {
        stage: 'EXECUTE', at, control: 'Carrying out: store', arithmetic: '',
        lit: ['CONTROL_UNIT', unitOf(register), 'MEMORY'], address, arrows: [{ from: unitOf(register), to: 'MEMORY' }],
        changed: [], changedAddress: address,
        says: `Execute: the processor writes the ${number} in ${words} into address ${address}, in place of the `
          + `${was} there.`,
        moving: `Moving now: ${number}, from ${words} into address ${address}.`,
      });
    }
    default:
      return step(s, {
        stage: 'EXECUTE', at, control: 'Stopped', arithmetic: '', lit: ['CONTROL_UNIT'], address: -1, arrows: [],
        changed: [], changedAddress: -1,
        says: `Execute: the processor stops, and the program counter stays at ${s.counter}. The program is done: `
          + `address 12 holds ${s.memory[12].number}, which is 6 + 4, and address 13 holds ${s.memory[13].number}, `
          + 'which is 9 − 2.',
        moving: 'Nothing moves: the processor has stopped.',
      });
  }
}

/** What Ready says before the instruction at {@code at}. */
function ready(at: number, registers: [number, number], memory: Cell[]): string {
  const next = `“${instructionWords(memory[at].instruction!)}”`;
  if (at === 0) {
    return 'The processor is ready to run the program. The program counter holds 0, the address of the first '
      + `instruction, ${next}, and the instruction register is empty. Press Next to fetch it.`;
  }
  return `The program has run as far as address ${at}, so register A holds ${registers[0]} and register B holds `
    + `${registers[1]}. The program counter holds ${at}, so the next instruction is ${next}. Press Next to fetch it.`;
}

// Where the user is: the choice shown, and the step reached in each. Choosing another keeps every choice's step.

export interface Place { choice: number; steps: number[] }

export const startingPlace = (): Place => ({ choice: 0, steps: choices().map(() => 0) });
export const placeChoice = (p: Place) => choices()[p.choice];
export const placeStepIndex = (p: Place) => p.steps[p.choice];
export const placeStep = (p: Place) => placeChoice(p).steps[placeStepIndex(p)];
export const hasNext = (p: Place) => placeStepIndex(p) < placeChoice(p).steps.length - 1;
export const hasBack = (p: Place) => placeStepIndex(p) > 0;

/** Shows choice {@code index}, at the step it was left at. */
export function choose(p: Place, index: number): Place {
  if (index < 0 || index >= choices().length) {
    throw new Error(`No choice ${index}`);
  }
  return { ...p, choice: index };
}

const moveBy = (p: Place, to: number): Place => ({ ...p, steps: p.steps.map((s, i) => (i === p.choice ? to : s)) });
export const next = (p: Place) => (hasNext(p) ? moveBy(p, placeStepIndex(p) + 1) : p);
export const back = (p: Place) => (hasBack(p) ? moveBy(p, placeStepIndex(p) - 1) : p);
export const startAgain = (p: Place) => moveBy(p, 0);

// Every word the screens show, the same as the desktop's ProcessorText.

export const TEXT = {
  INTRO: 'A processor carries out a program one instruction at a time, and every instruction goes through the same '
    + 'cycle: fetch, decode, execute. Step through the whole program, or choose one instruction, and watch the parts '
    + 'at work light up.',
  CHOICES_LABEL: 'Step through',
  CHOICES_HELP: 'Each choice keeps its step, so you can move between them and come back to where you were.',
  BACK: 'Back',
  NEXT: 'Next',
  START_AGAIN: 'Start again',
  START_AGAIN_HELP: "Back to this choice's first step",
  PROCESSOR: 'Processor',
  PROGRAM_MEMORY: 'Memory, 0 to 7',
  NUMBERS_MEMORY: 'Memory, 8 to 15',
  EMPTY: 'Empty',
  NOT_IN_USE: 'Not in use',
  AGAIN: 'then again',
  BACKGROUND_TITLE: 'How a processor works',
  BACKGROUND_BUTTON: 'How it works',
  WHERE_YOU_ARE: 'Where you are',
};

/** Such as "Step 3 of 28: Decode, the instruction at address 0". */
export function stepHeading(p: Place): string {
  const s = placeStep(p);
  return `Step ${placeStepIndex(p) + 1} of ${placeChoice(p).steps.length}: ${stageTitle(s.stage)}, the instruction `
    + `at address ${s.at}`;
}

/** What a part shows: its value, in words. */
export function value(s: Step, unit: Unit): string {
  switch (unit) {
    case 'PROGRAM_COUNTER': return String(s.programCounter);
    case 'INSTRUCTION_REGISTER': return s.instructionRegister ? instructionWords(s.instructionRegister) : TEXT.EMPTY;
    case 'CONTROL_UNIT': return s.control;
    case 'REGISTER_A': return String(s.registerA);
    case 'REGISTER_B': return String(s.registerB);
    case 'ARITHMETIC_UNIT': return s.arithmetic === '' ? TEXT.NOT_IN_USE : s.arithmetic;
    case 'MEMORY': return '';
  }
}

/** What the picture shows, for a screen reader. */
export function pictureLabel(p: Place): string {
  const s = placeStep(p);
  const parts = [`${stepHeading(p)}.`];
  for (const unit of UNITS) {
    if (unit !== 'MEMORY') {
      parts.push(`${unitTitle(unit)}: ${value(s, unit)}.`);
    }
  }
  const lit = UNITS.filter((u) => lights(s, u))
    .map((u) => (u === 'MEMORY' && s.address >= 0 ? `memory at address ${s.address}` : unitTitle(u).toLowerCase()));
  if (lit.length > 0) {
    parts.push(`At work: ${lit.join(', ')}.`);
  }
  parts.push(s.moving);
  return parts.join(' ');
}

/** How it works: the sections from the desktop's background file, then where the user is. */
export function backgroundSections(p: Place, file: string = __PROCESSOR_BACKGROUND__): Section[] {
  return [...parseBackground(file), whereYouAre(p)];
}

/** The choice shown, the step reached, and what the processor holds there. */
export function whereYouAre(p: Place): Section {
  const s = placeStep(p);
  const choice = p.choice === 0 ? 'the whole program' : `one ${placeChoice(p).name.toLowerCase()} instruction`;
  const parts: BackgroundPart[] = [
    {
      kind: 'paragraph',
      text: `You're stepping through ${choice}, at step ${placeStepIndex(p) + 1} of ${placeChoice(p).steps.length}: `
        + `${stageTitle(s.stage)}, the instruction at address ${s.at}. ${s.says}`,
    },
    { kind: 'item', text: `Program counter: ${s.programCounter}` },
    { kind: 'item', text: `Instruction register: ${value(s, 'INSTRUCTION_REGISTER')}` },
    { kind: 'item', text: `Register A: ${s.registerA}, register B: ${s.registerB}` },
  ];
  return { heading: TEXT.WHERE_YOU_ARE, parts };
}
