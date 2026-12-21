package com.dframework.webapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.dframework.core.audit.AuditLog;
import com.dframework.core.exec.CommandRunner;
import com.dframework.core.json.Json;
import com.dframework.core.json.JsonException;
import com.dframework.dig.DigReport;
import com.sun.net.httpserver.HttpServer;

/**
 * DFramework Web's local API over real HTTP, as the browser reaches it. Requests are written by hand on a
 * socket, because Java's own HTTP client won't send a Host header of a test's choosing.
 */
class WebApiTest {

    private final AuditLog audit = AuditLog.inMemory();
    private HttpServer server;

    /** Serves the API on 127.0.0.1, with dig where {@code findDig} says. */
    private int serve(Optional<Path> dig) throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        // Certificate Inspector as the demos have it; Signature Manager with a keyring folder that doesn't exist.
        com.dframework.sig.SigSetup noKeyring = new com.dframework.sig.SigSetup(Map.of("GNUPGHOME",
                Path.of(System.getProperty("java.io.tmpdir"), "no-such-keyring-" + System.nanoTime()).toString(),
                "PATH", System.getenv().getOrDefault("PATH", "")), com.dframework.sig.HostSystem.current());
        server.createContext(WebApi.PATH, new WebApi(new DigEndpoint(audit, () -> dig), new CertsEndpoint(audit),
                new SigEndpoint(audit, noKeyring)));
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.start();
        return server.getAddress().getPort();
    }

    @AfterEach
    void stop() {
        if (server != null) {
            server.stop(0);
        }
    }

    /** What came back: the status, the headers as one text, and the body. */
    private record Reply(int status, String headers, String body) {

        @SuppressWarnings("unchecked")
        Map<String, Object> json() {
            try {
                return (Map<String, Object>) Json.parse(body);
            } catch (JsonException e) {
                throw new AssertionError("Not JSON: " + body, e);
            }
        }
    }

    private static Reply ask(int port, String method, String path, String host, String origin) throws IOException {
        try (Socket socket = new Socket(InetAddress.getLoopbackAddress(), port)) {
            socket.setSoTimeout(30_000);
            StringBuilder request = new StringBuilder(method + " " + path + " HTTP/1.1\r\n");
            request.append("Host: ").append(host).append("\r\n");
            if (origin != null) {
                request.append("Origin: ").append(origin).append("\r\n");
            }
            request.append("Connection: close\r\n\r\n");
            OutputStream out = socket.getOutputStream();
            out.write(request.toString().getBytes(StandardCharsets.US_ASCII));
            out.flush();
            InputStream in = socket.getInputStream();
            String all = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            int split = all.indexOf("\r\n\r\n");
            String head = all.substring(0, split);
            return new Reply(Integer.parseInt(head.split(" ")[1]), head, all.substring(split + 4));
        }
    }

    private static Reply get(int port, String path) throws IOException {
        return ask(port, "GET", path, "127.0.0.1:" + port, null);
    }

    @Test
    void statusSaysWhetherDigIsInstalled() throws IOException {
        int port = serve(Optional.empty());
        Reply reply = get(port, "/dframework-api/status");
        assertThat(reply.status()).isEqualTo(200);
        assertThat(reply.headers()).containsIgnoringCase("Content-Type: application/json")
                .doesNotContainIgnoringCase("Access-Control-Allow-Origin");
        assertThat(reply.json()).containsEntry("localDig", true).containsEntry("digFound", false)
                .containsEntry("missingDig", DigReport.MISSING_DIG).containsEntry("certs", true)
                .containsEntry("sigKeys", true).containsKey("gpgFound");
    }

    @Test
    void aMissingDigIsAnAnswerNotAnErrorPage() throws IOException {
        int port = serve(Optional.empty());
        Reply reply = get(port, "/dframework-api/dig?name=example.com");
        assertThat(reply.status()).isEqualTo(200);
        assertThat(reply.json()).containsEntry("ok", false).containsEntry("digFound", false)
                .containsEntry("error", DigReport.MISSING_DIG);
        assertThat(audit.recent()).isEmpty();
    }

    @Test
    void refusesNamesAndServersDigWouldReadAsOptions() throws IOException {
        int port = serve(Optional.of(Path.of("dig")));
        for (String name : new String[] {"-f%2Fetc%2Fpasswd", "%2Bshort", "%40evil"}) {
            Reply reply = get(port, "/dframework-api/dig?name=" + name);
            assertThat(reply.status()).as(name).isEqualTo(400);
            assertThat(reply.json()).containsEntry("error", "A name can't start with -, + or @");
        }
        Reply server = get(port, "/dframework-api/dig?name=example.com&server=-f");
        assertThat(server.json()).containsEntry("error", "A server can't start with -, + or @");
        assertThat(audit.recent()).as("refusals aren't recorded").isEmpty();
    }

    @Test
    void refusesAnythingNotOnTheFixedLists() throws IOException {
        int port = serve(Optional.of(Path.of("dig")));
        Map<String, String> asked = Map.of(
                "/dframework-api/dig?name=example.com&type=AXFR", "Unknown record type: AXFR",
                "/dframework-api/dig?name=example.com&flags=short,%2Bnotcp", "Unknown flag: +notcp",
                "/dframework-api/dig?name=example.com&extra=%2Btries%3D1", "Unknown parameter: extra",
                "/dframework-api/dig?name=example.com&name=other.com", "Given twice: name",
                "/dframework-api/dig?name=example.com&timeout=31", "The timeout must be 1 to 30 seconds",
                "/dframework-api/dig?name=example.com&flags=reverse", "A reverse lookup needs an IP address, like 8.8.8.8",
                "/dframework-api/dig?name=example.com&run=..%2Fx", "A run id is letters, digits and hyphens");
        for (var entry : asked.entrySet()) {
            Reply reply = get(port, entry.getKey());
            assertThat(reply.status()).as(entry.getKey()).isEqualTo(400);
            assertThat(reply.json()).as(entry.getKey()).containsEntry("error", entry.getValue());
        }
    }

    @Test
    void readsFlagsTheWayTheDesktopNamesThem() {
        DigEndpoint.Parsed parsed = DigEndpoint.parse("name=8.8.8.8&flags=reverse,answer-only,dnssec&server=1.1.1.1&timeout=3&run=a1");
        assertThat(parsed.refusal()).isNull();
        assertThat(String.join(" ", com.dframework.dig.DigCommand.arguments(parsed.options())))
                .isEqualTo("dig @1.1.1.1 -x 8.8.8.8 +dnssec +noall +answer +time=3");
        assertThat(parsed.run()).isEqualTo("a1");
    }

    @Test
    void refusesOtherHostsOriginsAndMethods() throws IOException {
        int port = serve(Optional.empty());
        String path = "/dframework-api/status";
        // DNS rebinding: a name of someone else's pointed at 127.0.0.1.
        assertThat(ask(port, "GET", path, "evil.example:" + port, null).status()).isEqualTo(403);
        assertThat(ask(port, "GET", path, "127.0.0.1:1", null).status()).isEqualTo(403);
        // Another website's page asking.
        assertThat(ask(port, "GET", path, "127.0.0.1:" + port, "https://evil.example").status()).isEqualTo(403);
        assertThat(ask(port, "GET", path, "127.0.0.1:" + port, "http://127.0.0.1:" + port).status()).isEqualTo(200);
        assertThat(ask(port, "GET", path, "localhost:" + port, "http://localhost:" + port).status()).isEqualTo(200);
        Reply post = ask(port, "POST", path, "127.0.0.1:" + port, null);
        assertThat(post.status()).isEqualTo(405);
        assertThat(post.headers()).contains("Allow: GET");
        assertThat(get(port, "/dframework-api/nothing").status()).isEqualTo(404);
    }

    @Test
    void runsARealLookupWhenDigIsInstalled() throws IOException {
        Optional<Path> dig = CommandRunner.locate("dig");
        assumeTrue(dig.isPresent(), "dig isn't installed here");
        int port = serve(dig);
        Reply reply = get(port, "/dframework-api/dig?name=example.com&type=A&timeout=2");
        Map<String, Object> json = reply.json();
        // The network may or may not be there, so the exit code can be anything: dig ran, and said so.
        assertThat(json).containsEntry("ok", true).containsEntry("command", "dig example.com A +time=2")
                .containsKeys("exitCode", "lines", "durationMs", "records", "statusTone", "statusText")
                .containsEntry("cancelled", false);
        assertThat(audit.recent()).singleElement().satisfies(entry -> {
            assertThat(entry.source()).isEqualTo("com.dframework.dig");
            assertThat(entry.details()).containsEntry("via", "DFramework Web")
                    .containsEntry("command", "dig example.com A +time=2");
        });
    }

    @Test
    void stopEndsTheRunningDig() throws Exception {
        Optional<Path> dig = CommandRunner.locate("dig");
        assumeTrue(dig.isPresent(), "dig isn't installed here");
        int port = serve(dig);
        // 192.0.2.1 is reserved for documentation, so nothing answers and dig would wait 3 × 10 seconds.
        CompletableFuture<Reply> lookup = CompletableFuture.supplyAsync(() -> {
            try {
                return get(port, "/dframework-api/dig?name=example.com&server=192.0.2.1&timeout=10&run=test-1");
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        });
        Reply stopped = null;
        for (int i = 0; i < 50; i++) {
            Thread.sleep(100);
            stopped = get(port, "/dframework-api/dig/stop?run=test-1");
            if (Boolean.TRUE.equals(stopped.json().get("stopped"))) {
                break;
            }
        }
        assertThat(stopped.json()).containsEntry("stopped", true);
        Map<String, Object> json = lookup.get(10, TimeUnit.SECONDS).json();
        assertThat(json).containsEntry("ok", true).containsEntry("cancelled", true)
                .containsEntry("statusTone", "warning");
        assertThat((String) json.get("statusText")).startsWith("Cancelled after");
        assertThat(((Number) json.get("durationMs")).longValue()).isLessThan(10_000);
    }
}
