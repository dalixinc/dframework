package com.dframework.spring;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Moving through the tour: each part keeps its step. */
class SpringPlaceTest {

    @Test
    void startsAtTheFirstStepOfSpring() {
        SpringPlace place = new SpringPlace();
        assertThat(place.part().id()).isEqualTo("spring");
        assertThat(place.stepIndex()).isZero();
        assertThat(place.hasBack()).isFalse();
        assertThat(place.hasNext()).isTrue();
    }

    @Test
    void eachPartKeepsItsStep() {
        SpringPlace place = new SpringPlace();
        place.next();
        place.next();
        place.next();
        place.choose(2);
        assertThat(place.stepIndex()).isZero();
        place.next();
        place.choose(0);
        assertThat(place.stepIndex()).isEqualTo(3);
        assertThat(place.step().title()).isEqualTo("A request arrives");
        place.choose(2);
        assertThat(place.stepIndex()).isEqualTo(1);
    }

    @Test
    void stopsAtEitherEndAndStartsAgain() {
        SpringPlace place = new SpringPlace();
        place.choose(3);
        place.back();
        assertThat(place.stepIndex()).isZero();
        for (int i = 0; i < 20; i++) {
            place.next();
        }
        assertThat(place.stepIndex()).isEqualTo(7);
        assertThat(place.hasNext()).isFalse();
        place.startAgain();
        assertThat(place.stepIndex()).isZero();
    }
}
