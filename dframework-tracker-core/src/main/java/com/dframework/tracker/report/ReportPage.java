package com.dframework.tracker.report;

import com.dframework.tracker.AccessFlag;
import com.dframework.tracker.Session;
import com.dframework.tracker.Tracker;
import com.dframework.tracker.data.Call;
import com.dframework.tracker.data.CallFilter;
import com.dframework.tracker.data.Choice;
import com.dframework.tracker.data.Comment;
import com.dframework.tracker.data.Customer;
import com.dframework.tracker.data.Lookup;
import com.dframework.tracker.data.TimeLine;
import com.dframework.tracker.page.Action;
import com.dframework.tracker.page.Field;
import com.dframework.tracker.page.Formats;
import com.dframework.tracker.page.Kind;
import com.dframework.tracker.page.Outcome;
import com.dframework.tracker.page.Page;
import com.dframework.tracker.page.Section;
import java.sql.SQLException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * One of the seven reports: the options Tracker Two's report form offered, and Show report, which fills the report
 * with JasperReports. The filters, groupings, sorts and totals follow the old forms; the layout is plain, as the
 * Crystal layouts couldn't be read from the source.
 */
public final class ReportPage extends Page {

    public static final String STATUS = "status", FROM_NUMBER = "fromNumber", TO_NUMBER = "toNumber",
            FROM_NAME = "fromName", TO_NAME = "toName", FROM_POST = "fromPost", TO_POST = "toPost",
            INDUSTRY = "industry", GROUP = "group", AREA = "area", SORT = "sort", GROUP_BY = "groupBy",
            WHOSE = "whose", PERSON = "person", PERIOD = "period", FROM = "from", TO = "to", PRIORITY = "priority",
            CALL_STATUS = "callStatus", CUSTOMER = "customer", CALL = "call", OPEN_ONLY = "openOnly";

    /** The periods the old forms offered. */
    enum Period {
        THIS_DAY("This day"), PAST_WEEK("Past week"), WEEK_TO_DATE("Week to date"), ONE_MONTH("One month"),
        MONTH_TO_DATE("Month to date"), ALL("All dates"), BETWEEN("Between the dates below");

        final String text;

        Period(String text) {
            this.text = text;
        }

        int id() {
            return ordinal() + 1;
        }

        static Period of(int id) {
            return id < 1 || id > values().length ? ALL : values()[id - 1];
        }
    }

    private static final int OWNED_BY = 1, LOGGED_BY = 2;

    private final ReportKind kind;
    private final Session me;

    public ReportPage(Tracker tracker, Session me, ReportKind kind) {
        super(tracker);
        this.kind = kind;
        this.me = me;
    }

    public ReportKind kind() {
        return kind;
    }

    @Override
    public String title() {
        return kind.title() + " Report";
    }

    @Override
    public String intro() {
        return "Choose what to include, then press Show report. You can print it, or save it as a web page.";
    }

    @Override
    public List<Section> sections() {
        return switch (kind) {
            case CUSTOMERS, CUSTOMER_GROUPS -> customerSections();
            case CALL_SUMMARY, CALLS_BY_CUSTOMER, CALL_ANALYSIS -> callSections();
            case INDIVIDUAL_CALL -> List.of(Section.of("", Field.number(CALL, "Call number").required()));
            case TIME_SHEET -> timeSections();
        };
    }

    private List<Section> customerSections() {
        List<Field> first = new ArrayList<>();
        if (kind == ReportKind.CUSTOMER_GROUPS) {
            first.add(choice(GROUP_BY, "Group by", "Industry", "Group", "Area"));
        }
        first.add(Field.choice(STATUS, "Status", v -> pickFirst("Any", store.choices(Lookup.STATUS))));
        first.add(kind == ReportKind.CUSTOMERS
                ? choice(SORT, "Sort by", "Customer number", "Customer", "Address", "Town", "Post code", "Telephone")
                : choice(SORT, "Sort by", "Customer", "Customer number", "Contact person", "Telephone"));
        return List.of(new Section("Include", 2, first),
                Section.twoColumns("Only these", Field.number(FROM_NUMBER, "Customer numbers from"),
                        Field.number(TO_NUMBER, "to"), Field.text(FROM_NAME, "Names from").hint("such as A"),
                        Field.text(TO_NAME, "to").hint("such as M"), Field.text(FROM_POST, "Post codes from"),
                        Field.text(TO_POST, "to"),
                        Field.choice(INDUSTRY, "Industry", v -> pickFirst("All industries", store.choices(Lookup.INDUSTRY))),
                        Field.choice(GROUP, "Group", v -> pickFirst("All groups", store.choices(Lookup.GROUP))),
                        Field.choice(AREA, "Area", v -> pickFirst("All areas", store.choices(Lookup.AREA)))));
    }

    private List<Section> callSections() {
        List<Field> fields = new ArrayList<>();
        if (kind == ReportKind.CALL_ANALYSIS) {
            fields.add(choice(GROUP_BY, "Group by", "Owner", "Customer", "Logged by", "Category"));
        }
        if (kind == ReportKind.CALLS_BY_CUSTOMER) {
            fields.add(Field.choice(CUSTOMER, "Customer", v -> pickFirst("All customers", store.customerChoices(true))));
        }
        fields.add(choice(WHOSE, "Calls", "Owned by", "Logged by"));
        fields.add(Field.choice(PERSON, "Person", v -> me.may(AccessFlag.VIEW_ALL_CALLS)
                ? pickFirst("Everyone", store.people()) : List.of(new Choice(me.employeeId(), me.name()))));
        fields.add(Field.choice(CALL_STATUS, "Status", v -> pickFirst("Any", store.choices(Lookup.CALL_STATUS))));
        fields.add(Field.choice(PRIORITY, "Priority", v -> pickFirst("Any", store.choices(Lookup.PRIORITY))));
        fields.add(Field.check(OPEN_ONLY, "Open calls only"));
        if (kind != ReportKind.CALLS_BY_CUSTOMER) {
            fields.add(choice(SORT, "Sort by", "Newest first", "Reference", "Owner", "Customer", "Description",
                    "Logged by", "Priority", "Status"));
        }
        return List.of(new Section("Include", 2, fields), periodSection(kind == ReportKind.CALL_SUMMARY
                ? List.of(Period.THIS_DAY, Period.PAST_WEEK, Period.ALL, Period.BETWEEN) : List.of(Period.values())));
    }

    private List<Section> timeSections() {
        return List.of(Section.twoColumns("Include", choice(GROUP_BY, "By", "Employee", "Customer"),
                        Field.choice(PERSON, "Person", v -> me.may(AccessFlag.VIEW_ALL_CALLS)
                                ? pickFirst("Everyone", store.people()) : List.of(new Choice(me.employeeId(), me.name()))),
                        Field.choice(CUSTOMER, "Customer", v -> pickFirst("All customers", store.customerChoices(true))),
                        choice(SORT, "Sort by", "Date", "Employee", "Customer", "Start", "Finish", "Hours",
                                "What was done", "Kilometres")),
                periodSection(List.of(Period.values())));
    }

    private Section periodSection(List<Period> periods) {
        List<Choice> choices = periods.stream().map(p -> new Choice(p.id(), p.text)).toList();
        return Section.twoColumns("When", Field.choice(PERIOD, "Period", v -> choices), Field.space("blank"),
                Field.date(FROM, "From"), Field.date(TO, "To"));
    }

    @Override
    public List<Action> actions() {
        return List.of(Action.primary("show", "Show report", v -> show()));
    }

    @Override
    public void opened() {
        values.put(SORT, 1).put(GROUP_BY, 1).put(WHOSE, OWNED_BY).put(PERIOD, Period.ALL.id())
                .put(PERSON, me.may(AccessFlag.VIEW_ALL_CALLS) ? 0 : me.employeeId());
        if (kind == ReportKind.CUSTOMERS || kind == ReportKind.CUSTOMER_GROUPS) {
            values.put(STATUS, 1);
        }
        if (kind == ReportKind.CALL_SUMMARY) {
            values.put(PERIOD, Period.PAST_WEEK.id());
        }
        if (kind == ReportKind.TIME_SHEET) {
            values.put(PERIOD, Period.WEEK_TO_DATE.id());
        }
    }

    @Override
    public Outcome request(Map<String, Object> request) throws Exception {
        if (kind == ReportKind.INDIVIDUAL_CALL && request.get("call") instanceof Integer number) {
            values.put(CALL, number);
            return show();
        }
        return Outcome.NOTHING;
    }

    @Override
    public Set<String> locked() {
        Set<String> locked = new java.util.HashSet<>(Set.of("blank"));
        if (!me.may(AccessFlag.VIEW_ALL_CALLS)) {
            locked.add(PERSON);
        }
        if (Period.of(values.id(PERIOD)) != Period.BETWEEN) {
            locked.addAll(List.of(FROM, TO));
        }
        return locked;
    }

    /** Fills the report with what's chosen. */
    public Outcome show() throws Exception {
        if (kind == ReportKind.INDIVIDUAL_CALL && values.number(CALL) == null) {
            return Outcome.problem("Type the call's number.");
        }
        if (Period.of(values.id(PERIOD)) == Period.BETWEEN && (values.date(FROM) == null || values.date(TO) == null)) {
            return Outcome.problem("Type both dates, or choose another period.");
        }
        List<Map<String, ?>> rows = rows();
        if (kind == ReportKind.INDIVIDUAL_CALL && rows.isEmpty()) {
            return Outcome.problem("There's no call " + values.number(CALL) + ".");
        }
        var print = Reports.fill(kind, rows, options(), "Printed " + Formats.show(tracker.now()) + " by " + me.name());
        return Outcome.report(print, rows.isEmpty() ? "Nothing matches these options." : "");
    }

    /** The report's rows for what's chosen, as its design's fields name them. */
    public List<Map<String, ?>> rows() throws SQLException {
        return switch (kind) {
            case CUSTOMERS -> customers(false);
            case CUSTOMER_GROUPS -> customers(true);
            case CALL_SUMMARY, CALL_ANALYSIS -> calls();
            case CALLS_BY_CUSTOMER -> callsWithComments();
            case INDIVIDUAL_CALL -> individualCall();
            case TIME_SHEET -> timeSheet();
        };
    }

    // ---------------------------------------------------------------- customers

    private List<Map<String, ?>> customers(boolean grouped) throws SQLException {
        Integer fromNumber = values.number(FROM_NUMBER), toNumber = values.number(TO_NUMBER);
        String fromName = values.text(FROM_NAME).toLowerCase(Locale.ROOT), toName = values.text(TO_NAME).toLowerCase(Locale.ROOT);
        String fromPost = values.text(FROM_POST), toPost = values.text(TO_POST);
        List<Map<String, Object>> found = new ArrayList<>();
        for (Map<String, Object> c : store.customerReportRows(values.id(STATUS))) {
            int number = (Integer) c.get("CustomerAID");
            String name = ((String) c.get("TradingName")).toLowerCase(Locale.ROOT);
            String post = (String) c.get("PostCode");
            if (fromNumber != null && number < fromNumber || toNumber != null && number > toNumber
                    || !fromName.isEmpty() && name.compareTo(fromName) < 0
                    || !toName.isEmpty() && !name.startsWith(toName) && name.compareTo(toName) > 0
                    || !fromPost.isEmpty() && post.compareTo(fromPost) < 0 || !toPost.isEmpty() && post.compareTo(toPost) > 0
                    || values.id(INDUSTRY) != 0 && !Integer.valueOf(values.id(INDUSTRY)).equals(c.get("IndustryAID"))
                    || values.id(GROUP) != 0 && !Integer.valueOf(values.id(GROUP)).equals(c.get("CustomerGroupAID"))
                    || values.id(AREA) != 0 && !Integer.valueOf(values.id(AREA)).equals(c.get("AreaAID"))) {
                continue;
            }
            Map<String, Object> row = new HashMap<>(c);
            String knownAs = (String) c.get("KnownAs");
            row.put("KnownAs", knownAs.isBlank() ? c.get("TradingName") : knownAs);
            row.put("Name", c.get("TradingName"));
            row.put("Address", Stream.of("Address1", "Address2", "Address3").map(k -> (String) c.get(k))
                    .filter(s -> !s.isBlank()).collect(Collectors.joining(", ")));
            row.put("Telephone", c.get("Telephone1"));
            if (grouped) {
                String[] by = switch (values.id(GROUP_BY)) {
                    case 2 -> new String[] {"CustomerGroup", "Group"};
                    case 3 -> new String[] {"Area", "Area"};
                    default -> new String[] {"Industry", "Industry"};
                };
                String key = (String) c.get(by[0]);
                row.put("GroupKey", key.isBlank() ? "No " + by[1].toLowerCase(Locale.ROOT) : by[1] + ": " + key);
            }
            found.add(row);
        }
        Comparator<Map<String, Object>> order = grouped
                ? by("GroupKey").thenComparing(by(switch (values.id(SORT)) {
                    case 2 -> "CustomerAID";
                    case 3 -> "ContactName";
                    case 4 -> "Telephone";
                    default -> "KnownAs";
                }))
                : by(switch (values.id(SORT)) {
                    case 2 -> "Name";
                    case 3 -> "Address1";
                    case 4 -> "Address3";
                    case 5 -> "PostCode";
                    case 6 -> "Telephone";
                    default -> "CustomerAID";
                });
        found.sort(order);
        return strings(found);
    }

    // ---------------------------------------------------------------- calls

    private CallFilter filter() {
        LocalDateTime[] range = range();
        int person = me.may(AccessFlag.VIEW_ALL_CALLS) ? values.id(PERSON) : me.employeeId();
        return new CallFilter(values.id(WHOSE) != LOGGED_BY, person, values.yes(OPEN_ONLY), range[0], range[1],
                values.id(CALL_STATUS), values.id(PRIORITY), values.id(CUSTOMER), 0);
    }

    private List<Map<String, ?>> calls() throws SQLException {
        List<Map<String, Object>> found = new ArrayList<>();
        for (Map<String, Object> call : store.callRows(filter())) {
            Map<String, Object> row = new HashMap<>(call);
            if (kind == ReportKind.CALL_ANALYSIS) {
                row.put("GroupKey", switch (values.id(GROUP_BY)) {
                    case 2 -> "Customer: " + call.get("Customer");
                    case 3 -> "Logged by " + call.get("LoggedBy");
                    case 4 -> "Category: " + call.get("Category");
                    default -> "Owner: " + call.get("Owner");
                });
            }
            found.add(row);
        }
        Comparator<Map<String, Object>> sort = switch (values.id(SORT)) {
            case 2 -> by("ReferenceAID");
            case 3 -> by("Owner");
            case 4 -> by("Customer");
            case 5 -> by("Description");
            case 6 -> by("LoggedBy");
            case 7 -> by("PriorityAID").reversed();
            case 8 -> by("CallStatus");
            default -> by("DateLogged").reversed();
        };
        found.sort(kind == ReportKind.CALL_ANALYSIS ? by("GroupKey").thenComparing(sort) : sort);
        return strings(found);
    }

    private List<Map<String, ?>> callsWithComments() throws SQLException {
        List<Map<String, Object>> calls = new ArrayList<>(store.callRows(filter()));
        calls.sort(by("Customer").thenComparing(by("DateLogged")));
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Map<String, Object> call : calls) {
            List<Comment> comments = store.comments((Integer) call.get("ReferenceAID"));
            for (int i = 0; i < Math.max(1, comments.size()); i++) {
                Map<String, Object> row = new HashMap<>(call);
                row.put("GroupKey", call.get("Customer"));
                addComment(row, i < comments.size() ? comments.get(i) : null);
                rows.add(row);
            }
        }
        return strings(rows);
    }

    private List<Map<String, ?>> individualCall() throws SQLException {
        int number = values.number(CALL);
        Call call = store.call(number).orElse(null);
        if (call == null) {
            return List.of();
        }
        Map<String, Object> base = store.callRows(CallFilter.ALL.withCustomer(call.customerId())).stream()
                .filter(row -> row.get("ReferenceAID").equals(number)).findFirst().orElseThrow();
        Customer customer = store.customer(call.customerId()).orElseThrow();
        List<Comment> comments = store.comments(number);
        List<Map<String, Object>> rows = new ArrayList<>();
        for (int i = 0; i < Math.max(1, comments.size()); i++) {
            Map<String, Object> row = new HashMap<>(base);
            row.put("Customer", customer.tradingName());
            row.put("KnownAs", customer.knownAs());
            addComment(row, i < comments.size() ? comments.get(i) : null);
            rows.add(row);
        }
        return strings(rows);
    }

    private static void addComment(Map<String, Object> row, Comment comment) {
        row.put("CommentTime", comment == null ? "" : Formats.show(comment.time()));
        row.put("AddedBy", comment == null ? "" : comment.addedBy());
        row.put("CommentDetails", comment == null ? "" : comment.details());
    }

    // ---------------------------------------------------------------- time sheets

    private List<Map<String, ?>> timeSheet() throws SQLException {
        LocalDateTime[] range = range();
        int person = me.may(AccessFlag.VIEW_ALL_CALLS) ? values.id(PERSON) : me.employeeId();
        Map<Integer, String> people = names(store.people());
        Map<Integer, String> customers = names(store.customerChoices(true));
        boolean byCustomer = values.id(GROUP_BY) == 2;
        List<Map<String, Object>> rows = new ArrayList<>();
        for (TimeLine line : store.lines(person, range[0] == null ? null : range[0].toLocalDate(),
                range[1] == null ? null : range[1].toLocalDate().minusDays(1), 0, values.id(CUSTOMER))) {
            String employee = people.getOrDefault(line.employeeId(), "");
            String customer = line.customerId() == 0 ? "" : customers.getOrDefault(line.customerId(), "");
            Map<String, Object> row = new HashMap<>();
            row.put("GroupKey", byCustomer ? (customer.isEmpty() ? "No customer" : customer) : employee);
            row.put("Other", byCustomer ? employee : customer);
            row.put("Employee", employee);
            row.put("Customer", customer);
            row.put("JobDate", line.date());
            row.put("Start", line.start());
            row.put("Finish", line.finish());
            row.put("Minutes", (int) line.duration().toMinutes());
            row.put("Hours", line.duration());
            row.put("Description", line.description());
            row.put("Completed", line.completed());
            row.put("Km", line.km());
            rows.add(row);
        }
        Comparator<Map<String, Object>> sort = switch (values.id(SORT)) {
            case 2 -> by("Employee");
            case 3 -> by("Customer");
            case 4 -> by("Start");
            case 5 -> by("Finish");
            case 6 -> by("Minutes");
            case 7 -> by("Description");
            case 8 -> by("Km");
            default -> by("JobDate").thenComparing(by("Start"));
        };
        rows.sort(by("GroupKey").thenComparing(sort));
        List<Map<String, ?>> shown = strings(rows);
        for (int i = 0; i < rows.size(); i++) {
            @SuppressWarnings("unchecked")
            Map<String, Object> row = (Map<String, Object>) shown.get(i);
            row.put("Minutes", rows.get(i).get("Minutes"));
        }
        return shown;
    }

    // ---------------------------------------------------------------- helpers

    /** The period chosen, as from (inclusive) and to (exclusive); {@code null} for open ends. */
    LocalDateTime[] range() {
        LocalDate today = tracker.now().toLocalDate();
        LocalDate tomorrow = today.plusDays(1);
        return switch (Period.of(values.id(PERIOD))) {
            case THIS_DAY -> new LocalDateTime[] {today.atStartOfDay(), tomorrow.atStartOfDay()};
            case PAST_WEEK -> new LocalDateTime[] {today.minusDays(6).atStartOfDay(), tomorrow.atStartOfDay()};
            case WEEK_TO_DATE -> new LocalDateTime[] {today.with(DayOfWeek.MONDAY).atStartOfDay(), tomorrow.atStartOfDay()};
            case ONE_MONTH -> new LocalDateTime[] {today.minusMonths(1).plusDays(1).atStartOfDay(), tomorrow.atStartOfDay()};
            case MONTH_TO_DATE -> new LocalDateTime[] {today.withDayOfMonth(1).atStartOfDay(), tomorrow.atStartOfDay()};
            case BETWEEN -> new LocalDateTime[] {values.date(FROM) == null ? null : values.date(FROM).atStartOfDay(),
                    values.date(TO) == null ? null : values.date(TO).plusDays(1).atStartOfDay()};
            case ALL -> new LocalDateTime[] {null, null};
        };
    }

    /** What's chosen, in words, for under the report's title. */
    String options() throws SQLException {
        List<String> parts = new ArrayList<>();
        for (Section section : sections()) {
            for (Field field : section.fields()) {
                if (field.label().isEmpty() || locked().contains(field.key()) && !field.key().equals(PERSON)) {
                    continue;
                }
                String shown = switch (field.kind()) {
                    case CHOICE -> field.choices().choices(values).stream().filter(c -> c.id() == values.id(field.key()))
                            .map(Choice::text).findFirst().orElse("");
                    case CHECK -> values.yes(field.key()) ? "yes" : "";
                    default -> field.kind() == Kind.SHOWN ? "" : values.text(field.key());
                };
                if (!shown.isEmpty()) {
                    parts.add(field.label() + ": " + shown);
                }
            }
        }
        return String.join("   \u00b7   ", parts);
    }

    private Field choice(String key, String label, String... texts) {
        List<Choice> choices = new ArrayList<>();
        for (int i = 0; i < texts.length; i++) {
            choices.add(new Choice(i + 1, texts[i]));
        }
        return Field.choice(key, label, v -> choices);
    }

    private static List<Choice> pickFirst(String text, List<Choice> choices) {
        List<Choice> all = new ArrayList<>();
        all.add(new Choice(0, text));
        all.addAll(choices);
        return all;
    }

    private static Map<Integer, String> names(List<Choice> choices) {
        return choices.stream().collect(Collectors.toMap(Choice::id, Choice::text, (a, b) -> a));
    }

    /** Orders by one value: numbers and dates as themselves, text without regard to case, blanks last. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Comparator<Map<String, Object>> by(String key) {
        Function<Map<String, Object>, Object> get = row -> row.get(key);
        return (a, b) -> {
            Object x = get.apply(a), y = get.apply(b);
            boolean xBlank = x == null || "".equals(x), yBlank = y == null || "".equals(y);
            if (xBlank || yBlank) {
                return Boolean.compare(xBlank, yBlank);
            }
            if (x instanceof String s && y instanceof String t) {
                return s.compareToIgnoreCase(t);
            }
            if (x instanceof Comparable c && x.getClass() == y.getClass()) {
                return c.compareTo(y);
            }
            return x.toString().compareToIgnoreCase(y.toString());
        };
    }

    /** Every value as the report shows it: the designs' fields are text, but for the minutes added up. */
    private static List<Map<String, ?>> strings(List<Map<String, Object>> rows) {
        List<Map<String, ?>> shown = new ArrayList<>(rows.size());
        for (Map<String, Object> row : rows) {
            Map<String, Object> strings = new LinkedHashMap<>();
            row.forEach((key, value) -> strings.put(key, Formats.show(value)));
            shown.add(strings);
        }
        return shown;
    }
}
