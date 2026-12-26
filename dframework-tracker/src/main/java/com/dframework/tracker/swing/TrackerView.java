package com.dframework.tracker.swing;

import com.dframework.swing.plugin.PluginContext;
import com.dframework.tracker.Pages;
import com.dframework.tracker.Screen;
import com.dframework.tracker.Tracker;
import com.dframework.tracker.page.LoginPage;
import com.dframework.tracker.page.Outcome;
import java.awt.BorderLayout;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;

/**
 * One screen's Cartridge view: a login first if nobody has logged in, then the screen itself, as its access level
 * allows.
 */
final class TrackerView extends JPanel {

    private static final long serialVersionUID = 1L;

    private final Screen screen;
    private final transient PluginContext context;
    private transient Tracker tracker;
    private transient Runnable listener;
    private PageView shown;

    TrackerView(Screen screen, PluginContext context) {
        super(new BorderLayout());
        this.screen = screen;
        this.context = context;
        try {
            tracker = Tracker.get();
        } catch (Exception e) {
            add(new JLabel("<html>Tracker Three can't open its database: " + e.getMessage() + "</html>",
                    SwingConstants.CENTER));
            return;
        }
        listener = () -> SwingUtilities.invokeLater(this::showScreen);
        tracker.onSessionChange(listener);
        showScreen();
    }

    /** The page showing now. */
    PageView page() {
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
        PageView view = tracker.session()
                .map(session -> new PageView(Pages.create(screen, tracker, session), this::after))
                .orElseGet(() -> new PageView(new LoginPage(tracker, session -> { }), outcome -> { }));
        removeAll();
        add(view, BorderLayout.CENTER);
        shown = view;
        view.start();
        revalidate();
        repaint();
    }

    private void after(Outcome outcome) {
        if (outcome.report() != null) {
            ReportWindow.show(this, shown.page().title(), outcome.report());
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
