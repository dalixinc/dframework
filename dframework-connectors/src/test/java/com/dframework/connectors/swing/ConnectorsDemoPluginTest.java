package com.dframework.connectors.swing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeFalse;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.net.ConnectException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Predicate;
import java.util.prefs.Preferences;

import javax.swing.SwingUtilities;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.dframework.connectors.ConnectorsDemoInfo;
import com.dframework.connectors.DatabaseKind;
import com.dframework.connectors.Secrets;
import com.dframework.core.audit.AuditLog;
import com.dframework.swing.plugin.DPluginHost;
import com.dframework.swing.plugin.DPluginPane;

/** Connectors Demo's Swing screen, against a sample database in a temporary folder. No server or internet needed. */
class ConnectorsDemoPluginTest {

    private static final String PASSWORD = "S3cret-Pa55-word";

    // A throwaway settings root, so the tests never touch the user's real plugin settings.
    private final Preferences settings = Preferences.userRoot().node("com/dframework/test/connectors-" + UUID.randomUUID());
    private final AuditLog audit = AuditLog.inMemory();
    private final DPluginHost host = new DPluginHost(audit, settings);

    @TempDir
    Path dir;

    @AfterEach
    void forget() throws Exception {
        SwingUtilities.invokeAndWait(host::disposeAll);
        settings.removeNode();
    }

    private ConnectorsDemoView view() throws Exception {
        return onEdt(() -> {
            DPluginPane pane = host.mount(new ConnectorsDemoPlugin(dir.resolve("sample.db")));
            pane.start();
            assertThat(pane.isFailed()).as("view built").isFalse();
            return (ConnectorsDemoView) pane.getView().orElseThrow();
        });
    }

    private static <T> T onEdt(Callable<T> work) throws Exception {
        AtomicReference<T> result = new AtomicReference<>();
        AtomicReference<Exception> failure = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            try {
                result.set(work.call());
            } catch (Exception e) {
                failure.set(e);
            }
        });
        if (failure.get() != null) {
            throw failure.get();
        }
        return result.get();
    }

    private static void run(Runnable work) throws Exception {
        SwingUtilities.invokeAndWait(work);
    }

    private static void await(ConnectorsDemoView view, Predicate<ConnectorsDemoView> done) throws Exception {
        long deadline = System.currentTimeMillis() + 30_000;
        while (!onEdt(() -> done.test(view))) {
            assertThat(System.currentTimeMillis()).as("waited too long").isLessThan(deadline);
            Thread.sleep(50);
        }
    }

    private static void idle(ConnectorsDemoView view) throws Exception {
        Thread.sleep(50);
        await(view, v -> !v.isBusy());
    }

    private String everythingKept() throws Exception {
        StringBuilder b = new StringBuilder();
        audit.recent().forEach(e -> b.append(e.toJson()));
        Preferences node = settings.node(ConnectorsDemoInfo.ID);
        for (String key : node.keys()) {
            b.append(key).append('=').append(node.get(key, "")).append('\n');
        }
        return b.toString();
    }

    @Test
    void isFoundByTheHostThroughItsServiceFile() {
        assertThat(DPluginHost.discover()).anySatisfy(p -> {
            assertThat(p).isInstanceOf(ConnectorsDemoPlugin.class);
            assertThat(p.id()).isEqualTo("com.dframework.connectors");
            assertThat(p.name()).isEqualTo("Connectors Demo");
            assertThat(p.iconId()).isEqualTo("database");
            assertThat(p.iconUrl()).isNotNull();
        });
    }

    @Test
    void queriesTheSampleDatabaseReadOnlyAndShowsHowItConnects() throws Exception {
        ConnectorsDemoView view = view();
        run(view.sql::run);
        idle(view);

        assertThat(onEdt(view.sql::rowCount)).isEqualTo(21);
        assertThat(onEdt(() -> view.sql.cell(0, 1))).isEqualTo("A Christmas Carol");
        assertThat(onEdt(view.sql::summary)).startsWith("21 rows, in ");
        assertThat(onEdt(view.sql::connectionText)).isEqualTo("Connected to the SQLite sample database, read-only.");
        assertThat(onEdt(view::underTheHoodText)).contains("jdbc:sqlite:", "open_mode = 1",
                "the file is opened read-only", "SELECT id, title, year, genre, price, stock FROM books ORDER BY title");
        assertThat(onEdt(view::historySize)).isEqualTo(2);   // the connection and the query
        assertThat(dir.resolve("sample.db")).isRegularFile();
    }

    @Test
    void refusesChangesUntilAllowedAndNeverRemembersThem() throws Exception {
        ConnectorsDemoView view = view();
        run(() -> view.sql.setQuery("DELETE FROM books WHERE stock = 0"));
        run(view.sql::run);
        idle(view);
        assertThat(onEdt(view.sql::message)).startsWith("Read-only: DELETE changes data, so it isn't run.");

        run(() -> view.sql.setAllowChanges(true));
        assertThat(onEdt(view.sql::message)).startsWith("Changes are allowed for now");
        run(view.sql::run);
        idle(view);
        assertThat(onEdt(view.sql::message)).startsWith("Done: 2 rows changed");
        assertThat(onEdt(view.sql::connectionText)).endsWith("changes allowed.");

        run(view.sql::resetSample);
        idle(view);
        assertThat(onEdt(view.sql::message)).startsWith("The sample database was made again");
        run(() -> view.sql.setAllowChanges(false));
        run(() -> view.sql.setQuery("SELECT COUNT(*) FROM books"));
        run(view.sql::run);
        idle(view);
        assertThat(onEdt(() -> view.sql.cell(0, 0))).isEqualTo("21");

        run(host::disposeAll);
        ConnectorsDemoView again = view();
        assertThat(onEdt(again.sql::allowsChanges)).as("off every time it opens").isFalse();
        assertThat(audit.recent()).extracting(AuditLog.Entry::action).contains("reset-sample");
    }

    @Test
    void saysPlainlyWhenNoServerAnswersAndNeverKeepsThePassword() throws Exception {
        int port;
        try (ServerSocket s = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            port = s.getLocalPort();
        }
        ConnectorsDemoView view = view();
        for (DatabaseKind kind : List.of(DatabaseKind.POSTGRESQL, DatabaseKind.MYSQL)) {
            run(() -> view.sql.setKind(kind));
            run(() -> view.sql.setServer("127.0.0.1", String.valueOf(port), "shop", "reader", PASSWORD));
            assertThat(onEdt(view::underTheHoodText)).contains("password = " + Secrets.HIDDEN, "user = reader")
                    .doesNotContain(PASSWORD);
            run(view.sql::run);
            idle(view);
            assertThat(onEdt(view.sql::message)).startsWith("Couldn't connect to " + kind.shortName() + " at 127.0.0.1:"
                    + port + ". Is the server running, and are the host, port, database, user and password right?")
                    .doesNotContain(PASSWORD).doesNotContain("No suitable driver");
            assertThat(onEdt(view.sql::connectionText)).isEqualTo("Not connected.");
        }

        String kept = everythingKept();
        assertThat(kept).contains("sql.kind=MYSQL", "sql.user=reader", "sql.port=" + port)
                .doesNotContain(PASSWORD).doesNotContain("password=");
        assertThat(audit.recent()).filteredOn(e -> e.action().equals("connect")).hasSize(2)
                .allSatisfy(e -> assertThat(e.details()).containsEntry("outcome", "failed"));
    }

    @Test
    void callsTheSampleApiAndStopsItWhenClosed() throws Exception {
        ConnectorsDemoView view = view();
        run(() -> view.rest.setApiPort(0));
        run(view.rest::startApi);
        String base = onEdt(() -> view.apiDesk.sampleApi().orElseThrow().base());
        int port = onEdt(() -> view.apiDesk.sampleApi().orElseThrow().port());
        assertThat(onEdt(view.rest::apiStatus)).isEqualTo("running at " + base);

        run(() -> view.rest.pick(1));
        assertThat(onEdt(view.rest::address)).isEqualTo(base + "books/1");
        run(view.rest::send);
        idle(view);
        assertThat(onEdt(view.rest::status)).startsWith("200 OK, in ");
        assertThat(onEdt(view.rest::responseBody)).contains("\"title\":\"Pride and Prejudice\"");

        run(() -> view.rest.setRequest("GET", base + "books/999", "Authorization: Bearer " + PASSWORD, ""));
        run(() -> view.selectTab(1));
        assertThat(onEdt(view::underTheHoodText)).contains("Authorization: " + Secrets.HIDDEN)
                .doesNotContain(PASSWORD);
        run(view.rest::send);
        idle(view);
        assertThat(onEdt(view.rest::status)).startsWith("404 Not Found");

        run(view.rest::stopApi);
        run(() -> view.rest.setRequest("GET", base + "health", "", ""));
        run(view.rest::send);
        idle(view);
        assertThat(onEdt(view.rest::message)).isEqualTo("Nothing answered at http://127.0.0.1:" + port + ".");

        run(view.rest::startApi);
        assertThat(onEdt(() -> view.apiDesk.sampleApi()).isPresent()).isTrue();
        int again = onEdt(() -> view.apiDesk.sampleApi().orElseThrow().port());
        run(host::disposeAll);
        assertThat(refused(again)).as("stopped when Connectors Demo closed").isTrue();

        assertThat(audit.recent()).extracting(AuditLog.Entry::action).containsSubsequence(
                "sample-api-start", "request", "request", "sample-api-stop", "request", "sample-api-start",
                "sample-api-stop");
        assertThat(everythingKept()).doesNotContain(PASSWORD).doesNotContain("Bearer");
    }

    @Test
    void clearEmptiesTheSqlResultsAndKeepsTheQuery() throws Exception {
        ConnectorsDemoView view = view();
        assertThat(onEdt(() -> view.sql.clearButton().getText())).isEqualTo("Clear");
        assertThat(onEdt(() -> view.sql.clearButton().getToolTipText()))
                .isEqualTo("Clear the results. The SQL text stays as it is.");
        assertThat(onEdt(() -> view.sql.clearButton().getAccessibleContext().getAccessibleName()))
                .isEqualTo("Clear results");
        String sql = onEdt(view.sql::query);
        assertThat(onEdt(view.sql::emptyTableFillsItsSpace)).isTrue();
        run(view.sql::run);
        idle(view);
        assertThat(onEdt(view.sql::rowCount)).isEqualTo(21);
        assertThat(onEdt(view.sql::canCopy)).isTrue();
        int recorded = audit.recent().size();

        run(() -> view.sql.clearButton().doClick());
        assertThat(onEdt(view.sql::rowCount)).isZero();
        assertThat(onEdt(view.sql::columnCount)).isZero();
        assertThat(onEdt(view.sql::emptyTableFillsItsSpace)).isTrue();
        assertThat(onEdt(view.sql::summary)).isBlank();
        assertThat(onEdt(view.sql::message)).isEmpty();
        assertThat(onEdt(view.sql::canCopy)).isFalse();
        assertThat(onEdt(view.sql::query)).isEqualTo(sql);
        assertThat(onEdt(view.sql::connectionText)).isEqualTo("Connected to the SQLite sample database, read-only.");
        assertThat(audit.recent()).hasSize(recorded);

        run(() -> view.sql.setQuery("DELETE FROM books"));
        run(view.sql::run);
        idle(view);
        assertThat(onEdt(view.sql::message)).startsWith("Read-only: DELETE changes data");
        run(() -> view.sql.clearButton().doClick());
        assertThat(onEdt(view.sql::message)).isEmpty();
        assertThat(onEdt(view.sql::query)).isEqualTo("DELETE FROM books");
        assertThat(onEdt(view.sql::allowsChanges)).isFalse();
    }

    @Test
    void clearIsOffWhileAQueryOrRequestRuns() throws Exception {
        ConnectorsDemoView view = view();
        assertThat(onEdt(() -> {
            view.sql.run();
            boolean off = !view.sql.canClear();
            view.sql.clear();   // does nothing while it runs
            return off;
        })).isTrue();
        idle(view);
        assertThat(onEdt(view.sql::canClear)).isTrue();
        assertThat(onEdt(view.sql::rowCount)).isEqualTo(21);

        int closed = closedPort();
        run(() -> view.rest.setRequest("GET", "http://127.0.0.1:" + closed + "/api/health", "", ""));
        assertThat(onEdt(() -> {
            view.rest.send();
            return !view.rest.canClear();
        })).isTrue();
        idle(view);
        assertThat(onEdt(view.rest::canClear)).isTrue();
    }

    @Test
    void clearBeforeAnythingHasRunDoesNoHarm() throws Exception {
        ConnectorsDemoView view = view();
        String sql = onEdt(view.sql::query);
        String address = onEdt(view.rest::address);
        int recorded = audit.recent().size();   // only the Cartridge starting
        run(() -> view.sql.clearButton().doClick());
        run(() -> view.rest.clearButton().doClick());
        assertThat(onEdt(view.sql::rowCount)).isZero();
        assertThat(onEdt(view.sql::query)).isEqualTo(sql);
        assertThat(onEdt(view.rest::address)).isEqualTo(address);
        assertThat(onEdt(view.rest::status)).isBlank();
        assertThat(audit.recent()).hasSize(recorded);
    }

    @Test
    void clearEmptiesTheResponseAndKeepsTheRequest() throws Exception {
        ConnectorsDemoView view = view();
        assertThat(onEdt(() -> view.rest.clearButton().getText())).isEqualTo("Clear");
        assertThat(onEdt(() -> view.rest.clearButton().getToolTipText()))
                .isEqualTo("Clear the response. The request stays as it is.");
        assertThat(onEdt(() -> view.rest.clearButton().getAccessibleContext().getAccessibleName()))
                .isEqualTo("Clear response");
        run(() -> view.rest.setApiPort(0));
        run(view.rest::startApi);
        String base = onEdt(() -> view.apiDesk.sampleApi().orElseThrow().base());
        run(() -> view.rest.setRequest("POST", base + "books", "Accept: application/json", "{\"title\": \"Emma\"}"));
        run(view.rest::send);
        idle(view);
        assertThat(onEdt(view.rest::status)).startsWith("405");
        assertThat(onEdt(view.rest::responseBody)).isNotEmpty();
        assertThat(onEdt(view.rest::responseHeaderCount)).isPositive();
        int recorded = audit.recent().size();

        run(() -> view.rest.clearButton().doClick());
        assertThat(onEdt(view.rest::status)).isBlank();
        assertThat(onEdt(view.rest::responseBody)).isEmpty();
        assertThat(onEdt(view.rest::responseHeaderCount)).isZero();
        assertThat(onEdt(view.rest::message)).isEmpty();
        assertThat(onEdt(view.rest::last)).isNull();
        assertThat(onEdt(view.rest::method)).isEqualTo("POST");
        assertThat(onEdt(view.rest::address)).isEqualTo(base + "books");
        assertThat(onEdt(view.rest::requestHeaders)).isEqualTo("Accept: application/json");
        assertThat(onEdt(view.rest::requestBody)).isEqualTo("{\"title\": \"Emma\"}");
        assertThat(onEdt(view.rest::apiStatus)).isEqualTo("running at " + base);
        assertThat(audit.recent()).hasSize(recorded);
    }

    /** The two newer requests under Try: a query in the address, and a POST the sample API accepts. */
    @Test
    void triesAQueryAndAPostTheSampleApiAccepts() throws Exception {
        ConnectorsDemoView view = view();
        run(() -> view.rest.setApiPort(0));
        run(view.rest::startApi);
        String base = onEdt(() -> view.apiDesk.sampleApi().orElseThrow().base());
        int query = RestTab.EXAMPLES.size() - 2;
        int post = RestTab.EXAMPLES.size() - 1;

        run(() -> view.rest.pick(query));
        assertThat(onEdt(view.rest::method)).isEqualTo("GET");
        assertThat(onEdt(view.rest::address)).isEqualTo(base + "books?genre=Mystery");
        run(view.rest::send);
        idle(view);
        assertThat(onEdt(view.rest::status)).startsWith("200 OK");
        assertThat(onEdt(view.rest::responseBody)).contains("A Study in Scarlet", "The Hound of the Baskervilles")
                .doesNotContain("Emma");

        run(() -> view.rest.pick(post));
        assertThat(onEdt(view.rest::method)).isEqualTo("POST");
        assertThat(onEdt(view.rest::address)).isEqualTo(base + "echo");
        assertThat(onEdt(view.rest::requestBody)).contains("\"title\": \"Emma\"");
        run(view.rest::send);
        idle(view);
        assertThat(onEdt(view.rest::status)).startsWith("201 Created");
        assertThat(onEdt(view.rest::responseBody)).contains("\"received\":", "Emma", "\"stored\":false");
    }

    /** One Clear on the REST API tab, on the request row beside Send, where it's seen without hunting. */
    @Test
    void restClearIsBesideSendAndTheOnlyOne() throws Exception {
        ConnectorsDemoView view = view();
        assertThat(onEdt(() -> buttonsCalled(view.rest, "Clear"))).isEqualTo(1);
        assertThat(onEdt(() -> view.rest.clearButton().getParent() == view.rest.sendButton().getParent())).isTrue();
    }

    private static int buttonsCalled(java.awt.Container c, String text) {
        int n = 0;
        for (java.awt.Component child : c.getComponents()) {
            if (child instanceof javax.swing.AbstractButton b && text.equals(b.getText())) {
                n++;
            }
            if (child instanceof java.awt.Container inner) {
                n += buttonsCalled(inner, text);
            }
        }
        return n;
    }

    /** After a request that failed, Clear empties the message about it as well, and keeps the request. */
    @Test
    void clearEmptiesTheMessageAfterARequestFails() throws Exception {
        int closed;
        try (ServerSocket s = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            closed = s.getLocalPort();
        }
        ConnectorsDemoView view = view();
        String address = "http://127.0.0.1:" + closed + "/api/books";
        run(() -> view.rest.setRequest("GET", address, "Accept: application/json", ""));
        run(view.rest::send);
        idle(view);
        assertThat(onEdt(view.rest::message)).isNotBlank();

        run(() -> view.rest.clearButton().doClick());
        assertThat(onEdt(view.rest::message)).isEmpty();
        assertThat(onEdt(view.rest::status)).isBlank();
        assertThat(onEdt(view.rest::responseBody)).isEmpty();
        assertThat(onEdt(view.rest::method)).isEqualTo("GET");
        assertThat(onEdt(view.rest::address)).isEqualTo(address);
        assertThat(onEdt(view.rest::requestHeaders)).isEqualTo("Accept: application/json");
    }

    /** In a real window, Clear hands the focus back to the SQL text, or to the address. */
    @Test
    void clearPutsTheFocusWhereTheNextTryStarts() throws Exception {
        assumeFalse(java.awt.GraphicsEnvironment.isHeadless(), "needs a screen");
        ConnectorsDemoView view = view();
        javax.swing.JFrame frame = onEdt(() -> {
            java.awt.Component top = view;
            while (top.getParent() != null) {
                top = top.getParent();
            }
            javax.swing.JFrame f = new javax.swing.JFrame("Connectors Demo");
            f.add(top);
            f.setSize(1000, 640);
            f.setVisible(true);
            return f;
        });
        try {
            long until = System.currentTimeMillis() + 10_000;
            while (!onEdt(frame::isFocused) && System.currentTimeMillis() < until) {
                Thread.sleep(50);
            }
            assumeTrue(onEdt(frame::isFocused), "this display gives the test's window no focus");
            run(() -> view.sql.clearButton().requestFocusInWindow());
            run(() -> view.sql.clearButton().doClick());
            await(view, v -> v.sql.queryHasFocus());

            run(() -> view.selectTab(1));
            run(() -> view.rest.clearButton().requestFocusInWindow());
            run(() -> view.rest.clearButton().doClick());
            await(view, v -> v.rest.addressHasFocus());
        } finally {
            run(frame::dispose);
        }
    }

    private static int closedPort() throws Exception {
        try (ServerSocket s = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            return s.getLocalPort();
        }
    }

    private static boolean refused(int port) throws Exception {
        try (Socket s = new Socket(InetAddress.getLoopbackAddress(), port)) {
            return !s.isConnected();
        } catch (ConnectException e) {
            return true;
        }
    }
}
