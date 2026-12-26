package com.dframework.tracker.page;

import com.dframework.tracker.AccessFlag;
import com.dframework.tracker.Screen;
import com.dframework.tracker.Session;
import com.dframework.tracker.Tracker;
import com.dframework.tracker.data.Choice;
import com.dframework.tracker.data.TimeLine;
import java.sql.SQLException;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The time sheet, as Tracker Two's {@code frmTimeSheet} was: the jobs someone did between two dates, for which customer
 * and call, with the kilometres driven, and the time added up. Lines are added and deleted here; Log Call and Open
 * Call add lines for their call.
 */
public final class TimeSheetPage extends Page {

    public static final String PERSON = "person", FROM = "from", TO = "to", TOTAL = "total", LINES = "lines";
    public static final String DATE = "line.date", START = "line.start", FINISH = "line.finish",
            DESCRIPTION = "line.description", CUSTOMER = "line.customer", CALL = "line.call", DONE = "line.completed",
            KM_IN = "line.kmIn", KM_OUT = "line.kmOut";

    private final Session me;
    /** Each line's call, by the line's id, from the rows last listed: 0 for a line with none. */
    private final Map<Integer, Integer> callOf = new HashMap<>();

    public TimeSheetPage(Tracker tracker, Session me) {
        super(tracker);
        this.me = me;
    }

    @Override
    public String title() {
        return "Time Sheet";
    }

    @Override
    public String intro() {
        return "Your jobs between two dates. Add a line below; choose a line to delete it. Double-click a line with a "
                + "call to open the call.";
    }

    @Override
    public List<Section> sections() {
        return List.of(Section.twoColumns("Show",
                Field.choice(PERSON, "Person", v -> me.may(AccessFlag.VIEW_ALL_CALLS)
                        ? Picks.first("Everyone", store.people()) : List.of(new Choice(me.employeeId(), me.name()))),
                Field.shown(TOTAL, "Total time"), Field.date(FROM, "From"), Field.date(TO, "To")),
                Section.twoColumns("Add a line", Field.date(DATE, "Date").required(), Field.text(DESCRIPTION, "What was done"),
                        Field.time(START, "Start").required(), Field.time(FINISH, "Finish").required(),
                        Field.choice(CUSTOMER, "Customer", v -> Picks.first("", store.customerChoices(false))),
                        Field.number(CALL, "Call number").hint("if it was for a call"),
                        Field.number(KM_IN, "Kilometres in"), Field.number(KM_OUT, "Kilometres out"),
                        Field.check(DONE, "Completed")));
    }

    @Override
    public List<Table> tables() {
        return List.of(new Table(LINES, "", List.of(new Column("date", "Date", 11), new Column("start", "Start", 6),
                new Column("finish", "Finish", 6), new Column("duration", "Hours", 6),
                new Column("description", "What was done", 28), new Column("completed", "Done", 5),
                new Column("customer", "Customer", 16), new Column("call", "Call", 5), new Column("kmIn", "Km in", 7),
                new Column("kmOut", "Km out", 7), new Column("who", "Who", 13)), v -> rows(),
                "No time between these dates.", "open"));
    }

    @Override
    public List<Action> actions() {
        return List.of(Action.primary("add", "Add line", v -> add()), Action.normal("open", "Open call", v -> open()),
                Action.danger("delete", "Delete line", "Delete this line from the time sheet?", v -> delete()));
    }

    @Override
    public void opened() {
        LocalDate today = tracker.now().toLocalDate();
        values.put(PERSON, me.employeeId()).put(FROM, today.minusDays(today.getDayOfWeek().getValue() - 1L).minusWeeks(1))
                .put(TO, today).put(DATE, today);
    }

    @Override
    public Set<String> locked() {
        return me.may(AccessFlag.VIEW_ALL_CALLS) ? Set.of(TOTAL) : Set.of(TOTAL, PERSON);
    }

    @Override
    public Set<String> disabled() {
        Set<String> off = new HashSet<>();
        if (values.id(LINES) == 0) {
            off.add("delete");
        }
        if (callOf.getOrDefault(values.id(LINES), 0) == 0 || !me.may(Screen.OPEN_CALL)) {
            off.add("open");
        }
        return off;
    }

    /** Opens the chosen line's call in Open Call, as My Calls does. */
    private Outcome open() {
        int call = callOf.getOrDefault(values.id(LINES), 0);
        if (call == 0) {
            return Outcome.problem("This line isn't for a call.");
        }
        if (!me.may(Screen.OPEN_CALL)) {
            return Outcome.problem("Your access level can't open calls.");
        }
        return Outcome.open(Screen.OPEN_CALL.pluginId(), Map.of("call", call));
    }

    private Outcome add() throws SQLException {
        if (values.date(DATE) == null || values.time(START) == null || values.time(FINISH) == null) {
            return Outcome.problem("The date, start and finish are needed.");
        }
        if (values.time(FINISH).isBefore(values.time(START))) {
            return Outcome.problem("The finish is before the start.");
        }
        Integer call = values.number(CALL);
        if (call != null && store.call(call).isEmpty()) {
            return Outcome.problem("There's no call " + call + ".");
        }
        Integer kmIn = values.number(KM_IN), kmOut = values.number(KM_OUT);
        if (kmIn != null && kmOut != null && kmOut < kmIn) {
            return Outcome.problem("Kilometres out is less than kilometres in.");
        }
        store.addLine(new TimeLine(0, me.employeeId(), values.date(DATE), values.time(START), values.time(FINISH),
                values.text(DESCRIPTION), values.yes(DONE), kmIn, kmOut, call == null ? 0 : call, values.id(CUSTOMER)));
        values.clear(START, FINISH, DESCRIPTION, CALL, KM_IN, KM_OUT, DONE);
        return Outcome.done("Added the line.");
    }

    private Outcome delete() throws SQLException {
        int id = values.id(LINES);
        if (id == 0) {
            return Outcome.problem("Choose a line first.");
        }
        if (store.lineOwner(id) != me.employeeId()) {
            return Outcome.problem("Only the person whose line it is can delete it.");
        }
        store.deleteLine(id);
        values.clear(LINES);
        return Outcome.done("Deleted the line.");
    }

    private List<Row> rows() throws SQLException {
        int person = me.may(AccessFlag.VIEW_ALL_CALLS) ? values.id(PERSON) : me.employeeId();
        Map<Integer, String> people = new HashMap<>();
        for (Choice choice : store.people()) {
            people.put(choice.id(), choice.text());
        }
        Map<Integer, String> customers = new HashMap<>();
        for (Choice choice : store.customerChoices(true)) {
            customers.put(choice.id(), choice.text());
        }
        Duration total = Duration.ZERO;
        List<Row> rows = new ArrayList<>();
        callOf.clear();
        for (TimeLine line : store.lines(person, values.date(FROM), values.date(TO), 0, 0)) {
            Map<String, Object> cells = new LinkedHashMap<>();
            cells.put("date", line.date());
            cells.put("start", line.start());
            cells.put("finish", line.finish());
            cells.put("duration", line.duration());
            cells.put("description", line.description());
            cells.put("completed", line.completed());
            cells.put("customer", customers.getOrDefault(line.customerId(), ""));
            cells.put("call", line.callId() == 0 ? "" : line.callId());
            cells.put("kmIn", line.kmIn());
            cells.put("kmOut", line.kmOut());
            cells.put("who", people.getOrDefault(line.employeeId(), ""));
            rows.add(Row.of(line.id(), cells));
            callOf.put(line.id(), line.callId());
            total = total.plus(line.duration());
        }
        values.put(TOTAL, total);
        return rows;
    }
}
