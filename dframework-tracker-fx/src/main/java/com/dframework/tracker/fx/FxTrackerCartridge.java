package com.dframework.tracker.fx;

import com.dframework.fx.plugin.FxPlugin;
import com.dframework.fx.plugin.FxPluginContext;
import com.dframework.tracker.Screen;
import com.dframework.tracker.TrackerInfo;
import java.util.Map;
import javafx.scene.Node;

/**
 * One of Tracker Three's screens as a JavaFX Cartridge. Each screen has its own small class, so an App Deck can put
 * each where it likes; they share the logged-in user and the database.
 *
 * <p>A request from another Cartridge names what to show: {@code call} for Open Call and Individual Call,
 * {@code user}, {@code customer} or {@code contact} for Add User, Add Cust and Add Contact.
 */
public abstract class FxTrackerCartridge implements FxPlugin {

    private final Screen screen;
    private FxTrackerView view;

    protected FxTrackerCartridge(Screen screen) {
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
    public Node createView(FxPluginContext context) {
        view = new FxTrackerView(screen, context);
        return view;
    }

    @Override
    public boolean onRequest(Map<String, String> request) {
        return view != null && view.request(FxTrackerView.values(request));
    }

    @Override
    public void dispose() {
        if (view != null) {
            view.dispose();
        }
    }

    /** The page showing, for the tests. */
    FxPageView page() {
        return view == null ? null : view.page();
    }
}
