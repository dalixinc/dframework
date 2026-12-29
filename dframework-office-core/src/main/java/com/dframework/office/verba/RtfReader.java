package com.dframework.office.verba;

import com.dframework.office.verba.ParaFormat.Align;
import com.dframework.office.verba.ParaFormat.Count;
import com.dframework.office.verba.ParaFormat.ListItem;
import com.dframework.office.verba.ParaFormat.Mark;
import com.dframework.office.verba.ParaFormat.Rule;
import com.dframework.office.verba.ParaFormat.Spacing;
import com.dframework.office.verba.Styles.StyleLook;
import java.io.ByteArrayOutputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads rich text (RTF), whoever wrote it. Java's own reader loses pictures, lists, links and highlights. What this can't
 * keep, it {@linkplain Lost says}. It never runs, opens or fetches anything: an embedded object's data is skipped unread,
 * and a link is only words until someone follows it.
 */
final class RtfReader {

    private static final int DEEPEST = 2000;
    /** Room for a few thousand pictures' worth of numbers, and no more, in what a file says of itself. */
    private static final int MOST_ENTRIES = 20_000;
    private static final Pattern HYPERLINK = Pattern.compile("^\\s*HYPERLINK\\b(.*)$", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern QUOTED = Pattern.compile("^\\s*\"([^\"]*)\"|^\\s*([^\\\\\"\\s]\\S*)");

    /** What the text in a group is. */
    private enum In { BODY, SKIP, FONTS, COLOURS, STYLES, LISTS, OVERRIDES, LEVEL_TEXT, PICTURE, FIELD, SHAPE, SHAPE_NAME, OLD_LIST, OLD_BEFORE, OLD_AFTER,
        /** The same words twice: first as an older program would have them, which are passed over, and then in Unicode. */
        TWICE }

    /** What \plain sets. */
    private static final class Text implements Cloneable {
        int font = -1;
        int halves = 24;
        boolean bold;
        boolean italic;
        boolean underline;
        boolean strike;
        int colour;
        int highlight;
        int shade;
        boolean hidden;

        Text copy() {
            try {
                return (Text) clone();
            } catch (CloneNotSupportedException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    /** What \pard sets. */
    private static final class Para implements Cloneable {
        int style;
        Align align = Align.LEFT;
        int line;
        boolean times;
        int before;
        int after;
        int left;
        int right;
        int first;
        boolean indented;
        boolean newPage;
        int list;
        int level;
        Mark oldMark;
        int tabs;
        int tab;

        Para copy() {
            try {
                return (Para) clone();
            } catch (CloneNotSupportedException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    /** One { } field: what it does, and then what it shows. */
    private static final class Field {
        final StringBuilder does = new StringBuilder();
        String link;
        boolean read;
    }

    /** A picture's file as it's read. When its size was known, what comes out isn't another copy. */
    private static final class Bytes extends ByteArrayOutputStream {
        Bytes(int size) {
            super(size);
        }

        byte[] whole() {
            return count == buf.length ? buf : toByteArray();
        }
    }

    private static final class Pict {
        Bytes bytes = new Bytes(0);
        int half = -1;
        boolean usable;
        int wide;
        int high;
        int scaleX = 100;
        int scaleY = 100;
        boolean cropped;
    }

    /** One group's state. A group inside starts with a copy, and what it changes ends with it. */
    private static final class State {
        In in = In.BODY;
        /** What's lost if there's text in here that's skipped. */
        Lost lost;
        int skip = 1;   // \\uc
        Text text = new Text();
        Para para = new Para();
        Field field;
        /** Whether this group is where the thing it's in began, so its end is that thing's end. */
        boolean began;

        State inside() {
            State now = new State();
            now.in = in;
            now.lost = lost;
            now.skip = skip;
            now.text = text.copy();
            now.para = para.copy();
            now.field = field;
            now.began = in == In.STYLES && !began;   // each style is a group of its own, straight inside the table
            return now;
        }
    }

    private static final class Font {
        final StringBuilder name = new StringBuilder();
        Charset charset;
        boolean symbol;
    }

    private static final class Level {
        int kind;
        int start = 1;
        final StringBuilder text = new StringBuilder();
        int left = -1;
        int first;
    }

    private record NamedStyle(String name, Text text, Para para) {
    }

    private record ListUse(int id, Integer start) {
    }

    private final byte[] file;
    private int at;
    private final Deque<State> outer = new ArrayDeque<>();
    private State now = new State();
    private final ByteArrayOutputStream waiting = new ByteArrayOutputStream();
    /** One that's in the document many times, such as a logo, is only in the memory once. */
    private final Map<PictureData, PictureData> pictures = new HashMap<>();
    private int toSkip;
    private boolean star;
    private char high;

    private Charset usual = Charset.forName("windows-1252");
    private final Map<Integer, Font> fonts = new HashMap<>();
    private int font;
    private int usualFont;
    private final List<Integer> colours = new ArrayList<>();
    private int red;
    private int green;
    private int blue;
    private boolean coloured;
    private final Map<Integer, NamedStyle> named = new HashMap<>();
    private final StringBuilder styleName = new StringBuilder();
    private final List<Level> levels = new ArrayList<>();
    private final Map<Integer, List<Level>> lists = new HashMap<>();
    private int listId;
    private final Map<Integer, ListUse> uses = new HashMap<>();
    private int useId;
    private int useNumber;
    private Integer useStart;
    private boolean overriding;
    private final Map<Object, Integer> numbers = new HashMap<>();
    private final StringBuilder shapeName = new StringBuilder();
    private Pict pict;
    private int oldLists;
    private boolean lastOldList;
    private final StringBuilder oldBefore = new StringBuilder();
    private final StringBuilder oldAfter = new StringBuilder();
    private Count oldCount;
    private int oldStart;

    private final Set<Lost> lost = EnumSet.noneOf(Lost.class);
    private final List<Paragraph> paragraphs = new ArrayList<>();
    private final List<Run> runs = new ArrayList<>();
    private final StringBuilder words = new StringBuilder();
    private CharFormat wordsFormat;
    private long length;
    private boolean pageNext;
    private Styles styles;
    private int paperWide = 12240;
    private int paperHigh = 15840;
    private int marginLeft = 1800;
    private int marginRight = 1800;
    private int marginTop = 1440;
    private int marginBottom = 1440;
    private boolean sectionPaper;

    private RtfReader(byte[] file) {
        this.file = file;
    }

    static boolean looksLike(byte[] file) {
        return new String(file, 0, Math.min(file.length, 6), StandardCharsets.ISO_8859_1).equals("{\\rtf1")
                || new String(file, 0, Math.min(file.length, 6), StandardCharsets.ISO_8859_1).matches("\\{\\\\rtf[\\\\{ ]");
    }

    static Opened read(byte[] file) throws DocException {
        if (!looksLike(file)) {
            throw new DocException("That isn't a rich text file, though its name says it is.");
        }
        return new RtfReader(file).all();
    }

    private static DocException damaged(String why) {
        return new DocException("That file is damaged, and can't be opened: " + why + ".");
    }

    private Opened all() throws DocException {
        boolean ended = false;
        while (at < file.length && !ended) {
            int c = file[at++] & 0xFF;
            switch (c) {
                case '{' -> {
                    flushBytes();
                    if (outer.size() >= DEEPEST) {
                        throw damaged("its parts are inside one another more than " + DEEPEST + " deep");
                    }
                    outer.push(now);
                    now = now.inside();
                    toSkip = 0;
                    star = false;
                }
                case '}' -> {
                    flushBytes();
                    toSkip = 0;
                    star = false;
                    if (outer.isEmpty()) {
                        throw damaged("it ends something it never began");
                    }
                    ended = outer.size() == 1;
                    end();
                    if (ended) {
                        flushWords();
                        if (!runs.isEmpty() || paragraphs.isEmpty()) {
                            endParagraph();   // the last one needn't say that it ends
                        }
                    }
                    now = outer.pop();
                }
                case '\\' -> control();
                case '\r', '\n' -> {
                    // Only there to make the file easier to look at.
                }
                default -> {
                    if (toSkip > 0) {
                        toSkip--;
                    } else if (now.in == In.PICTURE) {
                        hex(c);
                    } else {
                        waiting.write(c);
                    }
                }
            }
        }
        if (!ended) {
            throw damaged("it stops before its end");
        }
        PageSetup page = new PageSetup(paperWide / 20.0, paperHigh / 20.0, Math.abs(marginTop) / 20.0, marginRight / 20.0, Math.abs(marginBottom) / 20.0, marginLeft / 20.0);
        return new Opened(new Doc(page, styles(), paragraphs), DocFile.Kind.RICH, TextForm.USUAL, List.copyOf(lost));
    }

    // Reading a control word or symbol.

    private void control() throws DocException {
        if (at >= file.length) {
            throw damaged("it stops before its end");
        }
        int c = file[at] & 0xFF;
        if (c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z') {
            int start = at;
            while (at < file.length && at - start < 40 && (file[at] >= 'a' && file[at] <= 'z' || file[at] >= 'A' && file[at] <= 'Z')) {
                at++;
            }
            String word = new String(file, start, at - start, StandardCharsets.US_ASCII);
            boolean minus = at + 1 < file.length && file[at] == '-' && file[at + 1] >= '0' && file[at + 1] <= '9';
            at += minus ? 1 : 0;
            boolean number = false;
            long value = 0;
            while (at < file.length && file[at] >= '0' && file[at] <= '9') {
                value = Math.min(value * 10 + file[at++] - '0', Integer.MAX_VALUE);
                number = true;
            }
            if (at < file.length && file[at] == ' ') {
                at++;
            }
            int amount = (int) (minus ? -value : value);
            if (word.equals("bin")) {
                binary(amount);
                return;
            }
            if (toSkip > 0) {
                toSkip--;
                return;
            }
            if (!word.equals("u")) {
                flushBytes();
            }
            boolean starred = star;
            star = false;
            word(word, number, amount, starred);
            return;
        }
        at++;
        if (c == '\'') {
            int one = at + 1 < file.length ? Character.digit(file[at], 16) : -1;
            int two = at + 1 < file.length ? Character.digit(file[at + 1], 16) : -1;
            if (one < 0 || two < 0) {
                return;   // some programs write these wrongly. There's nothing to show
            }
            at += 2;
            if (toSkip > 0) {
                toSkip--;
            } else if (now.in == In.LEVEL_TEXT) {
                flushBytes();
                int code = one * 16 + two;
                if (code < ' ') {
                    levelText((char) code);
                } else {
                    waiting.write(code);
                }
            } else {
                waiting.write(one * 16 + two);
            }
            return;
        }
        if (toSkip > 0) {
            toSkip--;
            return;
        }
        flushBytes();
        switch (c) {
            case '*' -> star = true;
            case '~' -> say("\u00A0");
            case '-' -> say("\u00AD");
            case '_' -> say("\u2011");
            case '\r', '\n' -> {
                if (now.in == In.BODY) {
                    endParagraph();
                }
            }
            case '\\', '{', '}' -> waiting.write(c);
            default -> {
                // An index entry's marks, or something newer.
            }
        }
    }

    private void binary(int length) throws DocException {
        if (length < 0 || length > file.length - at) {
            throw damaged("it says it has more in it than it does");
        }
        if (toSkip > 0) {
            toSkip--;
        } else if (now.in == In.PICTURE && pict != null) {
            pict.bytes.write(file, at, length);
        }
        at += length;
    }

    private void hex(int c) {
        int digit = Character.digit(c, 16);
        if (digit < 0 || pict == null) {
            return;
        }
        if (pict.half < 0) {
            if (pict.bytes.size() == 0) {
                pict.bytes = new Bytes(hexAhead());
            }
            pict.half = digit;
        } else {
            pict.bytes.write(pict.half * 16 + digit);
            pict.half = -1;
        }
    }

    /** How many bytes the digits from the one just read make, so that a large picture needn't grow its way there. */
    private int hexAhead() {
        int digits = 1;
        for (int i = at; i < file.length && file[i] != '}' && file[i] != '{' && file[i] != '\\'; i++) {
            digits += Character.digit(file[i], 16) >= 0 ? 1 : 0;
        }
        return digits / 2;
    }

    // Text.

    private Font fontNow() {
        return fonts.get(now.text.font < 0 ? usualFont : now.text.font);
    }

    private void flushBytes() throws DocException {
        if (waiting.size() == 0) {
            return;
        }
        byte[] bytes = waiting.toByteArray();
        waiting.reset();
        Font in = now.in == In.BODY ? fontNow() : now.in == In.FONTS ? fonts.get(font) : null;
        if (in != null && in.symbol && now.in == In.BODY) {
            StringBuilder said = new StringBuilder();
            for (byte each : bytes) {
                said.append(symbol(each & 0xFF));
            }
            say(said.toString());
            return;
        }
        say(new String(bytes, in == null || in.charset == null ? usual : in.charset));
    }

    /** The Symbol font has its own characters. The few that matter in text are these. */
    private static String symbol(int code) {
        return switch (code) {
            case 0xB7 -> "•";
            case 0xA7 -> "▪";
            case 0xD8 -> "➢";
            case 0xFC -> "✓";
            default -> code < 0x20 ? "" : code < 0x7F ? String.valueOf((char) code) : String.valueOf((char) (0xF000 + code));
        };
    }

    private void say(String said) throws DocException {
        switch (now.in) {
            case BODY -> {
                if (now.text.hidden) {
                    if (!said.isBlank()) {
                        lost.add(now.lost == null ? Lost.HIDDEN : now.lost);
                    }
                    return;
                }
                CharFormat format = format();
                if (!format.equals(wordsFormat)) {
                    flushWords();
                    wordsFormat = format;
                }
                length += said.length();
                if (length > Doc.MOST_TEXT) {
                    throw new DocException("That document is too long. The most is " + Doc.MOST_TEXT / 1_000_000 + " million characters.");
                }
                for (int i = 0; i < said.length(); i++) {
                    char c = said.charAt(i);
                    if (c == Run.PICTURE || c < ' ' && c != '\t' && c != Run.LINE) {
                        continue;   // these mean something in a document, or nothing at all
                    }
                    words.append(c);
                }
            }
            case SKIP -> {
                if (now.lost != null && !said.isBlank()) {
                    lost.add(now.lost);
                }
            }
            case FONTS -> {
                Font named = fonts.get(font);
                if (named != null && named.name.length() < 200) {
                    named.name.append(said);
                }
            }
            case COLOURS -> {
                for (int i = 0; i < said.length(); i++) {
                    if (said.charAt(i) == ';' && colours.size() < MOST_ENTRIES) {
                        colours.add(coloured ? red << 16 | green << 8 | blue : null);
                        coloured = false;
                        red = 0;
                        green = 0;
                        blue = 0;
                    }
                }
            }
            case STYLES -> {
                if (styleName.length() < 200) {
                    styleName.append(said);
                }
            }
            case LEVEL_TEXT -> {
                for (char c : said.toCharArray()) {
                    levelText(c);
                }
            }
            case FIELD -> {
                if (now.field != null && now.field.does.length() < 10_000) {
                    now.field.does.append(said);
                }
            }
            case SHAPE_NAME -> {
                if (shapeName.length() < 100) {
                    shapeName.append(said);
                }
            }
            case OLD_BEFORE -> oldBefore.append(said, 0, Math.min(8, said.length()));
            case OLD_AFTER -> oldAfter.append(said, 0, Math.min(8, said.length()));
            default -> {
                // Not text.
            }
        }
    }

    private void levelText(char c) {
        if (!levels.isEmpty() && levels.getLast().text.length() < 60) {
            levels.getLast().text.append(c);
        }
    }

    private Integer colour(int number) {
        return number >= 0 && number < colours.size() ? colours.get(number) : null;
    }

    private Styles styles() {
        if (styles == null) {
            Map<Style, StyleLook> looks = new EnumMap<>(Style.class);
            NamedStyle normal = named.get(0);
            for (NamedStyle each : named.values()) {
                if (each.name.equalsIgnoreCase("Normal")) {
                    normal = each;
                }
            }
            StyleLook usualLook = look(normal == null ? new Text() : normal.text, normal == null ? new Para() : normal.para);
            looks.put(Style.NORMAL, usualLook);
            for (Style style : Style.values()) {
                if (style.heading()) {
                    StyleLook own = Styles.USUAL.look(style);
                    looks.put(style, new StyleLook(usualLook.font(), own.size(), own.bold(), own.italic(), own.colour(), own.before(), own.after()));
                }
            }
            named.values().forEach(each -> {
                Style style = heading(each.name);
                if (style.heading()) {
                    looks.put(style, look(each.text, each.para));
                }
            });
            styles = new Styles(looks);
        }
        return styles;
    }

    private static Style heading(String name) {
        return switch (name.toLowerCase(Locale.ROOT)) {
            case "heading 1" -> Style.HEADING_1;
            case "heading 2" -> Style.HEADING_2;
            case "heading 3" -> Style.HEADING_3;
            default -> Style.NORMAL;
        };
    }

    private String fontName(int number) {
        Font found = fonts.get(number < 0 ? usualFont : number);
        String name = found == null ? "" : found.name.toString().strip();
        int end = name.indexOf(';');
        name = (end >= 0 ? name.substring(0, end) : name).strip();
        return name.isEmpty() || found.symbol ? Styles.USUAL.look(Style.NORMAL).font() : name;
    }

    private StyleLook look(Text text, Para para) {
        Integer colour = colour(text.colour);
        double size = Math.clamp(text.halves / 2.0, CharFormat.SMALLEST, CharFormat.LARGEST);
        return new StyleLook(fontName(text.font), size, text.bold, text.italic, colour == null ? 0 : colour, points(para.before), points(para.after));
    }

    private static double points(int twips) {
        return Math.clamp(twips / 20.0, 0, ParaFormat.MOST);
    }

    private Style style() {
        NamedStyle used = named.get(now.para.style);
        return used == null ? Style.NORMAL : heading(used.name);
    }

    private CharFormat format() {
        Text text = now.text;
        String link = now.field == null ? null : now.field.link;
        Integer colour = colour(text.colour);
        Integer behind = text.highlight != 0 ? colour(text.highlight) : text.shade != 0 ? colour(text.shade) : null;
        double size = Math.clamp(text.halves / 2.0, CharFormat.SMALLEST, CharFormat.LARGEST);
        boolean plainLink = link != null && colour == null;
        return styles().format(style(), new Look(fontName(text.font), size, text.bold, text.italic, text.underline, text.strike,
                plainLink ? Look.LINK : colour == null ? 0 : colour, behind, link));
    }

    private void flushWords() {
        if (!words.isEmpty()) {
            runs.add(new Run.Text(words.toString(), wordsFormat));
            words.setLength(0);
        }
        wordsFormat = null;
    }

    private void endParagraph() throws DocException {
        flushWords();
        if (paragraphs.size() >= Doc.MOST_PARAGRAPHS) {
            throw new DocException("That document is too long. The most is " + Doc.MOST_PARAGRAPHS / 1000 + " thousand paragraphs.");
        }
        Para para = now.para;
        ListItem item = item(para);
        double left = para.left;
        double first = para.first;
        if (item != null && !para.indented) {
            left = ParaFormat.STEP * 20 * (item.level() + 1);
            first = -ParaFormat.HANG * 20;
            Level level = level(para);
            if (level != null && level.left >= 0) {
                left = level.left;
                first = level.first;
            }
        }
        // In a list, one tab stop where the words start is only how the mark is set out.
        loses(para.tabs > 1 || para.tabs == 1 && (item == null || Math.abs(para.tab - left) > 20), Lost.TABS);
        Spacing spacing = para.line == 0 ? Spacing.SINGLE : para.times ? Spacing.times(Math.abs(para.line) / 240.0)
                : new Spacing(para.line < 0 ? Rule.EXACTLY : Rule.AT_LEAST, Math.abs((double) para.line) / 20);
        ParaFormat format = new ParaFormat(para.align, spacing, para.before / 20.0, para.after / 20.0, left / 20, para.right / 20.0, first / 20, item,
                para.newPage || pageNext);
        pageNext = false;
        paragraphs.add(new Paragraph(style(), format, runs, format().withLink(null)));
        runs.clear();
        length++;
    }

    // Lists.

    private Level level(Para para) {
        ListUse use = uses.get(para.list);
        List<Level> all = use == null ? null : lists.get(use.id);
        return all == null || para.level >= all.size() || para.level < 0 ? null : all.get(para.level);
    }

    private ListItem item(Para para) {
        if (para.oldMark != null) {
            if (!lastOldList) {
                oldLists++;
            }
            lastOldList = true;
            return new ListItem(number("old " + oldLists), para.level, para.oldMark);
        }
        lastOldList = false;
        Level level = para.list == 0 ? null : level(para);
        if (level == null || level.kind == 255) {
            return null;
        }
        ListUse use = uses.get(para.list);
        Object key = use.start == null ? use.id : "use " + para.list;
        return new ListItem(number(key), para.level, mark(level, para.level, use.start));
    }

    /** Lists are numbered from 1 as they come. */
    private int number(Object key) {
        return numbers.computeIfAbsent(key, each -> numbers.size() + 1);
    }

    private Mark mark(Level level, int depth, Integer start) {
        Count count = switch (level.kind) {
            case 0 -> Count.DECIMAL;
            case 1 -> Count.UPPER_ROMAN;
            case 2 -> Count.LOWER_ROMAN;
            case 3 -> Count.UPPER_LETTER;
            case 4 -> Count.LOWER_LETTER;
            case 23 -> Count.BULLET;
            default -> {
                lost.add(Lost.NUMBERING);
                yield Count.DECIMAL;
            }
        };
        if (count == Count.BULLET) {
            return Mark.BULLET;
        }
        // The first character is how many there are. Those under 9 stand for a level's number.
        String text = level.text.isEmpty() ? "" : level.text.substring(1, Math.min(level.text.length(), 1 + level.text.charAt(0)));
        StringBuilder before = new StringBuilder();
        StringBuilder after = new StringBuilder();
        boolean found = false;
        for (char c : text.toCharArray()) {
            if (c == depth) {
                found = true;
            } else if (c < 9) {
                lost.add(Lost.NUMBERING);
                before.setLength(0);
            } else {
                (found ? after : before).append(c);
            }
        }
        return new Mark(count, before.toString(), after.toString(), start != null && depth == 0 ? start : level.start);
    }

    // The ends of groups.

    private void end() throws DocException {
        if (!now.began) {
            return;
        }
        switch (now.in) {
            case PICTURE -> picture();
            case FIELD -> {
                Field field = now.field;
                if (field != null && !field.read) {
                    readField(field);
                }
            }
            case STYLES -> {
                String name = styleName.toString().strip();
                int stop = name.indexOf(';');
                if (named.size() < MOST_ENTRIES) {
                    named.put(now.para.style, new NamedStyle((stop >= 0 ? name.substring(0, stop) : name).strip(), now.text, now.para));
                }
                styleName.setLength(0);
            }
            case OLD_LIST -> {
                if (oldCount != null) {
                    // It's what the paragraph around it is in, so it goes on after this group.
                    outer.element().para.oldMark = new Mark(oldCount, oldBefore.toString(), oldAfter.toString(), oldStart);
                }
            }
            default -> {
                // Nothing to finish.
            }
        }
    }

    private void readField(Field field) {
        field.read = true;
        String does = field.does.toString();
        Matcher link = HYPERLINK.matcher(does);
        if (!link.matches()) {
            if (!does.isBlank()) {
                lost.add(Lost.FIELDS);
            }
            return;
        }
        Matcher where = QUOTED.matcher(link.group(1));
        String address = where.find() ? where.group(1) != null ? where.group(1) : where.group(2) : "";
        field.link = CharFormat.allowed(address).orElse(null);
        if (field.link == null) {
            lost.add(Lost.LINKS);
        }
    }

    private void picture() throws DocException {
        Pict done = pict;
        pict = null;
        if (done == null || done.bytes.size() == 0) {
            return;
        }
        if (!done.usable) {
            lost.add(Lost.PICTURES);
            return;
        }
        if (done.cropped) {
            lost.add(Lost.CROPPED);
        }
        PictureData data;
        try {
            data = PictureData.owned(done.bytes.whole());
            PictureData same = pictures.putIfAbsent(data, data);
            data = same == null ? data : same;
        } catch (DocException e) {
            lost.add(Lost.PICTURES);   // one bad picture isn't a reason to refuse the rest
            return;
        }
        double wide = done.wide > 0 ? done.wide / 20.0 * done.scaleX / 100 : data.width() * 0.75;
        double tall = done.high > 0 ? done.high / 20.0 * done.scaleY / 100 : data.height() * 0.75;
        flushWords();
        runs.add(new Run.Picture(data, wide, tall, format()));
        length++;
    }

    private void into(In in) {
        now.in = in;
        now.began = true;
    }

    private void skip(Lost ifAny) {
        now.in = In.SKIP;
        now.lost = ifAny;
    }

    private void word(String word, boolean number, int value, boolean starred) throws DocException {
        if (now.in == In.SKIP) {
            // Only the pictures and words that mustn't go unsaid are looked for in what's skipped.
            if (now.lost != null && word.equals("pict")) {
                lost.add(now.lost);
            }
            return;
        }
        if (word.equals("u")) {
            unicode(value);
            return;
        }
        if (destination(word, starred)) {
            return;
        }
        if (starred) {
            skip(null);
            return;
        }
        switch (now.in) {
            case FONTS -> fontWord(word, value);
            case COLOURS -> {
                switch (word) {
                    case "red" -> red = Math.clamp(value, 0, 255);
                    case "green" -> green = Math.clamp(value, 0, 255);
                    case "blue" -> blue = Math.clamp(value, 0, 255);
                    default -> {
                        return;
                    }
                }
                coloured = true;
            }
            case LISTS, LEVEL_TEXT -> listWord(word, value);
            case OVERRIDES -> overrideWord(word, value);
            case PICTURE -> pictureWord(word, value);
            case OLD_LIST -> oldListWord(word, value);
            case BODY, STYLES -> {
                if (!textWord(word, number, value) && !paraWord(word, value) && now.in == In.BODY) {
                    bodyWord(word, value);
                }
            }
            default -> {
                // Nothing in here changes anything.
            }
        }
    }

    private void unicode(int value) throws DocException {
        char c = (char) value;
        if (waiting.size() > 0) {
            flushBytes();
        }
        toSkip = now.skip;
        if (Character.isHighSurrogate(c)) {
            high = c;
        } else if (Character.isLowSurrogate(c)) {
            if (high != 0) {
                say(new String(new char[] {high, c}));
            }
            high = 0;
        } else {
            high = 0;
            Font used = now.in == In.BODY ? fontNow() : null;
            if (used != null && used.symbol && c >= 0xF020 && c <= 0xF0FF) {
                say(symbol(c - 0xF000));
            } else {
                say(String.valueOf(c));
            }
        }
    }

    /** What begins something other than the text around it. */
    private boolean destination(String word, boolean starred) {
        switch (word) {
            case "fonttbl" -> now.in = In.FONTS;
            case "colortbl" -> now.in = In.COLOURS;
            case "stylesheet" -> {
                now.in = In.STYLES;
                now.text = new Text();
                now.para = new Para();
            }
            case "listtable" -> now.in = In.LISTS;
            case "listoverridetable" -> now.in = In.OVERRIDES;
            case "pict" -> {
                boolean floating = now.in == In.SHAPE;
                if (now.in == In.BODY && !now.text.hidden || floating && shapeName.toString().strip().equals("pib")) {
                    pict = new Pict();
                    into(In.PICTURE);
                } else {
                    skip(null);
                }
            }
            case "shppict" -> {
                // What's in it is part of the text, though a program that doesn't know it would skip it.
            }
            case "upr" -> now.in = now.in == In.BODY ? In.TWICE : In.SKIP;
            case "ud" -> now.in = now.in == In.TWICE ? In.BODY : now.in;
            case "nonshppict", "info", "listtext", "pntext", "listname", "panose", "falt", "fontemb", "fontfile", "xe", "tc", "rxe", "txe",
                    "bkmkstart", "bkmkend", "private", "stylerev", "keycode", "ftnsep", "ftnsepc", "ftncn", "aftnsep", "aftnsepc", "aftncn", "shprslt",
                    "template", "filetbl", "revtbl", "levelnumbers", "listpicture", "picprop", "blipuid", "pnseclvl" -> skip(null);
            case "header", "headerl", "headerr", "headerf", "footer", "footerl", "footerr", "footerf" -> skip(Lost.HEADERS);
            case "footnote" -> skip(Lost.NOTES);
            case "annotation" -> skip(Lost.COMMENTS);
            case "objdata" -> {
                lost.add(Lost.OBJECTS);
                skip(null);
            }
            case "object" -> lost.add(Lost.OBJECTS);
            case "result" -> {
                return true;
            }
            case "objclass", "objname", "objalias", "objsect", "objtime", "atnid", "atnauthor", "atndate", "atnref", "atntime", "atnicn" -> skip(null);
            case "shpinst" -> {
                lost.add(Lost.DRAWINGS);
                now.in = In.SHAPE;
            }
            case "shptxt", "dptxbxtext" -> skip(Lost.DRAWINGS);
            case "do" -> {
                lost.add(Lost.DRAWINGS);
                skip(null);
            }
            case "sn" -> {
                if (now.in == In.SHAPE) {
                    shapeName.setLength(0);
                    now.in = In.SHAPE_NAME;
                }
            }
            case "field" -> now.field = new Field();
            case "fldinst" -> into(In.FIELD);
            case "fldrslt" -> {
                if (now.field != null && !now.field.read) {
                    readField(now.field);
                }
            }
            case "pn" -> {
                oldBefore.setLength(0);
                oldAfter.setLength(0);
                oldCount = null;
                oldStart = 1;
                into(In.OLD_LIST);
            }
            case "pntxtb" -> now.in = now.in == In.OLD_LIST ? In.OLD_BEFORE : In.SKIP;
            case "pntxta" -> now.in = now.in == In.OLD_LIST ? In.OLD_AFTER : In.SKIP;
            case "leveltext" -> now.in = In.LEVEL_TEXT;
            case "nesttableprops" -> {
                lost.add(Lost.TABLES);
                skip(null);
            }
            case "cs", "ds", "ts" -> {
                if (now.in != In.STYLES) {
                    return false;
                }
                skip(null);   // a style for something other than a paragraph
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    private void fontWord(String word, int value) {
        Font named = fonts.get(font);
        switch (word) {
            case "f" -> {
                font = value;
                if (fonts.size() < MOST_ENTRIES) {
                    fonts.put(value, new Font());
                }
            }
            case "fcharset" -> {
                if (named != null) {
                    named.symbol = value == 2;
                    named.charset = charset(value);
                }
            }
            case "cpg" -> {
                if (named != null) {
                    named.charset = page(value);
                }
            }
            default -> {
                // The kind of font, which its name says better.
            }
        }
    }

    private Charset charset(int number) {
        return switch (number) {
            case 77 -> named("x-MacRoman");
            case 128 -> page(932);
            case 129 -> page(949);
            case 134 -> page(936);
            case 136 -> page(950);
            case 161 -> page(1253);
            case 162 -> page(1254);
            case 163 -> page(1258);
            case 177 -> page(1255);
            case 178 -> page(1256);
            case 186 -> page(1257);
            case 204 -> page(1251);
            case 222 -> page(874);
            case 238 -> page(1250);
            case 255 -> page(437);
            case 0 -> page(1252);
            default -> null;
        };
    }

    private Charset named(String name) {
        return Charset.isSupported(name) ? Charset.forName(name) : usual;
    }

    private Charset page(int number) {
        return switch (number) {
            case 932 -> named("windows-31j");
            case 936 -> named("GBK");
            case 949 -> named("x-windows-949");
            case 950 -> named("x-windows-950");
            case 874 -> named("x-windows-874");
            case 10000 -> named("x-MacRoman");
            case 65001 -> StandardCharsets.UTF_8;
            case 437, 850, 852, 855, 857, 860, 861, 862, 863, 864, 865, 866 -> named("IBM" + number);
            default -> number >= 1250 && number <= 1258 ? named("windows-" + number) : usual;
        };
    }

    private void listWord(String word, int value) {
        switch (word) {
            case "list" -> levels.clear();
            case "listlevel" -> {
                if (levels.size() <= ListItem.DEEPEST) {
                    levels.add(new Level());
                }
            }
            case "listid" -> {
                listId = value;
                if (lists.size() < MOST_ENTRIES) {
                    lists.put(listId, List.copyOf(levels));
                }
            }
            default -> {
                if (levels.isEmpty()) {
                    return;
                }
                Level level = levels.getLast();
                switch (word) {
                    case "levelnfc", "levelnfcn" -> level.kind = value;
                    case "levelstartat" -> level.start = value;
                    case "li", "lin" -> level.left = Math.max(0, value);
                    case "fi" -> level.first = value;
                    default -> {
                        // Its font and colour, which follow the text's here.
                    }
                }
            }
        }
    }

    private void overrideWord(String word, int value) {
        switch (word) {
            case "listoverride" -> {
                useStart = null;
                overriding = false;
            }
            case "listid" -> useId = value;
            case "listoverridestartat" -> overriding = true;
            case "levelstartat" -> useStart = overriding && useStart == null ? Integer.valueOf(value) : useStart;
            case "ls" -> {
                useNumber = value;
                if (uses.size() < MOST_ENTRIES) {
                    uses.put(useNumber, new ListUse(useId, useStart));
                }
            }
            default -> {
                // Another way it looks.
            }
        }
    }

    private void oldListWord(String word, int value) {
        switch (word) {
            case "pnlvlblt" -> oldCount = Count.BULLET;
            case "pnlvlbody", "pnlvl", "pnlvlcont" -> oldCount = oldCount == null ? Count.DECIMAL : oldCount;
            case "pndec" -> oldCount = Count.DECIMAL;
            case "pnlcltr" -> oldCount = Count.LOWER_LETTER;
            case "pnucltr" -> oldCount = Count.UPPER_LETTER;
            case "pnlcrm" -> oldCount = Count.LOWER_ROMAN;
            case "pnucrm" -> oldCount = Count.UPPER_ROMAN;
            case "pnstart" -> oldStart = value;
            default -> {
                // Its font and where it goes.
            }
        }
    }

    private void pictureWord(String word, int value) {
        if (pict == null) {
            return;
        }
        switch (word) {
            case "pngblip", "jpegblip" -> pict.usable = true;
            case "picwgoal" -> pict.wide = Math.max(0, value);
            case "pichgoal" -> pict.high = Math.max(0, value);
            case "picscalex" -> pict.scaleX = Math.clamp(value, 1, 10_000);
            case "picscaley" -> pict.scaleY = Math.clamp(value, 1, 10_000);
            case "piccropl", "piccropr", "piccropt", "piccropb" -> pict.cropped |= Math.abs(value) > 20;
            default -> {
                // Its size in dots, which the picture itself says.
            }
        }
    }

    private boolean textWord(String word, boolean number, int value) {
        Text text = now.text;
        boolean on = !number || value != 0;
        switch (word) {
            case "plain" -> now.text = new Text();
            case "f" -> text.font = value;
            case "fs" -> text.halves = number ? Math.clamp(value, 2, 800) : 24;
            case "b" -> text.bold = on;
            case "i" -> text.italic = on;
            case "ul", "ulw", "uld", "uldash", "uldashd", "uldashdd", "uldb", "ulth", "ulthd", "ulthdash", "ulthdashd", "ulthdashdd", "ulwave",
                    "ulhwave", "ululdbwave", "ulldash", "ulthldash" -> text.underline = on;
            case "ulnone" -> text.underline = false;
            case "strike", "striked" -> text.strike = on;
            case "cf" -> text.colour = value;
            case "highlight" -> text.highlight = value;
            case "chcbpat" -> text.shade = value;
            case "cb" -> {
                // Word takes no notice of it, and writes chcbpat beside it.
            }
            case "v" -> text.hidden = on;
            case "deleted" -> {
                text.hidden = on;
                now.lost = on ? Lost.CHANGES : null;
            }
            case "revised" -> {
                if (on) {
                    lost.add(Lost.CHANGES);
                }
            }
            case "super", "sub", "caps", "scaps", "outl", "shad", "embo", "impr" -> effect(on);
            case "up", "dn" -> effect(number && value != 0 || !number);
            case "nosupersub" -> {
                // Back to where the text is.
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    private void effect(boolean on) {
        if (on && now.in == In.BODY) {
            lost.add(Lost.EFFECTS);
        }
    }

    private boolean paraWord(String word, int value) {
        Para para = now.para;
        boolean body = now.in == In.BODY;
        switch (word) {
            case "pard" -> now.para = new Para();
            case "s" -> para.style = value;
            case "ql" -> para.align = Align.LEFT;
            case "qc" -> para.align = Align.CENTRE;
            case "qr" -> para.align = Align.RIGHT;
            case "qj", "qd", "qt" -> para.align = Align.JUSTIFIED;
            case "sl" -> para.line = value;
            case "slmult" -> para.times = value == 1;
            case "sb" -> para.before = value;
            case "sa" -> para.after = value;
            case "li" -> {
                para.left = Math.max(0, value);
                para.indented = true;
            }
            case "lin", "rin", "culi", "curi", "cufi" -> {
                // The same again, for programs that know which way the text goes.
            }
            case "ri" -> para.right = Math.max(0, value);
            case "fi" -> {
                para.first = value;
                para.indented = true;
            }
            case "ls" -> para.list = value;
            case "ilvl" -> para.level = Math.clamp(value, 0, ListItem.DEEPEST);
            case "pagebb" -> para.newPage = value != 0 || file[at - 1] != '0';
            case "tx", "tb" -> {
                para.tabs++;
                para.tab = value;
            }
            case "brdrt", "brdrb", "brdrl", "brdrr", "box", "cbpat", "shading" -> loses(body && !word.equals("cbpat") || body && value != 0, Lost.BORDERS);
            case "rtlpar" -> loses(body, Lost.RIGHT_TO_LEFT);
            default -> {
                return false;
            }
        }
        return true;
    }

    private void loses(boolean really, Lost what) {
        if (really) {
            lost.add(what);
        }
    }

    private void bodyWord(String word, int value) throws DocException {
        switch (word) {
            case "par" -> endParagraph();
            case "sect" -> {
                endParagraph();
                pageNext = true;
            }
            case "page" -> {
                flushWords();
                if (!runs.isEmpty()) {
                    endParagraph();
                }
                pageNext = true;
            }
            case "line", "lbr" -> say(String.valueOf(Run.LINE));
            case "tab" -> say("\t");
            case "emdash" -> say("—");
            case "endash" -> say("–");
            case "lquote" -> say("‘");
            case "rquote" -> say("’");
            case "ldblquote" -> say("“");
            case "rdblquote" -> say("”");
            case "bullet" -> say("•");
            case "emspace" -> say("\u2003");
            case "enspace" -> say("\u2002");
            case "qmspace" -> say("\u2005");
            case "zwj" -> say("\u200D");
            case "zwnj" -> say("\u200C");
            case "zwbo" -> say("\u200B");
            case "ltrmark" -> say("\u200E");
            case "rtlmark" -> say("\u200F");
            case "uc" -> now.skip = Math.clamp(value, 0, 100);
            case "trowd" -> lost.add(Lost.TABLES);
            case "cell", "nestcell" -> say("\t");
            case "row", "nestrow" -> {
                flushWords();
                endParagraph();
            }
            case "cols" -> loses(value > 1, Lost.COLUMNS);
            case "ansicpg" -> usual = page(value);
            case "mac" -> usual = named("x-MacRoman");
            case "pc" -> usual = named("IBM437");
            case "pca" -> usual = named("IBM850");
            case "deff" -> usualFont = value;
            case "paperw" -> paperWide = value;
            case "paperh" -> paperHigh = value;
            case "margl" -> marginLeft = value;
            case "margr" -> marginRight = value;
            case "margt" -> marginTop = value;
            case "margb" -> marginBottom = value;
            case "pgwsxn" -> {
                loses(sectionPaper && paperWide != value, Lost.COLUMNS);
                paperWide = value;
                sectionPaper = true;
            }
            case "pghsxn" -> paperHigh = value;
            case "marglsxn" -> marginLeft = value;
            case "margrsxn" -> marginRight = value;
            case "margtsxn" -> marginTop = value;
            case "margbsxn" -> marginBottom = value;
            case "chpgn", "chdate", "chtime", "sectnum" -> lost.add(Lost.FIELDS);
            default -> {
                // Something that makes no difference here, or that's newer than this.
            }
        }
    }
}
