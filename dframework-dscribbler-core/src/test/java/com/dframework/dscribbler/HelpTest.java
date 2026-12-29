package com.dframework.dscribbler;

import static org.assertj.core.api.Assertions.assertThat;

import com.dframework.kb.Block;
import org.junit.jupiter.api.Test;

/** The online help covers what a person can do, and its links go to headings in the User Guide's chapter. */
class HelpTest {

    @Test
    void everyLinkGoesSomewhere() {
        assertThat(Help.DECK.title()).isEqualTo("DScribbler Help");
        assertThat(Help.DECK.problems()).isEmpty();
    }

    @Test
    void coversWhatAPersonCanDo() {
        assertThat(Help.DECK.topics().contents()).extracting(Block.Heading::plainText).doesNotHaveDuplicates()
                .contains("Notebooks, sections and pages", "Writing", "Pasting a picture", "Searching", "Saving as you type",
                        "The File menu", "Where your notes are", "Close one before you open another");
    }
}
