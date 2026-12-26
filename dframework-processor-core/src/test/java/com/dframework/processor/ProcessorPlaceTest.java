package com.dframework.processor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

/** Where the user is, in each choice. */
class ProcessorPlaceTest {

    @Test
    void stepsForwardAndBackWithinAChoice() {
        ProcessorPlace place = new ProcessorPlace();
        assertThat(place.hasBack()).isFalse();
        place.back();
        assertThat(place.stepIndex()).isZero();
        place.next();
        place.next();
        assertThat(place.step().stage()).isEqualTo(Processor.Stage.DECODE);
        place.back();
        assertThat(place.stepIndex()).isEqualTo(1);
        place.startAgain();
        assertThat(place.stepIndex()).isZero();
    }

    @Test
    void stopsAtTheLastStep() {
        ProcessorPlace place = new ProcessorPlace();
        place.choose(5);
        for (int i = 0; i < 10; i++) {
            place.next();
        }
        assertThat(place.stepIndex()).isEqualTo(3);
        assertThat(place.hasNext()).isFalse();
    }

    @Test
    void eachChoiceKeepsItsStep() {
        ProcessorPlace place = new ProcessorPlace();
        place.next();
        place.next();
        place.choose(2);
        assertThat(place.stepIndex()).isZero();
        place.next();
        place.choose(0);
        assertThat(place.stepIndex()).isEqualTo(2);
        place.choose(2);
        assertThat(place.stepIndex()).isEqualTo(1);
        assertThatThrownBy(() -> place.choose(6)).isInstanceOf(IllegalArgumentException.class);
    }
}
