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
    void dscribblerStartsInItsOwnProcessOrInTheBrowser() throws Exception {
        System.setProperty(DeckScreen.DSCRIBBLER.property(), "dscribbler.jar");
        System.setProperty(DeckScreen.DSCRIBBLER_WEB.property(), "dscribbler-web.jar");
        try {
            SwingUtilities.invokeAndWait(() -> {
                DeckScreen screen = new DeckScreen(DeckScreen.DSCRIBBLER, DeckScreen.DSCRIBBLER_WEB,
                        DeckScreen.DSCRIBBLER_INTRO, "notes");
                assertThat(screen.open.isEnabled()).isTrue();
                assertThat(screen.status.getText()).contains("com.dframework.dscribbler.swing.DScribblerApp")
                        .contains("com.dframework.dscribbler.web.DScribblerWeb --open");
            });
        } finally {
            System.clearProperty(DeckScreen.DSCRIBBLER.property());
            System.clearProperty(DeckScreen.DSCRIBBLER_WEB.property());
        }
    }

    @Test
    void dvisualiserStartsInItsOwnProcessOrInTheBrowser() throws Exception {
        System.setProperty(DeckScreen.DVISUALISER.property(), "dvisualiser.jar");
        System.setProperty(DeckScreen.DVISUALISER_WEB.property(), "dvisualiser-web.jar");
        try {
            SwingUtilities.invokeAndWait(() -> {
                DeckScreen screen = new DeckScreen(DeckScreen.DVISUALISER, DeckScreen.DVISUALISER_WEB,
                        DeckScreen.DVISUALISER_INTRO, "processes");
                assertThat(screen.open.isEnabled()).isTrue();
                assertThat(screen.status.getText()).contains("com.dframework.dvisualiser.swing.DVisualiserApp")
                        .contains("com.dframework.dvisualiser.web.DVisualiserWeb --open");
            });
        } finally {
            System.clearProperty(DeckScreen.DVISUALISER.property());
            System.clearProperty(DeckScreen.DVISUALISER_WEB.property());
        }
    }

    @Test
    void dpaintStartsInItsOwnProcessOrInTheBrowser() throws Exception {
        System.setProperty(DeckScreen.DPAINT.property(), "dpaint.jar");
        System.setProperty(DeckScreen.DPAINT_WEB.property(), "dpaint-web.jar");
        try {
            SwingUtilities.invokeAndWait(() -> {
                DeckScreen screen = new DeckScreen(DeckScreen.DPAINT, DeckScreen.DPAINT_WEB,
                        DeckScreen.DPAINT_INTRO, "theme");
                assertThat(screen.open.isEnabled()).isTrue();
                assertThat(screen.status.getText()).contains("com.dframework.dpaint.swing.DPaintApp")
                        .contains("com.dframework.dpaint.web.DPaintWeb --open");
            });
        } finally {
            System.clearProperty(DeckScreen.DPAINT.property());
            System.clearProperty(DeckScreen.DPAINT_WEB.property());
        }
    }

    @Test
    void aDeckWithNoWebVersionHasNoBrowserButton() throws Exception {
        SwingUtilities.invokeAndWait(() -> assertThat(new DeckScreen(DeckScreen.TRACKER_THREE,
                DeckScreen.TRACKER_THREE_INTRO, "tracker").browser).isNull());
    }
}
