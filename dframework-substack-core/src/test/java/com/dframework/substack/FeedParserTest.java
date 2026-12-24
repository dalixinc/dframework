package com.dframework.substack;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;

import org.junit.jupiter.api.Test;

class FeedParserTest {

    @Test
    void readsThePublicationAndItsPostsFromContentEncoded() throws Exception {
        Feed f = FeedParser.parse(SampleFeeds.bytes("sample-notes.xml"), SampleFeeds.NOTES);
        assertThat(f.name()).isEqualTo("Sample Notes");
        assertThat(f.link()).isEqualTo("https://sample-notes.substack.com");
        assertThat(f.posts()).hasSize(3);
        Post p = f.posts().get(0);
        assertThat(p.title()).isEqualTo("Gardening in Winter");
        assertThat(p.author()).isEqualTo("Ada Sample");
        assertThat(p.link()).isEqualTo("https://sample-notes.substack.com/p/gardening-in-winter");
        assertThat(p.published()).contains(Instant.parse("2026-12-22T10:00:00Z"));
        assertThat(p.subtitle()).isEqualTo("What to do when the ground is frozen");
        assertThat(p.publication()).isEqualTo("Sample Notes");
        assertThat(p.feed()).isEqualTo(SampleFeeds.NOTES);
        assertThat(p.partial()).isFalse();
        assertThat(p.text()).isEqualTo("""
                The ground is frozen, but the work goes on.

                Three jobs for December

                \u2022 Mulch the beds.
                \u2022 Clean the tools & oil them.
                \u2022 Plan next year\u2019s seeds.

                [Picture: Frost on a cabbage]

                A cabbage, frosted.

                Spring will come \u2014 it always does.""");
    }

    @Test
    void saysWhenTheFeedGivesOnlyPartOfAPost() throws Exception {
        Feed f = FeedParser.parse(SampleFeeds.bytes("sample-letters.xml"), SampleFeeds.LETTERS);
        assertThat(f.posts().get(0).partial()).isFalse();
        Post paid = f.posts().get(1);
        assertThat(paid.partial()).isTrue();
        assertThat(paid.text()).isEqualTo("The keeper climbed the stairs every evening at dusk.");
        Post locked = f.posts().get(2);
        assertThat(locked.partial()).isTrue();
        assertThat(locked.text()).isEqualTo("Only the subtitle is public");
    }

    @Test
    void refusesAWebPageAndSaysWhy() {
        assertThatThrownBy(() -> FeedParser.parse(SampleFeeds.bytes("not-a-feed.html"), SampleFeeds.PAGE))
                .isInstanceOf(FeedProblem.class)
                .hasMessage("https://a-web-page.example/feed answered with a web page, not a feed. "
                        + "Check the publication's address.");
        assertThatThrownBy(() -> FeedParser.parse("{\"not\":\"xml\"}".getBytes(), SampleFeeds.PAGE))
                .hasMessageContaining("didn't answer with an RSS feed");
        assertThatThrownBy(() -> FeedParser.parse("<feed xmlns=\"http://www.w3.org/2005/Atom\"/>".getBytes(),
                SampleFeeds.PAGE)).hasMessageContaining("didn't answer with an RSS feed");
    }

    @Test
    void takesNoDocumentTypeSoNoEntityIsFetched() {
        assertThatThrownBy(() -> FeedParser.parse(SampleFeeds.bytes("with-doctype.xml"), SampleFeeds.PAGE))
                .isInstanceOf(FeedProblem.class).hasMessageContaining("didn't answer with an RSS feed");
    }
}
