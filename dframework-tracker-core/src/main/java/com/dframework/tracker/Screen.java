package com.dframework.tracker;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;

/**
 * Tracker Three's screens, one Cartridge each, in the groups and order of Tracker Two's live Outlook bar, with the
 * access flags each needs.
 *
 * <p>An item shows on the bar only if the person's access template has every flag it needs, as Tracker Two's
 * {@code LoadMenu} decided. The screen asks again when it opens, so a Cartridge put somewhere else is just as safe.
 */
public enum Screen {
    LOG_CALL("log-call", "Log Call", Group.LOGGING, "log-call", "Log a new call: who called, about what, and who owns it",
            AccessFlag.LOG_CALLS),
    OPEN_CALL("open-call", "Open Call", Group.LOGGING, "open-call", "Find a call by its number or its customer, and work on it",
            AccessFlag.OPEN_CALLS),
    MY_CALLS("my-calls", "My Calls", Group.LOGGING, "my-calls", "The calls you own or logged, coloured by priority"),
    TIME_SHEET("time-sheet", "Time Sheet", Group.LOGGING, "time-sheet", "Your time: the jobs you did, when and for whom"),

    CUSTOMERS_REPORT("report-customers", "Customers", Group.REPORTS, "table", "A report listing customers and their addresses",
            AccessFlag.CUSTOMER_LIST_REPORT),
    CUSTOMER_GROUPS_REPORT("report-customer-groups", "Customer Groups", Group.REPORTS, "table",
            "A report of customers by industry, with their group, area and contact", AccessFlag.CUSTOMER_GROUPS_REPORT),
    CALL_SUMMARY_REPORT("report-call-summary", "Call Summary", Group.REPORTS, "print", "A report summarising calls",
            AccessFlag.CALL_SUMMARY_REPORT),
    CALLS_BY_CUSTOMER_REPORT("report-calls-by-customer", "Calls by Cust", Group.REPORTS, "print",
            "A report of a customer's calls, with their comments", AccessFlag.CALLS_BY_CUSTOMER_REPORT),
    INDIVIDUAL_CALL_REPORT("report-individual-call", "Individual Call", Group.REPORTS, "print",
            "A report of one call and all its comments", AccessFlag.INDIVIDUAL_CALL_REPORT),
    CALL_ANALYSIS_REPORT("report-call-analysis", "Call Analysis", Group.REPORTS, "print",
            "A report of calls grouped by owner, customer, who logged them, or category", AccessFlag.CALL_ANALYSIS_REPORT),
    TIME_SHEET_REPORT("report-time-sheet", "Time Sheet", Group.REPORTS, "time-sheet",
            "A report of time sheets, by employee or by customer, with the time added up", AccessFlag.TIME_SHEET_REPORT),

    ADD_USER("add-user", "Add User", Group.ADMIN, "user", "Add a user, and their login", AccessFlag.ADMIN_BAR,
            AccessFlag.VIEW_EMPLOYEES),
    USER_LIST("user-list", "User List", Group.ADMIN, "users", "Everyone who uses Tracker Three", AccessFlag.ADMIN_BAR,
            AccessFlag.VIEW_EMPLOYEES),
    ADD_CUSTOMER("add-customer", "Add Cust", Group.ADMIN, "add", "Add a customer", AccessFlag.ADMIN_BAR,
            AccessFlag.VIEW_CUSTOMERS),
    CUSTOMER_LIST("customer-list", "Customer List", Group.ADMIN, "table", "Every customer", AccessFlag.ADMIN_BAR,
            AccessFlag.VIEW_CUSTOMERS),
    ADD_CONTACT("add-contact", "Add Contact", Group.ADMIN, "new", "Add a contact at a customer", AccessFlag.ADMIN_BAR,
            AccessFlag.VIEW_CONTACTS),
    CONTACT_LIST("contact-list", "Contact List", Group.ADMIN, "fields", "Every customer's contacts", AccessFlag.ADMIN_BAR,
            AccessFlag.VIEW_CONTACTS),
    EDIT("edit", "Edit", Group.ADMIN, "edit", "The lists other screens choose from: areas, categories, countries and more",
            AccessFlag.ADMIN_BAR, AccessFlag.VIEW_CONTACTS),
    SETTINGS("settings", "Edit Registry", Group.ADMIN, "settings", "Tracker Three's settings on this computer",
            AccessFlag.ADMIN_BAR, AccessFlag.SET_SYSTEM_PARAMETERS);

    /** The Outlook bar's groups, as Tracker Two named them. */
    public enum Group {
        LOGGING("Logging"), REPORTS("Reports"), ADMIN("Admin");

        private final String title;

        Group(String title) {
            this.title = title;
        }

        public String title() {
            return title;
        }
    }

    private final String key;
    private final String title;
    private final Group group;
    private final String iconId;
    private final String description;
    private final Set<AccessFlag> needs;

    Screen(String key, String title, Group group, String iconId, String description, AccessFlag... needs) {
        this.key = key;
        this.title = title;
        this.group = group;
        this.iconId = iconId;
        this.description = description;
        this.needs = needs.length == 0 ? Set.of() : Set.copyOf(EnumSet.of(needs[0], needs));
    }

    /** Such as "log-call". */
    public String key() {
        return key;
    }

    /** Its name on the bar, such as "Log Call". */
    public String title() {
        return title;
    }

    public Group group() {
        return group;
    }

    /** One of DFramework's icons. */
    public String iconId() {
        return iconId;
    }

    public String description() {
        return description;
    }

    /** Its Cartridge's id, such as {@code com.dframework.tracker.log-call}. */
    public String pluginId() {
        return TrackerInfo.ID_PREFIX + key;
    }

    /** The flags someone needs, all of them, to see it. */
    public Set<AccessFlag> needs() {
        return needs;
    }

    /** Whether someone with these flags may use it. */
    public boolean allowedWith(Set<AccessFlag> flags) {
        return flags.containsAll(needs);
    }

    /** The screen whose Cartridge has this id. */
    public static Optional<Screen> byPluginId(String pluginId) {
        return Arrays.stream(values()).filter(screen -> screen.pluginId().equals(pluginId)).findFirst();
    }
}
