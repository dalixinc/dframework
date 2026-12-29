package com.dframework.tracker.page;

import com.dframework.tracker.AccessFlag;
import com.dframework.tracker.AccessTemplate;
import com.dframework.core.login.Passwords;
import com.dframework.tracker.Session;
import com.dframework.tracker.Tracker;
import com.dframework.tracker.data.Address;
import com.dframework.tracker.data.Lookup;
import com.dframework.tracker.data.TrackerStore;
import com.dframework.tracker.data.User;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Add User, as Tracker Two's {@code frmAdminEmployeeDetail} was: someone's name and details, and their login, access
 * level and password. Changing users needs Edit Employees; their access level, Set Access Control; their status,
 * Delete Employees.
 */
public final class UserPage extends Page {

    public static final String PICK = "pick", TITLE = "title", NUMBER = "number", FIRST = "first", LAST = "last",
            FRIENDLY = "friendly", EXTENSION = "extension", CELL = "cell", EMAIL = "email", LOGIN = "login",
            TEMPLATE = "template", ENABLED = "enabled", STATUS = "status", PASSWORD = "password", AGAIN = "again";

    private final Session me;
    private final AddressFields address = new AddressFields("address.");

    public UserPage(Tracker tracker, Session me) {
        super(tracker);
        this.me = me;
    }

    @Override
    public String title() {
        return "User Details";
    }

    @Override
    public String intro() {
        return values.id(PICK) == 0 ? "A new user. Give them a login and an access level, and a password if you can; "
                + "without one, they choose their own the first time they log in, on the computer Tracker Three runs on."
                : "Change what you need to, then save. Leave the password empty to keep it.";
    }

    @Override
    public List<Section> sections() {
        return List.of(Section.of("", Field.choice(PICK, "User", v -> Picks.first("New user", store.people()))),
                Section.twoColumns("Name", Field.choice(TITLE, "Title", v -> Picks.first("", store.choices(Lookup.TITLE))),
                        Field.text(NUMBER, "User number"), Field.text(FIRST, "First name").required(),
                        Field.text(LAST, "Last name").required(), Field.text(FRIENDLY, "Friendly name")),
                Section.twoColumns("Contact details", Field.text(EXTENSION, "Extension"), Field.text(CELL, "Cellphone"),
                        Field.text(EMAIL, "Email")),
                address.section("Address", store),
                Section.twoColumns("Login", Field.text(LOGIN, "Login name").required(),
                        Field.choice(TEMPLATE, "Access level", v -> store.templates()),
                        Field.choice(STATUS, "Status", v -> store.choices(Lookup.STATUS)), Field.check(ENABLED, "Enabled"),
                        Field.password(PASSWORD, "Password"), Field.password(AGAIN, "Password again")));
    }

    @Override
    public List<Action> actions() {
        return List.of(Action.primary("save", "Save", v -> save()), Action.normal("new", "New user", v -> clear()));
    }

    @Override
    public void opened() {
        clear();
    }

    @Override
    public Outcome request(Map<String, Object> request) throws Exception {
        if (request.get("user") instanceof Integer id) {
            values.put(PICK, id);
            return changed(PICK);
        }
        return Outcome.NOTHING;
    }

    @Override
    public Outcome changed(String key) throws Exception {
        if (key.equals(PICK)) {
            int id = values.id(PICK);
            if (id == 0) {
                return clear();
            }
            User user = store.user(id).orElse(null);
            if (user == null) {
                return Outcome.problem("There's no such user.");
            }
            values.put(TITLE, user.titleId()).put(NUMBER, user.number()).put(FIRST, user.firstName())
                    .put(LAST, user.lastName()).put(FRIENDLY, user.friendlyName()).put(EXTENSION, user.extension())
                    .put(CELL, user.cellPhone()).put(EMAIL, user.email()).put(LOGIN, user.loginName())
                    .put(TEMPLATE, user.templateId() == 0 ? AccessTemplate.WORKER.id() : user.templateId())
                    .put(ENABLED, user.enabled()).put(STATUS, user.statusId()).clear(PASSWORD, AGAIN);
            address.show(values, user.address());
        }
        return Outcome.NOTHING;
    }

    @Override
    public Set<String> locked() {
        Set<String> locked = new HashSet<>();
        if (!me.may(AccessFlag.EDIT_EMPLOYEES)) {
            locked.addAll(List.of(TITLE, NUMBER, FIRST, LAST, FRIENDLY, EXTENSION, CELL, EMAIL, LOGIN, TEMPLATE, ENABLED,
                    STATUS, PASSWORD, AGAIN));
            locked.addAll(Arrays.asList(address.keys()));
        }
        if (!me.may(AccessFlag.SET_ACCESS_CONTROL)) {
            locked.add(TEMPLATE);
        }
        if (!me.may(AccessFlag.DELETE_EMPLOYEES)) {
            locked.add(STATUS);
        }
        return locked;
    }

    @Override
    public Set<String> disabled() {
        return me.may(AccessFlag.EDIT_EMPLOYEES) ? Set.of() : Set.of("save", "new");
    }

    private Outcome clear() {
        values.clear(PICK, TITLE, NUMBER, FIRST, LAST, FRIENDLY, EXTENSION, CELL, EMAIL, LOGIN, PASSWORD, AGAIN);
        values.put(TEMPLATE, AccessTemplate.WORKER.id()).put(ENABLED, true).put(STATUS, TrackerStore.ACTIVE);
        address.show(values, Address.EMPTY);
        return Outcome.NOTHING;
    }

    private Outcome save() throws Exception {
        String missing = missing(FIRST, LAST, LOGIN);
        if (!missing.isEmpty()) {
            return Outcome.problem(missing);
        }
        char[] password = values.password(PASSWORD);
        char[] again = values.password(AGAIN);
        try {
            if (password.length > 0 || again.length > 0) {
                String problem = Passwords.problem(password, again);
                if (!problem.isEmpty()) {
                    return Outcome.problem(problem);
                }
            }
            int id = values.id(PICK);
            int template = values.id(TEMPLATE);
            if (id != 0 && !me.may(AccessFlag.SET_ACCESS_CONTROL)) {
                template = store.user(id).map(User::templateId).filter(t -> t != 0).orElse(AccessTemplate.WORKER.id());
            }
            int saved = store.saveUser(new User(id, values.text(NUMBER), values.id(TITLE), values.text(FIRST),
                    values.text(LAST), values.text(FRIENDLY), values.text(EXTENSION), values.text(CELL), values.text(EMAIL),
                    values.id(STATUS) == 0 ? TrackerStore.ACTIVE : values.id(STATUS), address.read(values),
                    values.text(LOGIN), template, values.yes(ENABLED)), password);
            values.put(PICK, saved);
            changed(PICK);
            return Outcome.done((id == 0 ? "Added " : "Saved ") + values.text(FIRST) + " " + values.text(LAST) + ".");
        } finally {
            Arrays.fill(password, '\0');
            Arrays.fill(again, '\0');
        }
    }
}
