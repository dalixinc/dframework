package com.dframework.host;

import static org.assertj.core.api.Assertions.assertThat;

import com.dframework.core.export.OwnPrograms;
import com.dframework.core.host.Hosting;
import com.dframework.core.login.OwnerSetting;
import com.sun.net.httpserver.HttpServer;
import java.io.ByteArrayInputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublisher;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** The door's limits. Its addresses, HTTPS and health check are tested with each App Deck's own server. */
class HostedDoorTest {

    private HttpServer server;

    /** Answers with how much was sent. */
    private void start(String... more) throws Exception {
        Map<String, String> settings = new HashMap<>(Map.of(Hosting.HOSTED, "yes", Hosting.PORT, "1", Hosting.ADDRESSES, "localhost",
                OwnerSetting.NAME, "dana", OwnerSetting.PASSWORD, "correct horse", Hosting.DATA, System.getProperty("java.io.tmpdir"),
                Hosting.MOST_UPLOAD, "1"));
        for (int i = 0; i < more.length; i += 2) {
            settings.put(more[i], more[i + 1]);
        }
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        var work = server.createContext("/x-api/", exchange -> {
            if (exchange.getRequestURI().getPath().endsWith("burst")) {
                throw new OutOfMemoryError("as if");
            }
            try (exchange) {
                byte[] said;
                int status = 200;
                try {
                    said = String.valueOf(exchange.getRequestBody().readAllBytes().length).getBytes(StandardCharsets.UTF_8);
                } catch (java.io.IOException e) {
                    said = e.getMessage().getBytes(StandardCharsets.UTF_8);
                    status = 500;
                }
                exchange.sendResponseHeaders(status, said.length);
                exchange.getResponseBody().write(said);
            }
        });
        HostedDoor.on(server, Hosting.read(OwnPrograms.DPAINT, settings).orElseThrow(), path -> path.endsWith("open"), work);
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private HttpResponse<String> send(String route, BodyPublisher body) throws Exception {
        return HttpClient.newHttpClient().send(HttpRequest.newBuilder(URI.create("http://localhost:" + server.getAddress().getPort() + "/x-api/" + route))
                .POST(body).build(), HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void whatsTooLargeIsRefusedWhetherOrNotItSaysSo() throws Exception {
        start();
        assertThat(send("any", BodyPublishers.ofByteArray(new byte[1 << 20])).body()).isEqualTo("1048576");
        HttpResponse<String> large = send("any", BodyPublishers.ofByteArray(new byte[(1 << 20) + 1]));
        assertThat(large.statusCode()).isEqualTo(413);
        assertThat(large.body()).contains("The most that DPaint's settings allow here is 1 MB.");
        HttpResponse<String> silent = send("any", BodyPublishers.ofInputStream(() -> new ByteArrayInputStream(new byte[1_100_000])));
        assertThat(silent.statusCode()).isEqualTo(500);
        assertThat(silent.body()).contains("too large");
    }

    @Test
    void withNoMemoryLeftNothingNewIsBegun() throws Exception {
        start(Hosting.MEMORY, "128");
        byte[][] held = new byte[100][];
        for (int i = 0; i < held.length; i++) {
            held[i] = new byte[1 << 20];
        }
        HttpResponse<String> open = send("open", BodyPublishers.noBody());
        assertThat(open.statusCode()).isEqualTo(507);
        assertThat(open.body()).contains("no memory left for that. Save your work");
        assertThat(send("save", BodyPublishers.noBody()).statusCode()).as("what they have can still be saved").isEqualTo(200);
        assertThat(held[held.length - 1]).as("still held until here").isNotNull();
        assertThat(send("burst", BodyPublishers.noBody()).statusCode()).isEqualTo(507);
    }
}
