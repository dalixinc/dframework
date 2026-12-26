package com.dframework.tracker.swing;

import com.dframework.swing.plugin.DPlugin;
import com.dframework.swing.plugin.PluginContext;
import com.dframework.tracker.Screen;
import com.dframework.tracker.TrackerInfo;
import java.util.Map;
import javax.swing.JComponent;

/**
 * One of Tracker Three's screens as a Swing Cartridge. Each screen has its own small class, so an App Deck can put
 * each where it likes; they share the logged-in user and the database.
 *
 * <p>A request from another Cartridge names what to show: {@code call} for Open Call and Individual Call,
 * {@code user}, {@code customer} or {@code contact} for Add User, Add Cust and Add Contact.
 */
public abstract class TrackerCartridge implements DPlugin {

    private final Screen screen;
    private TrackerView view;

    protected TrackerCartridge(Screen screen) {
        this.screen = screen;
    }

    public Screen screen() {
        return screen;
    }

    @Override
    public String id() {
        return screen.pluginId();
    }

    @Override
    public String name() {
        return screen.title();
    }

    @Override
    public String description() {
        return screen.description() + ". Part of " + TrackerInfo.NAME + ".";
    }

    @Override
    public String category() {
        return TrackerInfo.CATEGORY;
    }

    @Override
    public int order() {
        return screen.ordinal() + 1;
    }

    @Override
    public String iconId() {
        return screen.iconId();
    }

    @Override
    public JComponent createView(PluginContext context) {
        view = new TrackerView(screen, context);
        return view;
    }

    @Override
    public boolean onRequest(Map<String, String> request) {
        return view != null && view.request(TrackerView.values(request));
    }

    @Override
    public void dispose() {
        if (view != null) {
            view.dispose();
        }
    }

    /** The page showing, for the tests. */
    PageView page() {
        return view == null ? null : view.page();
    }
}
