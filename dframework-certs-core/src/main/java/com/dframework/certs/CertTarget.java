package com.dframework.certs;

import java.net.URI;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.dframework.core.field.InputFilter;
import com.dframework.core.field.Validator;

/**
 * A server to inspect: a host name or address, and a port.
 *
 * @param host the name to connect to and to check the certificate against, such as {@code example.com}
 * @param port the TLS port, 443 for HTTPS
 */
public record CertTarget(String host, int port) {

    public static final int HTTPS_PORT = 443;

    /** {@code host:port}, {@code [::1]:port}, or {@code host} alone. */
    private static final Pattern HOST_PORT = Pattern.compile("^(\\[[0-9A-Fa-f:.]+\\]|[^:/\\s\\[\\]]+)(?::(\\d{1,5}))?$");
    /** Letters, digits, dots and hyphens; or an IPv6 address. Nothing a command line could misread. */
    private static final Pattern HOST = Pattern.compile("^([A-Za-z0-9]([A-Za-z0-9-]*[A-Za-z0-9])?\\.?)+$|^[0-9A-Fa-f:.]+$");

    public CertTarget {
        if (host == null || host.isBlank()) {
            throw new IllegalArgumentException("A host is needed.");
        }
        if (port < 1 || port > 65_535) {
            throw new IllegalArgumentException("A port is between 1 and 65535.");
        }
        host = host.toLowerCase(Locale.ROOT);
    }

    /**
     * Reads what someone typed: {@code example.com}, {@code example.com:8443},
     * {@code https://example.com/page} or {@code [::1]:443}. A URL's own port
     * counts; otherwise the port is 443.
     *
     * @return empty if it isn't a server address
     */
    public static Optional<CertTarget> parse(String text) {
        String t = text == null ? "" : text.strip();
        if (t.isEmpty() || t.startsWith("-")) {
            return Optional.empty();
        }
        if (t.contains("://")) {
            try {
                URI uri = URI.create(t);
                String host = uri.getHost();
                if (host == null) {
                    return Optional.empty();
                }
                int port = uri.getPort() > 0 ? uri.getPort()
                        : "http".equalsIgnoreCase(uri.getScheme()) ? 80 : HTTPS_PORT;
                return of(host.startsWith("[") ? host.substring(1, host.length() - 1) : host, port);
            } catch (IllegalArgumentException e) {
                return Optional.empty();
            }
        }
        Matcher m = HOST_PORT.matcher(t);
        if (!m.matches()) {
            return Optional.empty();
        }
        String host = m.group(1);
        if (host.startsWith("[")) {
            host = host.substring(1, host.length() - 1);
        }
        try {
            return of(host, m.group(2) == null ? HTTPS_PORT : Integer.parseInt(m.group(2)));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }

    private static Optional<CertTarget> of(String host, int port) {
        if (!HOST.matcher(host).matches() || port < 1 || port > 65_535) {
            return Optional.empty();
        }
        return Optional.of(new CertTarget(host, port));
    }

    /** The address field's rule: something {@link #parse} reads. */
    public static Validator validator() {
        return Validator.required().and(Validator.of(text -> parse(text).isPresent(),
                "Type a server, such as example.com, example.com:8443 or https://example.com."));
    }

    /** No spaces, and nothing longer than a URL needs. */
    public static InputFilter filter() {
        return InputFilter.maxLength(300).and(InputFilter.regex("[^\\s]*"));
    }

    /** {@code example.com:443}, or {@code [::1]:443}. */
    public String display() {
        return (host.contains(":") ? "[" + host + "]" : host) + ":" + port;
    }

    /** Whether the host is an IP address rather than a name, so no name is sent (no SNI). */
    public boolean isAddress() {
        return host.contains(":") || host.matches("[0-9.]+");
    }
}
