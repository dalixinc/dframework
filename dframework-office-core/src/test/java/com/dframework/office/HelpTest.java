package com.dframework.office;

import static org.assertj.core.api.Assertions.assertThat;

import com.dframework.kb.Article;
import com.dframework.kb.Block;
import com.dframework.kb.DeckHelp;
import com.dframework.kb.Inline;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** The online help covers DVerba, and its links to the User Guide's chapter work. */
class HelpTest {

    private static List<String> headings(Article article) {
        return article.contents().stream().map(Block.Heading::plainText).toList();
    }

    @Test
    void everyTopicLinksToAHeadingInTheGuide() {
        Article guide = Help.DECK.guide();
        List<Inline.Link> links = Help.DECK.topics().blocks().stream()
                .flatMap(block -> block instanceof Block.Paragraph paragraph ? paragraph.text().stream() : Stream.empty())
                .filter(Inline.Link.class::isInstance).map(Inline.Link.class::cast).toList();
        long topics = Help.DECK.topics().contents().stream().filter(heading -> heading.level() == 3).count();
        assertThat(links).hasSize((int) topics).allSatisfy(link -> {
            assertThat(link.target()).startsWith(DeckHelp.GUIDE_LINK);
            assertThat(guide.heading(link.target().substring(DeckHelp.GUIDE_LINK.length()))).as(link.target()).isPresent();
        });
        assertThat(headings(Help.DECK.topics())).doesNotHaveDuplicates();
    }

    @Test
    void theGuideIsTheWholeChapterAndNoMore() {
        Article guide = Help.DECK.guide();
        assertThat(headings(guide).getFirst()).endsWith(". Office");
        assertThat(headings(guide)).contains("DVerba", "A login for Office", "Exporting Office");
        assertThat(guide.contents().stream().filter(heading -> heading.level() == 2)).hasSize(1);
        assertThat(guide.blocks().toString() + Help.DECK.topics().blocks()).contains("Ctrl+").doesNotContain("kbd>", "<http");
    }
}
