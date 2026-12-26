package com.dframework.tracker.web;

import com.dframework.tracker.data.Choice;
import com.dframework.tracker.page.Action;
import com.dframework.tracker.page.Column;
import com.dframework.tracker.page.Field;
import com.dframework.tracker.page.Formats;
import com.dframework.tracker.page.Kind;
import com.dframework.tracker.page.Outcome;
import com.dframework.tracker.page.Page;
import com.dframework.tracker.page.Row;
import com.dframework.tracker.page.Section;
import com.dframework.tracker.page.Table;
import com.dframework.tracker.page.Values;
import java.time.Duration;
import java.time.temporal.Temporal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * What the Swing {@code PageView} and the JavaFX {@code FxPageView} do with a page, for a browser: put in what was
 * typed, run a change or a button, and describe the page again, as JSON, for the browser to draw.
 *
 * <p>The page itself is the same object the desktop shows, so the rules (what's needed, what's locked, what a button
 * does, what a change fills in) are the desktop's, not a copy. A password is put in as typed and never sent back.
 */
final class PageState {

    private PageState() {
    }

    /** Every field on the page: its header, then each tab's sections. */
    static List<Field> fields(Page page) {
        List<Field> fields = new ArrayList<>();
        page.header().forEach(section -> fields.addAll(section.fields()));
        for (Page.Tab tab : page.tabs()) {
            tab.sections().forEach(section -> fields.addAll(section.fields()));
        }
        return fields;
    }

    /** Every table on the page, in each tab. */
    static List<Table> tables(Page page) {
        return page.tabs().stream().flatMap(tab -> tab.tables().stream()).toList();
    }

    /**
     * Puts what the browser sent into the page's values, as the desktop's fields do while someone types. A date,
     * time or number that can't be read is left empty, as on the desktop, and comes back in {@code wrong} with why,
     * and in {@code typed} as it was typed, so the browser can keep showing it.
     *
     * @param sent  by key: text for text, dates, times and numbers; a number for a choice or a table's chosen row;
     *              true or false for a tick box; text for a password
     */
    static void apply(Page page, Map<String, Object> sent, Map<String, String> wrong, Map<String, String> typed) {
        Values values = page.values();
        Set<String> locked = page.locked();
        for (Field field : fields(page)) {
            String key = field.key();
            if (!sent.containsKey(key) || field.kind() == Kind.SHOWN || locked.contains(key)) {
                continue;
            }
            Object value = sent.get(key);
            switch (field.kind()) {
                case CHOICE -> values.put(key, value instanceof Number n ? n.intValue() : 0);
                case CHECK -> values.put(key, Boolean.TRUE.equals(value));
                case PASSWORD -> values.put(key, value instanceof String s ? s.toCharArray() : new char[0]);
                default -> {
                    String text = value == null ? "" : String.valueOf(value);
                    try {
                        values.put(key, Formats.read(field.kind(), text));
                    } catch (IllegalArgumentException e) {
                        values.put(key, null);
                        wrong.put(key, e.getMessage());
                        typed.put(key, text);
                    }
                }
            }
        }
        for (Table table : tables(page)) {
            if (sent.get(table.key()) instanceof Number id) {
                values.put(table.key(), id.intValue());
            }
        }
    }

    /**
     * The page as the browser draws it, after an outcome, as the desktop's {@code refresh} then {@code say} show it.
     *
     * @param said    what to say on the message line, or empty
     * @param extra   added as they are, such as where to go next or a report to show
     */
    static Map<String, Object> describe(Page page, Outcome said, Map<String, String> wrong, Map<String, String> typed,
            Map<String, Object> extra) {
        Map<String, Object> out = new LinkedHashMap<>();
        Outcome message = said;
        Map<String, Object> values = new LinkedHashMap<>();
        Map<String, Object> body = new LinkedHashMap<>();
        try {
            body.put("title", page.title());
            body.put("intro", page.intro());
            body.put("header", sections(page.header(), page.values()));
            List<Object> tabs = new ArrayList<>();
            for (Page.Tab tab : page.tabs()) {
                Map<String, Object> t = new LinkedHashMap<>();
                t.put("title", tab.title());
                t.put("sections", sections(tab.sections(), page.values()));
                List<Object> tables = new ArrayList<>();
                for (Table table : tab.tables()) {
                    tables.add(table(table, page.values()));
                }
                t.put("tables", tables);
                tabs.add(t);
            }
            body.put("tabs", tabs);
            for (Field field : fields(page)) {
                if (!field.isSpace()) {
                    values.put(field.key(), shown(field, page.values(), typed));
                }
            }
            body.put("locked", List.copyOf(page.locked()));
            Set<String> disabled = page.disabled();
            List<Object> actions = new ArrayList<>();
            for (Action action : page.actions()) {
                Map<String, Object> a = new LinkedHashMap<>();
                a.put("key", action.key());
                a.put("label", action.label());
                a.put("style", action.style().name().toLowerCase(java.util.Locale.ROOT));
                a.put("confirm", action.confirm());
                a.put("disabled", disabled.contains(action.key()));
                actions.add(a);
            }
            body.put("actions", actions);
        } catch (Exception e) {
            message = Outcome.failed("Something went wrong: " + why(e));
        }
        out.putAll(body);
        out.put("values", values);
        out.put("wrong", Map.copyOf(wrong));
        if (message != null && !message.message().isEmpty()) {
            out.put("message", Map.of("text", message.message(), "tone", message.tone().name().toLowerCase(java.util.Locale.ROOT)));
        }
        out.putAll(extra);
        return out;
    }

    /** What went wrong, in words, as the desktop's views say it. */
    static String why(Exception e) {
        return e.getMessage() == null ? e.toString() : e.getMessage();
    }

    private static List<Object> sections(List<Section> sections, Values values) throws Exception {
        List<Object> out = new ArrayList<>();
        for (Section section : sections) {
            Map<String, Object> s = new LinkedHashMap<>();
            s.put("title", section.title());
            s.put("columns", section.columns());
            List<Object> fields = new ArrayList<>();
            for (Field field : section.fields()) {
                Map<String, Object> f = new LinkedHashMap<>();
                f.put("key", field.key());
                f.put("label", field.label());
                f.put("kind", field.kind().name().toLowerCase(java.util.Locale.ROOT).replace('_', '-'));
                f.put("mandatory", field.mandatory());
                f.put("hint", field.hint());
                if (field.kind() == Kind.CHOICE) {
                    List<Object> choices = new ArrayList<>();
                    for (Choice choice : field.choices().choices(values)) {
                        choices.add(Map.of("id", choice.id(), "text", choice.text()));
                    }
                    f.put("choices", choices);
                }
                fields.add(f);
            }
            s.put("fields", fields);
            out.add(s);
        }
        return out;
    }

    private static Object shown(Field field, Values values, Map<String, String> typed) {
        return switch (field.kind()) {
            case CHOICE -> values.id(field.key());
            case CHECK -> values.yes(field.key());
            case PASSWORD -> "";
            default -> Optional.ofNullable(typed.get(field.key())).orElseGet(() -> values.text(field.key()));
        };
    }

    private static Map<String, Object> table(Table table, Values values) throws Exception {
        Map<String, Object> t = new LinkedHashMap<>();
        t.put("key", table.key());
        t.put("title", table.title());
        List<Object> columns = new ArrayList<>();
        for (Column column : table.columns()) {
            columns.add(Map.of("key", column.key(), "title", column.title(), "width", column.width()));
        }
        t.put("columns", columns);
        List<Row> rows = table.rows().rows(values);
        int chosen = values.id(table.key());
        if (chosen != 0 && rows.stream().noneMatch(row -> row.id() == chosen)) {
            values.put(table.key(), 0);   // as the desktop's reload forgets a row that's gone
        }
        List<Object> out = new ArrayList<>();
        for (Row row : rows) {
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("id", row.id());
            Map<String, Object> cells = new LinkedHashMap<>();
            Map<String, Object> order = new LinkedHashMap<>();
            for (Column column : table.columns()) {
                Object value = row.get(column.key());
                cells.put(column.key(), Formats.show(value));
                order.put(column.key(), orderOf(value));
            }
            r.put("cells", cells);
            r.put("order", order);
            r.put("colour", row.colour());
            r.put("bold", row.bold());
            out.add(r);
        }
        t.put("rows", out);
        t.put("chosen", values.id(table.key()));
        t.put("empty", table.empty());
        t.put("opens", table.opens());
        return t;
    }

    /**
     * What a cell sorts by, as the desktop's tables sort: numbers as numbers, dates and times in time order, a
     * duration by its length, and text without regard to case. Blank is null, which the browser puts last.
     */
    static Object orderOf(Object value) {
        return switch (value) {
            case null -> null;
            case Integer i -> i.longValue();
            case Long l -> l;
            case Number n -> n.doubleValue();
            case Duration d -> d.toSeconds();
            case Temporal t -> t.toString();
            case Boolean b -> b ? 1L : 0L;
            default -> {
                String text = Formats.show(value);
                yield text.isEmpty() ? null : text.toLowerCase(java.util.Locale.ROOT);
            }
        };
    }
}
