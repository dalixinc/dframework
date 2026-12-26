package com.dframework.demo;

import static org.assertj.core.api.Assertions.assertThat;

import javax.swing.SwingUtilities;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** The App Decks group's Tracker Three screen: the desktop version, and the web version's Open in browser. */
class DeckScreenTest {

    @AfterEach
    void forget() {
        System.clearProperty(DeckScreen.TRACKER_THREE.property());
        System.clearProperty(DeckScreen.TRACKER_THREE_WEB.property());
    }

    @Test
    void openInBrowserStartsTheWebVersionWithOpen() throws Exception {
        System.setProperty(DeckScreen.TRACKER_THREE.property(), "tracker.jar");
        System.setProperty(DeckScreen.TRACKER_THREE_WEB.property(), "tracker-web.jar");
        SwingUtilities.invokeAndWait(() -> {
            DeckScreen screen = new DeckScreen(DeckScreen.TRACKER_THREE, DeckScreen.TRACKER_THREE_WEB,
                    DeckScreen.TRACKER_THREE_INTRO, "tracker");
            assertThat(screen.open.isEnabled()).isTrue();
            assertThat(screen.browser.getText()).isEqualTo("Open in browser");
            assertThat(screen.browser.isEnabled()).isTrue();
            assertThat(screen.status.getText()).contains("com.dframework.tracker.web.TrackerWeb --open");
        });
    }

    @Test
    void withoutTheWebVersionItSaysWhereItWouldBe() throws Exception {
        System.setProperty(DeckScreen.TRACKER_THREE.property(), "tracker.jar");
        SwingUtilities.invokeAndWait(() -> {
            DeckScreen screen = new DeckScreen(DeckScreen.TRACKER_THREE, DeckScreen.TRACKER_THREE_WEB,
                    DeckScreen.TRACKER_THREE_INTRO, "tracker");
            assertThat(screen.browser.isEnabled()).isFalse();
            assertThat(screen.status.getText()).contains("tracker-three-web folder");
        });
    }

    @Test
    void aDeckWithNoWebVersionHasNoBrowserButton() throws Exception {
        SwingUtilities.invokeAndWait(() -> assertThat(new DeckScreen(DeckScreen.TRACKER_THREE,
                DeckScreen.TRACKER_THREE_INTRO, "tracker").browser).isNull());
    }
}
