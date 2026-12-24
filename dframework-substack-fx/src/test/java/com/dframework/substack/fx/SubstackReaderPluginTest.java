package com.dframework.substack.fx;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.prefs.Preferences;

import javafx.application.Platform;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.dframework.core.audit.AuditLog;
import com.dframework.core.plugin.PluginCommand;
import com.dframework.fx.plugin.FxPluginHost;
import com.dframework.fx.plugin.FxPluginPane;
import com.dframework.substack.SubstackReaderInfo;

/** Substack RSS reader's JavaFX screen, on saved sample feeds. No internet, and no Substack account. */
class SubstackReaderPluginTest {

    // A throwaway settings root, so the tests never touch the user's real plugin settings.
    private final Preferences settings = Preferences.userRoot().node("com/dframework/test/substack-fx-" + UUID.randomUUID());
    private final AuditLog audit = AuditLog.inMemory();
    private final FxPluginHost host = new FxPluginHost(audit, settings);
    private final SampleFeeds web = new SampleFeeds();

    @BeforeAll
    static void startJavaFx() {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
        } catch (IllegalStateException alreadyRunning) {
            // fine
        } catch (RuntimeException | UnsatisfiedLinkError noDisplay) {
            assumeTrue(false, "JavaFX can't start here: " + noDisplay);
        }
    }

    @AfterEach
    void forget() throws Exception {
        run(host::disposeAll);
        settings.removeNode();
    }

    private SubstackReaderView view() throws Exception {
        return onFx(() -> {
            FxPluginPane pane = host.mount(new SubstackReaderPlugin(web));
            pane.start();
            assertThat(pane.isFailed()).as("view built").isFalse();
            return (SubstackReaderView) pane.getView().orElseThrow();
        });
    }

    private static <T> T onFx(Callable<T> work) throws Exception {
        FutureTask<T> task = new FutureTask<>(work);
        Platform.runLater(task);
        return task.get(60, TimeUnit.SECONDS);
    }

    private static void run(Runnable work) throws Exception {
        onFx(() -> {
            work.run();
            return null;
        });
    }

    private static void idle(SubstackReaderView view) throws Exception {
        long deadline = System.currentTimeMillis() + 30_000;
        Thread.sleep(30);
        while (onFx(view::isBusy)) {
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
        assertThat(FxPluginHost.discover()).anySatisfy(p -> {
            assertThat(p).isInstanceOf(SubstackReaderPlugin.class);
            assertThat(p.id()).isEqualTo("com.dframework.substack");
            assertThat(p.name()).isEqualTo("Substack RSS reader");
            assertThat(p.iconUrl()).isNotNull();
        });
    }

    @Test
    void offersItsActionsInThePalette() throws Exception {
        view();
        assertThat(host.getCommands()).extracting(PluginCommand::name).containsExactly("Add Publication",
                "Refresh Feeds", "Clear Subject Filter");
    }

    @Test
    void addsPublicationsAndListsTheirPostsNewestFirst() throws Exception {
        SubstackReaderView view = withBoth();
        assertThat(onFx(view::publicationNames)).containsExactly("Sample Notes", "Sample Letters");
        assertThat(onFx(view::message)).isEqualTo("Added Sample Letters, with 3 posts.");
        assertThat(onFx(view::postTitles)).containsExactly("Letters From the Coast", "Gardening in Winter",
                "For Paid Subscribers: The Lighthouse", "Bread at Home", "A Locked Post", "A Note on Compost");
        assertThat(audit.recent()).extracting(e -> e.action()).containsExactly("start", SubstackReaderInfo.ADD_ACTION,
                SubstackReaderInfo.ADD_ACTION);
    }

    @Test
    void refusesAnAddressThatIsntAFeedAndSaysWhy() throws Exception {
        SubstackReaderView view = view();
        add(view, "https://a-web-page.example");
        assertThat(onFx(view::message)).isEqualTo("https://a-web-page.example/feed answered with a web page, not a "
                + "feed. Check the publication's address.");
        add(view, "no-such-sample.substack.com");
        assertThat(onFx(view::message)).contains("(404)");
        add(view, "not an address");
        assertThat(onFx(view::message)).contains("isn't a web address");
        assertThat(onFx(view::publicationNames)).isEmpty();
        assertThat(audit.recent()).extracting(e -> e.action()).containsExactly("start");
    }

    @Test
    void theSubjectFilterMatchesPartOfAWordIgnoringCapitalsAndClears() throws Exception {
        SubstackReaderView view = withBoth();
        run(() -> view.typeSubject("GARDEN"));
        assertThat(onFx(view::postTitles)).containsExactly("Gardening in Winter", "A Note on Compost");
        run(() -> view.typeSubject("bread"));
        assertThat(onFx(view::postTitles)).containsExactly("Bread at Home");
        run(() -> view.clearSubjectButton().fire());
        assertThat(onFx(view::subjectText)).isEmpty();
        assertThat(onFx(view::postTitles)).hasSize(6);
    }

    @Test
    void hidingAPublicationTakesItsPostsAwayAndShowingItBringsThemBack() throws Exception {
        SubstackReaderView view = withBoth();
        run(() -> view.clickShow(0, false));
        assertThat(onFx(view::postTitles)).containsExactly("Letters From the Coast",
                "For Paid Subscribers: The Lighthouse", "A Locked Post");
        assertThat(onFx(view::publicationRows)).isEqualTo(2);
        run(() -> view.clickShow(0, true));
        assertThat(onFx(view::postTitles)).hasSize(6);
    }

    @Test
    void removingAPublicationTakesItAndItsPostsOut() throws Exception {
        SubstackReaderView view = withBoth();
        assertThat(onFx(() -> view.removeButton().isDisabled())).isTrue();
        run(() -> view.choosePublication(1));
        run(() -> view.removeButton().fire());
        assertThat(onFx(view::publicationNames)).containsExactly("Sample Notes");
        assertThat(onFx(view::postTitles)).containsExactly("Gardening in Winter", "Bread at Home", "A Note on Compost");
        assertThat(audit.recent().get(audit.recent().size() - 1).action()).isEqualTo(SubstackReaderInfo.REMOVE_ACTION);
    }

    @Test
    void remembersThePublicationsAndTheHiddenOnesWhenOpenedAgain() throws Exception {
        SubstackReaderView view = withBoth();
        run(() -> view.clickShow(1, false));
        run(host::disposeAll);

        SubstackReaderView again = view();
        idle(again);   // it reads the feeds again when it opens
        assertThat(onFx(again::publicationNames)).containsExactly("Sample Notes", "Sample Letters");
        assertThat(onFx(again::postTitles)).containsExactly("Gardening in Winter", "Bread at Home",
                "A Note on Compost");
    }

    @Test
    void showsAChosenPostAsReadableTextAndSaysCommentsArentInTheFeed() throws Exception {
        SubstackReaderView view = withBoth();
        run(() -> view.choosePost(1));   // Gardening in Winter
        String text = onFx(view::postText);
        assertThat(text).startsWith("Gardening in Winter\nAda Sample \u00b7 Sample Notes \u00b7 ")
                .contains("https://sample-notes.substack.com/p/gardening-in-winter",
                        "\u2022 Clean the tools & oil them.", "Spring will come \u2014 it always does.")
                .doesNotContain("<p>", "alert", "Subscribe for free", "&amp;");
        assertThat(onFx(view::postNote)).isEqualTo(SubstackReaderInfo.NO_COMMENTS);
    }

    @Test
    void saysWhenTheFeedGivesOnlyPartOfAPost() throws Exception {
        SubstackReaderView view = withBoth();
        run(() -> view.choosePost(2));   // For Paid Subscribers: The Lighthouse
        assertThat(onFx(view::postText)).endsWith("The keeper climbed the stairs every evening at dusk.");
        assertThat(onFx(view::postNote)).startsWith("The feed gives only part of this post; the rest isn't in the "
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
        assertThat(onFx(view::postTitles)).hasSize(6);
        assertThat(onFx(view::message)).isEmpty();
    }
}
