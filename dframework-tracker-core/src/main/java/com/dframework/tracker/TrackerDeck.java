package com.dframework.tracker;

import com.dframework.core.applet.AppletConfig;
import com.dframework.core.applet.AppletException;
import com.dframework.core.applet.AppletReader;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Tracker Three's App Deck: the bar Tracker Two had, as a DFramework App Deck file that the Meta Creator can open, and
 * add Cartridges to.
 */
public final class TrackerDeck {

    private TrackerDeck() {
    }

    /** The App Deck that comes with Tracker Three, or the one in this file if given, as a Meta Creator test run gives it. */
    public static AppletConfig read(Path file) throws AppletException {
        if (file != null) {
            return AppletReader.read(file);
        }
        try (InputStream in = TrackerDeck.class.getResourceAsStream(TrackerInfo.DECK_FILE)) {
            if (in == null) {
                throw new AppletException(TrackerInfo.DECK_FILE + " is missing from Tracker Three.");
            }
            return AppletReader.read(TrackerInfo.DECK_FILE, new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new AppletException("Can't read " + TrackerInfo.DECK_FILE + ": " + e.getMessage());
        }
    }

    /**
     * The deck with only what this person may use, as Tracker Two's {@code LoadMenu} chose the bar's items by their
     * flags. A Cartridge that isn't one of Tracker Three's screens, added in the Meta Creator, is always kept. A group
     * left empty is dropped.
     */
    public static AppletConfig forSession(AppletConfig deck, Session session) {
        List<AppletConfig.Group> groups = new ArrayList<>();
        for (AppletConfig.Group group : deck.bar()) {
            List<AppletConfig.Item> items = group.items().stream()
                    .filter(item -> Screen.byPluginId(item.plugin()).map(session::may).orElse(true)).toList();
            if (!items.isEmpty()) {
                groups.add(new AppletConfig.Group(group.title(), items));
            }
        }
        return new AppletConfig(deck.id(), deck.name(), deck.swingTheme(), deck.fxTheme(), deck.breadcrumbs(),
                deck.iconSet(), groups);
    }

    /** Such as "Tracker Three - Alex Morgan (alex) - on tracker-three.db", as Tracker Two's title bar had it. */
    public static String title(Tracker tracker, Session session) {
        return TrackerInfo.NAME + " - " + session.who() + " - on " + tracker.store().connector().describe();
    }
}
