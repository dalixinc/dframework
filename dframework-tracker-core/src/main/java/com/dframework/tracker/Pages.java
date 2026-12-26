package com.dframework.tracker;

import com.dframework.tracker.page.CallPage;
import com.dframework.tracker.page.ContactPage;
import com.dframework.tracker.page.CustomerPage;
import com.dframework.tracker.page.EditPage;
import com.dframework.tracker.page.ListPage;
import com.dframework.tracker.page.MyCallsPage;
import com.dframework.tracker.page.NotAllowedPage;
import com.dframework.tracker.page.Page;
import com.dframework.tracker.page.SettingsPage;
import com.dframework.tracker.page.TimeSheetPage;
import com.dframework.tracker.page.UserPage;
import com.dframework.tracker.report.ReportKind;
import com.dframework.tracker.report.ReportPage;

/** Makes each screen's page, for someone logged in, or says they may not use it. */
public final class Pages {

    private Pages() {
    }

    public static Page create(Screen screen, Tracker tracker, Session session) {
        if (!session.may(screen)) {
            return new NotAllowedPage(tracker, screen.title());
        }
        return switch (screen) {
            case LOG_CALL -> new CallPage(tracker, session, CallPage.Mode.LOG);
            case OPEN_CALL -> new CallPage(tracker, session, CallPage.Mode.OPEN);
            case MY_CALLS -> new MyCallsPage(tracker, session);
            case TIME_SHEET -> new TimeSheetPage(tracker, session);
            case ADD_USER -> new UserPage(tracker, session);
            case USER_LIST -> new ListPage(tracker, session, ListPage.Of.USERS);
            case ADD_CUSTOMER -> new CustomerPage(tracker, session);
            case CUSTOMER_LIST -> new ListPage(tracker, session, ListPage.Of.CUSTOMERS);
            case ADD_CONTACT -> new ContactPage(tracker, session);
            case CONTACT_LIST -> new ListPage(tracker, session, ListPage.Of.CONTACTS);
            case EDIT -> new EditPage(tracker, session);
            case SETTINGS -> new SettingsPage(tracker);
            default -> new ReportPage(tracker, session, ReportKind.of(screen).orElseThrow());
        };
    }
}
