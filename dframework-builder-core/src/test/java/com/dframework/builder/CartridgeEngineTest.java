package com.dframework.builder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.InetAddress;
import java.net.ServerSocket;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.dframework.connectors.SampleApi;

/** Built Cartridges' connectors against Connectors Demo's samples, on this computer only. */
class CartridgeEngineTest {

    @TempDir
    Path temp;

    private final TestServices services = new TestServices();

    private CartridgeEngine engine() {
        return new CartridgeEngine(services, temp.resolve("sample.db"), Map.of("TOKEN", "t0ken-s3cret")::get);
    }

    @Test
    void bookFinderFindsBooksByWhatsTyped() throws Exception {
        Connector books = Examples.bookFinder().connector("books").orElseThrow();
        try (CartridgeEngine e = engine()) {
            CartridgeEngine.Result all = e.run(books, Map.of("title", "", "inStock", "false")::get);
            assertThat(all.rows()).hasSize(21);
            assertThat(all.columns()).containsExactly("title", "author", "year", "genre", "price", "stock");
            CartridgeEngine.Result emma = e.run(books, Map.of("title", "Emm", "inStock", "false")::get);
            assertThat(emma.rows()).extracting(r -> r.getFirst()).containsExactly("Emma");
            assertThat(emma.summary()).startsWith("1 row, in ");
            assertThat(emma.shown()).contains("LIKE '%' || 'Emm' || '%'");
            assertThat(emma.text()).startsWith("title\tauthor\tyear").contains("Emma\tJane Austen");
            CartridgeEngine.Result inStock = e.run(books, Map.of("title", "", "inStock", "true")::get);
            assertThat(inStock.rows()).hasSizeLessThan(21).allSatisfy(r -> assertThat(r.getLast()).isNotEqualTo("0"));
            // What's typed is a value, and can't change the statement.
            assertThat(e.run(books, Map.of("title", "' OR 1=1 --", "inStock", "false")::get).rows()).isEmpty();
        }
        assertThat(services.everything()).contains("\"action\":\"query\"").contains("'Emm'");
    }

    @Test
    void sqlOnlyEverReads() throws Exception {
        Connector delete = new Connector("q", ConnectorKind.SQL, Map.of("sql", "DELETE FROM books"));
        try (CartridgeEngine e = engine()) {
            assertThatThrownBy(() -> e.run(delete, n -> "")).isInstanceOf(CartridgeEngine.Problem.class)
                    .hasMessageStartingWith("Read-only: DELETE");
            Connector elsewhere = new Connector("q", ConnectorKind.SQL, Map.of("database",
                    temp.resolve("nothing-here.db").toString()));
            assertThatThrownBy(() -> e.run(elsewhere, n -> "")).hasMessageStartingWith("There's no database at ");
            assertThat(temp.resolve("nothing-here.db")).doesNotExist();
            assertThat(e.run(Examples.bookFinder().connector("books").orElseThrow(),
                    Map.of("title", "", "inStock", "false")::get).rows()).hasSize(21);
        }
    }

    @Test
    void restReadsJsonIntoRowsAndKeepsKeysOutOfTheLog() throws Exception {
        int port;
        try (ServerSocket s = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            port = s.getLocalPort();
        }
        try (SampleApi api = SampleApi.start(port); CartridgeEngine e = engine()) {
            Connector one = new Connector("r", ConnectorKind.REST, Map.of("address", api.base() + "books/{book}",
                    "headers", "Accept: application/json\nAuthorization: Bearer {env:TOKEN}"));
            CartridgeEngine.Result emma = e.run(one, Map.of("book", "2")::get);
            assertThat(emma.summary()).startsWith("200 OK");
            assertThat(emma.text()).contains("  \"title\": \"Emma\",\n");
            assertThat(emma.columns()).contains("id", "title");
            assertThat(emma.rows()).hasSize(1);
            Connector all = one.with("address", api.base() + "books");
            assertThat(e.run(all, n -> "").rows()).hasSize(21);
            assertThat(e.run(one, Map.of("book", "99")::get).summary()).startsWith("404");
            assertThatThrownBy(() -> e.run(one.with("headers", "X-Key: {env:MISSING}"), n -> "1"))
                    .hasMessageContaining("MISSING isn't set");
        }
        assertThat(services.everything()).contains("\"action\":\"request\"").doesNotContain("t0ken-s3cret");
    }

    @Test
    void readsJsonAsRowsOnlyWhenItIsSome() {
        List<String> columns = new java.util.ArrayList<>();
        List<List<String>> rows = new java.util.ArrayList<>();
        CartridgeEngine.asRows("[{\"a\": 1, \"b\": \"x\"}, {\"b\": \"y\", \"c\": [1,2]}]", columns, rows);
        assertThat(columns).containsExactly("a", "b", "c");
        assertThat(rows).containsExactly(List.of("1", "x", ""), List.of("", "y", "[1,2]"));
        for (String notRows : List.of("[1, 2]", "\"text\"", "not json", "")) {
            columns.clear();
            rows.clear();
            CartridgeEngine.asRows(notRows, columns, rows);
            assertThat(columns).as(notRows).isEmpty();
        }
    }

    @Test
    void jsonIsShownIndented() {
        assertThat(CartridgeEngine.readable("{\"a\":1,\"b\":[true,\"x\"],\"c\":{},\"d\":[]}")).isEqualTo("""
                {
                  "a": 1,
                  "b": [
                    true,
                    "x"
                  ],
                  "c": {},
                  "d": []
                }
                """);
        assertThat(CartridgeEngine.readable("not json")).isEqualTo("not json");
        assertThat(CartridgeEngine.readable("42")).isEqualTo("42");
    }

    @Test
    void previewShowsWhatWouldRun() {
        try (CartridgeEngine e = engine()) {
            assertThat(e.preview(Examples.bookApi().connector("lookup").orElseThrow(), Map.of("book", "3")::get))
                    .isEqualTo("GET http://127.0.0.1:8765/api/books/3");
            assertThat(e.preview(new Connector("q", ConnectorKind.SQL, Map.of("sql", "SELECT {a}")),
                    Map.of("a", "it's")::get)).isEqualTo("SELECT 'it''s'");
        }
    }
}
