package com.dframework.tracker;

import static org.assertj.core.api.Assertions.assertThat;

import com.dframework.tracker.page.CallPage;
import com.dframework.tracker.page.Formats;
import com.dframework.tracker.page.Kind;
import com.dframework.tracker.page.LoginPage;
import com.dframework.tracker.page.MyCallsPage;
import com.dframework.tracker.page.NotAllowedPage;
import com.dframework.tracker.page.Outcome;
import com.dframework.tracker.page.Page;
import com.dframework.tracker.page.Row;
import com.dframework.tracker.page.TimeSheetPage;
import com.dframework.tracker.data.TrackerStore;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PagesTest {

    @TempDir
    Path folder;

    @Test
    void loggingInAsksANewUserForAPasswordThenLetsThemIn() throws Exception {
        Tracker tracker = TestTracker.open(folder);
        AtomicReference<Session> in = new AtomicReference<>();
        LoginPage page = new LoginPage(tracker, in::set);
        page.values().put(LoginPage.NAME, "priya");
        assertThat(run(page, "login").message()).contains("Choose a password");
        assertThat(page.choosingPassword()).isTrue();
        page.changed(LoginPage.NAME);   // only left, not changed, as when the help opens
        assertThat(page.choosingPassword()).isTrue();
        page.values().put(LoginPage.NAME, "tom");
        page.changed(LoginPage.NAME);
        assertThat(page.choosingPassword()).isFalse();
        page.values().put(LoginPage.NAME, "priya");
        assertThat(run(page, "login").message()).contains("Choose a password");
        page.values().put(LoginPage.NEW, "short".toCharArray()).put(LoginPage.AGAIN, "short".toCharArray());
        assertThat(run(page, "login").tone()).isEqualTo(Outcome.Tone.WARNING);
        page.values().put(LoginPage.NEW, "long enough".toCharArray()).put(LoginPage.AGAIN, "long enough".toCharArray());
        assertThat(run(page, "login").tone()).isEqualTo(Outcome.Tone.SUCCESS);
        assertThat(in.get().loginName()).isEqualTo("priya");
        assertThat(tracker.session()).isPresent();
        assertThat(tracker.settings().lastUser()).isEqualTo("priya");
    }

    @Test
    void logACallThenCommentAndAddTime() throws Exception {
        Tracker tracker = TestTracker.open(folder);
        Session tom = TestTracker.login(tracker, "tom");
        CallPage page = (CallPage) open(Pages.create(Screen.LOG_CALL, tracker, tom));
        assertThat(run(page, "log").tone()).isEqualTo(Outcome.Tone.WARNING);
        page.values().put(CallPage.CUSTOMER, tracker.store().customerChoices(false).get(1).id())
                .put(CallPage.CATEGORY, 1).put(CallPage.DESCRIPTION, "Screen flickers");
        page.changed(CallPage.CUSTOMER);
        assertThat(page.values().text(CallPage.PHONE)).isNotEmpty();
        Outcome logged = run(page, "log");
        assertThat(logged.message()).startsWith("Logged call 13");
        assertThat(page.disabled()).contains("log").doesNotContain("comment");
        page.values().put(CallPage.COMMENT, "Swapped the cable.");
        run(page, "comment");
        page.values().put(CallPage.TIME_START, LocalTime.of(10, 0)).put(CallPage.TIME_FINISH, LocalTime.of(10, 30));
        run(page, "time");
        assertThat(page.tables().get(0).rows().rows(page.values())).hasSize(1);
        assertThat(page.tables().get(1).rows().rows(page.values())).hasSize(1);
    }

    @Test
    void openCallStepsThroughACustomersCalls() throws Exception {
        Tracker tracker = TestTracker.open(folder);
        Session alex = TestTracker.login(tracker, "alex");
        CallPage page = (CallPage) open(Pages.create(Screen.OPEN_CALL, tracker, alex));
        int kestrel = tracker.store().customerChoices(false).stream().filter(c -> c.text().equals("Kestrel"))
                .findFirst().orElseThrow().id();
        page.values().put(CallPage.FIND_CUSTOMER, kestrel).put(CallPage.OPEN_ONLY, false);
        assertThat(run(page, "find").message()).contains("Found 2 calls");
        int first = page.call().id();
        run(page, "next");
        assertThat(page.call().id()).isNotEqualTo(first);
        assertThat(page.disabled()).contains("next");
    }

    @Test
    void myCallsShowsAWorkersOwnCallsAndUnseenOnesInBold() throws Exception {
        Tracker tracker = TestTracker.open(folder);
        Session tom = TestTracker.login(tracker, "tom");
        Page page = open(Pages.create(Screen.MY_CALLS, tracker, tom));
        List<Row> rows = page.tables().get(0).rows().rows(page.values());
        assertThat(rows).isNotEmpty().allMatch(row -> row.get("Owner").equals("Tom Botha"));
        assertThat(rows).anyMatch(Row::bold);
        assertThat(page.locked()).contains(MyCallsPage.PERSON);
        page.values().put(MyCallsPage.CALLS, rows.get(0).id());
        assertThat(run(page, "open").open().pluginId()).isEqualTo(Screen.OPEN_CALL.pluginId());
    }

    @Test
    void theTimeSheetAddsUpAndOnlyDeletesYourOwnLines() throws Exception {
        Tracker tracker = TestTracker.open(folder);
        Session alex = TestTracker.login(tracker, "alex");
        Page page = open(Pages.create(Screen.TIME_SHEET, tracker, alex));
        page.values().put(TimeSheetPage.FROM, LocalDate.of(2026, 12, 25)).put(TimeSheetPage.TO, LocalDate.of(2026, 12, 26));
        List<Row> rows = page.tables().get(0).rows().rows(page.values());
        assertThat(rows).hasSize(2);
        assertThat(Formats.show(page.values().get(TimeSheetPage.TOTAL))).isEqualTo("1:15");
        page.values().put(TimeSheetPage.PERSON, 0).put(TimeSheetPage.FROM, null).put(TimeSheetPage.TO, null);
        int toms = page.tables().get(0).rows().rows(page.values()).stream()
                .filter(row -> row.get("who").equals("Tom Botha")).findFirst().orElseThrow().id();
        page.values().put(TimeSheetPage.LINES, toms);
        assertThat(run(page, "delete").message()).contains("Only the person");
    }

    @Test
    void aTimeSheetLineForACallOpensItAsMyCallsDoes() throws Exception {
        Tracker tracker = TestTracker.open(folder);
        Session alex = TestTracker.login(tracker, "alex");
        Page page = open(Pages.create(Screen.TIME_SHEET, tracker, alex));
        LocalDate today = tracker.now().toLocalDate();
        page.values().put(TimeSheetPage.FROM, today).put(TimeSheetPage.TO, today).put(TimeSheetPage.DATE, today)
                .put(TimeSheetPage.START, java.time.LocalTime.of(14, 0)).put(TimeSheetPage.FINISH, java.time.LocalTime.of(15, 0))
                .put(TimeSheetPage.DESCRIPTION, "On site").put(TimeSheetPage.CALL, 1);
        assertThat(run(page, "add").message()).isEqualTo("Added the line.");
        page.values().put(TimeSheetPage.DATE, today).put(TimeSheetPage.START, java.time.LocalTime.of(15, 0))
                .put(TimeSheetPage.FINISH, java.time.LocalTime.of(16, 0)).put(TimeSheetPage.DESCRIPTION, "Paperwork");
        assertThat(run(page, "add").message()).isEqualTo("Added the line.");

        var table = page.tables().get(0);
        assertThat(table.opens()).isEqualTo("open");   // what a double-click or Enter presses
        List<Row> rows = table.rows().rows(page.values());
        int withCall = rows.stream().filter(row -> Integer.valueOf(1).equals(row.get("call"))).findFirst().orElseThrow().id();
        int without = rows.stream().filter(row -> "Paperwork".equals(row.get("description"))).findFirst().orElseThrow().id();

        page.values().put(TimeSheetPage.LINES, without);
        assertThat(page.disabled()).contains("open");
        page.values().put(TimeSheetPage.LINES, withCall);
        assertThat(page.disabled()).doesNotContain("open");
        Outcome opened = run(page, "open");
        assertThat(opened.open().pluginId()).isEqualTo(Screen.OPEN_CALL.pluginId());
        assertThat(opened.open().request()).containsEntry("call", 1);
    }

    @Test
    void aScreenTheTemplateDoesntAllowSaysSo() throws Exception {
        Tracker tracker = TestTracker.open(folder);
        Session tom = TestTracker.login(tracker, "tom");
        assertThat(Pages.create(Screen.ADD_USER, tracker, tom)).isInstanceOf(NotAllowedPage.class);
        assertThat(Pages.create(Screen.EDIT, tracker, tom)).isNotInstanceOf(NotAllowedPage.class);
    }

    @Test
    void everyScreenOpensForTheSuperUser() throws Exception {
        Tracker tracker = TestTracker.open(folder);
        Session alex = TestTracker.login(tracker, "alex");
        for (Screen screen : Screen.values()) {
            Page page = open(Pages.create(screen, tracker, alex));
            assertThat(page).isNotInstanceOf(NotAllowedPage.class);
            for (var section : page.sections()) {
                for (var field : section.fields()) {
                    if (field.kind() == Kind.CHOICE) {
                        assertThat(field.choices().choices(page.values())).as(screen + " " + field.key()).isNotNull();
                    }
                }
            }
            for (var table : page.tables()) {
                assertThat(table.rows().rows(page.values())).as(screen + " " + table.key()).isNotNull();
            }
        }
    }

    @Test
    void datesAndTimesAreReadAsTheyreTyped() {
        assertThat(Formats.read(Kind.DATE, "26 Dec 2026")).isEqualTo(LocalDate.of(2026, 12, 26));
        assertThat(Formats.read(Kind.DATE, "2026-12-26")).isEqualTo(LocalDate.of(2026, 12, 26));
        assertThat(Formats.read(Kind.DATE, "26/12/2026")).isEqualTo(LocalDate.of(2026, 12, 26));
        assertThat(Formats.read(Kind.TIME, "930")).isEqualTo(LocalTime.of(9, 30));
        assertThat(Formats.read(Kind.TIME, "14.05")).isEqualTo(LocalTime.of(14, 5));
        assertThat(Formats.read(Kind.DATE_TIME, "26 Dec 2026 09:30")).isEqualTo(LocalDate.of(2026, 12, 26).atTime(9, 30));
        assertThat(Formats.read(Kind.NUMBER, "")).isNull();
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> Formats.read(Kind.DATE, "soon"))
                .hasMessageContaining("such as 26 Dec 2026");
    }

    @Test
    void settingsAreKeptInPreferencesWithoutAPassword() throws Exception {
        Tracker tracker = TestTracker.open(folder);
        TrackerSettings settings = tracker.settings();
        settings.setColour(TrackerSettings.Colour.UNSEEN_CALL, "#123456");
        assertThat(settings.colour(TrackerSettings.Colour.UNSEEN_CALL)).isEqualTo("#123456");
        assertThat(settings.root().node("Database").keys()).doesNotContain("PWD", "Password");
        assertThat(TrackerStore.CLOSED).isEqualTo(5);
    }

    static Page open(Page page) throws Exception {
        page.opened();
        return page;
    }

    static Outcome run(Page page, String action) throws Exception {
        return page.actions().stream().filter(a -> a.key().equals(action)).findFirst().orElseThrow().run().run(page.values());
    }
}
