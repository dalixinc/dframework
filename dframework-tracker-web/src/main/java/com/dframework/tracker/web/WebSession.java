package com.dframework.tracker.web;

import com.dframework.tracker.Pages;
import com.dframework.tracker.Screen;
import com.dframework.tracker.Session;
import com.dframework.tracker.Tracker;
import com.dframework.tracker.page.LoginPage;
import com.dframework.tracker.page.Page;
import java.time.Instant;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import net.sf.jasperreports.engine.JasperPrint;

/**
 * One browser's Tracker Three: who logged in there, and the screens it has open, each kept as the desktop keeps a
 * Cartridge's view, so going back to a screen finds it as it was left. Its reports are kept too, a few at a time.
 */
final class WebSession {

    /** The page the login is on, and where the browser asks for it. */
    static final String LOGIN = "login";
    /** How many reports are kept for one browser: the latest few, for their pages and Save as web page. */
    static final int REPORTS_KEPT = 4;

    /** A report made here, by its number. */
    record Report(String title, JasperPrint print) {
    }

    private final Tracker tracker;
    private final Map<Screen, Page> pages = new EnumMap<>(Screen.class);
    private final Map<Integer, Report> reports = new LinkedHashMap<>() {
        private static final long serialVersionUID = 1L;

        @Override
        protected boolean removeEldestEntry(Map.Entry<Integer, Report> eldest) {
            return size() > REPORTS_KEPT;
        }
    };
    private LoginPage login;
    private Session session;
    private int nextReport = 1;
    private Instant used = Instant.now();

    WebSession(Tracker tracker) {
        this.tracker = tracker;
    }

    Optional<Session> session() {
        return Optional.ofNullable(session);
    }

    Instant used() {
        return used;
    }

    void touch() {
        used = Instant.now();
    }

    /**
     * The login page, a new one if there isn't one. It starts with the name this browser logged in with last, not
     * the last one on the server, which may be someone else's.
     */
    LoginPage login(String lastName) {
        if (login == null) {
            login = new LoginPage(tracker, this::loggedIn);
            login.values().put(LoginPage.NAME, lastName == null ? "" : lastName.strip());
        }
        return login;
    }

    /** The page for this key: the login, or one of the screens, made when first asked for. */
    Optional<Page> page(String key, String lastName) {
        if (LOGIN.equals(key)) {
            return Optional.of(login(lastName));
        }
        if (session == null) {
            return Optional.empty();
        }
        return java.util.Arrays.stream(Screen.values()).filter(screen -> screen.key().equals(key)).findFirst()
                .map(screen -> pages.computeIfAbsent(screen, s -> Pages.create(s, tracker, session)));
    }

    /** Whether this screen's page has been made yet: the first time, it's filled in. */
    boolean isOpen(String key) {
        return java.util.Arrays.stream(Screen.values()).anyMatch(screen -> screen.key().equals(key)
                && pages.containsKey(screen));
    }

    int keep(String title, JasperPrint print) {
        int number = nextReport++;
        reports.put(number, new Report(title, print));
        return number;
    }

    Optional<Report> report(int number) {
        return Optional.ofNullable(reports.get(number));
    }

    void logOut() {
        session = null;
        login = null;
        pages.clear();
        reports.clear();
    }

    private void loggedIn(Session who) {
        session = who;
        pages.clear();
        reports.clear();
    }
}
