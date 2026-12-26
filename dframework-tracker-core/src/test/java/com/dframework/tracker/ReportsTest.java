package com.dframework.tracker;

import static org.assertj.core.api.Assertions.assertThat;

import com.dframework.tracker.page.Outcome;
import com.dframework.tracker.report.ReportKind;
import com.dframework.tracker.report.ReportPage;
import com.dframework.tracker.report.Reports;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ReportsTest {

    @TempDir
    Path folder;

    @Test
    void everyReportFillsWithTheSampleData() throws Exception {
        Tracker tracker = TestTracker.open(folder);
        Session alex = TestTracker.login(tracker, "alex");
        for (ReportKind kind : ReportKind.values()) {
            ReportPage page = (ReportPage) PagesTest.open(Pages.create(kind.screen(), tracker, alex));
            page.values().put(ReportPage.PERIOD, 6);
            if (kind == ReportKind.INDIVIDUAL_CALL) {
                page.values().put(ReportPage.CALL, 1);
            }
            Outcome outcome = page.show();
            assertThat(outcome.report()).as(kind.name()).isNotNull();
            assertThat(outcome.report().getPages()).as(kind.name()).isNotEmpty();
        }
    }

    @Test
    void theTimeSheetReportGroupsByEmployeeAndKeepsTheMinutes() throws Exception {
        Tracker tracker = TestTracker.open(folder);
        Session alex = TestTracker.login(tracker, "alex");
        ReportPage page = (ReportPage) PagesTest.open(Pages.create(Screen.TIME_SHEET_REPORT, tracker, alex));
        page.values().put(ReportPage.PERIOD, 6);
        List<Map<String, ?>> rows = page.rows();
        assertThat(rows).isNotEmpty().allMatch(row -> row.get("Minutes") instanceof Integer);
        assertThat(rows.stream().map(row -> String.valueOf(row.get("GroupKey"))).toList()).contains("Alex Morgan", "Tom Botha");
    }

    @Test
    void callsByCustomerHasARowForEachComment() throws Exception {
        Tracker tracker = TestTracker.open(folder);
        Session alex = TestTracker.login(tracker, "alex");
        ReportPage page = (ReportPage) PagesTest.open(Pages.create(Screen.CALLS_BY_CUSTOMER_REPORT, tracker, alex));
        assertThat(page.rows()).filteredOn(row -> row.get("ReferenceAID").equals("1")).hasSize(3);
    }

    @Test
    void anUnknownCallIsSaidPlainly() throws Exception {
        Tracker tracker = TestTracker.open(folder);
        Session alex = TestTracker.login(tracker, "alex");
        ReportPage page = (ReportPage) PagesTest.open(Pages.create(Screen.INDIVIDUAL_CALL_REPORT, tracker, alex));
        page.values().put(ReportPage.CALL, 999);
        assertThat(page.show().message()).isEqualTo("There's no call 999.");
    }

    @Test
    void aReportSavesAsAWebPageAndDrawsAsPictures() throws Exception {
        Tracker tracker = TestTracker.open(folder);
        Session alex = TestTracker.login(tracker, "alex");
        ReportPage page = (ReportPage) PagesTest.open(Pages.create(Screen.CALL_SUMMARY_REPORT, tracker, alex));
        var print = page.show().report();
        Path html = folder.resolve("summary.html");
        Reports.saveHtml(print, html);
        assertThat(Files.readString(html)).contains("Call Summary");
        assertThat(Reports.pages(print, 1f)).hasSize(print.getPages().size());
    }
}
