package com.dframework.dvisualiser;

import static org.assertj.core.api.Assertions.assertThat;

import com.dframework.kb.Block;
import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/** The online help covers what a person can do, its examples work, and its links go to headings in the chapter. */
class HelpTest {

    @Test
    void everyLinkGoesSomewhere() {
        assertThat(Help.DECK.title()).isEqualTo("DVisualiser Help");
        assertThat(Help.DECK.problems()).isEmpty();
    }

    @Test
    void coversWhatAPersonCanDo() {
        assertThat(Help.DECK.topics().contents()).extracting(Block.Heading::plainText).doesNotHaveDuplicates()
                .contains("Typing an equation", "Letters and their values", "The ranges of x and y", "Colours",
                        "Saving and opening equations", "What it shows", "How many sine waves");
    }

    @Test
    void theExamplesWork() {
        List<String> examples = Pattern.compile("code=(y = [^\\]]+)\\]").matcher(Help.DECK.topics().blocks().toString()).results()
                .map(MatchResult::group).map(found -> found.substring(5, found.length() - 1)).distinct().toList();
        assertThat(examples).hasSizeGreaterThan(6).contains("y = sin(x)", "y = 1/(2x)");
        assertThat(examples).allSatisfy(example -> {
            Sheet sheet = new Sheet();
            Sheet.Line line = sheet.add(example);
            assertThat(sheet.graph()).isNotNull();
            assertThat(line.problem()).as(example).isEmpty();
        });
    }
}
