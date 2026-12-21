package com.dframework.sig;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * One hash as checksum files and tools write it: the hash alone; a line from
 * {@code sha256sum}, {@code shasum} or {@code md5sum} (the hash, then a space
 * and a space or a star, then the file name); or the BSD style,
 * {@code SHA256 (file name) = hash}.
 *
 * @param hex       the hash, in lower case
 * @param name      the file name the line gives, as written, or empty
 * @param algorithm the algorithm the line names (only the BSD style does)
 */
public record ChecksumLine(String hex, String name, Optional<HashAlgorithm> algorithm) {

    private static final Pattern BSD =
            Pattern.compile("^\\\\?([A-Za-z][A-Za-z0-9/_-]*)\\s*\\((.*)\\)\\s*=\\s*([0-9A-Fa-f]+)$");
    private static final Pattern SUM = Pattern.compile("^\\\\?([0-9A-Fa-f]{8,})[ \\t]+\\*?(.+)$");
    private static final Pattern ALONE = Pattern.compile("^([0-9A-Fa-f]{8,})$");

    public ChecksumLine {
        hex = hex.toLowerCase(Locale.ROOT);
    }

    /** Reads one line, or nothing if it isn't one of the shapes above. */
    public static Optional<ChecksumLine> parse(String line) {
        String s = line.strip();
        Matcher m = BSD.matcher(s);
        if (m.matches()) {
            return Optional.of(new ChecksumLine(m.group(3), unescape(s, m.group(2)), HashAlgorithm.fromName(m.group(1))));
        }
        m = ALONE.matcher(s);
        if (m.matches()) {
            return Optional.of(new ChecksumLine(m.group(1), "", Optional.empty()));
        }
        m = SUM.matcher(s);
        if (m.matches()) {
            return Optional.of(new ChecksumLine(m.group(1), unescape(s, m.group(2).strip()), Optional.empty()));
        }
        return Optional.empty();
    }

    /** The name's last part, without a leading {@code *} or {@code ./}: what's compared with the chosen file's name. */
    public String fileName() {
        return baseName(name);
    }

    /** The last part of a path as written in a checksum file, with either kind of slash. */
    static String baseName(String name) {
        String n = name.strip();
        while (n.startsWith("*")) {
            n = n.substring(1);
        }
        int slash = Math.max(n.lastIndexOf('/'), n.lastIndexOf('\\'));
        return slash >= 0 ? n.substring(slash + 1) : n;
    }

    /** GNU tools start a line with a backslash when its name has a backslash or a newline, which they escape. */
    private static String unescape(String line, String name) {
        if (!line.startsWith("\\")) {
            return name;
        }
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (c == '\\' && i + 1 < name.length()) {
                char next = name.charAt(++i);
                out.append(next == 'n' ? '\n' : next == 'r' ? '\r' : next);
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }
}
