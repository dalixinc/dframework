package com.dframework.tracker.report;

import com.dframework.tracker.Screen;
import java.util.Arrays;
import java.util.Optional;

/** The seven reports on Tracker Two's live Reports bar, each with its design in {@code src/main/reports}. */
public enum ReportKind {
    CUSTOMERS(Screen.CUSTOMERS_REPORT, "customers", "Customer List"),
    CUSTOMER_GROUPS(Screen.CUSTOMER_GROUPS_REPORT, "customer-groups", "Customers by Group"),
    CALL_SUMMARY(Screen.CALL_SUMMARY_REPORT, "call-summary", "Call Summary"),
    CALLS_BY_CUSTOMER(Screen.CALLS_BY_CUSTOMER_REPORT, "calls-by-customer", "Calls by Customer"),
    INDIVIDUAL_CALL(Screen.INDIVIDUAL_CALL_REPORT, "individual-call", "Individual Call"),
    CALL_ANALYSIS(Screen.CALL_ANALYSIS_REPORT, "call-analysis", "Call Analysis"),
    TIME_SHEET(Screen.TIME_SHEET_REPORT, "time-sheet", "Time Sheet");

    private final Screen screen;
    private final String design;
    private final String title;

    ReportKind(Screen screen, String design, String title) {
        this.screen = screen;
        this.design = design;
        this.title = title;
    }

    public Screen screen() {
        return screen;
    }

    /** Its compiled design, {@code <design>.jasper}, beside this class. */
    public String design() {
        return design;
    }

    /** The report's own title, printed at its top. */
    public String title() {
        return title;
    }

    public static Optional<ReportKind> of(Screen screen) {
        return Arrays.stream(values()).filter(kind -> kind.screen == screen).findFirst();
    }
}
