package com.dframework.tracker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.dframework.tracker.data.Call;
import com.dframework.tracker.data.CallFilter;
import com.dframework.tracker.data.Dialect;
import com.dframework.tracker.data.LoginResult;
import com.dframework.tracker.data.Lookup;
import com.dframework.tracker.data.SampleData;
import com.dframework.tracker.data.SqliteConnector;
import com.dframework.tracker.data.TimeLine;
import com.dframework.tracker.data.TrackerConnector;
import com.dframework.tracker.data.TrackerStore;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TrackerStoreTest {

    @TempDir
    Path folder;

    @Test
    void aNewDatabaseHasTheSampleCompanyAndTheOldLookups() throws Exception {
        TrackerStore store = TestTracker.open(folder).store();
        assertThat(store.people()).hasSize(5);
        assertThat(store.customerChoices(true)).hasSize(6);
        assertThat(store.callRows(CallFilter.ALL)).hasSize(12);
        assertThat(store.choices(Lookup.CALL_STATUS)).extracting("text")
                .containsExactly("Open", "Pending", "Deleted", "Urgent", "Closed");
        assertThat(store.choices(Lookup.PRIORITY)).extracting("text")
                .containsExactly("Very Low", "Low", "Normal", "High", "Critical");
        assertThat(store.templates()).extracting("text")
                .containsExactly("Super User", "Administrator", "Team Leader", "Worker", "Peon");
    }

    /** Each time it's opened to be written to, it waits for the disk, which can take a third of a second. */
    @Test
    void aNewDatabaseIsWrittenAllAtOnce() throws Exception {
        AtomicInteger opened = new AtomicInteger();
        TrackerStore store = new TrackerStore(counting(new SqliteConnector(folder.resolve("once.db")), opened));
        store.create(making -> SampleData.fill(making, Clock.systemDefaultZone()));
        assertThat(opened).hasValue(1);
        assertThat(store.callRows(CallFilter.ALL)).hasSize(12);
    }

    /** One that's stopped part-way is started again, not left half full. */
    @Test
    void aNewDatabaseIsWholeOrNotThere() throws Exception {
        SqliteConnector connector = new SqliteConnector(folder.resolve("half.db"));
        assertThatThrownBy(() -> new TrackerStore(connector).create(making -> {
            making.addLookup(Lookup.PROVINCE, "Gauteng");
            throw new SQLException("The power went");
        })).hasMessage("The power went");
        assertThat(connector.isNew()).isTrue();
        TrackerStore store = new TrackerStore(connector);
        store.create(making -> SampleData.fill(making, Clock.systemDefaultZone()));
        assertThat(store.people()).hasSize(5);
    }

    private static TrackerConnector counting(TrackerConnector of, AtomicInteger opened) {
        return new TrackerConnector() {
            @Override
            public Connection connect() throws SQLException {
                opened.incrementAndGet();
                return of.connect();
            }

            @Override
            public Dialect dialect() {
                return of.dialect();
            }

            @Override
            public String describe() {
                return of.describe();
            }

            @Override
            public boolean isNew() throws SQLException {
                return of.isNew();
            }
        };
    }

    @Test
    void theTemplatesHaveTheOldFlagsAndTheIndividualCallReport() throws Exception {
        TrackerStore store = TestTracker.open(folder).store();
        assertThat(store.flagsOf(AccessTemplate.WORKER.id())).extracting(AccessFlag::id)
                .containsExactlyInAnyOrder(1, 8, 9, 12, 14, 15, 16, 17, 20, 21, 24, 25);
        assertThat(store.flagsOf(AccessTemplate.ADMINISTRATOR.id())).extracting(AccessFlag::id)
                .containsExactlyInAnyOrder(1, 3, 4, 5, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 21, 22, 23, 24, 25);
        assertThat(store.flagsOf(AccessTemplate.SUPER_USER.id())).hasSize(25);
        assertThat(store.flagsOf(AccessTemplate.PEON.id())).isEmpty();
    }

    @Test
    void aSampleUserChoosesAPasswordFirstAndOnlyItsHashIsKept() throws Exception {
        Tracker tracker = TestTracker.open(folder);
        TrackerStore store = tracker.store();
        assertThat(store.login("alex", "anything".toCharArray())).isInstanceOf(LoginResult.NeedsPassword.class);
        Session alex = TestTracker.login(tracker, "alex");
        assertThat(alex.name()).isEqualTo("Alex Morgan");
        assertThat(alex.template()).isEqualTo("Super User");
        assertThat(store.login("ALEX", TestTracker.PASSWORD)).isInstanceOf(LoginResult.In.class);
        assertThat(store.login("alex", "wrong password".toCharArray())).isInstanceOf(LoginResult.Refused.class);
        assertThat(store.login("nobody", TestTracker.PASSWORD)).isInstanceOf(LoginResult.Refused.class);
        String file = Files.readString(folder.resolve("tracker.db"), StandardCharsets.ISO_8859_1);
        assertThat(file).doesNotContain(new String(TestTracker.PASSWORD)).contains("pbkdf2-sha256$");
    }

    @Test
    void aPeonCantLogIn() throws Exception {
        Tracker tracker = TestTracker.open(folder);
        LoginResult first = tracker.store().login("casey", new char[0]);
        tracker.store().setPassword(((LoginResult.NeedsPassword) first).accessControlId(), TestTracker.PASSWORD);
        assertThat(tracker.store().login("casey", TestTracker.PASSWORD)).isInstanceOf(LoginResult.Refused.class);
    }

    @Test
    void callsCommentsAndTimeAreKept() throws Exception {
        Tracker tracker = TestTracker.open(folder);
        TrackerStore store = tracker.store();
        int customer = store.customerChoices(false).get(0).id();
        int id = store.logCall(new Call(0, tracker.now(), null, 1, 2, 1, customer, 0, 3, TrackerStore.OPEN, "Printer", false));
        store.addComment(id, 1, "Looked at it.", tracker.now());
        store.addLine(new TimeLine(0, 1, LocalDate.of(2026, 12, 26), LocalTime.of(9, 0), LocalTime.of(10, 15), "Fixed",
                true, 100, 130, id, 0));
        assertThat(store.call(id)).get().extracting(Call::description).isEqualTo("Printer");
        assertThat(store.comments(id)).extracting("details").containsExactly("Looked at it.");
        TimeLine line = store.lines(0, null, null, id, 0).get(0);
        assertThat(line.duration().toMinutes()).isEqualTo(75);
        assertThat(line.km()).isEqualTo(30);
        assertThat(line.customerId()).isEqualTo(customer);
        assertThat(store.callsOf(customer, true, true)).contains(id);
    }

    @Test
    void aLookupInUseCantBeDeleted() throws Exception {
        TrackerStore store = TestTracker.open(folder).store();
        int retail = store.choices(Lookup.INDUSTRY).stream().filter(c -> c.text().equals("Retail")).findFirst()
                .orElseThrow().id();
        assertThat(store.uses(Lookup.INDUSTRY, retail)).isPositive();
        assertThatThrownBy(() -> store.deleteLookup(Lookup.INDUSTRY, retail)).hasMessageContaining("in use");
        int unused = store.addLookup(Lookup.INDUSTRY, "Mining");
        store.deleteLookup(Lookup.INDUSTRY, unused);
        assertThat(store.choices(Lookup.INDUSTRY)).extracting("text").doesNotContain("Mining");
    }

    @Test
    void theSampleLoginsAreOnePerTemplate() {
        assertThat(SampleData.LOGINS).hasSize(AccessTemplate.values().length);
    }
}
