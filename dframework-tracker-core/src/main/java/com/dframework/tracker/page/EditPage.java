package com.dframework.tracker.page;

import com.dframework.tracker.AccessFlag;
import com.dframework.tracker.Session;
import com.dframework.tracker.Tracker;
import com.dframework.tracker.data.Choice;
import com.dframework.tracker.data.Lookup;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Edit, as Tracker Two's {@code frmEditSelect} and its six editors were: the provinces, industries, groups,
 * countries, categories and areas other screens choose from. Deleting needs DeleteStuff, and only works for an entry
 * nothing uses.
 */
public final class EditPage extends Page {

    public static final String LIST = "list", ENTRIES = "entries", NAME = "name";

    private static final List<Lookup> LISTS = List.of(Lookup.PROVINCE, Lookup.INDUSTRY, Lookup.GROUP, Lookup.COUNTRY,
            Lookup.CATEGORY, Lookup.AREA);

    private final Session me;

    public EditPage(Tracker tracker, Session me) {
        super(tracker);
        this.me = me;
    }

    @Override
    public String title() {
        return "Edit System";
    }

    @Override
    public String intro() {
        return "Choose a list. Type a name and press Add, or choose an entry to rename or delete it.";
    }

    @Override
    public List<Section> sections() {
        List<Choice> lists = new ArrayList<>();
        for (int i = 0; i < LISTS.size(); i++) {
            lists.add(new Choice(i + 1, LISTS.get(i).plural()));
        }
        return List.of(Section.twoColumns("", Field.choice(LIST, "List", v -> lists), Field.text(NAME, "Name")));
    }

    @Override
    public List<Table> tables() {
        return List.of(new Table(ENTRIES, "", List.of(new Column("id", "Id", 5), new Column("name", "Name", 30),
                new Column("uses", "Used by", 8)), v -> rows(), "This list is empty.", ""));
    }

    @Override
    public List<Action> actions() {
        return List.of(Action.primary("add", "Add", v -> add()), Action.normal("rename", "Rename", v -> rename()),
                Action.danger("delete", "Delete", "Delete this entry?", v -> delete()));
    }

    @Override
    public void opened() {
        values.put(LIST, 1);
    }

    @Override
    public Outcome changed(String key) throws SQLException {
        if (key.equals(LIST)) {
            values.clear(ENTRIES, NAME);
        } else if (key.equals(ENTRIES)) {
            values.put(NAME, store.describe(lookup(), values.id(ENTRIES)));
        }
        return Outcome.NOTHING;
    }

    @Override
    public Set<String> disabled() {
        Set<String> disabled = new HashSet<>();
        if (values.id(ENTRIES) == 0) {
            disabled.addAll(List.of("rename", "delete"));
        }
        if (!me.may(AccessFlag.DELETE_STUFF)) {
            disabled.add("delete");
        }
        return disabled;
    }

    private Lookup lookup() {
        int list = values.id(LIST);
        return LISTS.get(list < 1 || list > LISTS.size() ? 0 : list - 1);
    }

    private Outcome add() throws SQLException {
        String name = values.text(NAME);
        if (name.isEmpty()) {
            return Outcome.problem("Type the name first.");
        }
        if (store.choices(lookup()).stream().anyMatch(choice -> choice.text().equalsIgnoreCase(name))) {
            return Outcome.problem(name + " is already there.");
        }
        values.put(ENTRIES, store.addLookup(lookup(), name));
        return Outcome.done("Added " + name + ".");
    }

    private Outcome rename() throws SQLException {
        String name = values.text(NAME);
        if (values.id(ENTRIES) == 0 || name.isEmpty()) {
            return Outcome.problem("Choose an entry, and type its new name.");
        }
        store.renameLookup(lookup(), values.id(ENTRIES), name);
        return Outcome.done("Renamed it " + name + ".");
    }

    private Outcome delete() throws SQLException {
        int id = values.id(ENTRIES);
        int uses = store.uses(lookup(), id);
        if (uses > 0) {
            return Outcome.problem("It can't be deleted: " + uses + (uses == 1 ? " record uses" : " records use") + " it.");
        }
        store.deleteLookup(lookup(), id);
        values.clear(ENTRIES, NAME);
        return Outcome.done("Deleted it.");
    }

    private List<Row> rows() throws SQLException {
        List<Row> rows = new ArrayList<>();
        for (Choice choice : store.choices(lookup())) {
            Map<String, Object> cells = new LinkedHashMap<>();
            cells.put("id", choice.id());
            cells.put("name", choice.text());
            cells.put("uses", store.uses(lookup(), choice.id()));
            rows.add(Row.of(choice.id(), cells));
        }
        return rows;
    }
}
