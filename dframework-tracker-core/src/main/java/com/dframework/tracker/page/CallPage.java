package com.dframework.tracker.page;

import com.dframework.tracker.AccessFlag;
import com.dframework.tracker.Session;
import com.dframework.tracker.Tracker;
import com.dframework.tracker.data.Address;
import com.dframework.tracker.data.Call;
import com.dframework.tracker.data.Choice;
import com.dframework.tracker.data.Comment;
import com.dframework.tracker.data.Customer;
import com.dframework.tracker.data.GlobalSetting;
import com.dframework.tracker.data.Lookup;
import com.dframework.tracker.data.TimeLine;
import com.dframework.tracker.data.TrackerStore;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Log Call and Open Call, as Tracker Two's {@code frmLog} and {@code frmLogOpen} were: a call, who it's for and who
 * owns it, its comments, and the time spent on it. Open Call finds calls first, by number or by customer, as
 * {@code frmReferenceOpener} did, and steps through a customer's calls.
 */
public final class CallPage extends Page {

    /** Which of the two screens it is. */
    public enum Mode {
        LOG, OPEN
    }

    public static final String NUMBER = "find.number", FIND_CUSTOMER = "find.customer", OPEN_ONLY = "find.openOnly",
            NEWEST = "find.newest";
    public static final String REF = "ref", LOGGED = "logged", LOGGED_BY = "loggedBy", CUSTOMER = "customer",
            CONTACT = "contact", OWNER = "owner", STATUS = "status", PRIORITY = "priority", CATEGORY = "category",
            DUE = "due", DESCRIPTION = "description";
    public static final String PHONE = "customer.phone", EMAIL = "customer.email", ADDRESS = "customer.address";
    public static final String COMMENT = "comment.new", COMMENTS = "comments";
    public static final String TIME_DATE = "time.date", TIME_START = "time.start", TIME_FINISH = "time.finish",
            TIME_DESCRIPTION = "time.description", TIME_DONE = "time.completed", TIME = "time";

    private static final List<String> CALL_FIELDS = List.of(CUSTOMER, CONTACT, OWNER, STATUS, PRIORITY, CATEGORY, DUE,
            DESCRIPTION);

    private final Mode mode;
    private final Session me;
    private Call call;
    private List<Integer> found = List.of();
    private int position;

    public CallPage(Tracker tracker, Session me, Mode mode) {
        super(tracker);
        this.me = me;
        this.mode = mode;
    }

    @Override
    public String title() {
        return mode == Mode.LOG ? "Log a Call" : "Open a Call";
    }

    @Override
    public String intro() {
        if (mode == Mode.LOG) {
            return call == null ? "Who called, about what, and who owns it. Log it to give it a number; then add comments "
                    + "and time." : "Call " + call.id() + " is logged. Add comments and time, or change it and save.";
        }
        if (call == null) {
            return "Type a call's number, or choose a customer to step through their calls, then press Find.";
        }
        return found.size() > 1 ? "Call " + call.id() + ", " + (position + 1) + " of " + found.size() + " for this customer."
                : "Call " + call.id() + ".";
    }

    @Override
    public List<Section> sections() {
        List<Section> sections = new ArrayList<>();
        if (mode == Mode.OPEN) {
            sections.add(Section.twoColumns("Find", Field.number(NUMBER, "Call number"),
                    Field.choice(FIND_CUSTOMER, "Customer", v -> Picks.first("", store.customerChoices(true))),
                    Field.check(OPEN_ONLY, "Open calls only"), Field.check(NEWEST, "Newest first")));
        }
        sections.add(Section.twoColumns("Call", Field.shown(REF, "Reference"), Field.shown(LOGGED, "Logged"),
                Field.shown(LOGGED_BY, "Logged by"),
                Field.choice(CUSTOMER, "Customer", v -> Picks.keeping(store.customerChoices(false), v.id(CUSTOMER),
                        store.customerName(v.id(CUSTOMER)))).required(),
                Field.choice(CONTACT, "Contact", v -> Picks.first("", store.contactsOf(v.id(CUSTOMER)))),
                Field.choice(OWNER, "Responsible", v -> Picks.keeping(store.people(), v.id(OWNER),
                        store.personName(v.id(OWNER)))).required(),
                Field.choice(STATUS, "Status", v -> store.choices(Lookup.CALL_STATUS)).required(),
                Field.choice(PRIORITY, "Priority", v -> store.choices(Lookup.PRIORITY)).required(),
                Field.choice(CATEGORY, "Category", v -> Picks.first("", store.choices(Lookup.CATEGORY))).required(),
                Field.dateTime(DUE, "Due").hint("only if it has a due date")));
        sections.add(Section.of("", Field.longText(DESCRIPTION, "Description").required()));
        sections.add(Section.twoColumns("Customer details", Field.shown(PHONE, "Telephone"), Field.shown(EMAIL, "Email"),
                Field.shown(ADDRESS, "Address")));
        sections.add(Section.of("Add a comment", Field.longText(COMMENT, "Comment")));
        sections.add(Section.twoColumns("Add time spent on this call", Field.date(TIME_DATE, "Date"),
                Field.time(TIME_START, "Start"), Field.time(TIME_FINISH, "Finish"), Field.check(TIME_DONE, "Completed"),
                Field.text(TIME_DESCRIPTION, "What was done")));
        return sections;
    }

    @Override
    public List<Section> header() {
        List<Section> all = sections();
        return mode == Mode.OPEN ? List.of(all.get(0)) : List.of();
    }

    /** As Tracker Two's tabs: the call, its comments, its time, and its customer. */
    @Override
    public List<Tab> tabs() {
        List<Section> all = sections();
        int at = mode == Mode.OPEN ? 1 : 0;
        List<Table> tables = tables();
        return List.of(new Tab("Call", List.of(all.get(at), all.get(at + 1)), List.of()),
                new Tab("Comments", List.of(all.get(at + 3)), List.of(tables.get(0))),
                new Tab("Time", List.of(all.get(at + 4)), List.of(tables.get(1))),
                new Tab("Customer details", List.of(all.get(at + 2)), List.of()));
    }

    @Override
    public List<Table> tables() {
        return List.of(new Table(COMMENTS, "Comments", List.of(new Column("time", "When", 16), new Column("by", "By", 14),
                        new Column("details", "Comment", 50)), v -> comments(), "No comments yet.", ""),
                new Table(TIME, "Time spent", List.of(new Column("date", "Date", 11), new Column("start", "Start", 6),
                        new Column("finish", "Finish", 6), new Column("duration", "Hours", 6), new Column("who", "Who", 14),
                        new Column("description", "What was done", 30)), v -> time(), "No time on this call yet.", ""));
    }

    @Override
    public List<Action> actions() {
        List<Action> actions = new ArrayList<>();
        if (mode == Mode.LOG) {
            actions.add(Action.primary("log", "Log call", v -> logCall()));
            actions.add(Action.normal("new", "New call", v -> newCall()));
        } else {
            actions.add(Action.primary("find", "Find", v -> find()));
            actions.add(Action.normal("previous", "Previous", v -> step(-1)));
            actions.add(Action.normal("next", "Next", v -> step(1)));
        }
        actions.add(Action.normal("save", "Save changes", v -> save()));
        actions.add(Action.normal("comment", "Add comment", v -> addComment()));
        actions.add(Action.normal("time", "Add time", v -> addTime()));
        return actions;
    }

    @Override
    public void opened() throws SQLException {
        values.put(OPEN_ONLY, true).put(NEWEST, true);
        if (mode == Mode.LOG) {
            newCall();
        } else {
            values.put(TIME_DATE, tracker.now().toLocalDate());
        }
    }

    @Override
    public Outcome request(Map<String, Object> request) throws SQLException {
        if (request.get("call") instanceof Integer number) {
            found = List.of(number);
            position = 0;
            return load(number);
        }
        return Outcome.NOTHING;
    }

    @Override
    public Outcome changed(String key) throws SQLException {
        if (key.equals(CUSTOMER)) {
            values.clear(CONTACT);
            showCustomer();
        }
        return Outcome.NOTHING;
    }

    @Override
    public Set<String> locked() {
        Set<String> locked = new HashSet<>();
        if (call == null && mode == Mode.OPEN || call != null && !mayChange()) {
            locked.addAll(CALL_FIELDS);
        }
        if (call != null && !editableDescription()) {
            locked.add(DESCRIPTION);
        }
        if (call == null) {
            locked.addAll(List.of(COMMENT, TIME_DATE, TIME_START, TIME_FINISH, TIME_DESCRIPTION, TIME_DONE));
        }
        return locked;
    }

    @Override
    public Set<String> disabled() {
        Set<String> disabled = new HashSet<>();
        if (call == null) {
            disabled.addAll(List.of("save", "comment", "time"));
        } else {
            disabled.add("log");
            if (!mayChange()) {
                disabled.add("save");
            }
        }
        if (position <= 0) {
            disabled.add("previous");
        }
        if (position >= found.size() - 1) {
            disabled.add("next");
        }
        return disabled;
    }

    /** The call shown, if any. */
    public Call call() {
        return call;
    }

    private boolean mayChange() {
        return me.may(AccessFlag.EDIT_STUFF) || call.ownerId() == me.employeeId() || call.loggedById() == me.employeeId();
    }

    private boolean editableDescription() {
        try {
            return store.globalFlag(GlobalSetting.EDITABLE_COMMENTS);
        } catch (SQLException e) {
            return false;
        }
    }

    private Outcome newCall() throws SQLException {
        call = null;
        found = List.of();
        position = 0;
        values.clear(REF, CUSTOMER, CONTACT, CATEGORY, DUE, DESCRIPTION, COMMENT, TIME_START, TIME_FINISH,
                TIME_DESCRIPTION, TIME_DONE, PHONE, EMAIL, ADDRESS);
        values.put(LOGGED, tracker.now()).put(LOGGED_BY, me.name()).put(OWNER, me.employeeId())
                .put(STATUS, TrackerStore.OPEN).put(PRIORITY, 3).put(TIME_DATE, tracker.now().toLocalDate());
        return Outcome.NOTHING;
    }

    private Outcome logCall() throws SQLException {
        String missing = missing(CUSTOMER, OWNER, STATUS, PRIORITY, CATEGORY, DESCRIPTION);
        if (!missing.isEmpty()) {
            return Outcome.problem(missing);
        }
        LocalDateTime now = tracker.now();
        Call fresh = fromFields(new Call(0, now, null, me.employeeId(), 0, 0, 0, 0, 0, 0, "", false));
        int id = store.logCall(new Call(0, now, fresh.due(), me.employeeId(), fresh.ownerId(), fresh.categoryId(),
                fresh.customerId(), fresh.contactId(), fresh.priorityId(), fresh.statusId(), fresh.description(),
                fresh.ownerId() == me.employeeId()));
        found = List.of(id);
        load(id);
        return Outcome.done("Logged call " + id + ". Its reference number is " + id + ".");
    }

    private Outcome save() throws SQLException {
        String missing = missing(CUSTOMER, OWNER, STATUS, PRIORITY, CATEGORY, DESCRIPTION);
        if (!missing.isEmpty()) {
            return Outcome.problem(missing);
        }
        Call changed = fromFields(call);
        store.updateCall(new Call(changed.id(), changed.logged(), changed.due(), changed.loggedById(), changed.ownerId(),
                changed.categoryId(), changed.customerId(), changed.contactId(), changed.priorityId(), changed.statusId(),
                changed.description(), changed.ownerId() == me.employeeId() && call.checked()));
        load(call.id());
        return Outcome.done("Saved call " + call.id() + ".");
    }

    private Call fromFields(Call base) {
        return new Call(base.id(), base.logged(), values.dateTime(DUE), base.loggedById(), values.id(OWNER),
                values.id(CATEGORY), values.id(CUSTOMER), values.id(CONTACT), values.id(PRIORITY), values.id(STATUS),
                values.text(DESCRIPTION), base.checked());
    }

    private Outcome addComment() throws SQLException {
        String text = values.text(COMMENT);
        if (text.isEmpty()) {
            return Outcome.problem("Type the comment first.");
        }
        store.addComment(call.id(), me.employeeId(), text, tracker.now());
        if (call.ownerId() != me.employeeId()) {
            store.setChecked(call.id(), false);
        }
        values.clear(COMMENT);
        load(call.id());
        return Outcome.done("Added the comment to call " + call.id() + ".");
    }

    private Outcome addTime() throws SQLException {
        if (values.date(TIME_DATE) == null || values.time(TIME_START) == null || values.time(TIME_FINISH) == null) {
            return Outcome.problem("The date, start and finish are needed.");
        }
        if (values.time(TIME_FINISH).isBefore(values.time(TIME_START))) {
            return Outcome.problem("The finish is before the start.");
        }
        store.addLine(new TimeLine(0, me.employeeId(), values.date(TIME_DATE), values.time(TIME_START),
                values.time(TIME_FINISH), values.text(TIME_DESCRIPTION), values.yes(TIME_DONE), null, null, call.id(), 0));
        values.clear(TIME_START, TIME_FINISH, TIME_DESCRIPTION, TIME_DONE);
        return Outcome.done("Added the time to call " + call.id() + ".");
    }

    private Outcome find() throws SQLException {
        Integer number = values.number(NUMBER);
        if (number != null) {
            found = List.of(number);
            position = 0;
            return load(number);
        }
        int customer = values.id(FIND_CUSTOMER);
        if (customer == 0) {
            return Outcome.problem("Type a call's number, or choose a customer.");
        }
        found = store.callsOf(customer, values.yes(OPEN_ONLY), values.yes(NEWEST));
        position = 0;
        if (found.isEmpty()) {
            call = null;
            return Outcome.info(store.customerName(customer) + " has no " + (values.yes(OPEN_ONLY) ? "open " : "") + "calls.");
        }
        load(found.get(0));
        return Outcome.info("Found " + found.size() + (found.size() == 1 ? " call" : " calls") + " for "
                + store.customerName(customer) + ".");
    }

    private Outcome step(int by) throws SQLException {
        int next = position + by;
        if (next < 0 || next >= found.size()) {
            return Outcome.NOTHING;
        }
        position = next;
        return load(found.get(position));
    }

    private Outcome load(int id) throws SQLException {
        var loaded = store.call(id);
        if (loaded.isEmpty()) {
            call = null;
            return Outcome.problem("There's no call " + id + ".");
        }
        call = loaded.get();
        if (call.ownerId() == me.employeeId() && !call.checked()) {
            store.setChecked(id, true);
            call = store.call(id).orElseThrow();
        }
        values.put(REF, call.id()).put(LOGGED, call.logged()).put(LOGGED_BY, store.personName(call.loggedById()))
                .put(CUSTOMER, call.customerId()).put(CONTACT, call.contactId()).put(OWNER, call.ownerId())
                .put(STATUS, call.statusId()).put(PRIORITY, call.priorityId()).put(CATEGORY, call.categoryId())
                .put(DUE, call.due()).put(DESCRIPTION, call.description());
        if (mode == Mode.OPEN) {
            values.put(NUMBER, call.id());
        }
        showCustomer();
        return Outcome.NOTHING;
    }

    private void showCustomer() throws SQLException {
        Customer customer = store.customer(values.id(CUSTOMER)).orElse(null);
        if (customer == null) {
            values.clear(PHONE, EMAIL, ADDRESS);
            return;
        }
        Address street = customer.street();
        values.put(PHONE, customer.telephone1()).put(EMAIL, customer.email()).put(ADDRESS, String.join(", ",
                java.util.stream.Stream.of(street.line1(), street.line2(), street.line3(), street.postCode())
                        .filter(s -> !s.isBlank()).toList()));
    }

    private List<Row> comments() throws SQLException {
        if (call == null) {
            return List.of();
        }
        List<Row> rows = new ArrayList<>();
        for (Comment comment : store.comments(call.id())) {
            Map<String, Object> cells = new LinkedHashMap<>();
            cells.put("time", comment.time());
            cells.put("by", comment.addedBy());
            cells.put("details", comment.details());
            rows.add(Row.of(comment.id(), cells));
        }
        return rows;
    }

    private List<Row> time() throws SQLException {
        if (call == null) {
            return List.of();
        }
        Map<Integer, String> names = new java.util.HashMap<>();
        for (Choice person : store.people()) {
            names.put(person.id(), person.text());
        }
        List<Row> rows = new ArrayList<>();
        for (TimeLine line : store.lines(0, null, null, call.id(), 0)) {
            Map<String, Object> cells = new LinkedHashMap<>();
            cells.put("date", line.date());
            cells.put("start", line.start());
            cells.put("finish", line.finish());
            cells.put("duration", line.duration());
            cells.put("who", names.getOrDefault(line.employeeId(), ""));
            cells.put("description", line.description());
            rows.add(Row.of(line.id(), cells));
        }
        return rows;
    }
}
