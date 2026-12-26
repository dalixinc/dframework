package com.dframework.processor;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * A small processor and the short program it runs, worked through one stage at a time: fetch, decode, execute, and
 * then the program counter moving on. Every stage is a {@link Step}: what every part holds after it, which parts
 * were at work, what moved, and what happened, in words.
 *
 * <p>Memory has 16 addresses. The program is at 0 to 6, and the numbers it works on are at 8 to 15. It adds 6 and 4
 * in register A and stores the answer, then takes 2 away from 9 in register B and stores that, then stops.
 */
public final class Processor {

    /** How many addresses memory has. */
    public static final int MEMORY_SIZE = 16;

    /** The first address of the numbers; the program is below it. */
    public static final int NUMBERS_FROM = 8;

    /** What an instruction asks the processor to do. */
    public enum Op {
        LOAD("Load"), ADD("Add"), SUBTRACT("Subtract"), STORE("Store"), STOP("Stop");

        private final String word;

        Op(String word) {
            this.word = word;
        }

        /** Its name in words: Load, Add, Subtract, Store or Stop. */
        public String word() {
            return word;
        }
    }

    /** The registers, which hold the numbers the processor is working on. */
    public enum Register {
        A("register A"), B("register B");

        private final String words;

        Register(String words) {
            this.words = words;
        }

        /** "register A". */
        public String words() {
            return words;
        }
    }

    /** One instruction: what to do, with which register and which address. Stop has neither. */
    public record Instruction(Op op, Register register, int address) {

        public static Instruction load(int address, Register register) {
            return new Instruction(Op.LOAD, register, address);
        }

        public static Instruction add(int address, Register register) {
            return new Instruction(Op.ADD, register, address);
        }

        public static Instruction subtract(int address, Register register) {
            return new Instruction(Op.SUBTRACT, register, address);
        }

        public static Instruction store(Register register, int address) {
            return new Instruction(Op.STORE, register, address);
        }

        public static Instruction stop() {
            return new Instruction(Op.STOP, null, -1);
        }

        /** The instruction in plain words, as memory holds it: "Add address 9 to register A". */
        public String words() {
            return switch (op) {
                case LOAD -> "Load address " + address + " into " + register.words();
                case ADD -> "Add address " + address + " to " + register.words();
                case SUBTRACT -> "Subtract address " + address + " from " + register.words();
                case STORE -> "Store " + register.words() + " in address " + address;
                case STOP -> "Stop";
            };
        }

        /** What the control unit makes of it, in pieces: "add, with register A and address 9". */
        public String decoded() {
            return op == Op.STOP ? "stop" : op.word().toLowerCase(java.util.Locale.ROOT) + ", with "
                    + register.words() + " and address " + address;
        }

        /** What it means, in a sentence. */
        public String meaning() {
            return switch (op) {
                case LOAD -> "copy the number at address " + address + " into " + register.words() + ".";
                case ADD -> "add the number at address " + address + " to the number in " + register.words()
                        + ", using the arithmetic unit.";
                case SUBTRACT -> "take the number at address " + address + " away from the number in "
                        + register.words() + ", using the arithmetic unit.";
                case STORE -> "copy the number in " + register.words() + " into memory, at address " + address + ".";
                case STOP -> "stop, because the program is finished.";
            };
        }
    }

    /** What one address in memory holds: an instruction, or a number. */
    public record Cell(Instruction instruction, int number) {

        public static Cell of(Instruction instruction) {
            return new Cell(instruction, 0);
        }

        public static Cell of(int number) {
            return new Cell(null, number);
        }

        public boolean isInstruction() {
            return instruction != null;
        }

        /** What it holds, in words: the instruction, or the number. */
        public String words() {
            return instruction != null ? instruction.words() : Integer.toString(number);
        }
    }

    /** The stages of the cycle, with Ready before the first. */
    public enum Stage {
        READY("Ready"), FETCH("Fetch"), DECODE("Decode"), EXECUTE("Execute"), MOVE_ON("Move on");

        private final String title;

        Stage(String title) {
            this.title = title;
        }

        public String title() {
            return title;
        }
    }

    /** The parts of the processor, and memory. */
    public enum Unit {
        MEMORY("Memory"),
        PROGRAM_COUNTER("Program counter"),
        INSTRUCTION_REGISTER("Instruction register"),
        CONTROL_UNIT("Control unit"),
        REGISTER_A("Register A"),
        REGISTER_B("Register B"),
        ARITHMETIC_UNIT("Arithmetic unit");

        private final String title;

        Unit(String title) {
            this.title = title;
        }

        public String title() {
            return title;
        }

        static Unit of(Register register) {
            return register == Register.A ? REGISTER_A : REGISTER_B;
        }
    }

    /** Something moving from one part to another, drawn as an arrow. Memory's end is the step's address. */
    public record Arrow(Unit from, Unit to) {
    }

    /**
     * One stage, and everything after it.
     *
     * @param stage the stage
     * @param at the address of the instruction this stage belongs to
     * @param memory what each address holds
     * @param programCounter the program counter
     * @param instructionRegister the instruction register, or null while it's empty
     * @param registerA register A
     * @param registerB register B
     * @param control what the control unit is doing, in words
     * @param arithmetic the arithmetic unit's sum, or an empty string when it isn't in use
     * @param lit the parts at work
     * @param address the address in memory at work, or -1 when memory isn't
     * @param arrows what moved
     * @param changed the parts whose value this stage changed
     * @param changedAddress the address whose number this stage changed, or -1
     * @param says what happened, in a sentence or two
     * @param moving the line under the picture, about what moved
     */
    public record Step(Stage stage, int at, List<Cell> memory, int programCounter, Instruction instructionRegister,
            int registerA, int registerB, String control, String arithmetic, Set<Unit> lit, int address,
            List<Arrow> arrows, Set<Unit> changed, int changedAddress, String says, String moving) {

        public Step {
            memory = List.copyOf(memory);
            lit = lit.isEmpty() ? Set.of() : Set.copyOf(lit);
            arrows = List.copyOf(arrows);
            changed = changed.isEmpty() ? Set.of() : Set.copyOf(changed);
        }

        public boolean lights(Unit unit) {
            return lit.contains(unit);
        }

        public int register(Register register) {
            return register == Register.A ? registerA : registerB;
        }
    }

    /** Something to step through: the whole program, or one instruction. */
    public record Choice(String name, String help, List<Step> steps) {

        public Choice {
            steps = List.copyOf(steps);
        }

        public Step step(int index) {
            return steps.get(index);
        }
    }

    private Processor() {
    }

    /** Memory before the program runs. */
    public static List<Cell> program() {
        List<Cell> memory = new ArrayList<>(List.of(
                Cell.of(Instruction.load(8, Register.A)),
                Cell.of(Instruction.add(9, Register.A)),
                Cell.of(Instruction.store(Register.A, 12)),
                Cell.of(Instruction.load(10, Register.B)),
                Cell.of(Instruction.subtract(11, Register.B)),
                Cell.of(Instruction.store(Register.B, 13)),
                Cell.of(Instruction.stop()),
                Cell.of(0),
                Cell.of(6), Cell.of(4), Cell.of(9), Cell.of(2)));
        while (memory.size() < MEMORY_SIZE) {
            memory.add(Cell.of(0));
        }
        return List.copyOf(memory);
    }

    /** The whole program, then one choice for each kind of instruction, at its first place in the program. */
    public static List<Choice> choices() {
        List<List<Step>> run = run();
        List<Choice> choices = new ArrayList<>();
        List<Step> whole = new ArrayList<>();
        for (List<Step> one : run) {
            whole.addAll(whole.isEmpty() ? one : one.subList(1, one.size()));
        }
        choices.add(new Choice("Whole program", "Step through the whole program, one stage at a time", whole));
        for (Op op : Op.values()) {
            for (int at = 0; at < run.size(); at++) {
                Instruction instruction = run.get(at).get(0).memory().get(at).instruction();
                if (instruction.op() == op) {
                    choices.add(new Choice(op.word(), "Step through one " + op.word().toLowerCase(java.util.Locale.ROOT)
                            + " instruction, at address " + at + ", as the program reaches it", run.get(at)));
                    break;
                }
            }
        }
        return List.copyOf(choices);
    }

    /** Each instruction's steps, in order, each starting with Ready: as the program reaches it. */
    static List<List<Step>> run() {
        List<List<Step>> run = new ArrayList<>();
        List<Cell> memory = new ArrayList<>(program());
        int counter = 0;
        int[] registers = {0, 0};
        Instruction held = null;
        String control = "Waiting for the first instruction";
        while (true) {
            int at = counter;
            Instruction instruction = memory.get(at).instruction();
            List<Step> steps = new ArrayList<>();
            steps.add(new Step(Stage.READY, at, memory, counter, held, registers[0], registers[1], control, "",
                    Set.of(), -1, List.of(), Set.of(), -1, ready(at, registers, memory),
                    "Nothing has moved yet. Press Next to fetch the instruction at address " + at + "."));

            held = instruction;
            control = "Fetching the instruction at address " + at;
            steps.add(new Step(Stage.FETCH, at, memory, counter, held, registers[0], registers[1], control, "",
                    EnumSet.of(Unit.PROGRAM_COUNTER, Unit.MEMORY, Unit.INSTRUCTION_REGISTER), at,
                    List.of(new Arrow(Unit.MEMORY, Unit.INSTRUCTION_REGISTER)), EnumSet.of(Unit.INSTRUCTION_REGISTER),
                    -1, "Fetch: the program counter holds " + at + ", so the processor reads the instruction at address "
                            + at + " from memory into the instruction register: “" + instruction.words() + "”.",
                    "Moving now: the instruction at address " + at + ", from memory into the instruction register."));

            control = "Decoded: " + instruction.decoded();
            steps.add(new Step(Stage.DECODE, at, memory, counter, held, registers[0], registers[1], control, "",
                    EnumSet.of(Unit.INSTRUCTION_REGISTER, Unit.CONTROL_UNIT), -1,
                    List.of(new Arrow(Unit.INSTRUCTION_REGISTER, Unit.CONTROL_UNIT)), Set.of(), -1,
                    "Decode: the control unit works out what the instruction asks it to do. It means: "
                            + instruction.meaning(),
                    "Moving now: the instruction, from the instruction register into the control unit, which decodes it."));

            steps.add(execute(at, instruction, memory, counter, registers));
            control = steps.get(steps.size() - 1).control();
            if (instruction.op() == Op.STOP) {
                run.add(List.copyOf(steps));
                return List.copyOf(run);
            }

            int from = counter;
            counter++;
            control = "Moving the program counter on";
            steps.add(new Step(Stage.MOVE_ON, at, memory, counter, held, registers[0], registers[1], control, "",
                    EnumSet.of(Unit.PROGRAM_COUNTER), -1, List.of(), EnumSet.of(Unit.PROGRAM_COUNTER), -1,
                    "Move on: the program counter goes up by one, from " + from + " to " + counter
                            + ", the address of the next instruction. Next comes another fetch.",
                    "Moving on: the program counter goes from " + from + " to " + counter + "."));
            control = "Waiting for the next instruction";
            run.add(List.copyOf(steps));
        }
    }

    /** Carries out {@code instruction}, changing {@code memory} and {@code registers}, and says what happened. */
    private static Step execute(int at, Instruction instruction, List<Cell> memory, int counter, int[] registers) {
        Register register = instruction.register();
        int address = instruction.address();
        switch (instruction.op()) {
            case LOAD -> {
                int number = memory.get(address).number();
                registers[register.ordinal()] = number;
                return new Step(Stage.EXECUTE, at, memory, counter, instruction, registers[0], registers[1],
                        "Carrying out: load", "", EnumSet.of(Unit.CONTROL_UNIT, Unit.MEMORY, Unit.of(register)),
                        address, List.of(new Arrow(Unit.MEMORY, Unit.of(register))), EnumSet.of(Unit.of(register)), -1,
                        "Execute: the processor reads " + number + " from address " + address + " and puts it in "
                                + register.words() + ".",
                        "Moving now: " + number + ", from address " + address + " into " + register.words() + ".");
            }
            case ADD, SUBTRACT -> {
                boolean adding = instruction.op() == Op.ADD;
                int number = memory.get(address).number();
                int was = registers[register.ordinal()];
                int answer = adding ? was + number : was - number;
                registers[register.ordinal()] = answer;
                String sum = was + (adding ? " + " : " − ") + number + " = " + answer;
                String says = adding
                        ? "Execute: the arithmetic unit adds " + number + ", from address " + address + ", to the " + was
                                + " in " + register.words() + ", and puts the answer, " + answer + ", back in "
                                + register.words() + "."
                        : "Execute: the arithmetic unit takes " + number + ", from address " + address + ", away from the "
                                + was + " in " + register.words() + ", and puts the answer, " + answer + ", back in "
                                + register.words() + ".";
                return new Step(Stage.EXECUTE, at, memory, counter, instruction, registers[0], registers[1],
                        "Carrying out: " + instruction.op().word().toLowerCase(java.util.Locale.ROOT), sum,
                        EnumSet.of(Unit.CONTROL_UNIT, Unit.MEMORY, Unit.ARITHMETIC_UNIT, Unit.of(register)), address,
                        List.of(new Arrow(Unit.MEMORY, Unit.ARITHMETIC_UNIT), new Arrow(Unit.ARITHMETIC_UNIT,
                                Unit.of(register))), EnumSet.of(Unit.of(register)), -1, says,
                        "Moving now: " + number + ", from address " + address + " into the arithmetic unit, and the answer, "
                                + answer + ", into " + register.words() + ".");
            }
            case STORE -> {
                int number = registers[register.ordinal()];
                int was = memory.get(address).number();
                memory.set(address, Cell.of(number));
                return new Step(Stage.EXECUTE, at, memory, counter, instruction, registers[0], registers[1],
                        "Carrying out: store", "", EnumSet.of(Unit.CONTROL_UNIT, Unit.of(register), Unit.MEMORY),
                        address, List.of(new Arrow(Unit.of(register), Unit.MEMORY)), Set.of(), address,
                        "Execute: the processor writes the " + number + " in " + register.words() + " into address "
                                + address + ", in place of the " + was + " there.",
                        "Moving now: " + number + ", from " + register.words() + " into address " + address + ".");
            }
            default -> {
                return new Step(Stage.EXECUTE, at, memory, counter, instruction, registers[0], registers[1], "Stopped",
                        "", EnumSet.of(Unit.CONTROL_UNIT), -1, List.of(), Set.of(), -1,
                        "Execute: the processor stops, and the program counter stays at " + counter
                                + ". The program is done: address 12 holds " + memory.get(12).number()
                                + ", which is 6 + 4, and address 13 holds " + memory.get(13).number() + ", which is 9 − 2.",
                        "Nothing moves: the processor has stopped.");
            }
        }
    }

    /** What Ready says before the instruction at {@code at}. */
    private static String ready(int at, int[] registers, List<Cell> memory) {
        String next = "“" + memory.get(at).instruction().words() + "”";
        if (at == 0) {
            return "The processor is ready to run the program. The program counter holds 0, the address of the first "
                    + "instruction, " + next + ", and the instruction register is empty. Press Next to fetch it.";
        }
        return "The program has run as far as address " + at + ", so register A holds " + registers[0]
                + " and register B holds " + registers[1] + ". The program counter holds " + at
                + ", so the next instruction is " + next + ". Press Next to fetch it.";
    }
}
