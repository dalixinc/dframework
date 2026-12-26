package com.dframework.tracker.page;

import com.dframework.tracker.AccessFlag;
import com.dframework.tracker.Screen;
import com.dframework.tracker.Session;
import com.dframework.tracker.Tracker;
import com.dframework.tracker.TrackerSettings.Colour;
import com.dframework.tracker.data.CallFilter;
import com.dframework.tracker.data.Choice;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * My Calls, as Tracker Two's {@code frmMyCalls} was: the calls someone owns or logged, coloured by priority, with the
 * calls they haven't seen in bold. With View All Calls, anyone's calls. Double-click opens one in Open Call.
 */
public final class MyCallsPage extends Page {

    public static final String WHOSE = "whose", PERSON = "person", OPEN_ONLY = "openOnly", FROM = "from", TO = "to",
            CALLS = "calls";
    private static final int OWNED_BY = 1, LOGGED_BY = 2;

    private final Session me;

    public MyCallsPage(Tracker tracker, Session me) {
        super(tracker);
        this.me = me;
    }

    @Override
    public String title() {
        return "My Calls";
    }

    @Override
    public String intro() {
        return "Calls in bold have changed since their owner last opened them. Double-click a call to open it.";
    }

    @Override
    public List<Section> sections() {
        return List.of(Section.twoColumns("Show",
                Field.choice(WHOSE, "Calls", v -> List.of(new Choice(OWNED_BY, "Owned by"), new Choice(LOGGED_BY, "Logged by"))),
                Field.choice(PERSON, "Person", v -> me.may(AccessFlag.VIEW_ALL_CALLS)
                        ? Picks.first("Everyone", store.people()) : List.of(new Choice(me.employeeId(), me.name()))),
                Field.check(OPEN_ONLY, "Open calls only"), Field.date(FROM, "Logged from"), Field.date(TO, "Logged to")));
    }

    @Override
    public List<Table> tables() {
        return List.of(new Table(CALLS, "", List.of(new Column("ReferenceAID", "Ref #", 6),
                new Column("DateLogged", "Date", 15), new Column("Customer", "Customer", 18),
                new Column("Description", "Description", 32), new Column("Owner", "Owner", 13),
                new Column("LoggedBy", "Logged by", 13), new Column("Priority", "Priority", 8),
                new Column("CallStatus", "Call status", 9), new Column("Phone", "Telephone", 12)),
                v -> rows(), "No calls match.", "open"));
    }

    @Override
    public List<Action> actions() {
        return List.of(Action.primary("open", "Open call", v -> open()), Action.normal("refresh", "Refresh",
                v -> Outcome.NOTHING));
    }

    @Override
    public void opened() {
        values.put(WHOSE, OWNED_BY).put(PERSON, me.employeeId()).put(OPEN_ONLY, true);
    }

    @Override
    public Set<String> locked() {
        return me.may(AccessFlag.VIEW_ALL_CALLS) ? Set.of() : Set.of(PERSON);
    }

    @Override
    public Set<String> disabled() {
        return values.id(CALLS) == 0 || !me.may(Screen.OPEN_CALL) ? Set.of("open") : Set.of();
    }

    private Outcome open() {
        int id = values.id(CALLS);
        if (id == 0) {
            return Outcome.problem("Choose a call first.");
        }
        return Outcome.open(Screen.OPEN_CALL.pluginId(), Map.of("call", id));
    }

    private List<Row> rows() throws SQLException {
        int person = me.may(AccessFlag.VIEW_ALL_CALLS) ? values.id(PERSON) : me.employeeId();
        CallFilter filter = new CallFilter(values.id(WHOSE) != LOGGED_BY, person, values.yes(OPEN_ONLY),
                values.date(FROM) == null ? null : values.date(FROM).atStartOfDay(),
                values.date(TO) == null ? null : values.date(TO).plusDays(1).atStartOfDay(), 0, 0, 0, 0);
        List<Row> rows = new ArrayList<>();
        for (Map<String, Object> call : store.callRows(filter)) {
            boolean unseen = !(Boolean) call.get("Checked") && (Integer) call.get("OwnerAID") == me.employeeId();
            rows.add(new Row((Integer) call.get("ReferenceAID"), call,
                    unseen ? tracker.settings().colour(Colour.UNSEEN_CALL) : priorityColour((Integer) call.get("PriorityAID")),
                    unseen));
        }
        return rows;
    }

    private String priorityColour(int priority) {
        return switch (priority) {
            case 1 -> tracker.settings().colour(Colour.VERY_LOW_PRIORITY);
            case 2 -> tracker.settings().colour(Colour.LOW_PRIORITY);
            case 4 -> tracker.settings().colour(Colour.HIGH_PRIORITY);
            case 5 -> tracker.settings().colour(Colour.CRITICAL_PRIORITY);
            default -> "";
        };
    }
}
