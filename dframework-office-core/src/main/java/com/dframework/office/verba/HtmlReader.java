package com.dframework.office.verba;

import com.dframework.office.verba.ParaFormat.Align;
import com.dframework.office.verba.ParaFormat.ListItem;
import com.dframework.office.verba.ParaFormat.Mark;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads what's pasted from a browser: its words, the formatting DVerba has, and pictures that are in it. Nothing else gets in.
 * Scripts and styles are passed over, a link is only kept if it's an ordinary one, and a picture on the web is never fetched.
 */
final class HtmlReader {

    /** @param left how many pictures are only on the web */
    record Read(Doc doc, int left) {
    }

    private static final int LONGEST = 40_000_000;
    private static final int DEEPEST = 500;
    private static final Pattern ATTRIBUTE = Pattern.compile("([a-zA-Z-]+)\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\s\"'>]+))");
    private static final Pattern RGB = Pattern.compile("rgba?\\(\\s*(\\d{1,3})[\\s,]+(\\d{1,3})[\\s,]+(\\d{1,3})(?:[\\s,/]+([\\d.]+%?))?\\s*\\)");
    private static final Pattern LENGTH = Pattern.compile("([\\d.]{1,8})(pt|px|em|rem|%)?");
    private static final Set<String> SKIPPED = Set.of("script", "style", "head", "title", "template", "noscript", "iframe", "object", "svg", "math", "select", "textarea", "button");
    private static final Set<String> BLOCKS = Set.of("p", "div", "h1", "h2", "h3", "h4", "h5", "h6", "li", "ul", "ol", "tr", "table", "tbody", "thead", "blockquote", "pre",
            "section", "article", "header", "footer", "main", "nav", "aside", "figure", "figcaption", "address", "dl", "dt", "dd", "hr", "body", "html", "form", "fieldset");
    private static final Set<String> ALONE = Set.of("br", "hr", "img", "meta", "link", "input", "col", "wbr", "area", "base", "source", "embed", "track", "param");
    private static final Set<String> ANY_FONT = Set.of("serif", "sans-serif", "system-ui", "inherit", "initial", "unset", "cursive", "fantasy", "-apple-system", "blinkmacsystemfont", "ui-sans-serif",
            "ui-serif", "ui-monospace");
    private static final Map<String, String> ENTITIES = Map.ofEntries(Map.entry("amp", "&"), Map.entry("lt", "<"), Map.entry("gt", ">"), Map.entry("quot", "\""), Map.entry("apos", "'"),
            Map.entry("nbsp", "\u00A0"), Map.entry("ndash", "–"), Map.entry("mdash", "—"), Map.entry("hellip", "…"), Map.entry("lsquo", "‘"), Map.entry("rsquo", "’"),
            Map.entry("ldquo", "“"), Map.entry("rdquo", "”"), Map.entry("bull", "•"), Map.entry("euro", "€"), Map.entry("pound", "£"), Map.entry("copy", "©"), Map.entry("reg", "®"),
            Map.entry("trade", "™"), Map.entry("deg", "°"), Map.entry("middot", "·"), Map.entry("times", "×"), Map.entry("laquo", "«"), Map.entry("raquo", "»"), Map.entry("shy", "\u00AD"));
    private static final Map<String, Integer> COLOURS = Map.ofEntries(Map.entry("black", 0), Map.entry("white", 0xFFFFFF), Map.entry("red", 0xFF0000), Map.entry("green", 0x008000),
            Map.entry("blue", 0x0000FF), Map.entry("yellow", 0xFFFF00), Map.entry("orange", 0xFFA500), Map.entry("purple", 0x800080), Map.entry("gray", 0x808080), Map.entry("grey", 0x808080),
            Map.entry("cyan", 0x00FFFF), Map.entry("magenta", 0xFF00FF), Map.entry("lime", 0x00FF00), Map.entry("navy", 0x000080), Map.entry("teal", 0x008080), Map.entry("maroon", 0x800000));

    /** What an element changes, for itself and what's in it. */
    private record State(String tag, CharFormat format, Style style, Align align, boolean asWritten, int list, int level, Mark mark) {

        State with(CharFormat now) {
            return new State(tag, now, style, align, asWritten, list, level, mark);
        }
    }

    private final String html;
    private final Deque<State> outer = new ArrayDeque<>();
    private State now = new State("", CharFormat.PLAIN, Style.NORMAL, Align.LEFT, false, 0, -1, null);
    private final List<Paragraph> paragraphs = new ArrayList<>();
    private final List<Run> runs = new ArrayList<>();
    private boolean spaceBefore = true;
    private boolean marked;
    private int lists;
    private int left;
    private long length;

    private HtmlReader(String html) {
        this.html = html;
    }

    static Read read(String html) {
        String part = html.length() > LONGEST ? html.substring(0, LONGEST) : html;
        int from = part.indexOf("<!--StartFragment-->");   // what Windows and browsers say was really copied
        int to = part.lastIndexOf("<!--EndFragment-->");
        return new HtmlReader(from >= 0 && to > from ? part.substring(from, to) : part).all();
    }

    private Read all() {
        int at = 0;
        while (at < html.length() && length < Doc.MOST_TEXT && paragraphs.size() < Doc.MOST_PARAGRAPHS) {
            int tag = html.indexOf('<', at);
            words(html.substring(at, tag < 0 ? html.length() : tag));
            if (tag < 0) {
                break;
            }
            if (html.startsWith("<!--", tag)) {
                int end = html.indexOf("-->", tag);
                at = end < 0 ? html.length() : end + 3;
                continue;
            }
            int next = tag + 1 < html.length() ? html.charAt(tag + 1) : ' ';
            if (!Character.isLetter(next) && next != '/' && next != '!' && next != '?') {
                words("<");
                at = tag + 1;
                continue;
            }
            int end = close(tag);
            if (end < 0) {
                break;
            }
            at = element(html.substring(tag + 1, end), end + 1);
        }
        block();
        return new Read(new Doc(PageSetup.A4, Styles.USUAL, paragraphs), left);
    }

    /** Where a tag ends. A quoted part can have a > in it. */
    private int close(int from) {
        char quote = 0;
        for (int i = from; i < html.length(); i++) {
            char c = html.charAt(i);
            if (quote != 0) {
                quote = c == quote ? 0 : quote;
            } else if (c == '>') {
                return i;
            } else if ((c == '"' || c == '\'') && html.charAt(i - 1) == '=') {
                quote = c;
            }
        }
        return -1;
    }

    /** Answers where to go on from. */
    private int element(String tag, int after) {
        boolean closing = tag.startsWith("/");
        String body = closing ? tag.substring(1) : tag;
        int end = 0;
        while (end < body.length() && Character.isLetterOrDigit(body.charAt(end))) {
            end++;
        }
        String name = body.substring(0, end).toLowerCase(Locale.ROOT);
        if (name.isEmpty()) {
            return after;
        }
        if (closing) {
            closed(name);
            return after;
        }
        if (SKIPPED.contains(name)) {
            if (body.endsWith("/")) {
                return after;
            }
            Matcher until = Pattern.compile("</" + name + "\\s*>", Pattern.CASE_INSENSITIVE).matcher(html);
            return until.find(after) ? until.end() : html.length();
        }
        Map<String, String> attributes = new HashMap<>();
        Matcher each = ATTRIBUTE.matcher(body);
        each.region(end, body.length());
        while (each.find()) {
            String value = each.group(2) != null ? each.group(2) : each.group(3) != null ? each.group(3) : each.group(4);
            attributes.putIfAbsent(each.group(1).toLowerCase(Locale.ROOT), value);
        }
        switch (name) {
            case "br" -> {
                add(String.valueOf(Run.LINE));
                spaceBefore = true;
            }
            case "hr" -> block();
            case "img" -> image(attributes);
            default -> opened(name, attributes);
        }
        return after;
    }

    private void opened(String name, Map<String, String> attributes) {
        if (ALONE.contains(name)) {
            return;
        }
        if (BLOCKS.contains(name)) {
            block();
        } else if ((name.equals("td") || name.equals("th")) && !runs.isEmpty()) {
            add("\t");
            spaceBefore = true;
        }
        if (outer.size() >= DEEPEST) {
            return;
        }
        outer.push(now);
        CharFormat format = now.format();
        Style style = now.style();
        Align align = now.align();
        boolean asWritten = now.asWritten() || name.equals("pre");
        int list = now.list();
        int level = now.level();
        Mark mark = now.mark();
        switch (name) {
            case "b", "strong", "th" -> format = format.withBold(true);
            case "i", "em", "cite", "var" -> format = format.withItalic(true);
            case "u", "ins" -> format = format.withUnderline(true);
            case "s", "strike", "del" -> format = format.withStrike(true);
            case "mark" -> format = format.withHighlight(0xFFFF00);
            case "code", "pre", "kbd", "samp", "tt" -> format = format.withFont("Courier New");
            case "a" -> format = format.withLink(entities(attributes.getOrDefault("href", "")));
            case "h1" -> style = Style.HEADING_1;
            case "h2" -> style = Style.HEADING_2;
            case "h3", "h4", "h5", "h6" -> style = Style.HEADING_3;
            case "ul", "ol" -> {
                list = level < 0 ? ++lists : list;
                level = Math.min(ListItem.DEEPEST, level + 1);
                mark = name.equals("ul") ? Mark.BULLET : Mark.NUMBER;
            }
            case "li" -> marked = false;
            default -> {
                // Only what its style says.
            }
        }
        String own = entities(attributes.getOrDefault("style", "")) + ";" + (attributes.containsKey("align") ? "text-align:" + attributes.get("align") : "")
                + (name.equals("font") && attributes.containsKey("color") ? ";color:" + attributes.get("color") : "");
        for (String rule : own.split(";")) {
            int colon = rule.indexOf(':');
            if (colon < 0) {
                continue;
            }
            String property = rule.substring(0, colon).strip().toLowerCase(Locale.ROOT);
            String value = rule.substring(colon + 1).strip();
            if (property.equals("text-align")) {
                align = switch (value.toLowerCase(Locale.ROOT)) {
                    case "center" -> Align.CENTRE;
                    case "right", "end" -> Align.RIGHT;
                    case "justify" -> Align.JUSTIFIED;
                    default -> Align.LEFT;
                };
            } else if (property.equals("white-space")) {
                asWritten = value.startsWith("pre");
            } else {
                format = styled(format, style, property, value.toLowerCase(Locale.ROOT), value);
            }
        }
        now = new State(name, format, style, align, asWritten, list, level, mark);
    }

    private static CharFormat styled(CharFormat format, Style style, String property, String value, String written) {
        boolean heading = style.heading();
        return switch (property) {
            case "font-weight" -> {
                boolean bold = value.startsWith("bold") || value.matches("[6-9]00");
                yield format.withBold(bold == heading ? null : (Boolean) bold);
            }
            case "font-style" -> format.withItalic(value.startsWith("italic") || value.startsWith("oblique") ? Boolean.TRUE : null);
            case "text-decoration", "text-decoration-line" -> value.contains("none") && format.link() == null ? format.withUnderline(false).withStrike(false)
                    : format.withUnderline(format.underline() || value.contains("underline")).withStrike(format.strike() || value.contains("line-through"));
            case "color" -> {
                Integer colour = colour(value);
                // Black is how text is anyway, and a link has its own colour.
                yield format.withColour(colour == null || colour == 0 || format.link() != null ? null : colour);
            }
            case "background-color", "background" -> {
                Integer colour = colour(value);
                yield colour == null ? format : format.withHighlight(colour == 0xFFFFFF ? null : colour);
            }
            case "font-family" -> {
                String first = written.split(",")[0].replaceAll("[\"']", "").strip();
                yield first.isEmpty() || first.length() > 60 || ANY_FONT.contains(first.toLowerCase(Locale.ROOT)) ? format
                        : format.withFont(first.equalsIgnoreCase("monospace") ? "Courier New" : first);
            }
            case "font-size" -> {
                Matcher size = LENGTH.matcher(value);
                if (!size.matches() || size.group(2) == null) {
                    yield format;
                }
                try {
                    double amount = Double.parseDouble(size.group(1));
                    yield switch (size.group(2)) {
                        case "pt" -> format.withSize(amount);
                        case "px" -> format.withSize(amount * 0.75);
                        default -> format;
                    };
                } catch (NumberFormatException e) {
                    yield format;
                }
            }
            default -> format;
        };
    }

    /** A colour, or null if it isn't one, or can be seen through. */
    private static Integer colour(String value) {
        Matcher rgb = RGB.matcher(value);
        if (rgb.find()) {
            if (rgb.group(4) != null && rgb.group(4).matches("0?\\.?0*%?")) {
                return null;
            }
            return Math.min(255, Integer.parseInt(rgb.group(1))) << 16 | Math.min(255, Integer.parseInt(rgb.group(2))) << 8 | Math.min(255, Integer.parseInt(rgb.group(3)));
        }
        if (value.matches("#[0-9a-f]{6}")) {
            return Integer.parseInt(value.substring(1), 16);
        }
        if (value.matches("#[0-9a-f]{3}")) {
            int each = Integer.parseInt(value.substring(1), 16);
            return (each >> 8 & 15) * 0x110000 | (each >> 4 & 15) * 0x1100 | (each & 15) * 0x11;
        }
        return COLOURS.get(value);
    }

    private void closed(String name) {
        if (BLOCKS.contains(name)) {
            block();
        }
        // A tag that was never opened closes nothing.
        if (now.tag().equals(name) || outer.stream().anyMatch(each -> each.tag().equals(name))) {
            State last;
            do {
                last = now;
                now = outer.pop();
            } while (!last.tag().equals(name) && !outer.isEmpty());
        }
    }

    private void image(Map<String, String> attributes) {
        String source = attributes.getOrDefault("src", "");
        int comma = source.indexOf(',');
        if (!source.startsWith("data:image/") || comma < 0 || !source.substring(0, comma).endsWith(";base64")) {
            left += source.isEmpty() ? 0 : 1;
            return;
        }
        try {
            PictureData data = PictureData.of(Base64.getMimeDecoder().decode(source.substring(comma + 1)));
            Run.Picture picture = Run.Picture.fitted(data, PageSetup.A4.textWidth());
            String width = attributes.getOrDefault("width", "");
            if (width.matches("\\d{1,5}")) {
                picture = picture.wide(Math.min(PageSetup.A4.textWidth(), Integer.parseInt(width) * 0.75));
            }
            runs.add(picture.withFormat(CharFormat.PLAIN.withLink(now.format().link())));
            spaceBefore = false;
        } catch (DocException | IllegalArgumentException e) {
            left++;
        }
    }

    private void words(String raw) {
        if (raw.isEmpty()) {
            return;
        }
        String text = entities(raw);
        if (now.asWritten()) {
            add(Editor.clean(text).replace('\n', Run.LINE));
            return;
        }
        StringBuilder said = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == ' ' || c == '\n' || c == '\r' || c == '\t' || c == '\f') {
                if (!spaceBefore) {
                    said.append(' ');
                    spaceBefore = true;
                }
            } else {
                said.append(c);
                spaceBefore = false;
            }
        }
        add(Editor.clean(said.toString()));
    }

    private void add(String text) {
        if (!text.isEmpty()) {
            runs.add(new Run.Text(text, now.format()));
            length += text.length();
        }
    }

    private static String entities(String text) {
        if (text.indexOf('&') < 0) {
            return text;
        }
        StringBuilder out = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            int end = c == '&' ? text.indexOf(';', i) : -1;
            if (end < 0 || end - i > 12) {
                out.append(c);
                continue;
            }
            String name = text.substring(i + 1, end);
            String means = ENTITIES.get(name);
            if (means == null && name.matches("#\\d{1,7}|#[xX][0-9a-fA-F]{1,6}")) {
                int code = Character.toLowerCase(name.charAt(1)) == 'x' ? Integer.parseInt(name.substring(2), 16) : Integer.parseInt(name.substring(1));
                means = Character.isValidCodePoint(code) && (code < 0xD800 || code > 0xDFFF) ? Character.toString(code) : "";
            }
            if (means == null) {
                out.append(c);
            } else {
                out.append(means);
                i = end;
            }
        }
        return out.toString();
    }

    /** Ends the paragraph, if there's one. */
    private void block() {
        // The space or the line that a block ends with isn't one that shows.
        boolean line = false;
        while (!runs.isEmpty() && runs.getLast() instanceof Run.Text last && (last.text().endsWith(" ") || last.text().endsWith(String.valueOf(Run.LINE)) && !line)) {
            line |= last.text().endsWith(String.valueOf(Run.LINE));
            runs.removeLast();
            if (last.text().length() > 1) {
                runs.add(new Run.Text(last.text().substring(0, last.text().length() - 1), last.format()));
            }
        }
        spaceBefore = true;
        if (runs.isEmpty() && !line) {
            return;
        }
        ParaFormat format = ParaFormat.USUAL.withAlign(now.align());
        if (now.mark() != null && !marked) {
            format = format.inList(new ListItem(now.list(), now.level(), now.mark()));
            marked = true;   // an item has one mark, however many paragraphs it has
        } else if (now.mark() != null) {
            format = format.withIndents(ParaFormat.STEP * (now.level() + 1), 0, 0);
        }
        Styles.StyleLook look = Styles.USUAL.look(now.style());
        paragraphs.add(new Paragraph(now.style(), format.withAround(look.before(), look.after()), runs, CharFormat.PLAIN));
        runs.clear();
    }
}
