package com.dframework.processor;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.dframework.processor.Processor.Stage;
import com.dframework.processor.Processor.Step;
import com.dframework.processor.Processor.Unit;

/** The processor running its program, stage by stage. */
class ProcessorTest {

    private final List<Processor.Choice> choices = Processor.choices();

    @Test
    void offersTheWholeProgramAndEachKindOfInstruction() {
        assertThat(choices).extracting(Processor.Choice::name)
                .containsExactly("Whole program", "Load", "Add", "Subtract", "Store", "Stop");
    }

    @Test
    void theProgramAddsAndSubtractsThenStops() {
        List<Step> steps = choices.get(0).steps();
        // Ready, then fetch, decode, execute and move on for six instructions, then fetch, decode and execute stop.
        assertThat(steps).hasSize(1 + 6 * 4 + 3);
        Step last = steps.get(steps.size() - 1);
        assertThat(last.stage()).isEqualTo(Stage.EXECUTE);
        assertThat(last.instructionRegister().op()).isEqualTo(Processor.Op.STOP);
        assertThat(last.registerA()).isEqualTo(10);
        assertThat(last.registerB()).isEqualTo(7);
        assertThat(last.memory().get(12).number()).isEqualTo(10);
        assertThat(last.memory().get(13).number()).isEqualTo(7);
        assertThat(last.programCounter()).isEqualTo(6);
        assertThat(last.says()).contains("The program is done", "address 12 holds 10", "address 13 holds 7");
        // The program itself is never changed.
        for (int at = 0; at <= 6; at++) {
            assertThat(last.memory().get(at)).isEqualTo(Processor.program().get(at));
        }
    }

    @Test
    void everyInstructionGoesThroughTheSameCycle() {
        List<Step> steps = choices.get(0).steps();
        assertThat(steps.get(0).stage()).isEqualTo(Stage.READY);
        for (int i = 1; i < steps.size(); i++) {
            Stage expected = new Stage[] {Stage.FETCH, Stage.DECODE, Stage.EXECUTE, Stage.MOVE_ON}[(i - 1) % 4];
            assertThat(steps.get(i).stage()).as("step " + (i + 1)).isEqualTo(expected);
        }
    }

    @Test
    void fetchReadsTheInstructionAtTheProgramCounterIntoTheInstructionRegister() {
        Step ready = choices.get(0).step(0);
        assertThat(ready.instructionRegister()).isNull();
        assertThat(ready.programCounter()).isZero();
        Step fetch = choices.get(0).step(1);
        assertThat(fetch.instructionRegister()).isEqualTo(Processor.program().get(0).instruction());
        assertThat(fetch.lit()).containsExactlyInAnyOrder(Unit.PROGRAM_COUNTER, Unit.MEMORY, Unit.INSTRUCTION_REGISTER);
        assertThat(fetch.address()).isZero();
        assertThat(fetch.arrows()).containsExactly(new Processor.Arrow(Unit.MEMORY, Unit.INSTRUCTION_REGISTER));
        assertThat(fetch.says()).isEqualTo("Fetch: the program counter holds 0, so the processor reads the instruction "
                + "at address 0 from memory into the instruction register: “Load address 8 into register A”.");
    }

    @Test
    void decodeWorksOutWhatTheInstructionAsks() {
        Step decode = choices.get(0).step(2);
        assertThat(decode.lit()).containsExactlyInAnyOrder(Unit.INSTRUCTION_REGISTER, Unit.CONTROL_UNIT);
        assertThat(decode.control()).isEqualTo("Decoded: load, with register A and address 8");
        assertThat(decode.says()).endsWith("It means: copy the number at address 8 into register A.");
    }

    @Test
    void executeLoadsAddsStoresAndSubtracts() {
        Step load = choices.get(1).step(3);
        assertThat(load.registerA()).isEqualTo(6);
        assertThat(load.changed()).containsExactly(Unit.REGISTER_A);
        assertThat(load.arrows()).containsExactly(new Processor.Arrow(Unit.MEMORY, Unit.REGISTER_A));

        Step add = choices.get(2).step(3);
        assertThat(add.registerA()).isEqualTo(10);
        assertThat(add.arithmetic()).isEqualTo("6 + 4 = 10");
        assertThat(add.lit()).contains(Unit.ARITHMETIC_UNIT, Unit.REGISTER_A, Unit.MEMORY);
        assertThat(add.address()).isEqualTo(9);

        Step subtract = choices.get(3).step(3);
        assertThat(subtract.registerB()).isEqualTo(7);
        assertThat(subtract.arithmetic()).isEqualTo("9 − 2 = 7");

        Step store = choices.get(4).step(3);
        assertThat(store.memory().get(12).number()).isEqualTo(10);
        assertThat(store.changedAddress()).isEqualTo(12);
        assertThat(store.arrows()).containsExactly(new Processor.Arrow(Unit.REGISTER_A, Unit.MEMORY));
        assertThat(store.says()).isEqualTo("Execute: the processor writes the 10 in register A into address 12, "
                + "in place of the 0 there.");
    }

    @Test
    void theProgramCounterMovesOnUnlessTheInstructionWasStop() {
        Step moveOn = choices.get(0).step(4);
        assertThat(moveOn.stage()).isEqualTo(Stage.MOVE_ON);
        assertThat(moveOn.programCounter()).isEqualTo(1);
        assertThat(moveOn.changed()).containsExactly(Unit.PROGRAM_COUNTER);

        List<Step> stop = choices.get(5).steps();
        assertThat(stop).extracting(Step::stage)
                .containsExactly(Stage.READY, Stage.FETCH, Stage.DECODE, Stage.EXECUTE);
        assertThat(stop.get(3).programCounter()).isEqualTo(6);
    }

    @Test
    void oneInstructionStartsWhereTheProgramReachesIt() {
        Step ready = choices.get(2).step(0);
        assertThat(ready.stage()).isEqualTo(Stage.READY);
        assertThat(ready.at()).isEqualTo(1);
        assertThat(ready.programCounter()).isEqualTo(1);
        assertThat(ready.registerA()).isEqualTo(6);
        assertThat(ready.says()).isEqualTo("The program has run as far as address 1, so register A holds 6 and "
                + "register B holds 0. The program counter holds 1, so the next instruction is “Add address 9 to "
                + "register A”. Press Next to fetch it.");
        assertThat(choices.get(2).steps()).hasSize(5);
    }
}
