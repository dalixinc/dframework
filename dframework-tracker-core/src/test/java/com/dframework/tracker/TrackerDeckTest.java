package com.dframework.tracker;

import static org.assertj.core.api.Assertions.assertThat;

import com.dframework.core.applet.AppletConfig;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Tracker Three's App Deck, and the bar each access level sees. */
class TrackerDeckTest {

    @TempDir
    Path folder;

    @Test
    void theDeckHasTrackerTwosThreeGroupsWithEveryScreenInOrder() throws Exception {
        AppletConfig deck = TrackerDeck.read(null);
        assertThat(deck.name()).isEqualTo("Tracker Three");
        assertThat(deck.bar()).extracting(AppletConfig.Group::title).containsExactly("Logging", "Reports", "Admin");
        List<String> plugins = new ArrayList<>();
        deck.bar().forEach(group -> group.items().forEach(item -> plugins.add(item.plugin())));
        assertThat(plugins).containsExactlyElementsOf(Arrays.stream(Screen.values()).map(Screen::pluginId).toList());
        for (AppletConfig.Group group : deck.bar()) {
            for (AppletConfig.Item item : group.items()) {
                assertThat(Screen.byPluginId(item.plugin()).orElseThrow().group().title()).isEqualTo(group.title());
            }
        }
    }

    @Test
    void eachAccessLevelSeesOnlyWhatItMayUse() throws Exception {
        Tracker tracker = TestTracker.open(folder);
        AppletConfig deck = TrackerDeck.read(null);

        Session alex = TestTracker.login(tracker, "alex");
        assertThat(count(TrackerDeck.forSession(deck, alex))).isEqualTo(Screen.values().length);

        // A Worker, as Tracker Two's own templates had it: the Admin bar, but only to look at customers and contacts.
        Session tom = TestTracker.login(tracker, "tom");
        AppletConfig worker = TrackerDeck.forSession(deck, tom);
        List<String> seen = new ArrayList<>();
        worker.bar().forEach(group -> group.items().forEach(item -> seen.add(item.plugin())));
        assertThat(seen).contains(Screen.LOG_CALL.pluginId(), Screen.MY_CALLS.pluginId(),
                Screen.CUSTOMER_LIST.pluginId(), Screen.CONTACT_LIST.pluginId());
        assertThat(seen).doesNotContain(Screen.ADD_USER.pluginId(), Screen.USER_LIST.pluginId(),
                Screen.SETTINGS.pluginId(), Screen.CALLS_BY_CUSTOMER_REPORT.pluginId());
        for (AppletConfig.Group group : worker.bar()) {
            for (AppletConfig.Item item : group.items()) {
                assertThat(tom.may(Screen.byPluginId(item.plugin()).orElseThrow())).isTrue();
            }
        }
    }

    @Test
    void aCartridgeAddedInTheMetaCreatorIsShownToEveryone() throws Exception {
        String json;
        try (InputStream in = TrackerDeck.class.getResourceAsStream(TrackerInfo.DECK_FILE)) {
            json = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        json = json.replace("{\"plugin\": \"com.dframework.tracker.time-sheet\"}",
                "{\"plugin\": \"com.dframework.tracker.time-sheet\"},\n      {\"plugin\": \"com.example.notes\"}");
        Path file = folder.resolve("tracker-three.json");
        java.nio.file.Files.writeString(file, json);
        Tracker tracker = TestTracker.open(folder);
        Session tom = TestTracker.login(tracker, "tom");
        AppletConfig deck = TrackerDeck.forSession(TrackerDeck.read(file), tom);
        assertThat(deck.bar().get(0).items()).extracting(AppletConfig.Item::plugin).contains("com.example.notes");
        assertThat(deck.bar().get(0).items()).extracting(AppletConfig.Item::plugin)
                .doesNotContain(Screen.SETTINGS.pluginId());
    }

    @Test
    void theTitleSaysWhoIsLoggedInAndOnWhat() throws Exception {
        Tracker tracker = TestTracker.open(folder);
        Session jordan = TestTracker.login(tracker, "jordan");
        assertThat(TrackerDeck.title(tracker, jordan)).startsWith("Tracker Three - Jordan Lee (jordan) - on ")
                .contains("tracker.db");
    }

    @Test
    void nothingSaysIndependentSystems() throws Exception {
        assertThat(TrackerInfo.about()).contains("Image 7 Synthetics").doesNotContainIgnoringCase("independent");
        try (InputStream in = TrackerDeck.class.getResourceAsStream(TrackerInfo.DECK_FILE)) {
            assertThat(new String(in.readAllBytes(), StandardCharsets.UTF_8)).doesNotContainIgnoringCase("independent");
        }
        try (InputStream in = TrackerInfo.class.getResourceAsStream(TrackerInfo.LOGO)) {
            assertThat(in).as("the Image 7 Synthetics logo").isNotNull();
            assertThat(javax.imageio.ImageIO.read(in).getWidth()).isGreaterThan(100);
        }
    }

    private static int count(AppletConfig deck) {
        return deck.bar().stream().mapToInt(group -> group.items().size()).sum();
    }
}
