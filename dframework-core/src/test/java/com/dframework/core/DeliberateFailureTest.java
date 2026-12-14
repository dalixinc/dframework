package com.dframework.core;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Fails on purpose, to show that a failing test turns the checks on GitHub red. The next commit removes it. */
class DeliberateFailureTest {

    @Test
    void failsOnPurpose() {
        assertThat("red").isEqualTo("green");
    }
}
