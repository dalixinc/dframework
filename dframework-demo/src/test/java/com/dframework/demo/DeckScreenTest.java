package com.dframework.demo;

import static org.assertj.core.api.Assertions.assertThat;

import com.dframework.core.export.OwnProgram;
import com.dframework.core.export.OwnPrograms;
import com.dframework.core.export.Toolkit;
import java.util.Map;
import java.util.Optional;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** The App Decks group's Tracker Three screen: the desktop version, and the web version's Open in browser. */
class DeckScreenTest {

    @AfterEach
    void forget() {
        System.clearProperty(OwnPrograms.TRACKER_THREE.deck(Toolkit.SWING).property());
        System.clearProperty(OwnPrograms.TRACKER_THREE.webDeck().property());
    }

    @Test
    void openInBrowserStartsTheWebVersionWithOpen() throws Exception {
        System.setProperty(OwnPrograms.TRACKER_THREE.deck(Toolkit.SWING).property(), "tracker.jar");
        System.setProperty(OwnPrograms.TRACKER_THREE.webDeck().property(), "tracker-web.jar");
        SwingUtilities.invokeAndWait(() -> {
            DeckScreen screen = new DeckScreen(OwnPrograms.TRACKER_THREE, DeckScreen.TRACKER_THREE_INTRO);
            assertThat(screen.open.isEnabled()).isTrue();
            assertThat(screen.browser.getText()).isEqualTo("Open in browser");
            assertThat(screen.browser.isEnabled()).isTrue();
            assertThat(screen.status.getText()).contains("com.dframework.tracker.web.TrackerWeb --open");
        });
    }

    @Test
    void withoutTheWebVersionItSaysWhereItWouldBe() throws Exception {
        System.setProperty(OwnPrograms.TRACKER_THREE.deck(Toolkit.SWING).property(), "tracker.jar");
        SwingUtilities.invokeAndWait(() -> {
            DeckScreen screen = new DeckScreen(OwnPrograms.TRACKER_THREE, DeckScreen.TRACKER_THREE_INTRO);
            assertThat(screen.browser.isEnabled()).isFalse();
            assertThat(screen.status.getText()).contains("tracker-three-web folder");
        });
    }

    @Test
    void dscribblerStartsInItsOwnProcessOrInTheBrowser() throws Exception {
        System.setProperty(OwnPrograms.DSCRIBBLER.deck(Toolkit.SWING).property(), "dscribbler.jar");
        System.setProperty(OwnPrograms.DSCRIBBLER.webDeck().property(), "dscribbler-web.jar");
        try {
            SwingUtilities.invokeAndWait(() -> {
                DeckScreen screen = new DeckScreen(OwnPrograms.DSCRIBBLER, DeckScreen.DSCRIBBLER_INTRO);
                assertThat(screen.open.isEnabled()).isTrue();
                assertThat(screen.status.getText()).contains("com.dframework.dscribbler.swing.DScribblerApp")
                        .contains("com.dframework.dscribbler.web.DScribblerWeb --open");
            });
        } finally {
            System.clearProperty(OwnPrograms.DSCRIBBLER.deck(Toolkit.SWING).property());
            System.clearProperty(OwnPrograms.DSCRIBBLER.webDeck().property());
        }
    }

    @Test
    void dvisualiserStartsInItsOwnProcessOrInTheBrowser() throws Exception {
        System.setProperty(OwnPrograms.DVISUALISER.deck(Toolkit.SWING).property(), "dvisualiser.jar");
        System.setProperty(OwnPrograms.DVISUALISER.webDeck().property(), "dvisualiser-web.jar");
        try {
            SwingUtilities.invokeAndWait(() -> {
                DeckScreen screen = new DeckScreen(OwnPrograms.DVISUALISER, DeckScreen.DVISUALISER_INTRO);
                assertThat(screen.open.isEnabled()).isTrue();
                assertThat(screen.status.getText()).contains("com.dframework.dvisualiser.swing.DVisualiserApp")
                        .contains("com.dframework.dvisualiser.web.DVisualiserWeb --open");
            });
        } finally {
            System.clearProperty(OwnPrograms.DVISUALISER.deck(Toolkit.SWING).property());
            System.clearProperty(OwnPrograms.DVISUALISER.webDeck().property());
        }
    }

    @Test
    void dpaintStartsInItsOwnProcessOrInTheBrowser() throws Exception {
        System.setProperty(OwnPrograms.DPAINT.deck(Toolkit.SWING).property(), "dpaint.jar");
        System.setProperty(OwnPrograms.DPAINT.webDeck().property(), "dpaint-web.jar");
        try {
            SwingUtilities.invokeAndWait(() -> {
                DeckScreen screen = new DeckScreen(OwnPrograms.DPAINT, DeckScreen.DPAINT_INTRO);
                assertThat(screen.open.isEnabled()).isTrue();
                assertThat(screen.status.getText()).contains("com.dframework.dpaint.swing.DPaintApp")
                        .contains("com.dframework.dpaint.web.DPaintWeb --open");
            });
        } finally {
            System.clearProperty(OwnPrograms.DPAINT.deck(Toolkit.SWING).property());
            System.clearProperty(OwnPrograms.DPAINT.webDeck().property());
        }
    }

    @Test
    void aDeckWithNoWebVersionHasNoBrowserButton() throws Exception {
        OwnProgram plain = new OwnProgram("plain", "Plain", "tracker", Map.of(Toolkit.SWING, "com.example.Plain"), "It opens.",
                Optional.empty());
        SwingUtilities.invokeAndWait(() -> {
            DeckScreen screen = new DeckScreen(plain, "An App Deck with no web version.");
            assertThat(screen.browser).isNull();
            assertThat(screen.export.isEnabled()).isFalse();   // nor its jars
        });
    }
}
