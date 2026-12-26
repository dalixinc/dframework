package com.dframework.tracker.page;

import com.dframework.tracker.Tracker;
import com.dframework.tracker.data.TrackerStore;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * One of Tracker Three's screens, described once for both Swing and JavaFX: sections of fields, tables and buttons,
 * with what's in the fields kept in {@link #values()}.
 *
 * <p>The view draws the {@link #header()} and the {@link #tabs()} once. Then, whenever it refreshes, it asks the
 * tables for their rows (so a table can work out a total for a field), then shows the values again, asks the choice
 * fields for their choices again, and asks which fields can be changed and which buttons used.
 * When the person changes a field, the view puts the new value in {@link #values()} and calls {@link #changed}; when
 * they press a button, it runs the action and shows its {@link Outcome}.
 */
public abstract class Page {

    protected final Tracker tracker;
    protected final TrackerStore store;
    protected final Values values = new Values();

    protected Page(Tracker tracker) {
        this.tracker = tracker;
        this.store = tracker.store();
    }

    /** Its heading. */
    public abstract String title();

    /** A sentence under the heading, saying what it's for, or {@code ""}. */
    public String intro() {
        return "";
    }

    public abstract List<Section> sections();

    public List<Table> tables() {
        return List.of();
    }

    public abstract List<Action> actions();

    /**
     * A tab of the page: some of its sections, then some of its tables.
     *
     * @param title the tab's name, or {@code ""} when the page has only one
     */
    public record Tab(String title, List<Section> sections, List<Table> tables) {
        public Tab {
            sections = List.copyOf(sections);
            tables = List.copyOf(tables);
        }
    }

    /** Sections shown above the tabs, whichever tab is chosen. None, usually. */
    public List<Section> header() {
        return List.of();
    }

    /** How the sections and tables are laid out: one tab, with no name, usually. */
    public List<Tab> tabs() {
        return List.of(new Tab("", sections(), tables()));
    }

    public Values values() {
        return values;
    }

    /** Called when the page is first shown, to fill in its fields. */
    public void opened() throws Exception {
    }

    /**
     * Called when another screen asks this one to show something, such as {@code {"call": 12}}.
     *
     * @return what to tell the person, if anything
     */
    public Outcome request(Map<String, Object> request) throws Exception {
        return Outcome.NOTHING;
    }

    /**
     * Called after the person changes a field. The page may change other values; the view then refreshes.
     *
     * @return what to tell the person, if anything
     */
    public Outcome changed(String key) throws Exception {
        return Outcome.NOTHING;
    }

    /** The fields that can't be changed now. */
    public Set<String> locked() {
        return Set.of();
    }

    /** The buttons that can't be used now. */
    public Set<String> disabled() {
        return Set.of();
    }

    /** What a required field that's empty says, or "" if they're all filled in. */
    protected String missing(String... keys) {
        for (Section section : sections()) {
            for (Field field : section.fields()) {
                for (String key : keys) {
                    if (field.key().equals(key) && isEmpty(field)) {
                        return field.label() + " is needed.";
                    }
                }
            }
        }
        return "";
    }

    private boolean isEmpty(Field field) {
        return switch (field.kind()) {
            case CHOICE -> values.id(field.key()) == 0;
            case TEXT, LONG_TEXT -> values.text(field.key()).isEmpty();
            default -> values.get(field.key()) == null;
        };
    }
}
