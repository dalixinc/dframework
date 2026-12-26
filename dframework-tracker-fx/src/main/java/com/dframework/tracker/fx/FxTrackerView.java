package com.dframework.tracker.fx;

import com.dframework.fx.plugin.FxPluginContext;
import com.dframework.tracker.Pages;
import com.dframework.tracker.Screen;
import com.dframework.tracker.Tracker;
import com.dframework.tracker.page.LoginPage;
import com.dframework.tracker.page.Outcome;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import javafx.application.Platform;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;

/**
 * One screen's Cartridge view: a login first if nobody has logged in, then the screen itself, as its access level
 * allows.
 */
final class FxTrackerView extends StackPane {

    private final Screen screen;
    private final FxPluginContext context;
    private Tracker tracker;
    private Runnable listener;
    private FxPageView shown;

    FxTrackerView(Screen screen, FxPluginContext context) {
        this.screen = screen;
        this.context = context;
        try {
            tracker = Tracker.get();
        } catch (Exception e) {
            getChildren().add(new Label("Tracker Three can't open its database: " + e.getMessage()));
            return;
        }
        listener = () -> Platform.runLater(this::showScreen);
        tracker.onSessionChange(listener);
        showScreen();
    }

    FxPageView page() {
        return shown;
    }

    boolean request(Map<String, Object> request) {
        if (shown == null || shown.page() instanceof LoginPage) {
            return false;
        }
        shown.request(request);
        return true;
    }

    void dispose() {
        if (tracker != null && listener != null) {
            tracker.removeSessionListener(listener);
        }
    }

    private void showScreen() {
        if (shown != null && !(shown.page() instanceof LoginPage)) {
            return;
        }
        FxPageView view = tracker.session()
                .map(session -> new FxPageView(Pages.create(screen, tracker, session), this::after))
                .orElseGet(() -> new FxPageView(new LoginPage(tracker, session -> { }), outcome -> { }));
        getChildren().setAll(view);
        shown = view;
        view.start();
    }

    private void after(Outcome outcome) {
        if (outcome.report() != null) {
            try {
                FxReportWindow.show(getScene() == null ? null : getScene().getWindow(), shown.page().title(),
                        outcome.report());
            } catch (Exception e) {
                shown.request(Map.of());
            }
        }
        if (outcome.open() != null) {
            Map<String, String> request = new LinkedHashMap<>();
            outcome.open().request().forEach((key, value) -> request.put(key, String.valueOf(value)));
            context.open(outcome.open().pluginId(), request);
        }
    }

    /** A request's values, with whole numbers as numbers. */
    static Map<String, Object> values(Map<String, String> request) {
        Map<String, Object> values = new HashMap<>();
        request.forEach((key, value) -> values.put(key, value != null && value.matches("-?\\d{1,9}")
                ? (Object) Integer.valueOf(value) : value));
        return values;
    }
}
