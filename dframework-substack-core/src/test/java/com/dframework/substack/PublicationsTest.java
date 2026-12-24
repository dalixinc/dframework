package com.dframework.substack;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.URI;
import java.util.UUID;
import java.util.prefs.Preferences;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** The list, the filters and what's remembered, on saved sample feeds. No internet needed. */
class PublicationsTest {

    private final SampleFeeds web = new SampleFeeds();
    private final Preferences node = Preferences.userRoot().node("com/dframework/test/substack-" + UUID.randomUUID());

    @AfterEach
    void forget() throws Exception {
        node.removeNode();
    }

    private Publications both() throws Exception {
        Publications p = new Publications();
        p.add(web.read(p.toAdd("sample-notes.substack.com")));
        p.add(web.read(p.toAdd("https://www.sample-letters.example")));
        return p;
    }

    private static java.util.List<String> titles(Publications p) {
        return p.posts().stream().map(Post::title).toList();
    }

    @Test
    void showsThePostsOfBothNewestFirst() throws Exception {
        Publications p = both();
        assertThat(p.list()).extracting(Publications.Publication::name).containsExactly("Sample Notes", "Sample Letters");
        assertThat(titles(p)).containsExactly("Letters From the Coast", "Gardening in Winter",
                "For Paid Subscribers: The Lighthouse", "Bread at Home", "A Locked Post", "A Note on Compost");
        assertThat(p.postCount(SampleFeeds.NOTES)).contains(3);
    }

    @Test
    void theSubjectMatchesAWholeWordOrPartOfOneInTitleOrTextIgnoringCapitals() throws Exception {
        Publications p = both();
        p.setSubject("garden");   // part of a word: "Gardening" in a title, "GARDEN" in a text
        assertThat(titles(p)).containsExactly("Gardening in Winter", "A Note on Compost");
        p.setSubject("BREAD");   // a whole word, in other capitals
        assertThat(titles(p)).containsExactly("Bread at Home");
        p.setSubject("tide");   // only in a post's text
        assertThat(titles(p)).containsExactly("Letters From the Coast");
        p.setSubject("zebra");
        assertThat(p.posts()).isEmpty();
    }

    @Test
    void clearingTheSubjectRestoresTheList() throws Exception {
        Publications p = both();
        int all = p.posts().size();
        p.setSubject("bread");
        assertThat(p.posts()).hasSize(1);
        p.clearSubject();
        assertThat(p.subject()).isEmpty();
        assertThat(p.posts()).hasSize(all);
        p.setSubject("   ");
        assertThat(p.posts()).hasSize(all);
    }

    @Test
    void hidingAPublicationTakesItsPostsAwayAndShowingItBringsThemBack() throws Exception {
        Publications p = both();
        p.setHidden(SampleFeeds.NOTES, true);
        assertThat(p.posts()).extracting(Post::publication).containsOnly("Sample Letters");
        assertThat(p.list()).hasSize(2);
        p.setHidden(SampleFeeds.NOTES, false);
        assertThat(p.posts()).extracting(Post::publication).contains("Sample Notes", "Sample Letters");
        assertThat(p.posts()).hasSize(6);
    }

    @Test
    void removingAPublicationTakesItAndItsPostsOut() throws Exception {
        Publications p = both();
        assertThat(p.remove(SampleFeeds.LETTERS)).isTrue();
        assertThat(p.list()).extracting(Publications.Publication::name).containsExactly("Sample Notes");
        assertThat(p.posts()).extracting(Post::publication).containsOnly("Sample Notes");
        assertThat(p.remove(SampleFeeds.LETTERS)).isFalse();
    }

    @Test
    void aNameAFullAddressAndAFeedAddressAllReachTheSameFeed() throws Exception {
        for (String typed : new String[] {"sample-notes.substack.com", "https://sample-notes.substack.com",
                "https://sample-notes.substack.com/feed"}) {
            Publications p = new Publications();
            URI feed = p.toAdd(typed);
            assertThat(feed).isEqualTo(SampleFeeds.NOTES);
            assertThat(p.add(web.read(feed)).name()).isEqualTo("Sample Notes");
        }
    }

    @Test
    void refusesAnAddressThatIsntAFeedAndOneAlreadyThere() throws Exception {
        Publications p = both();
        assertThatThrownBy(() -> web.read(p.toAdd("https://a-web-page.example")))
                .hasMessageContaining("answered with a web page, not a feed");
        assertThatThrownBy(() -> web.read(p.toAdd("no-such-sample.substack.com")))
                .hasMessage("Nothing is published at https://no-such-sample.substack.com/feed (404). "
                        + "Check the publication's address.");
        assertThatThrownBy(() -> p.toAdd("https://sample-notes.substack.com/feed"))
                .hasMessage("Sample Notes is already in the list.");
        assertThat(p.list()).hasSize(2);
    }

    @Test
    void remembersThePublicationsAndWhichAreHidden() throws Exception {
        Publications p = both();
        p.setHidden(SampleFeeds.LETTERS, true);
        p.save(node);

        Publications again = Publications.load(node);
        assertThat(again.list()).containsExactly(
                new Publications.Publication(SampleFeeds.NOTES, "Sample Notes", false),
                new Publications.Publication(SampleFeeds.LETTERS, "Sample Letters", true));
        assertThat(again.posts()).isEmpty();   // until the feeds are read again
        again.update(web.read(SampleFeeds.NOTES));
        again.update(web.read(SampleFeeds.LETTERS));
        assertThat(again.posts()).extracting(Post::publication).containsOnly("Sample Notes");
    }

    @Test
    void aFeedThatFailsKeepsWhatWasReadBefore() throws Exception {
        Publications p = both();
        p.failed(SampleFeeds.NOTES, "Couldn't reach sample-notes.substack.com.");
        assertThat(p.problem(SampleFeeds.NOTES)).contains("Couldn't reach sample-notes.substack.com.");
        assertThat(p.postCount(SampleFeeds.NOTES)).contains(3);
        p.update(web.read(SampleFeeds.NOTES));
        assertThat(p.problem(SampleFeeds.NOTES)).isEmpty();
    }
}
