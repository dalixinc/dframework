package com.dframework.core.field;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PasteCleanersTest {

    @Test
    void keepsTheFirstNonBlankLineAndCell() {
        assertThat(PasteCleaners.firstValue("a1fa325\n")).isEqualTo("a1fa325");
        assertThat(PasteCleaners.firstValue("\r\n  main  \r\nmore")).isEqualTo("main");
        assertThat(PasteCleaners.firstValue("\ta1fa325\tMerge branch")).isEqualTo("a1fa325");
        assertThat(PasteCleaners.firstValue("\n \t \n")).isEmpty();
    }

    @Test
    void leavesPlainTextAlone() {
        assertThat(PasteCleaners.firstValue(" spaces kept ")).isEqualTo(" spaces kept ");
        assertThat(PasteCleaners.firstValue(null)).isNull();
    }
}
