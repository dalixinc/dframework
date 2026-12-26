package com.dframework.processor;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

import com.dframework.relativity.RelativityBackground.Part;
import com.dframework.relativity.RelativityBackground.Section;

/** The words the screens show, and How it works. */
class ProcessorTextTest {

    @Test
    void headsEachStepWithItsStageAndInstruction() {
        ProcessorPlace place = new ProcessorPlace();
        assertThat(ProcessorText.stepHeading(place)).isEqualTo("Step 1 of 28: Ready, the instruction at address 0");
        place.next();
        place.next();
        assertThat(ProcessorText.stepHeading(place)).isEqualTo("Step 3 of 28: Decode, the instruction at address 0");
    }

    @Test
    void saysWhatThePictureShowsForAScreenReader() {
        ProcessorPlace place = new ProcessorPlace();
        place.choose(2);
        place.next();
        place.next();
        place.next();
        assertThat(ProcessorText.pictureLabel(place)).contains("Step 4 of 5: Execute", "Register A: 10.",
                "Arithmetic unit: 6 + 4 = 10.", "At work: memory at address 9,", "Moving now: 4, from address 9");
    }

    @Test
    void showsAnEmptyInstructionRegisterAndAnIdleArithmeticUnitInWords() {
        Processor.Step ready = Processor.choices().get(0).step(0);
        assertThat(ProcessorText.value(ready, Processor.Unit.INSTRUCTION_REGISTER)).isEqualTo("Empty");
        assertThat(ProcessorText.value(ready, Processor.Unit.ARITHMETIC_UNIT)).isEqualTo("Not in use");
    }

    @Test
    void neverUsesALetterAloneForAPart() {
        Pattern letter = Pattern.compile("(^|[^a-z])(PC|IR|ALU|CU)([^a-z]|$)");
        for (Processor.Choice choice : Processor.choices()) {
            for (Processor.Step step : choice.steps()) {
                for (String words : List.of(step.says(), step.moving(), step.control())) {
                    assertThat(letter.matcher(words).find()).as(words).isFalse();
                }
            }
        }
    }

    @Test
    void howItWorksExplainsTheCycleTheProgramCounterAndRegisters() {
        List<Section> sections = ProcessorBackground.sections(new ProcessorPlace());
        assertThat(sections).extracting(Section::heading).containsExactly("Fetch, decode, execute",
                "The program counter", "Registers", "Memory holds the program and the numbers",
                "Very fast, over and over", "What the tutorial leaves out", "Where you are");
        String all = String.join(" ", sections.stream().flatMap(s -> s.parts().stream()).map(Part::text).toList());
        assertThat(all).contains("holds the address of the next instruction", "millions or billions of times a second",
                "A register is a tiny, very fast store inside the processor");
    }

    @Test
    void whereYouAreFollowsThePlace() {
        ProcessorPlace place = new ProcessorPlace();
        place.choose(4);
        place.next();
        Section where = ProcessorBackground.whereYouAre(place);
        assertThat(where.parts().get(0).text()).startsWith("You're stepping through one store instruction, at step 2 "
                + "of 5: Fetch, the instruction at address 2.");
        assertThat(where.parts()).extracting(Part::text).contains("Program counter: 2",
                "Instruction register: Store register A in address 12", "Register A: 10, register B: 0");
    }

    @Test
    void isListedUnderTutorialsAfterGeneralRelativity() {
        assertThat(ProcessorInfo.CATEGORY).isEqualTo("Tutorials");
        assertThat(ProcessorInfo.ORDER).isEqualTo(5);
        assertThat(ProcessorInfo.iconUrl()).isNotNull();
    }
}
