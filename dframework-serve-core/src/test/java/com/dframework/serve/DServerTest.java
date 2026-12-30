package com.dframework.serve;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.net.BindException;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DServerTest {

    @TempDir
    Path site;

    private final List<ServeRequest> heard = new CopyOnWriteArrayList<>();
    private final HttpClient client = HttpClient.newHttpClient();

    private HttpResponse<String> get(DServer server, String path) throws Exception {
        return client.send(HttpRequest.newBuilder(URI.create(server.url().replaceAll("/$", "") + path)).build(),
                HttpResponse.BodyHandlers.ofString());
    }

    /** Requests are reported after they're answered, on a server thread, so wait a moment for them. */
    private void awaitHeard(int n) throws InterruptedException {
        for (int i = 0; i < 200 && heard.size() < n; i++) {
            Thread.sleep(10);
        }
    }

    @Test
    void servesTheFolderAndReportsEachRequest() throws Exception {
        Files.writeString(site.resolve("index.html"), "<h1>Hello</h1>");
        try (DServer server = DServer.start(new ServeOptions(site.toString(), 0, false), heard::add)) {
            assertThat(server.url()).startsWith("http://127.0.0.1:").endsWith("/");
            assertThat(server.port()).isPositive();

            HttpResponse<String> page = get(server, "/");
            assertThat(page.statusCode()).isEqualTo(200);
            assertThat(page.body()).isEqualTo("<h1>Hello</h1>");
            awaitHeard(1);   // each is reported on a thread of its own, so the second could be reported first
            assertThat(get(server, "/missing.png").statusCode()).isEqualTo(404);

            awaitHeard(2);
            assertThat(heard).extracting(ServeRequest::path).containsExactly("/", "/missing.png");
            ServeRequest first = heard.get(0);
            assertThat(first.method()).isEqualTo("GET");
            assertThat(first.status()).isEqualTo(200);
            assertThat(first.bytes()).isEqualTo(14);
            assertThat(first.client()).isEqualTo("127.0.0.1");
            assertThat(heard.get(1).failed()).isTrue();
            assertThat(heard.get(1).statusText()).isEqualTo("404 Not Found");
            assertThat(server.requestCount()).isEqualTo(2);
        }
    }

    @Test
    void keepsHiddenFilesLinksAndParentFoldersPrivate() throws Exception {
        Path inside = Files.createDirectory(site.resolve("public"));
        Files.writeString(site.resolve("secret.txt"), "outside");
        Files.writeString(inside.resolve(".env"), "API_KEY=x");
        Files.writeString(Files.createDirectory(inside.resolve(".git")).resolve("config"), "token=x");
        Files.writeString(inside.resolve("a.b.txt"), "dots elsewhere are fine");
        Files.createSymbolicLink(inside.resolve("link"), site);
        try (DServer server = DServer.start(new ServeOptions(inside.toString(), 0, false), heard::add)) {
            assertThat(get(server, "/a.b.txt").statusCode()).isEqualTo(200);
            for (String hidden : List.of("/.env", "/%2Eenv", "/.git/", "/.git/config", "/%5C.env", "/.git%5Cconfig",
                    "/ENV~1", "/GIT~1/config")) {   // the last two are Windows' short names for them
                assertThat(get(server, hidden).statusCode()).as(hidden).isEqualTo(404);
            }
            HttpResponse<String> refused = get(server, "/.env");
            assertThat(refused.body()).doesNotContain("API_KEY");
            awaitHeard(10);
            assertThat(heard).as("refused requests are listed too").filteredOn(ServeRequest::failed).hasSize(9);
            assertThat(get(server, "/link/secret.txt").statusCode()).isEqualTo(404);
            assertThat(get(server, "/../secret.txt").statusCode()).isEqualTo(404);
            assertThat(get(server, "/%2e%2e/secret.txt").statusCode()).isEqualTo(404);
        }
    }

    @Test
    void stopsAndRefusesFurtherRequests() throws Exception {
        DServer server = DServer.start(new ServeOptions(site.toString(), 0, false), heard::add);
        server.stop();
        assertThat(server.isRunning()).isFalse();
        assertThatThrownBy(() -> get(server, "/")).isInstanceOf(IOException.class);
        server.stop();   // twice is fine
    }

    @Test
    void aTakenPortIsReportedPlainly() throws Exception {
        try (ServerSocket taken = new ServerSocket(0, 50, java.net.InetAddress.getLoopbackAddress())) {
            ServeOptions options = new ServeOptions(site.toString(), taken.getLocalPort(), false);
            assertThatThrownBy(() -> DServer.start(options, heard::add))
                    .isInstanceOf(BindException.class)
                    .satisfies(e -> assertThat(ServeReport.couldNotStart(options, e)).contains("already in use"));
        }
    }

    @Test
    void aFailingListenerDoesNotStopServing() throws Exception {
        Files.writeString(site.resolve("a.txt"), "a");
        try (DServer server = DServer.start(new ServeOptions(site.toString(), 0, false), r -> {
            throw new IllegalStateException("listener broke");
        })) {
            assertThat(get(server, "/a.txt").statusCode()).isEqualTo(200);
            assertThat(get(server, "/a.txt").statusCode()).isEqualTo(200);
        }
    }
}
