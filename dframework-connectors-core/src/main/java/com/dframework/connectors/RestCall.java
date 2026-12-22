package com.dframework.connectors;

import java.io.IOException;
import java.net.ConnectException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.http.HttpClient;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * One request from Connectors Demo's REST tab: a method, an address, headers and a body. {@link #send} makes it,
 * and {@link #underTheHood} shows what will be sent, with secrets hidden.
 */
public record RestCall(String method, String address, List<Header> headers, String body) {

    /** Seconds to wait for an answer. */
    public static final int TIMEOUT_SECONDS = 5;

    /** Body text shown at most, in characters. */
    public static final int BODY_LIMIT = 200_000;

    public static final List<String> METHODS = List.of("GET", "POST", "PUT", "DELETE");

    /** The address the tab starts with. */
    public static final String DEFAULT_ADDRESS = "http://127.0.0.1:" + SampleApi.DEFAULT_PORT + "/api/books";

    /** Headers the JDK's client sets itself and won't take. */
    private static final Set<String> RESTRICTED = Set.of("connection", "content-length", "expect", "host", "upgrade");

    public record Header(String name, String value) {
    }

    /** What came back. */
    public record Response(int status, String reason, List<Header> headers, String body, boolean bodyCut,
            long durationMs) {

        /** "200 OK, in 12 ms" */
        public String summary() {
            return status + (reason.isEmpty() ? "" : " " + reason) + ", in " + durationMs + " ms";
        }
    }

    /** A request that couldn't be made, said plainly. */
    public static final class Problem extends Exception {
        private static final long serialVersionUID = 1L;

        Problem(String message) {
            super(message);
        }
    }

    public RestCall {
        method = method.strip().toUpperCase(Locale.ROOT);
        address = address.strip();
        headers = List.copyOf(headers);
        body = body == null ? "" : body;
    }

    /**
     * Reads "Name: value" lines as headers. Blank lines are skipped.
     *
     * @throws Problem naming the line that isn't one
     */
    public static List<Header> parseHeaders(String text) throws Problem {
        List<Header> out = new ArrayList<>();
        int n = 0;
        for (String line : text.split("\\R")) {
            n++;
            if (line.isBlank()) {
                continue;
            }
            int colon = line.indexOf(':');
            String name = colon < 0 ? "" : line.substring(0, colon).strip();
            if (colon < 0 || !name.matches("[A-Za-z0-9!#$%&'*+.^_`|~-]+")) {
                throw new Problem("Header line " + n + " should look like Name: value, such as Accept: application/json.");
            }
            if (RESTRICTED.contains(name.toLowerCase(Locale.ROOT))) {
                throw new Problem("Java sets the " + name + " header itself, so leave it out (line " + n + ").");
            }
            out.add(new Header(name, line.substring(colon + 1).strip()));
        }
        return out;
    }

    /** The address as a URI, or why it isn't one. */
    public URI uri() throws Problem {
        URI uri;
        try {
            uri = new URI(address);
        } catch (URISyntaxException e) {
            throw new Problem("That isn't an address: " + e.getReason() + ". Try " + DEFAULT_ADDRESS + ".");
        }
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if (!scheme.equals("http") && !scheme.equals("https")) {
            throw new Problem("The address should start with http:// or https://, such as " + DEFAULT_ADDRESS + ".");
        }
        if (uri.getHost() == null || uri.getHost().isEmpty()) {
            throw new Problem("The address needs a host, such as 127.0.0.1.");
        }
        return uri;
    }

    /** What will be sent, as text, with secret headers and any password in the address hidden. */
    public String underTheHood() {
        StringBuilder b = new StringBuilder();
        String shown = Secrets.address(address);
        String target = shown;
        String host = "";
        try {
            URI u = new URI(address);
            target = (u.getRawPath() == null || u.getRawPath().isEmpty() ? "/" : u.getRawPath())
                    + (u.getRawQuery() == null ? "" : "?" + Secrets.address("x://h/?" + u.getRawQuery()).substring(7));
            host = u.getHost() + (u.getPort() < 0 ? "" : ":" + u.getPort());
        } catch (URISyntaxException e) {
            // shown whole below
        }
        b.append(method).append(' ').append(target).append(" HTTP/1.1\n");
        if (!host.isEmpty()) {
            b.append("Host: ").append(host).append('\n');
        }
        for (Header h : headers) {
            b.append(h.name()).append(": ").append(Secrets.headerValue(h.name(), h.value())).append('\n');
        }
        if (hasBody() && headers.stream().noneMatch(h -> h.name().equalsIgnoreCase("Content-Type"))) {
            b.append("Content-Type: application/json\n");
        }
        if (hasBody()) {
            b.append('\n').append(body).append('\n');
        }
        b.append("\n(to ").append(shown).append(", waiting ").append(TIMEOUT_SECONDS).append(" seconds at most)");
        return b.toString();
    }

    private boolean hasBody() {
        return !body.isEmpty() && (method.equals("POST") || method.equals("PUT") || method.equals("DELETE"));
    }

    /** What may be recorded of it: no headers, no body, and the address with secrets hidden. */
    public Map<String, Object> details() {
        Map<String, Object> d = new LinkedHashMap<>();
        d.put("method", method);
        d.put("address", Secrets.address(address));
        return d;
    }

    /**
     * Sends it and waits up to {@link #TIMEOUT_SECONDS}.
     *
     * @throws Problem with a plain message if the address is wrong or nothing answered
     */
    public Response send(HttpClient client) throws Problem, InterruptedException {
        if (!METHODS.contains(method)) {
            throw new Problem("The method should be one of " + String.join(", ", METHODS) + ".");
        }
        URI uri = uri();
        HttpRequest.BodyPublisher publisher = hasBody()
                ? HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8)
                : HttpRequest.BodyPublishers.noBody();
        HttpRequest.Builder r = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(TIMEOUT_SECONDS))
                .method(method, publisher);
        boolean typed = false;
        for (Header h : headers) {
            try {
                r.header(h.name(), h.value());
            } catch (IllegalArgumentException e) {
                throw new Problem("Java won't send the " + h.name() + " header: " + e.getMessage());
            }
            typed |= h.name().equalsIgnoreCase("Content-Type");
        }
        if (hasBody() && !typed) {
            r.header("Content-Type", "application/json");
        }
        long start = System.nanoTime();
        HttpResponse<byte[]> answer;
        try {
            answer = client.send(r.build(), HttpResponse.BodyHandlers.ofByteArray());
        } catch (HttpConnectTimeoutException | ConnectException e) {
            throw nothingAnswered(uri);
        } catch (HttpTimeoutException e) {
            throw new Problem(Secrets.origin(uri) + " didn't answer within " + TIMEOUT_SECONDS + " seconds.");
        } catch (IOException e) {
            if (e.getCause() instanceof ConnectException) {
                throw nothingAnswered(uri);
            }
            throw new Problem("The request to " + Secrets.origin(uri) + " failed: "
                    + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage()));
        } catch (IllegalArgumentException e) {
            throw new Problem("Java won't send that request: " + e.getMessage());
        }
        long ms = (System.nanoTime() - start) / 1_000_000;
        List<Header> got = new ArrayList<>();
        answer.headers().map().forEach((name, values) -> {
            if (!name.equals(":status")) {
                values.forEach(v -> got.add(new Header(name, v)));
            }
        });
        String text = new String(answer.body(), StandardCharsets.UTF_8);
        boolean cut = text.length() > BODY_LIMIT;
        return new Response(answer.statusCode(), reason(answer.statusCode()), got,
                cut ? text.substring(0, BODY_LIMIT) : text, cut, ms);
    }

    private static Problem nothingAnswered(URI uri) {
        String where = Secrets.origin(uri);
        boolean sample = (uri.getHost().equals("127.0.0.1") || uri.getHost().equalsIgnoreCase("localhost"))
                && uri.getPort() == SampleApi.DEFAULT_PORT;
        return new Problem("Nothing answered at " + where + "." + (sample ? " Is the sample API running?" : ""));
    }

    /** The usual phrase for a status, as HTTP/2 sends none. */
    static String reason(int status) {
        return switch (status) {
            case 200 -> "OK";
            case 201 -> "Created";
            case 204 -> "No Content";
            case 301 -> "Moved Permanently";
            case 302 -> "Found";
            case 304 -> "Not Modified";
            case 400 -> "Bad Request";
            case 401 -> "Unauthorized";
            case 403 -> "Forbidden";
            case 404 -> "Not Found";
            case 405 -> "Method Not Allowed";
            case 409 -> "Conflict";
            case 429 -> "Too Many Requests";
            case 500 -> "Internal Server Error";
            case 502 -> "Bad Gateway";
            case 503 -> "Service Unavailable";
            default -> "";
        };
    }
}
