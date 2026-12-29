package com.dframework.tracker.page;

import com.dframework.core.login.Passwords;
import com.dframework.tracker.Session;
import com.dframework.tracker.Tracker;
import com.dframework.tracker.TrackerInfo;
import com.dframework.tracker.data.LoginResult;
import com.dframework.tracker.data.TrackerStore;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Logging in, and changing a password, as Tracker Two's {@code frmLogin} and {@code frmChangePWD} did. The password
 * is checked against its hash. A login with no password yet is asked to choose one.
 */
public final class LoginPage extends Page {

    public static final String NAME = "name", PASSWORD = "password", NEW = "new", AGAIN = "again";

    private final Consumer<Session> loggedIn;
    private int needsPassword;
    /** The user name a new password was asked for. */
    private String askedFor = "";
    private boolean mayChooseFirst = true;

    /** @param loggedIn told who logged in, after {@link Tracker#logIn} */
    public LoginPage(Tracker tracker, Consumer<Session> loggedIn) {
        super(tracker);
        this.loggedIn = loggedIn;
        values.put(NAME, tracker.settings().lastUser());
    }

    /**
     * Whether someone with no password yet may choose one here. Not from another computer, where whoever got there first
     * would have the login.
     */
    public void mayChooseFirst(boolean may) {
        mayChooseFirst = may;
        if (!may) {
            needsPassword = 0;
        }
    }

    @Override
    public String title() {
        return "Log in to " + TrackerInfo.NAME;
    }

    @Override
    public String intro() {
        return needsPassword != 0
                ? "This login has no password yet. Choose one, at least " + Passwords.SHORTEST
                  + " characters, type it twice, then press Choose password and log in."
                : "Type your user name and password. To change your password, type the new one twice as well.";
    }

    @Override
    public List<Section> sections() {
        return List.of(Section.of("", Field.text(NAME, "User name").required(), Field.password(PASSWORD, "Password")),
                Section.of("New password", Field.password(NEW, "New password").hint("only to change it"),
                        Field.password(AGAIN, "New password again")));
    }

    @Override
    public Set<String> locked() {
        return needsPassword != 0 ? Set.of(PASSWORD) : Set.of();
    }

    @Override
    public List<Action> actions() {
        return List.of(Action.primary("login", needsPassword != 0 ? "Choose password and log in" : "Log in", v -> logIn()));
    }

    @Override
    public Outcome changed(String key) {
        // The box also says this when it only loses the keyboard, as it does when the help opens.
        if (key.equals(NAME) && !values.text(NAME).equals(askedFor)) {
            needsPassword = 0;
        }
        return Outcome.NOTHING;
    }

    /** Whether the page is waiting for a new password, so the view can relabel its button. */
    public boolean choosingPassword() {
        return needsPassword != 0;
    }

    private Outcome logIn() throws Exception {
        String name = values.text(NAME);
        if (name.isEmpty()) {
            return Outcome.problem("Type your user name.");
        }
        char[] password = values.password(PASSWORD);
        char[] fresh = values.password(NEW);
        char[] again = values.password(AGAIN);
        try {
            if (needsPassword != 0 || fresh.length > 0) {
                String problem = Passwords.problem(fresh, again);
                if (!problem.isEmpty()) {
                    return Outcome.problem(problem);
                }
            }
            LoginResult result = store.login(name, password);
            if (result instanceof LoginResult.NeedsPassword && !mayChooseFirst) {
                Passwords.matchNobody(password);
                result = new LoginResult.Refused(TrackerStore.REFUSED);   // the same answer as for a wrong password
            }
            if (result instanceof LoginResult.NeedsPassword needs) {
                if (fresh.length > 0) {
                    store.setPassword(needs.accessControlId(), fresh);
                    result = store.login(name, fresh);
                } else {
                    needsPassword = needs.accessControlId();
                    askedFor = name;
                    return Outcome.info("Choose a password for " + needs.loginName() + ".");
                }
            } else if (result instanceof LoginResult.In in && fresh.length > 0) {
                store.setPassword(in.session().accessControlId(), fresh);
            }
            if (result instanceof LoginResult.Refused refused) {
                values.clear(PASSWORD);
                return Outcome.problem(refused.reason());
            }
            Session session = ((LoginResult.In) result).session();
            values.clear(PASSWORD, NEW, AGAIN);
            needsPassword = 0;
            tracker.logIn(session);
            loggedIn.accept(session);
            return Outcome.done("Logged in as " + session.who() + ".");
        } finally {
            Arrays.fill(password, '\0');
            Arrays.fill(fresh, '\0');
            Arrays.fill(again, '\0');
        }
    }
}
