package com.dframework.host;

import com.dframework.core.login.WebLogin;
import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import java.util.List;

/** What a login needs from a request. */
public final class Callers {

    private Callers() {
    }

    /**
     * Who is asking. A header that was sent more than once is one with every value in it, in order: a visitor could send an
     * X-Forwarded-For of their own, and the first one alone would be theirs, not the proxy's.
     */
    public static WebLogin.Caller of(HttpExchange exchange) {
        Headers headers = exchange.getRequestHeaders();
        return new WebLogin.Caller(name -> all(headers, name), headers.getOrDefault("Cookie", List.of()),
                exchange.getRemoteAddress().getAddress().getHostAddress());
    }

    static String all(Headers headers, String name) {
        List<String> values = headers.get(name);
        return values == null || values.isEmpty() ? null : String.join(",", values);
    }
}
