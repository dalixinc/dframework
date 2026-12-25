package com.dframework.connectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.InetAddress;
import java.net.ServerSocket;
import java.nio.file.Path;
import java.util.List;
import java.util.prefs.Preferences;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.dframework.core.audit.AuditLog;
import com.dframework.core.plugin.Plugin;
import com.dframework.core.plugin.PluginServices;

/** What the two desks record: every step, and never a password or a secret header. */
class DeskAuditTest {

    private static final String PASSWORD = "Tr0ub4dor&3-secret";

    @TempDir
    Path temp;

    private final AuditLog log = AuditLog.inMemory();
    private final PluginServices services = new PluginServices() {
        @Override
        public Plugin plugin() {
            return new Plugin() {
                @Override
                public String id() {
                    return ConnectorsDemoInfo.ID;
                }

                @Override
                public String name() {
                    return ConnectorsDemoInfo.NAME;
                }
            };
        }

        @Override
        public AuditLog auditLog() {
            return log;
        }

        @Override
        public Preferences preferences() {
            throw new UnsupportedOperationException("not used");
        }

        @Override
        public void addCommand(String category, String name, Runnable action) {
        }
    };

    private String everything() {
        return log.recent().stream().map(AuditLog.Entry::toJson).reduce("", String::concat);
    }

    @Test
    void valuesAreSentAsValuesAndShownInTheirPlaces() throws Exception {
        DbTarget sample = DbTarget.sqlite(temp.resolve("sample.db"));
        try (SqlDesk desk = new SqlDesk(services)) {
            String sql = "SELECT title FROM books WHERE title LIKE '%' || ? || '%' ORDER BY title";
            assertThat(desk.run(sample, null, false, sql, List.of("Emma")).rows()).containsExactly(List.of("Emma"));
            // A value that would change the statement, if it were written into it, is only a value.
            assertThat(desk.run(sample, null, false, sql, List.of("x' OR '1'='1")).rows()).isEmpty();
            assertThat(desk.run(sample, null, false, "SELECT ? AS a, '?' AS b", List.of("it's")).rows())
                    .containsExactly(List.of("it's", "?"));
        }
        assertThat(everything()).contains("LIKE '%' || 'Emma' || '%'")
                .contains("'x'' OR ''1''=''1'")
                .contains("SELECT 'it''s' AS a, '?' AS b");
    }

    @Test
    void withValuesLeavesQuotedQuestionMarksAlone() {
        assertThat(ConnectorsReport.withValues("SELECT ?, '?', \"?\", ?", List.of("a", "b")))
                .isEqualTo("SELECT 'a', '?', \"?\", 'b'");
        assertThat(ConnectorsReport.withValues("SELECT 1", List.of())).isEqualTo("SELECT 1");
    }

    @Test
    void recordsConnectionsAndQueriesWithoutThePassword() throws Exception {
        DbTarget sample = DbTarget.sqlite(temp.resolve("sample.db"));
        int port;
        try (ServerSocket s = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            port = s.getLocalPort();
        }
        try (SqlDesk desk = new SqlDesk(services)) {
            assertThat(desk.run(sample, PASSWORD.toCharArray(), false, "SELECT * FROM books").rows()).hasSize(21);
            desk.run(sample, PASSWORD.toCharArray(), false, "SELECT 1");
            assertThat(desk.connectedTo()).contains("the SQLite sample database");
            assertThatThrownBy(() -> desk.run(sample, PASSWORD.toCharArray(), false, "DELETE FROM books"))
                    .hasMessageStartingWith("Read-only: DELETE");
            assertThatThrownBy(() -> desk.run(sample, PASSWORD.toCharArray(), false, "SELECT nothing FROM nowhere"))
                    .hasMessageStartingWith("SQLite said: ");

            DbTarget pg = DbTarget.server(DatabaseKind.POSTGRESQL, "127.0.0.1", port, "shop", "reader");
            assertThatThrownBy(() -> desk.run(pg, PASSWORD.toCharArray(), false,
                    "SELECT '" + PASSWORD + "'")).hasMessageStartingWith("Couldn't connect to PostgreSQL");
            assertThat(desk.connectedTo()).isEmpty();
        }

        List<AuditLog.Entry> entries = log.recent();
        assertThat(entries).extracting(AuditLog.Entry::action).containsExactly(
                "connect", "query", "query", "query", "query", "connect");
        assertThat(entries.get(0).details()).containsEntry("outcome", "connected").containsEntry("read-only", "true")
                .containsKey("file");
        assertThat(entries.get(1).details()).containsEntry("command", "SELECT * FROM books")
                .containsEntry("rows", "21").containsEntry("outcome", "ok").containsEntry("refused", "false");
        assertThat(entries.get(3).details()).containsEntry("outcome", "refused").containsEntry("refused", "true");
        assertThat(entries.get(4).details()).containsEntry("outcome", "failed");
        assertThat(entries.get(5).details()).containsEntry("outcome", "failed").containsEntry("host", "127.0.0.1")
                .containsEntry("user", "reader").containsEntry("database", "shop")
                .containsEntry("port", String.valueOf(port));
        assertThat(everything()).doesNotContain(PASSWORD).doesNotContain("Tr0ub4dor");
    }

    @Test
    void recordsTheSampleApiAndRequestsWithoutSecretHeaders() throws Exception {
        try (ApiDesk desk = new ApiDesk(services)) {
            SampleApi api = desk.startSampleApi(0);
            RestCall call = new RestCall("GET", api.base() + "books/2?token=" + PASSWORD,
                    RestCall.parseHeaders("Authorization: Bearer " + PASSWORD), "");
            assertThat(desk.send(call).status()).isEqualTo(200);
            assertThat(desk.send(new RestCall("GET", api.base() + "nope", List.of(), "")).status()).isEqualTo(404);
            desk.stopSampleApi();
            assertThatThrownBy(() -> desk.send(new RestCall("GET", api.base() + "health", List.of(), "")))
                    .hasMessageStartingWith("Nothing answered at http://127.0.0.1:" + api.port());
        }
        assertThat(log.recent()).extracting(AuditLog.Entry::action).containsExactly(
                "sample-api-start", "request", "request", "sample-api-stop", "request");
        assertThat(log.recent().get(1).details()).containsEntry("status", "200").containsEntry("outcome", "ok")
                .containsEntry("method", "GET");
        assertThat(log.recent().get(2).details()).containsEntry("outcome", "error 404");
        assertThat(log.recent().get(4).details()).containsEntry("outcome", "failed");
        assertThat(everything()).doesNotContain(PASSWORD).doesNotContain("Bearer");
    }

    @Test
    void underTheHoodNeverShowsThePassword() {
        DbTarget pg = DbTarget.server(DatabaseKind.POSTGRESQL, "localhost", 5432, "shop", "reader");
        String shown = ConnectorsReport.connection(pg, true, false);
        assertThat(shown).contains("URL:    jdbc:postgresql://localhost:5432/shop", "user = reader",
                "password = " + Secrets.HIDDEN, "readOnly = true", "connectTimeout = 5", "Connection.setReadOnly(true)");
        assertThat(ConnectorsReport.connection(pg, false, true)).contains("password = (none typed)",
                "Changes: allowed").doesNotContain("readOnly");
        assertThat(ConnectorsReport.connection(DbTarget.sqlite(temp.resolve("s.db")), false, false))
                .contains("open_mode = 1", "the file is opened read-only").doesNotContain("password");
    }
}
