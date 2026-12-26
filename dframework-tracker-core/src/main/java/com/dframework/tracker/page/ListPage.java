package com.dframework.tracker.page;

import com.dframework.tracker.Screen;
import com.dframework.tracker.Session;
import com.dframework.tracker.Tracker;
import com.dframework.tracker.data.GlobalSetting;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * User List, Customer List and Contact List, as Tracker Two's {@code frmEmployeeList}, {@code frmCustomerList} and
 * {@code frmContactlist} were: everyone, with deleted ones shown if asked. Double-click opens one to change it.
 */
public final class ListPage extends Page {

    /** Which list. */
    public enum Of {
        USERS("User List", GlobalSetting.SHOW_DELETED_EMPLOYEES, Screen.ADD_USER, "user", "Users"),
        CUSTOMERS("Customer List", GlobalSetting.SHOW_DELETED_CUSTOMERS, Screen.ADD_CUSTOMER, "customer", "Customers"),
        CONTACTS("Contact List", GlobalSetting.SHOW_DELETED_CONTACTS, Screen.ADD_CONTACT, "contact", "Contacts");

        final String title;
        final GlobalSetting showDeleted;
        final Screen opens;
        final String request;
        final String plural;

        Of(String title, GlobalSetting showDeleted, Screen opens, String request, String plural) {
            this.title = title;
            this.showDeleted = showDeleted;
            this.opens = opens;
            this.request = request;
            this.plural = plural;
        }
    }

    public static final String DELETED = "showDeleted", ROWS = "rows";

    private final Session me;
    private final Of of;

    public ListPage(Tracker tracker, Session me, Of of) {
        super(tracker);
        this.me = me;
        this.of = of;
    }

    @Override
    public String title() {
        return of.title;
    }

    @Override
    public String intro() {
        return "Double-click a row to open it. Type in the search box to find one.";
    }

    @Override
    public List<Section> sections() {
        return List.of(Section.of("", Field.check(DELETED, "Show deleted " + of.plural.toLowerCase(java.util.Locale.ROOT))));
    }

    @Override
    public List<Table> tables() {
        List<Column> columns = switch (of) {
            case USERS -> List.of(new Column("Number", "User #", 7), new Column("Title", "Title", 5),
                    new Column("FirstName", "First name", 12), new Column("LastName", "Last name", 12),
                    new Column("Extension", "Extension", 8), new Column("CellPhone", "Cellphone", 12),
                    new Column("EMail", "Email", 22), new Column("LoginName", "Login", 10),
                    new Column("AccessLevel", "Access level", 12), new Column("Status", "Status", 8));
            case CUSTOMERS -> List.of(new Column("Id", "Cust #", 6), new Column("TradingName", "Trading name", 24),
                    new Column("KnownAs", "Known as", 14), new Column("Phone", "Telephone", 12),
                    new Column("CustomerGroup", "Group", 12), new Column("Industry", "Industry", 12),
                    new Column("Area", "Area", 8), new Column("Status", "Status", 8));
            case CONTACTS -> List.of(new Column("Id", "Cont #", 6), new Column("Title", "Title", 5),
                    new Column("FirstName", "First name", 12), new Column("LastName", "Last name", 12),
                    new Column("Customer", "Customer", 22), new Column("Phone", "Telephone", 12),
                    new Column("CellPhone", "Cellphone", 12), new Column("EMail", "Email", 22),
                    new Column("Status", "Status", 8));
        };
        return List.of(new Table(ROWS, "", columns, v -> rows(), "There's nothing to list.", "open"));
    }

    @Override
    public List<Action> actions() {
        return List.of(Action.primary("open", "Open", v -> open()), Action.normal("refresh", "Refresh", v -> Outcome.NOTHING));
    }

    @Override
    public void opened() throws SQLException {
        values.put(DELETED, store.globalFlag(of.showDeleted));
    }

    @Override
    public Set<String> disabled() {
        return values.id(ROWS) == 0 || !me.may(of.opens) ? Set.of("open") : Set.of();
    }

    private Outcome open() {
        int id = values.id(ROWS);
        return id == 0 ? Outcome.problem("Choose one first.") : Outcome.open(of.opens.pluginId(), Map.of(of.request, id));
    }

    private List<Row> rows() throws SQLException {
        List<Map<String, Object>> found = switch (of) {
            case USERS -> store.userRows(values.yes(DELETED));
            case CUSTOMERS -> store.customerRows(values.yes(DELETED));
            case CONTACTS -> store.contactRows(values.yes(DELETED));
        };
        List<Row> rows = new ArrayList<>();
        for (Map<String, Object> row : found) {
            rows.add(Row.of((Integer) row.get("Id"), row));
        }
        return rows;
    }
}
