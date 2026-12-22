package com.dframework.connectors;

import java.net.URI;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Keeping secrets out of what Connectors Demo shows, copies and records: passwords in driver messages, secret
 * headers, and passwords or keys in addresses.
 */
public final class Secrets {

    /** What a hidden secret shows as. */
    public static final String HIDDEN = "••••••";

    private static final Pattern PASSWORD_SETTING =
            Pattern.compile("(?i)\\b(password|passwd|pwd)(\\s*[=:]\\s*)([^\\s&;,)\"']+)");

    private static final Pattern SECRET_NAME =
            Pattern.compile("(?i)(auth|token|secret|password|passwd|pwd|api[-_]?key|cookie|session|signature|credential)");

    private Secrets() {
    }

    /**
     * {@code text} with the password, and anything that looks like a password setting, hidden. Drivers sometimes
     * repeat what they were given in their messages.
     */
    public static String scrub(String text, char[] password) {
        if (text == null) {
            return "";
        }
        String out = text;
        if (password != null && password.length > 0) {
            out = out.replace(new String(password), HIDDEN);
        }
        return PASSWORD_SETTING.matcher(out).replaceAll(m -> Matcher.quoteReplacement(m.group(1) + m.group(2) + HIDDEN));
    }

    /** Whether a header's value is a secret, by its name: Authorization, Cookie, X-Api-Key, …Token and the like. */
    public static boolean isSecretHeader(String name) {
        return SECRET_NAME.matcher(name).find();
    }

    /** The header's value as it may be shown: hidden if it's a secret. */
    public static String headerValue(String name, String value) {
        return isSecretHeader(name) ? HIDDEN : value;
    }

    /**
     * An address as it may be shown and recorded: a password in it ({@code user:password@}) and the values of
     * query parameters named like secrets ({@code ?api_key=…}) hidden.
     */
    public static String address(String address) {
        String out = address.replaceAll("(?<=//)([^/@:]*):[^/@]*@", "$1:" + Matcher.quoteReplacement(HIDDEN) + "@");
        int q = out.indexOf('?');
        if (q < 0) {
            return out;
        }
        StringBuilder b = new StringBuilder(out.substring(0, q + 1));
        String[] parts = out.substring(q + 1).split("&", -1);
        for (int i = 0; i < parts.length; i++) {
            String part = parts[i];
            int eq = part.indexOf('=');
            if (eq > 0 && SECRET_NAME.matcher(part.substring(0, eq)).find()) {
                part = part.substring(0, eq + 1) + HIDDEN;
            }
            b.append(i > 0 ? "&" : "").append(part);
        }
        return b.toString();
    }

    /** "http://127.0.0.1:8765", for saying where nothing answered. */
    public static String origin(URI uri) {
        String scheme = uri.getScheme() == null ? "http" : uri.getScheme().toLowerCase(Locale.ROOT);
        return scheme + "://" + uri.getHost() + (uri.getPort() < 0 ? "" : ":" + uri.getPort());
    }
}
