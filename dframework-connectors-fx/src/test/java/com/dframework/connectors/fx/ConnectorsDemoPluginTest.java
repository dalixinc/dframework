package com.dframework.connectors.fx;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.net.ConnectException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import java.util.prefs.Preferences;

import javafx.application.Platform;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.dframework.connectors.ConnectorsDemoInfo;
import com.dframework.connectors.DatabaseKind;
import com.dframework.connectors.Secrets;
import com.dframework.core.audit.AuditLog;
import com.dframework.core.plugin.PluginCommand;
import com.dframework.fx.plugin.FxPluginHost;
import com.dframework.fx.plugin.FxPluginPane;

/** Connectors Demo's JavaFX screen, against a sample database in a temporary folder. No server or internet needed. */
class ConnectorsDemoPluginTest {

    private static final String PASSWORD = "S3cret-Pa55-word";

    // A throwaway settings root, so the tests never touch the user's real plugin settings.
    private final Preferences settings = Preferences.userRoot().node("com/dframework/test/connectors-fx-" + UUID.randomUUID());
    private final AuditLog audit = AuditLog.inMemory();
    private final FxPluginHost host = new FxPluginHost(audit, settings);

    @TempDir
    Path dir;

    @BeforeAll
    static void startJavaFx() {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
        } catch (IllegalStateException alreadyRunning) {
            // fine
        } catch (RuntimeException | UnsatisfiedLinkError noDisplay) {
            assumeTrue(false, "JavaFX can't start here: " + noDisplay);
        }
    }

    @AfterEach
    void forget() throws Exception {
        run(host::disposeAll);
        settings.removeNode();
    }

    private ConnectorsDemoView view() throws Exception {
        return onFx(() -> {
            FxPluginPane pane = host.mount(new ConnectorsDemoPlugin(dir.resolve("sample.db")));
            pane.start();
            assertThat(pane.isFailed()).as("view built").isFalse();
            return (ConnectorsDemoView) pane.getView().orElseThrow();
        });
    }

    private static <T> T onFx(Callable<T> work) throws Exception {
        FutureTask<T> task = new FutureTask<>(work);
        Platform.runLater(task);
        return task.get(60, TimeUnit.SECONDS);   // generous: a busy parallel build can hold up the JavaFX thread
    }

    private static void run(Runnable work) throws Exception {
        onFx(() -> {
            work.run();
            return null;
        });
    }

    private static void await(ConnectorsDemoView view, Predicate<ConnectorsDemoView> done) throws Exception {
        long deadline = System.currentTimeMillis() + 30_000;
        while (!onFx(() -> done.test(view))) {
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
    void offersItsActionsInThePalette() throws Exception {
        view();
        assertThat(host.getCommands()).extracting(PluginCommand::name).containsExactly("Run Query", "Stop Query",
                "Reset Sample Database", "Send Request", "Start Sample API", "Stop Sample API",
                "Show or Hide Under the Hood");
    }

    @Test
    void isFoundByTheHostWithTheSameIdAsTheSwingPlugin() {
        assertThat(FxPluginHost.discover()).anySatisfy(p -> {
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

        assertThat(onFx(view.sql::rowCount)).isEqualTo(21);
        assertThat(onFx(() -> view.sql.cell(0, 1))).isEqualTo("A Christmas Carol");
        assertThat(onFx(view.sql::summary)).startsWith("21 rows, in ");
        assertThat(onFx(view.sql::connectionText)).isEqualTo("Connected to the SQLite sample database, read-only.");
        assertThat(onFx(view::underTheHoodText)).contains("jdbc:sqlite:", "open_mode = 1",
                "the file is opened read-only", "SELECT id, title, year, genre, price, stock FROM books ORDER BY title");
        assertThat(onFx(view::historySize)).isEqualTo(2);   // the connection and the query
        assertThat(dir.resolve("sample.db")).isRegularFile();
    }

    @Test
    void refusesChangesUntilAllowedAndNeverRemembersThem() throws Exception {
        ConnectorsDemoView view = view();
        run(() -> view.sql.setQuery("DELETE FROM books WHERE stock = 0"));
        run(view.sql::run);
        idle(view);
        assertThat(onFx(view.sql::message)).startsWith("Read-only: DELETE changes data, so it isn't run.");

        run(() -> view.sql.setAllowChanges(true));
        assertThat(onFx(view.sql::message)).startsWith("Changes are allowed for now");
        run(view.sql::run);
        idle(view);
        assertThat(onFx(view.sql::message)).startsWith("Done: 2 rows changed");
        assertThat(onFx(view.sql::connectionText)).endsWith("changes allowed.");

        run(view.sql::resetSample);
        idle(view);
        assertThat(onFx(view.sql::message)).startsWith("The sample database was made again");
        run(() -> view.sql.setAllowChanges(false));
        run(() -> view.sql.setQuery("SELECT COUNT(*) FROM books"));
        run(view.sql::run);
        idle(view);
        assertThat(onFx(() -> view.sql.cell(0, 0))).isEqualTo("21");

        run(host::disposeAll);
        ConnectorsDemoView again = view();
        assertThat(onFx(again.sql::allowsChanges)).as("off every time it opens").isFalse();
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
            assertThat(onFx(view::underTheHoodText)).contains("password = " + Secrets.HIDDEN, "user = reader")
                    .doesNotContain(PASSWORD);
            run(view.sql::run);
            idle(view);
            assertThat(onFx(view.sql::message)).startsWith("Couldn't connect to " + kind.shortName() + " at 127.0.0.1:"
                    + port + ". Is the server running, and are the host, port, database, user and password right?")
                    .doesNotContain(PASSWORD).doesNotContain("No suitable driver");
            assertThat(onFx(view.sql::connectionText)).isEqualTo("Not connected.");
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
        String base = onFx(() -> view.apiDesk.sampleApi().orElseThrow().base());
        int port = onFx(() -> view.apiDesk.sampleApi().orElseThrow().port());
        assertThat(onFx(view.rest::apiStatus)).isEqualTo("running at " + base);

        run(() -> view.rest.pick(1));
        assertThat(onFx(view.rest::address)).isEqualTo(base + "books/1");
        run(view.rest::send);
        idle(view);
        assertThat(onFx(view.rest::status)).startsWith("200 OK, in ");
        assertThat(onFx(view.rest::responseBody)).contains("\"title\":\"Pride and Prejudice\"");

        run(() -> view.rest.setRequest("GET", base + "books/999", "Authorization: Bearer " + PASSWORD, ""));
        run(() -> view.selectTab(1));
        assertThat(onFx(view::underTheHoodText)).contains("Authorization: " + Secrets.HIDDEN)
                .doesNotContain(PASSWORD);
        run(view.rest::send);
        idle(view);
        assertThat(onFx(view.rest::status)).startsWith("404 Not Found");

        run(view.rest::stopApi);
        run(() -> view.rest.setRequest("GET", base + "health", "", ""));
        run(view.rest::send);
        idle(view);
        assertThat(onFx(view.rest::message)).isEqualTo("Nothing answered at http://127.0.0.1:" + port + ".");

        run(view.rest::startApi);
        assertThat(onFx(() -> view.apiDesk.sampleApi()).isPresent()).isTrue();
        int again = onFx(() -> view.apiDesk.sampleApi().orElseThrow().port());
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
        assertThat(onFx(() -> view.sql.clearButton().getText())).isEqualTo("Clear");
        assertThat(onFx(() -> view.sql.clearButton().getTooltip().getText()))
                .isEqualTo("Clear the results. The SQL text stays as it is.");
        assertThat(onFx(() -> view.sql.clearButton().getAccessibleText())).isEqualTo("Clear results");
        String sql = onFx(view.sql::query);
        run(view.sql::run);
        idle(view);
        assertThat(onFx(view.sql::rowCount)).isEqualTo(21);
        assertThat(onFx(view.sql::canCopy)).isTrue();
        int recorded = audit.recent().size();

        run(() -> view.sql.clearButton().fire());
        assertThat(onFx(view.sql::rowCount)).isZero();
        assertThat(onFx(view.sql::columnCount)).isZero();
        assertThat(onFx(view.sql::summary)).isBlank();
        assertThat(onFx(view.sql::message)).isEmpty();
        assertThat(onFx(view.sql::canCopy)).isFalse();
        assertThat(onFx(view.sql::query)).isEqualTo(sql);
        assertThat(onFx(view.sql::connectionText)).isEqualTo("Connected to the SQLite sample database, read-only.");
        assertThat(audit.recent()).hasSize(recorded);

        run(() -> view.sql.setQuery("DELETE FROM books"));
        run(view.sql::run);
        idle(view);
        assertThat(onFx(view.sql::message)).startsWith("Read-only: DELETE changes data");
        run(() -> view.sql.clearButton().fire());
        assertThat(onFx(view.sql::message)).isEmpty();
        assertThat(onFx(view.sql::query)).isEqualTo("DELETE FROM books");
        assertThat(onFx(view.sql::allowsChanges)).isFalse();
    }

    @Test
    void clearIsOffWhileAQueryOrRequestRuns() throws Exception {
        ConnectorsDemoView view = view();
        assertThat(onFx(() -> {
            view.sql.run();
            boolean off = !view.sql.canClear();
            view.sql.clear();   // does nothing while it runs
            return off;
        })).isTrue();
        idle(view);
        assertThat(onFx(view.sql::canClear)).isTrue();
        assertThat(onFx(view.sql::rowCount)).isEqualTo(21);

        int closed;
        try (ServerSocket s = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            closed = s.getLocalPort();
        }
        run(() -> view.rest.setRequest("GET", "http://127.0.0.1:" + closed + "/api/health", "", ""));
        assertThat(onFx(() -> {
            view.rest.send();
            return !view.rest.canClearAny();
        })).isTrue();
        idle(view);
        assertThat(onFx(view.rest::canClear)).isTrue();
    }

    @Test
    void clearBeforeAnythingHasRunDoesNoHarm() throws Exception {
        ConnectorsDemoView view = view();
        String sql = onFx(view.sql::query);
        String address = onFx(view.rest::address);
        int recorded = audit.recent().size();   // only the Cartridge starting
        run(() -> view.sql.clearButton().fire());
        run(() -> view.rest.clearButton().fire());
        assertThat(onFx(view.sql::rowCount)).isZero();
        assertThat(onFx(view.sql::query)).isEqualTo(sql);
        assertThat(onFx(view.rest::address)).isEqualTo(address);
        assertThat(onFx(view.rest::status)).isBlank();
        assertThat(audit.recent()).hasSize(recorded);
    }

    @Test
    void clearEmptiesTheResponseAndKeepsTheRequest() throws Exception {
        ConnectorsDemoView view = view();
        assertThat(onFx(() -> view.rest.clearButton().getText())).isEqualTo("Clear response");
        assertThat(onFx(() -> view.rest.clearButton().getTooltip().getText()))
                .isEqualTo("Clear the response. The request stays as it is.");
        assertThat(onFx(() -> view.rest.clearButton().getAccessibleText())).isEqualTo("Clear response");
        run(() -> view.rest.setApiPort(0));
        run(view.rest::startApi);
        String base = onFx(() -> view.apiDesk.sampleApi().orElseThrow().base());
        run(() -> view.rest.setRequest("POST", base + "books", "Accept: application/json", "{\"title\": \"Emma\"}"));
        run(view.rest::send);
        idle(view);
        assertThat(onFx(view.rest::status)).startsWith("405");
        assertThat(onFx(view.rest::responseBody)).isNotEmpty();
        assertThat(onFx(view.rest::responseHeaderCount)).isPositive();
        int recorded = audit.recent().size();

        run(() -> view.rest.clearButton().fire());
        assertThat(onFx(view.rest::status)).isBlank();
        assertThat(onFx(view.rest::responseBody)).isEmpty();
        assertThat(onFx(view.rest::responseHeaderCount)).isZero();
        assertThat(onFx(view.rest::message)).isEmpty();
        assertThat(onFx(view.rest::last)).isNull();
        assertThat(onFx(view.rest::method)).isEqualTo("POST");
        assertThat(onFx(view.rest::address)).isEqualTo(base + "books");
        assertThat(onFx(view.rest::requestHeaders)).isEqualTo("Accept: application/json");
        assertThat(onFx(view.rest::requestBody)).isEqualTo("{\"title\": \"Emma\"}");
        assertThat(onFx(view.rest::apiStatus)).isEqualTo("running at " + base);
        assertThat(audit.recent()).hasSize(recorded);
    }

    /** The two newer requests under Try: a query in the address, and a POST the sample API accepts. */
    @Test
    void triesAQueryAndAPostTheSampleApiAccepts() throws Exception {
        ConnectorsDemoView view = view();
        run(() -> view.rest.setApiPort(0));
        run(view.rest::startApi);
        String base = onFx(() -> view.apiDesk.sampleApi().orElseThrow().base());
        int query = RestTab.EXAMPLES.size() - 2;
        int post = RestTab.EXAMPLES.size() - 1;

        run(() -> view.rest.pick(query));
        assertThat(onFx(view.rest::method)).isEqualTo("GET");
        assertThat(onFx(view.rest::address)).isEqualTo(base + "books?genre=Mystery");
        run(view.rest::send);
        idle(view);
        assertThat(onFx(view.rest::status)).startsWith("200 OK");
        assertThat(onFx(view.rest::responseBody)).contains("A Study in Scarlet", "The Hound of the Baskervilles")
                .doesNotContain("Emma");

        run(() -> view.rest.pick(post));
        assertThat(onFx(view.rest::method)).isEqualTo("POST");
        assertThat(onFx(view.rest::address)).isEqualTo(base + "echo");
        assertThat(onFx(view.rest::requestBody)).contains("\"title\": \"Emma\"");
        run(view.rest::send);
        idle(view);
        assertThat(onFx(view.rest::status)).startsWith("201 Created");
        assertThat(onFx(view.rest::responseBody)).contains("\"received\":", "Emma", "\"stored\":false");
    }

    /**
     * Three Clears on the REST API tab, together on the row above Send, named for the side each clears. The request
     * row keeps only Send, so the address has room.
     */
    @Test
    void theRestClearsSitTogetherAboveSend() throws Exception {
        ConnectorsDemoView view = view();
        assertThat(onFx(() -> view.rest.lookupAll(".button").stream()
                .filter(n -> n instanceof javafx.scene.control.Button b && b.getText().startsWith("Clear"))
                .map(n -> ((javafx.scene.control.Button) n).getText()).toList()))
                .containsExactly("Clear request", "Clear response", "Clear all");
        assertThat(onFx(() -> view.rest.clearRequestButton().getParent() == view.rest.clearButton().getParent()
                && view.rest.clearAllButton().getParent() == view.rest.clearButton().getParent())).isTrue();
        assertThat(onFx(() -> view.rest.clearButton().getParent() == view.rest.sendButton().getParent())).isFalse();
        assertThat(onFx(() -> view.rest.clearRequestButton().getTooltip().getText()))
                .isEqualTo("Clear the request's headers and body. The method, the address and the response stay as they are.");
        assertThat(onFx(() -> view.rest.clearRequestButton().getAccessibleText())).isEqualTo("Clear request");
        assertThat(onFx(() -> view.rest.clearAllButton().getTooltip().getText()))
                .isEqualTo("Clear the request's headers and body, and the response. The method and the address stay as they are.");
        assertThat(onFx(() -> view.rest.clearAllButton().getAccessibleText())).isEqualTo("Clear all");
    }

    /** Sends a request the sample API answers with a body and headers, so there is something on both sides. */
    private String sendSomething(ConnectorsDemoView view) throws Exception {
        run(() -> view.rest.setApiPort(0));
        run(view.rest::startApi);
        String base = onFx(() -> view.apiDesk.sampleApi().orElseThrow().base());
        run(() -> view.rest.setRequest("POST", base + "echo", "Accept: application/json", "{\"title\": \"Emma\"}"));
        run(view.rest::send);
        idle(view);
        assertThat(onFx(view.rest::status)).startsWith("201");
        return base + "echo";
    }

    /** Clear request empties the request's headers and body, and keeps the method, the address and the response. */
    @Test
    void clearRequestEmptiesTheRequestAndKeepsTheRest() throws Exception {
        ConnectorsDemoView view = view();
        String address = sendSomething(view);
        String response = onFx(view.rest::responseBody);
        int headers = onFx(view.rest::responseHeaderCount);
        int recorded = audit.recent().size();

        run(() -> view.rest.clearRequestButton().fire());
        assertThat(onFx(view.rest::requestHeaders)).isEmpty();
        assertThat(onFx(view.rest::requestBody)).isEmpty();
        assertThat(onFx(view.rest::method)).isEqualTo("POST");
        assertThat(onFx(view.rest::address)).isEqualTo(address);
        assertThat(onFx(view.rest::status)).startsWith("201");
        assertThat(onFx(view.rest::responseBody)).isEqualTo(response);
        assertThat(onFx(view.rest::responseHeaderCount)).isEqualTo(headers);
        assertThat(audit.recent()).hasSize(recorded);
    }

    /** Clear all empties both sides at once, and keeps the method and the address. */
    @Test
    void clearAllEmptiesBothSides() throws Exception {
        ConnectorsDemoView view = view();
        String address = sendSomething(view);
        int recorded = audit.recent().size();

        run(() -> view.rest.clearAllButton().fire());
        assertThat(onFx(view.rest::requestHeaders)).isEmpty();
        assertThat(onFx(view.rest::requestBody)).isEmpty();
        assertThat(onFx(view.rest::status)).isBlank();
        assertThat(onFx(view.rest::responseBody)).isEmpty();
        assertThat(onFx(view.rest::responseHeaderCount)).isZero();
        assertThat(onFx(view.rest::message)).isEmpty();
        assertThat(onFx(view.rest::method)).isEqualTo("POST");
        assertThat(onFx(view.rest::address)).isEqualTo(address);
        assertThat(audit.recent()).hasSize(recorded);
    }

    /** While a request is being sent, none of the three Clears can be pressed, and pressing one does nothing. */
    @Test
    void everyClearIsOffWhileARequestIsSent() throws Exception {
        ConnectorsDemoView view = view();
        int closed = closedPortForClears();
        run(() -> view.rest.setRequest("GET", "http://127.0.0.1:" + closed + "/api/health", "Accept: text/plain", "x"));
        assertThat(onFx(() -> {
            view.rest.send();
            boolean off = view.rest.clearRequestButton().isDisabled();
            view.rest.clearRequest();
            view.rest.clearAll();
            return off && !view.rest.canClearAny() && "x".equals(view.rest.requestBody());
        })).isTrue();
        idle(view);
        assertThat(onFx(view.rest::canClear)).isTrue();
    }

    private static int closedPortForClears() throws Exception {
        try (ServerSocket s = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            return s.getLocalPort();
        }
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
        assertThat(onFx(view.rest::message)).isNotBlank();

        run(() -> view.rest.clearButton().fire());
        assertThat(onFx(view.rest::message)).isEmpty();
        assertThat(onFx(view.rest::status)).isBlank();
        assertThat(onFx(view.rest::responseBody)).isEmpty();
        assertThat(onFx(view.rest::method)).isEqualTo("GET");
        assertThat(onFx(view.rest::address)).isEqualTo(address);
        assertThat(onFx(view.rest::requestHeaders)).isEqualTo("Accept: application/json");
    }

    /**
     * In a real window, Clear hands the focus back to the SQL text, or to the address. It asks the scene for its
     * focus owner, because on some displays (GitHub's Macs) the test's window never becomes the active one.
     */
    @Test
    void clearPutsTheFocusWhereTheNextTryStarts() throws Exception {
        ConnectorsDemoView view = view();
        javafx.stage.Stage stage = onFx(() -> {
            javafx.stage.Stage s = new javafx.stage.Stage();
            javafx.scene.Parent top = view;
            while (top.getParent() != null) {
                top = top.getParent();
            }
            s.setScene(new javafx.scene.Scene(top, 1000, 640));
            s.show();
            return s;
        });
        try {
            run(() -> view.sql.clearButton().requestFocus());
            run(() -> view.sql.clearButton().fire());
            await(view, v -> v.sql.queryHasFocus());

            run(() -> view.selectTab(1));
            run(() -> view.rest.clearButton().requestFocus());
            run(() -> view.rest.clearButton().fire());
            await(view, v -> v.rest.addressHasFocus());
            for (javafx.scene.control.Button b : List.of(view.rest.clearRequestButton(), view.rest.clearAllButton())) {
                run(b::requestFocus);
                run(b::fire);
                await(view, v -> v.rest.addressHasFocus());
            }
        } finally {
            run(stage::close);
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
