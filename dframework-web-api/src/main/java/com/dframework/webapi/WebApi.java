package com.dframework.webapi;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

import com.dframework.core.audit.AuditLog;
import com.dframework.core.json.Json;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

/**
 * DFramework Web's local API: the addresses under {@code /dframework-api/} that the desktop demos answer
 * when they serve the browser version. {@code WebLauncher} puts it beside the app's files.
 *
 * <table>
 *   <caption>What it answers, all GET</caption>
 *   <tr><td>{@code status}</td><td>{@code {"localDig": true, "digFound": true}}: what's on offer</td></tr>
 *   <tr><td>{@code dig?name=…&type=…&server=…&flags=…&timeout=…&run=…}</td><td>runs a lookup:
 *       see {@link DigEndpoint#lookup}</td></tr>
 *   <tr><td>{@code dig/stop?run=…}</td><td>stops that lookup's dig</td></tr>
 * </table>
 *
 * <p>Before anything else, every request must pass these checks, or it gets a 403 or 405 and nothing runs:
 * <ul>
 *   <li><b>GET only.</b> Nothing here changes anything, and other methods are refused.</li>
 *   <li><b>From this computer.</b> {@code WebLauncher} only listens on 127.0.0.1 anyway.</li>
 *   <li><b>The Host header is this server's own</b>, {@code 127.0.0.1} or {@code localhost} with its port.
 *       A web page elsewhere can point a name of its own at 127.0.0.1 ("DNS rebinding"), but its requests
 *       then carry that name, and are refused.</li>
 *   <li><b>No Origin header from anywhere else.</b> Browsers add one to requests from other websites.</li>
 * </ul>
 * And no {@code Access-Control-Allow-Origin} header is ever sent, so other websites can't read an answer.
 *
 * <p>More Cartridges can be added later as more paths beside {@code dig}.
 */
public final class WebApi implements HttpHandler {

    /** Where the API lives: the same as {@code WebLauncher.API_PATH}. */
    public static final String PATH = "/dframework-api/";

    private final DigEndpoint dig;

    /** The API with Local dig, using {@code dig} as DNS Dig does. */
    public WebApi(DigEndpoint dig) {
        this.dig = dig;
    }

    /** The API the demos serve: Local dig with this computer's dig, recorded in the application's audit log. */
    public static WebApi forDemos() {
        return new WebApi(new DigEndpoint(AuditLog.getDefault()));
    }

    /** Stops any lookups still running. */
    public void stopAll() {
        dig.stopAll();
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            String refusal = refusal(exchange);
            if (refusal != null) {
                int status = exchange.getRequestMethod().equals("GET") ? 403 : 405;
                if (status == 405) {
                    exchange.getResponseHeaders().set("Allow", "GET");
                }
                send(exchange, status, error(refusal));
                return;
            }
            String path = exchange.getRequestURI().getPath();
            String query = exchange.getRequestURI().getRawQuery();
            switch (path.substring(PATH.length())) {
                case "status" -> {
                    Map<String, Object> body = new LinkedHashMap<>();
                    body.put("localDig", true);
                    body.putAll(dig.status());
                    send(exchange, 200, body);
                }
                case "dig" -> {
                    DigEndpoint.Answer answer = dig.lookup(query);
                    send(exchange, answer.status(), answer.body());
                }
                case "dig/stop" -> {
                    DigEndpoint.Answer answer = dig.stop(query);
                    send(exchange, answer.status(), answer.body());
                }
                default -> send(exchange, 404, error("Nothing here: " + path));
            }
        }
    }

    /** Why this request may not be answered at all, or {@code null} if it may. */
    static String refusal(HttpExchange exchange) {
        if (!exchange.getRequestMethod().equals("GET")) {
            return "Only GET is answered here.";
        }
        InetSocketAddress from = exchange.getRemoteAddress();
        if (from == null || !from.getAddress().isLoopbackAddress()) {
            return "Only this computer may ask.";
        }
        int port = exchange.getLocalAddress().getPort();
        String host = exchange.getRequestHeaders().getFirst("Host");
        if (host == null || !(host.equals("127.0.0.1:" + port) || host.equals("localhost:" + port))) {
            return "Open DFramework Web as http://127.0.0.1:" + port + "/ to use this.";
        }
        String origin = exchange.getRequestHeaders().getFirst("Origin");
        if (origin != null && !(origin.equals("http://127.0.0.1:" + port) || origin.equals("http://localhost:" + port))) {
            return "Only DFramework Web itself may ask.";
        }
        return null;
    }

    private static Map<String, Object> error(String why) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("ok", false);
        body.put("refused", true);
        body.put("error", why);
        return body;
    }

    private static void send(HttpExchange exchange, int status, Map<String, Object> body) throws IOException {
        byte[] bytes = Json.write(body).getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
    }
}
