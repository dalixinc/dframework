package com.dframework.connectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import java.net.InetAddress;
import java.net.ServerSocket;
import java.time.Duration;

import org.junit.jupiter.api.Test;

/** PostgreSQL and MySQL with no server there: a plain message, quickly, and never the password. No server needed. */
class ServerConnectionTest {

    private static final char[] PASSWORD = "hunter2-Secret!".toCharArray();

    private static int closedPort() throws Exception {
        try (ServerSocket s = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            return s.getLocalPort();
        }
    }

    @Test
    void sayPlainlyWhenNoServerIsThere() throws Exception {
        for (DatabaseKind kind : new DatabaseKind[] {DatabaseKind.POSTGRESQL, DatabaseKind.MYSQL}) {
            int port = closedPort();
            DbTarget target = DbTarget.server(kind, "127.0.0.1", port, "shop", "reader");
            long start = System.nanoTime();
            SqlProblem p = catchThrowableOfType(SqlProblem.class, () -> SqlSession.open(target, PASSWORD, false));
            long seconds = Duration.ofNanos(System.nanoTime() - start).toSeconds();

            assertThat(p.kind()).isEqualTo(SqlProblem.Kind.CONNECT);
            assertThat(p.getMessage()).as(kind.name()).startsWith("Couldn't connect to " + kind.shortName()
                    + " at 127.0.0.1:" + port + ". Is the server running, and are the host, port, database, user "
                    + "and password right?").doesNotContain("hunter2").doesNotContain("\tat ")
                    .as("the driver itself answered").doesNotContain("No suitable driver");
            assertThat(seconds).as(kind + " took").isLessThan(DbTarget.CONNECT_SECONDS + 2);
        }
    }

    @Test
    void checksTheDetailsBeforeTryingAnything() {
        DbTarget noHost = DbTarget.server(DatabaseKind.POSTGRESQL, " ", 5432, "shop", "reader");
        assertThat(catchThrowableOfType(SqlProblem.class, () -> SqlSession.open(noHost, PASSWORD, false)))
                .hasMessage("Type the server's host, such as localhost.")
                .extracting(SqlProblem::kind).isEqualTo(SqlProblem.Kind.REFUSED);
        assertThat(DbTarget.server(DatabaseKind.MYSQL, "db", 0, "shop", "u").problem()).contains("usually uses 3306");
        assertThat(DbTarget.server(DatabaseKind.MYSQL, "db", 3306, "shop;drop", "u").problem()).contains("letters");
    }

    @Test
    void neverPutsThePasswordInTheUrlOrTheDetails() {
        DbTarget t = DbTarget.server(DatabaseKind.POSTGRESQL, "localhost", 5432, "shop", "reader");
        assertThat(t.jdbcUrl()).isEqualTo("jdbc:postgresql://localhost:5432/shop");
        assertThat(t.details()).containsOnlyKeys("database kind", "host", "port", "database", "user");
        assertThat(t.details().toString()).doesNotContain("hunter2");
        assertThat(t.properties(PASSWORD, true)).containsEntry("password", "hunter2-Secret!")
                .containsEntry("readOnly", "true");
        assertThat(DbTarget.server(DatabaseKind.MYSQL, "::1", 3306, "shop", "u").jdbcUrl())
                .isEqualTo("jdbc:mysql://[::1]:3306/shop");
    }

    @Test
    void hidesPasswordsInWhatDriversSay() {
        assertThat(Secrets.scrub("FATAL: login for hunter2-Secret! failed", PASSWORD)).isEqualTo("FATAL: login for "
                + Secrets.HIDDEN + " failed");
        assertThat(Secrets.scrub("url=jdbc:x?user=a&password=abc123&ssl=true", new char[0]))
                .isEqualTo("url=jdbc:x?user=a&password=" + Secrets.HIDDEN + "&ssl=true");
    }

    @Test
    void findsAllThreeDrivers() {
        assertThat(DriverCheck.found()).doesNotContainValue(null).containsOnlyKeys(DatabaseKind.values());
    }
}
