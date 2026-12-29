package com.dframework.dpaint;

import static org.assertj.core.api.Assertions.assertThat;

import com.dframework.kb.Article;
import com.dframework.kb.Block;
import com.dframework.kb.DeckHelp;
import com.dframework.kb.Inline;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** The online help covers everything, and its links to the User Guide's chapter work. */
class HelpTest {

    private static Stream<Inline> words(Block block) {
        return block instanceof Block.Paragraph paragraph ? paragraph.text().stream() : Stream.empty();
    }

    private static List<String> headings(Article article) {
        return article.contents().stream().map(Block.Heading::plainText).toList();
    }

    @Test
    void coversEveryToolAndTheRest() {
        List<String> headings = headings(Help.DECK.topics());
        assertThat(headings).containsAll(Arrays.stream(Tool.values()).map(Tool::label).toList());
        assertThat(headings).contains("Gradient", "Opening and saving", "Undo and redo", "Scale", "Zoom", "Copy, cut and paste",
                "Rotate and flip", "Layers", "Animated GIFs", "Effects", "Filters", "Blur and pixelate", "Sepia", "Drop shadow",
                "Outlined text");
        assertThat(headings).doesNotHaveDuplicates();
    }

    @Test
    void everyTopicLinksToAHeadingInTheGuide() {
        Article guide = Help.DECK.guide();
        List<Inline.Link> links = Help.DECK.topics().blocks().stream().flatMap(HelpTest::words)
                .filter(Inline.Link.class::isInstance).map(Inline.Link.class::cast).toList();
        long topics = Help.DECK.topics().contents().stream().filter(heading -> heading.level() == 3).count();
        assertThat(links).hasSize((int) topics).allSatisfy(link -> {
            assertThat(link.target()).startsWith(DeckHelp.GUIDE_LINK);
            assertThat(guide.heading(link.target().substring(DeckHelp.GUIDE_LINK.length()))).as(link.target()).isPresent();
        });
    }

    @Test
    void theGuideIsTheWholeChapterAndNoMore() {
        Article guide = Help.DECK.guide();
        assertThat(headings(guide).getFirst()).endsWith(". DPaint");
        assertThat(headings(guide)).contains("Opening and saving pictures", "What DPaint doesn't do yet");
        assertThat(guide.contents().stream().filter(heading -> heading.level() == 2)).hasSize(1);
        String all = guide.blocks().toString() + Help.DECK.topics().blocks();
        assertThat(all).contains("Ctrl+Shift+S").doesNotContain("kbd>", "<http");
    }
}
