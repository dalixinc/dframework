package com.dframework.kb;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads the Markdown the knowledge base is written in: headings, paragraphs, bulleted and numbered lists (nested),
 * fenced code, tables, dividing lines, and within text bold, italic, code, links and line breaks. It is the part of
 * GitHub's Markdown the articles use, not all of it. Anything it doesn't know stays as plain text, and HTML in the
 * text is never read as HTML (apart from {@code <br>}, a line break).
 */
public final class MarkdownReader {

    private static final Pattern HEADING = Pattern.compile("^(#{1,6})\\s+(.*?)\\s*#*\\s*$");
    private static final Pattern LIST_ITEM = Pattern.compile("^( *)([-*+]|\\d{1,9}[.)])\\s+(.*)$");
    private static final Pattern RULE = Pattern.compile("^ {0,3}([-*_])( *\\1){2,} *$");
    private static final Pattern TABLE_DIVIDER = Pattern.compile("^ *\\|? *:?-+:? *(\\| *:?-+:? *)*\\|? *$");
    private static final Pattern BREAK_TAG = Pattern.compile("(?i)^<br\\s*/?>");

    private final List<String> lines;
    private final Map<String, Integer> anchorsUsed = new HashMap<>();
    private int at;

    private MarkdownReader(String markdown) {
        List<String> all = new ArrayList<>();
        for (String line : markdown.replace("\r\n", "\n").replace('\r', '\n').split("\n", -1)) {
            all.add(line.replace("\t", "    "));
        }
        this.lines = all;
    }

    /** Reads an article. Its title is its first level-1 heading, or {@code fallbackTitle} when it has none. */
    public static Article read(String markdown, String fallbackTitle) {
        List<Block> blocks = new MarkdownReader(markdown).blocks();
        String title = blocks.stream()
                .filter(b -> b instanceof Block.Heading h && h.level() == 1)
                .map(b -> ((Block.Heading) b).plainText())
                .findFirst()
                .orElse(fallbackTitle);
        return new Article(title, blocks);
    }

    /** The anchor GitHub gives a heading: lower case, punctuation dropped, spaces as hyphens. */
    public static String anchor(String headingText) {
        StringBuilder out = new StringBuilder();
        for (char c : headingText.toLowerCase(Locale.ROOT).toCharArray()) {
            if (Character.isLetterOrDigit(c) || c == '-' || c == '_') {
                out.append(c);
            } else if (c == ' ') {
                out.append('-');
            }
        }
        return out.toString();
    }

    // ---- blocks ----------------------------------------------------------------------------

    private List<Block> blocks() {
        List<Block> blocks = new ArrayList<>();
        while (at < lines.size()) {
            String line = lines.get(at);
            if (line.isBlank()) {
                at++;
            } else if (isFence(line)) {
                blocks.add(code());
            } else if (HEADING.matcher(line).matches()) {
                blocks.add(heading());
            } else if (RULE.matcher(line).matches()) {
                blocks.add(new Block.Rule());
                at++;
            } else if (isTableStart(at)) {
                blocks.add(table());
            } else if (LIST_ITEM.matcher(line).matches()) {
                blocks.add(list(indent(line)));
            } else {
                blocks.add(paragraph());
            }
        }
        return blocks;
    }

    private static boolean isFence(String line) {
        return line.stripLeading().startsWith("```");
    }

    private boolean startsBlock(int index) {
        String line = lines.get(index);
        return isFence(line) || HEADING.matcher(line).matches() || RULE.matcher(line).matches()
                || isTableStart(index) || LIST_ITEM.matcher(line).matches();
    }

    private Block.CodeBlock code() {
        String fence = lines.get(at).stripLeading();
        int ticks = 0;
        while (ticks < fence.length() && fence.charAt(ticks) == '`') {
            ticks++;
        }
        String language = fence.substring(ticks).trim();
        int space = language.indexOf(' ');
        if (space > 0) {
            language = language.substring(0, space);
        }
        String closing = "`".repeat(ticks);
        at++;
        StringBuilder code = new StringBuilder();
        while (at < lines.size() && !lines.get(at).strip().equals(closing)) {
            if (!code.isEmpty()) {
                code.append('\n');
            }
            code.append(lines.get(at));
            at++;
        }
        at++;   // the closing fence, if there was one
        return new Block.CodeBlock(language, code.toString());
    }

    private Block.Heading heading() {
        Matcher m = HEADING.matcher(lines.get(at));
        m.matches();
        at++;
        List<Inline> text = inlines(m.group(2));
        String base = anchor(Inline.plain(text));
        // As GitHub does, a second heading with the same name gets -1, a third -2.
        int seen = anchorsUsed.merge(base, 1, Integer::sum) - 1;
        return new Block.Heading(m.group(1).length(), text, seen == 0 ? base : base + "-" + seen);
    }

    private Block.Paragraph paragraph() {
        List<Inline> text = new ArrayList<>();
        boolean first = true;
        while (at < lines.size() && !lines.get(at).isBlank() && (first || !startsBlock(at))) {
            String line = lines.get(at);
            if (!first && !(text.getLast() instanceof Inline.Break)) {
                text.add(new Inline.Text(" "));
            }
            boolean hardBreak = line.endsWith("  ") || line.endsWith("\\");
            String content = line.endsWith("\\") ? line.substring(0, line.length() - 1) : line;
            text.addAll(inlines(content.strip()));
            if (hardBreak) {
                text.add(new Inline.Break());
            }
            first = false;
            at++;
        }
        while (!text.isEmpty() && text.getLast() instanceof Inline.Break) {
            text.removeLast();
        }
        return new Block.Paragraph(merge(text));
    }

    private Block.ListBlock list(int indent) {
        Matcher first = LIST_ITEM.matcher(lines.get(at));
        first.matches();
        boolean ordered = Character.isDigit(first.group(2).charAt(0));
        int start = ordered ? Integer.parseInt(first.group(2).substring(0, first.group(2).length() - 1)) : 1;
        List<Block.ListItem> items = new ArrayList<>();
        List<Inline> text = null;
        List<Block.ListBlock> children = new ArrayList<>();
        while (at < lines.size()) {
            String line = lines.get(at);
            if (line.isBlank()) {
                int next = at + 1;
                while (next < lines.size() && lines.get(next).isBlank()) {
                    next++;
                }
                Matcher after = next < lines.size() ? LIST_ITEM.matcher(lines.get(next)) : null;
                if (after != null && after.matches() && indent(lines.get(next)) >= indent
                        && (indent(lines.get(next)) > indent || ordered == isOrdered(after))) {
                    at = next;   // a list with blank lines between its items
                    continue;
                }
                break;
            }
            Matcher m = LIST_ITEM.matcher(line);
            if (!m.matches()) {
                if (text != null && indent(line) > indent && !isFence(line)) {
                    // the item's text, carried on to the next line
                    text.add(new Inline.Text(" "));
                    text.addAll(inlines(line.strip()));
                    at++;
                    continue;
                }
                break;
            }
            int itemIndent = m.group(1).length();
            if (itemIndent < indent) {
                break;
            }
            if (itemIndent > indent && text != null) {
                children.add(list(itemIndent));
                continue;
            }
            if (isOrdered(m) != ordered) {
                break;
            }
            if (text != null) {
                items.add(new Block.ListItem(merge(text), children));
            }
            text = new ArrayList<>(inlines(m.group(3).strip()));
            children = new ArrayList<>();
            at++;
        }
        if (text != null) {
            items.add(new Block.ListItem(merge(text), children));
        }
        return new Block.ListBlock(ordered, start, items);
    }

    private static boolean isOrdered(Matcher item) {
        return Character.isDigit(item.group(2).charAt(0));
    }

    private static int indent(String line) {
        int n = 0;
        while (n < line.length() && line.charAt(n) == ' ') {
            n++;
        }
        return n;
    }

    private boolean isTableStart(int index) {
        return lines.get(index).strip().startsWith("|") && index + 1 < lines.size()
                && lines.get(index + 1).contains("-") && TABLE_DIVIDER.matcher(lines.get(index + 1)).matches();
    }

    private Block.Table table() {
        List<List<Inline>> header = cells(lines.get(at)).stream().map(MarkdownReader::inlines).toList();
        at += 2;
        List<List<List<Inline>>> rows = new ArrayList<>();
        while (at < lines.size() && lines.get(at).strip().startsWith("|")) {
            List<String> cells = cells(lines.get(at));
            List<List<Inline>> row = new ArrayList<>();
            for (int c = 0; c < header.size(); c++) {
                row.add(c < cells.size() ? inlines(cells.get(c)) : List.of());
            }
            rows.add(row);
            at++;
        }
        return new Block.Table(header, rows);
    }

    /** A table row's cells: split on {@code |}, but not on one inside code or written {@code \|}. */
    static List<String> cells(String row) {
        String s = row.strip();
        if (s.startsWith("|")) {
            s = s.substring(1);
        }
        if (s.endsWith("|") && !s.endsWith("\\|")) {
            s = s.substring(0, s.length() - 1);
        }
        List<String> cells = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        boolean inCode = false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length() && s.charAt(i + 1) == '|') {
                cell.append('|');
                i++;
            } else if (c == '`') {
                inCode = !inCode;
                cell.append(c);
            } else if (c == '|' && !inCode) {
                cells.add(cell.toString().strip());
                cell.setLength(0);
            } else {
                cell.append(c);
            }
        }
        cells.add(cell.toString().strip());
        return cells;
    }

    // ---- text within a block -------------------------------------------------------------

    /** Reads a line's bold, italic, code, links and line breaks. */
    static List<Inline> inlines(String s) {
        List<Inline> out = new ArrayList<>();
        StringBuilder text = new StringBuilder();
        int i = 0;
        while (i < s.length()) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length() && isPunctuation(s.charAt(i + 1))) {
                text.append(s.charAt(i + 1));
                i += 2;
                continue;
            }
            if (c == '`') {
                int ticks = run(s, i, '`');
                int close = findTicks(s, i + ticks, ticks);
                if (close >= 0) {
                    flush(text, out);
                    String code = s.substring(i + ticks, close);
                    if (code.length() > 1 && code.startsWith(" ") && code.endsWith(" ") && !code.isBlank()) {
                        code = code.substring(1, code.length() - 1);
                    }
                    out.add(new Inline.Code(code));
                    i = close + ticks;
                    continue;
                }
                text.append("`".repeat(ticks));
                i += ticks;
                continue;
            }
            if (s.startsWith("**", i) && i + 2 < s.length() && !Character.isWhitespace(s.charAt(i + 2))) {
                int close = findStrongClose(s, i + 2);
                if (close > i + 2) {
                    flush(text, out);
                    out.add(new Inline.Strong(inlines(s.substring(i + 2, close))));
                    i = close + 2;
                    continue;
                }
            }
            if (c == '*' && !s.startsWith("**", i) && i + 1 < s.length() && !Character.isWhitespace(s.charAt(i + 1))) {
                int close = findEmphasisClose(s, i + 1);
                if (close > i + 1) {
                    flush(text, out);
                    out.add(new Inline.Emphasis(inlines(s.substring(i + 1, close))));
                    i = close + 1;
                    continue;
                }
            }
            if (c == '[') {
                int labelEnd = matching(s, i, '[', ']');
                if (labelEnd > 0 && labelEnd + 1 < s.length() && s.charAt(labelEnd + 1) == '(') {
                    int targetEnd = matching(s, labelEnd + 1, '(', ')');
                    if (targetEnd > 0) {
                        flush(text, out);
                        out.add(new Inline.Link(inlines(s.substring(i + 1, labelEnd)),
                                s.substring(labelEnd + 2, targetEnd).strip()));
                        i = targetEnd + 1;
                        continue;
                    }
                }
            }
            if (c == '<') {
                Matcher br = BREAK_TAG.matcher(s.substring(i));
                if (br.find()) {
                    flush(text, out);
                    out.add(new Inline.Break());
                    i += br.end();
                    continue;
                }
            }
            text.append(c);
            i++;
        }
        flush(text, out);
        return out;
    }

    private static boolean isPunctuation(char c) {
        return "\\`*_{}[]()#+-.!|<>~\"'".indexOf(c) >= 0;
    }

    private static int run(String s, int from, char c) {
        int n = 0;
        while (from + n < s.length() && s.charAt(from + n) == c) {
            n++;
        }
        return n;
    }

    /** Where a code span of {@code ticks} backticks closes, or -1. */
    private static int findTicks(String s, int from, int ticks) {
        int i = from;
        while (i < s.length()) {
            if (s.charAt(i) == '`') {
                int n = run(s, i, '`');
                if (n == ticks) {
                    return i;
                }
                i += n;
            } else {
                i++;
            }
        }
        return -1;
    }

    /** Skips a code span starting at {@code i}, returning where scanning should go on. */
    private static int skipCode(String s, int i) {
        int ticks = run(s, i, '`');
        int close = findTicks(s, i + ticks, ticks);
        return close < 0 ? i + ticks : close + ticks;
    }

    private static int findStrongClose(String s, int from) {
        int i = from;
        while (i < s.length() - 1) {
            char c = s.charAt(i);
            if (c == '`') {
                i = skipCode(s, i);
            } else if (c == '\\') {
                i += 2;
            } else if (s.startsWith("**", i) && !Character.isWhitespace(s.charAt(i - 1))) {
                // In "***", the bold closes on the last two: the first belongs to italic inside it.
                while (i + 2 < s.length() && s.charAt(i + 2) == '*') {
                    i++;
                }
                return i;
            } else {
                i++;
            }
        }
        return -1;
    }

    private static int findEmphasisClose(String s, int from) {
        int i = from;
        while (i < s.length()) {
            char c = s.charAt(i);
            if (c == '`') {
                i = skipCode(s, i);
            } else if (c == '\\') {
                i += 2;
            } else if (s.startsWith("**", i)) {
                int close = findStrongClose(s, i + 2);
                if (close < 0) {
                    return -1;
                }
                i = close + 2;   // bold inside the italic
            } else if (c == '*' && !Character.isWhitespace(s.charAt(i - 1))) {
                return i;
            } else {
                i++;
            }
        }
        return -1;
    }

    /** Where the bracket opened at {@code open} closes, counting nested ones and skipping code; or -1. */
    private static int matching(String s, int open, char opening, char closing) {
        int depth = 0;
        int i = open;
        while (i < s.length()) {
            char c = s.charAt(i);
            if (c == '`') {
                i = skipCode(s, i);
                continue;
            }
            if (c == '\\') {
                i += 2;
                continue;
            }
            if (c == opening) {
                depth++;
            } else if (c == closing && --depth == 0) {
                return i;
            }
            i++;
        }
        return -1;
    }

    private static void flush(StringBuilder text, List<Inline> out) {
        if (!text.isEmpty()) {
            out.add(new Inline.Text(text.toString()));
            text.setLength(0);
        }
    }

    /** Joins neighbouring plain texts, so a paragraph's lines read as one. */
    private static List<Inline> merge(List<Inline> inlines) {
        List<Inline> out = new ArrayList<>();
        for (Inline inline : inlines) {
            if (inline instanceof Inline.Text t && !out.isEmpty() && out.getLast() instanceof Inline.Text before) {
                out.set(out.size() - 1, new Inline.Text(before.text() + t.text()));
            } else {
                out.add(inline);
            }
        }
        return out;
    }
}
