package com.dframework.tracker;

import java.util.Arrays;
import java.util.Optional;

/**
 * What an access template allows, as Tracker Two's {@code AccessFlag} table has it, with the same numbers.
 *
 * <p>Tracker Two's screens asked for a flag by its position, such as {@code gCollAllAccessFlags.Item(8)}. The
 * positions are the ids in order, so each constant keeps its id. {@link #INDIVIDUAL_CALL_REPORT} is new: the old bar
 * asked for a 25th flag that the old data doesn't have.
 */
public enum AccessFlag {
    LOGIN(1, "Login"),
    SET_SYSTEM_PARAMETERS(2, "Set System Parameters"),
    EDIT_EMPLOYEES(3, "Edit Employees"),
    EDIT_CONTACTS(4, "Edit Contacts"),
    EDIT_CUSTOMERS(5, "Edit Customers"),
    DELETE_CONTACTS(6, "Delete Contacts"),
    DELETE_CUSTOMERS(7, "Delete Customers"),
    LOG_CALLS(8, "Log Calls"),
    OPEN_CALLS(9, "Open Calls"),
    VIEW_ALL_CALLS(10, "View All Calls"),
    CALLS_BY_CUSTOMER_REPORT(11, "View RefsByCust Report (ADO Version)"),
    ADMIN_BAR(12, "Admin Bar"),
    DELETE_STUFF(13, "DeleteStuff"),
    CALL_SUMMARY_REPORT(14, "DailyCallsReport"),
    CUSTOMER_LIST_REPORT(15, "CustomerListReport"),
    CALL_ANALYSIS_REPORT(16, "OutstandingCallsReport"),
    TIME_SHEET_REPORT(17, "TimeSheetReport"),
    DELETE_EMPLOYEES(18, "Delete Employees"),
    VIEW_EMPLOYEES(19, "View Employees"),
    VIEW_CONTACTS(20, "View Contacts"),
    VIEW_CUSTOMERS(21, "View Customers"),
    EDIT_STUFF(22, "EditStuff"),
    SET_ACCESS_CONTROL(23, "Set Access Control"),
    CUSTOMER_GROUPS_REPORT(24, "CustomerListGroupReport"),
    INDIVIDUAL_CALL_REPORT(25, "Individual Call Report");

    private final int id;
    private final String flagName;

    AccessFlag(int id, String flagName) {
        this.id = id;
        this.flagName = flagName;
    }

    /** Its {@code AccessFlagAID}. */
    public int id() {
        return id;
    }

    /** Its {@code FlagName}, as Tracker Two has it. */
    public String flagName() {
        return flagName;
    }

    /** The flag with this id, if there is one. */
    public static Optional<AccessFlag> byId(int id) {
        return Arrays.stream(values()).filter(flag -> flag.id == id).findFirst();
    }
}
