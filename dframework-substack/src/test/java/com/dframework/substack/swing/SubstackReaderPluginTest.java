package com.dframework.substack.swing;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicReference;
import java.util.prefs.Preferences;

import javax.swing.SwingUtilities;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.dframework.core.audit.AuditLog;
import com.dframework.substack.SubstackReaderInfo;
import com.dframework.swing.plugin.DPluginHost;
import com.dframework.swing.plugin.DPluginPane;

/** Substack RSS reader's Swing screen, on saved sample feeds. No internet, and no Substack account. */
class SubstackReaderPluginTest {

    // A throwaway settings root, so the tests never touch the user's real plugin settings.
    private final Preferences settings = Preferences.userRoot().node("com/dframework/test/substack-" + UUID.randomUUID());
    private final AuditLog audit = AuditLog.inMemory();
    private final DPluginHost host = new DPluginHost(audit, settings);
    private final SampleFeeds web = new SampleFeeds();

    @AfterEach
    void forget() throws Exception {
        SwingUtilities.invokeAndWait(host::disposeAll);
        settings.removeNode();
    }

    private SubstackReaderView view() throws Exception {
        return onEdt(() -> {
            DPluginPane pane = host.mount(new SubstackReaderPlugin(web));
            pane.start();
            assertThat(pane.isFailed()).as("view built").isFalse();
            return (SubstackReaderView) pane.getView().orElseThrow();
        });
    }

    private static <T> T onEdt(Callable<T> work) throws Exception {
        AtomicReference<T> result = new AtomicReference<>();
        AtomicReference<Exception> failure = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            try {
                result.set(work.call());
            } catch (Exception e) {
                failure.set(e);
            }
        });
        if (failure.get() != null) {
            throw failure.get();
        }
        return result.get();
    }

    private static void run(Runnable work) throws Exception {
        SwingUtilities.invokeAndWait(work);
    }

    private static void idle(SubstackReaderView view) throws Exception {
        long deadline = System.currentTimeMillis() + 30_000;
        Thread.sleep(30);
        while (onEdt(view::isBusy)) {
            assertThat(System.currentTimeMillis()).as("waited too long").isLessThan(deadline);
            Thread.sleep(30);
        }
    }

    private static void add(SubstackReaderView view, String typed) throws Exception {
        run(() -> view.typeAddress(typed));
        run(view::addPublication);
        idle(view);
    }

    private SubstackReaderView withBoth() throws Exception {
        SubstackReaderView view = view();
        add(view, "sample-notes.substack.com");
        add(view, "https://www.sample-letters.example");
        return view;
    }

    @Test
    void isFoundByTheHostThroughItsServiceFile() {
        assertThat(DPluginHost.discover()).anySatisfy(p -> {
            assertThat(p).isInstanceOf(SubstackReaderPlugin.class);
            assertThat(p.id()).isEqualTo("com.dframework.substack");
            assertThat(p.name()).isEqualTo("Substack RSS reader");
            assertThat(p.iconUrl()).isNotNull();
        });
    }

    @Test
    void addsPublicationsAndListsTheirPostsNewestFirst() throws Exception {
        SubstackReaderView view = withBoth();
        assertThat(onEdt(view::publicationNames)).containsExactly("Sample Notes", "Sample Letters");
        assertThat(onEdt(view::message)).isEqualTo("Added Sample Letters, with 3 posts.");
        assertThat(onEdt(view::postTitles)).containsExactly("Letters From the Coast", "Gardening in Winter",
                "For Paid Subscribers: The Lighthouse", "Bread at Home", "A Locked Post", "A Note on Compost");
        assertThat(audit.recent()).extracting(e -> e.action()).containsExactly("start", SubstackReaderInfo.ADD_ACTION,
                SubstackReaderInfo.ADD_ACTION);
    }

    @Test
    void refusesAnAddressThatIsntAFeedAndSaysWhy() throws Exception {
        SubstackReaderView view = view();
        add(view, "https://a-web-page.example");
        assertThat(onEdt(view::message)).isEqualTo("https://a-web-page.example/feed answered with a web page, not a "
                + "feed. Check the publication's address.");
        add(view, "no-such-sample.substack.com");
        assertThat(onEdt(view::message)).contains("(404)");
        add(view, "not an address");
        assertThat(onEdt(view::message)).contains("isn't a web address");
        assertThat(onEdt(view::publicationNames)).isEmpty();
        assertThat(audit.recent()).extracting(e -> e.action()).containsExactly("start");
    }

    @Test
    void theSubjectFilterMatchesPartOfAWordIgnoringCapitalsAndClears() throws Exception {
        SubstackReaderView view = withBoth();
        run(() -> view.typeSubject("GARDEN"));
        assertThat(onEdt(view::postTitles)).containsExactly("Gardening in Winter", "A Note on Compost");
        run(() -> view.typeSubject("bread"));
        assertThat(onEdt(view::postTitles)).containsExactly("Bread at Home");
        run(() -> view.clearSubjectButton().doClick());
        assertThat(onEdt(view::subjectText)).isEmpty();
        assertThat(onEdt(view::postTitles)).hasSize(6);
    }

    @Test
    void hidingAPublicationTakesItsPostsAwayAndShowingItBringsThemBack() throws Exception {
        SubstackReaderView view = withBoth();
        run(() -> view.clickShow(0, false));
        assertThat(onEdt(view::postTitles)).containsExactly("Letters From the Coast",
                "For Paid Subscribers: The Lighthouse", "A Locked Post");
        assertThat(onEdt(view::publicationRows)).isEqualTo(2);
        run(() -> view.clickShow(0, true));
        assertThat(onEdt(view::postTitles)).hasSize(6);
    }

    @Test
    void removingAPublicationTakesItAndItsPostsOut() throws Exception {
        SubstackReaderView view = withBoth();
        assertThat(onEdt(() -> view.removeButton().isEnabled())).isFalse();
        run(() -> view.choosePublication(1));
        run(() -> view.removeButton().doClick());
        assertThat(onEdt(view::publicationNames)).containsExactly("Sample Notes");
        assertThat(onEdt(view::postTitles)).containsExactly("Gardening in Winter", "Bread at Home", "A Note on Compost");
        assertThat(audit.recent().get(audit.recent().size() - 1).action()).isEqualTo(SubstackReaderInfo.REMOVE_ACTION);
    }

    @Test
    void remembersThePublicationsAndTheHiddenOnesWhenOpenedAgain() throws Exception {
        SubstackReaderView view = withBoth();
        run(() -> view.clickShow(1, false));
        run(host::disposeAll);

        SubstackReaderView again = view();
        idle(again);   // it reads the feeds again when it opens
        assertThat(onEdt(again::publicationNames)).containsExactly("Sample Notes", "Sample Letters");
        assertThat(onEdt(again::postTitles)).containsExactly("Gardening in Winter", "Bread at Home",
                "A Note on Compost");
    }

    @Test
    void showsAChosenPostAsReadableTextAndSaysCommentsArentInTheFeed() throws Exception {
        SubstackReaderView view = withBoth();
        run(() -> view.choosePost(1));   // Gardening in Winter
        String text = onEdt(view::postText);
        assertThat(text).startsWith("Gardening in Winter\nAda Sample \u00b7 Sample Notes \u00b7 ")
                .contains("https://sample-notes.substack.com/p/gardening-in-winter",
                        "\u2022 Clean the tools & oil them.", "Spring will come \u2014 it always does.")
                .doesNotContain("<p>", "alert", "Subscribe for free", "&amp;");
        assertThat(onEdt(view::postNote)).isEqualTo(SubstackReaderInfo.NO_COMMENTS);
    }

    @Test
    void saysWhenTheFeedGivesOnlyPartOfAPost() throws Exception {
        SubstackReaderView view = withBoth();
        run(() -> view.choosePost(2));   // For Paid Subscribers: The Lighthouse
        assertThat(onEdt(view::postText)).endsWith("The keeper climbed the stairs every evening at dusk.");
        assertThat(onEdt(view::postNote)).startsWith("The feed gives only part of this post; the rest isn't in the "
                + "public feed. It's on the post's page: https://www.sample-letters.example/p/the-lighthouse")
                .endsWith(SubstackReaderInfo.NO_COMMENTS);
    }

    @Test
    void refreshReadsEveryFeedAgain() throws Exception {
        SubstackReaderView view = withBoth();
        int before = web.fetches;
        run(view::refresh);
        idle(view);
        assertThat(web.fetches).isEqualTo(before + 2);
        assertThat(onEdt(view::postTitles)).hasSize(6);
        assertThat(onEdt(view::message)).isEmpty();
    }
}
