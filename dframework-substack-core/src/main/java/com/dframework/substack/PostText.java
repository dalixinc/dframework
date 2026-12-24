package com.dframework.substack;

import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Turns a post's HTML into readable text: paragraphs, headings and list items on lines of their own, entities
 * decoded, and nothing run. Scripts, styles, pictures drawn in SVG, forms, buttons and embedded frames are dropped
 * with what's in them, as are Substack's subscribe and share boxes. A picture becomes its description, if it has
 * one. The result is plain text, so nothing in a feed can run or fetch anything.
 */
public final class PostText {

    /** The readable text, and whether the feed gave only part of the post. */
    public record Result(String text, boolean partial) {
    }

    /** Elements dropped with everything inside them. */
    private static final Set<String> DROPPED = Set.of("script", "style", "svg", "form", "button", "iframe",
            "noscript", "template", "object", "video", "audio", "select", "textarea", "head", "math");

    /** Substack's own boxes inside a post, dropped too: subscribe, share and button rows. */
    private static final Pattern DROPPED_CLASS = Pattern.compile(
            "class\\s*=\\s*\"[^\"]*\\b(subscription-widget[\\w-]*|button-wrapper|captioned-button-wrap|"
                    + "subscribe-widget|share-dialog|image-link-expand|footnote-anchor)\\b", Pattern.CASE_INSENSITIVE);

    /** Elements that start a paragraph of their own. */
    private static final Set<String> BLOCKS = Set.of("p", "div", "h1", "h2", "h3", "h4", "h5", "h6", "blockquote",
            "pre", "ul", "ol", "figure", "figcaption", "table", "tr", "hr", "section", "article", "header",
            "footer", "aside", "dl", "dt", "dd");

    /** A paid post's feed entry ends with only a "Read more" link to the post. */
    private static final Pattern READ_MORE = Pattern.compile(
            "<p>\\s*<a\\b[^>]*>\\s*Read more\\s*</a>\\s*</p>\\s*$", Pattern.CASE_INSENSITIVE);

    private static final Pattern ALT = Pattern.compile("\\balt\\s*=\\s*\"([^\"]*)\"", Pattern.CASE_INSENSITIVE);

    private static final Map<String, String> ENTITIES = Map.ofEntries(Map.entry("amp", "&"), Map.entry("lt", "<"),
            Map.entry("gt", ">"), Map.entry("quot", "\""), Map.entry("apos", "'"), Map.entry("nbsp", "\u00a0"),
            Map.entry("ndash", "\u2013"), Map.entry("mdash", "\u2014"), Map.entry("hellip", "\u2026"),
            Map.entry("lsquo", "\u2018"), Map.entry("rsquo", "\u2019"), Map.entry("ldquo", "\u201c"),
            Map.entry("rdquo", "\u201d"), Map.entry("copy", "\u00a9"), Map.entry("reg", "\u00ae"),
            Map.entry("trade", "\u2122"), Map.entry("bull", "\u2022"), Map.entry("middot", "\u00b7"),
            Map.entry("laquo", "\u00ab"), Map.entry("raquo", "\u00bb"), Map.entry("deg", "\u00b0"),
            Map.entry("times", "\u00d7"), Map.entry("pound", "\u00a3"), Map.entry("euro", "\u20ac"));

    private PostText() {
    }

    /**
     * @param html the post's HTML, from {@code content:encoded}
     * @param link the post's page, which a cut-short post sends the reader to
     */
    public static Result read(String html, String link) {
        String h = html == null ? "" : html;
        Matcher more = READ_MORE.matcher(h);
        boolean partial = more.find();
        if (partial) {
            h = h.substring(0, more.start());
        }
        return new Result(toText(h), partial);
    }

    static String toText(String html) {
        StringBuilder out = new StringBuilder();
        int pre = 0;
        int item = 0;   // inside a list item, whose paragraphs stay on its line
        int i = 0;
        int n = html.length();
        while (i < n) {
            char c = html.charAt(i);
            if (c != '<') {
                int next = html.indexOf('<', i);
                int end = next < 0 ? n : next;
                String text = decode(html.substring(i, end));
                out.append(pre > 0 ? text : text.replaceAll("\\s+", " "));
                i = end;
                continue;
            }
            if (html.startsWith("<!--", i)) {
                int close = html.indexOf("-->", i + 4);
                i = close < 0 ? n : close + 3;
                continue;
            }
            int close = tagEnd(html, i);
            if (close < 0) {   // a lone "<": text, not a tag
                out.append('<');
                i++;
                continue;
            }
            String tag = html.substring(i + 1, close);
            i = close + 1;
            boolean closing = tag.startsWith("/");
            String name = name(closing ? tag.substring(1) : tag);
            if (name.isEmpty() || tag.startsWith("!") || tag.startsWith("?")) {
                continue;
            }
            boolean selfClosing = tag.endsWith("/");
            if (!closing && !selfClosing && (DROPPED.contains(name) || DROPPED_CLASS.matcher(tag).find())) {
                i = skip(html, i, name);
                continue;
            }
            switch (name) {
                case "br" -> out.append('\n');
                case "li" -> {
                    if (closing) {
                        item = Math.max(item - 1, 0);
                    } else {
                        item++;
                        out.append("\n\u2022 ");
                    }
                }
                case "img" -> {
                    Matcher alt = ALT.matcher(tag);
                    if (alt.find() && !alt.group(1).isBlank()) {
                        out.append("\n[Picture: ").append(decode(alt.group(1)).strip()).append("]\n");
                    }
                }
                case "td", "th" -> out.append(' ');
                default -> {
                    if (BLOCKS.contains(name) && item > 0 && (name.equals("p") || name.equals("div"))) {
                        if (!out.isEmpty() && !Character.isWhitespace(out.charAt(out.length() - 1))) {
                            out.append(' ');
                        }
                    } else if (BLOCKS.contains(name)) {
                        out.append("\n\n");
                        if (name.equals("pre")) {
                            pre += closing ? -1 : 1;
                            pre = Math.max(pre, 0);
                        }
                    }
                }
            }
        }
        return tidy(out.toString());
    }

    /** Where the tag starting at {@code start} ends, quotes respected; -1 if it doesn't. */
    private static int tagEnd(String html, int start) {
        if (start + 1 >= html.length()) {
            return -1;
        }
        char first = html.charAt(start + 1);
        if (!Character.isLetter(first) && first != '/' && first != '!' && first != '?') {
            return -1;
        }
        char quote = 0;
        for (int j = start + 1; j < html.length(); j++) {
            char c = html.charAt(j);
            if (quote != 0) {
                if (c == quote) {
                    quote = 0;
                }
            } else if (c == '"' || c == '\'') {
                quote = c;
            } else if (c == '>') {
                return j;
            }
        }
        return -1;
    }

    private static String name(String tag) {
        int j = 0;
        while (j < tag.length() && (Character.isLetterOrDigit(tag.charAt(j)) || tag.charAt(j) == '-')) {
            j++;
        }
        return tag.substring(0, j).toLowerCase(Locale.ROOT);
    }

    /** Past the element called {@code name} whose start tag ends just before {@code from}, nested ones counted. */
    private static int skip(String html, int from, String name) {
        Pattern p = Pattern.compile("<(/?)" + Pattern.quote(name) + "\\b[^>]*?(/?)>", Pattern.CASE_INSENSITIVE);
        Matcher m = p.matcher(html);
        int depth = 1;
        int at = from;
        while (m.find(at)) {
            if (m.group(1).isEmpty()) {
                if (m.group(2).isEmpty()) {
                    depth++;
                }
            } else if (--depth == 0) {
                return m.end();
            }
            at = m.end();
        }
        return html.length();
    }

    static String decode(String s) {
        if (s.indexOf('&') < 0) {
            return s;
        }
        StringBuilder b = new StringBuilder();
        int i = 0;
        while (i < s.length()) {
            char c = s.charAt(i);
            int semi = c == '&' ? s.indexOf(';', i) : -1;
            if (semi > i + 1 && semi - i <= 10) {
                String e = s.substring(i + 1, semi);
                String r = null;
                try {
                    if (e.startsWith("#x") || e.startsWith("#X")) {
                        r = new String(Character.toChars(Integer.parseInt(e.substring(2), 16)));
                    } else if (e.startsWith("#")) {
                        r = new String(Character.toChars(Integer.parseInt(e.substring(1))));
                    } else {
                        r = ENTITIES.get(e);
                    }
                } catch (IllegalArgumentException notANumber) {
                    r = null;
                }
                if (r != null) {
                    b.append(r);
                    i = semi + 1;
                    continue;
                }
            }
            b.append(c);
            i++;
        }
        return b.toString();
    }

    /** Each line trimmed, at most one blank line between paragraphs, none at either end. */
    private static String tidy(String s) {
        StringBuilder b = new StringBuilder();
        int blank = 0;
        for (String line : s.replace('\u00a0', ' ').split("\n", -1)) {
            String t = line.strip();
            if (t.isEmpty()) {
                blank++;
                continue;
            }
            if (b.toString().endsWith("\u2022")) {   // a list item whose text is in a paragraph of its own
                b.append(' ');
            } else if (!b.isEmpty()) {
                b.append(blank > 0 ? "\n\n" : "\n");
            }
            b.append(t);
            blank = 0;
        }
        return b.toString();
    }
}
