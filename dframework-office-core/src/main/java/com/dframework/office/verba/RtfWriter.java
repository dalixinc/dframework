package com.dframework.office.verba;

import com.dframework.office.verba.ParaFormat.ListItem;
import com.dframework.office.verba.ParaFormat.Rule;
import com.dframework.office.verba.Styles.StyleLook;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Writes rich text, in version 1 of RTF, in a way that Word, LibreOffice and {@link RtfReader} all read. Everything that
 * isn't ASCII is written as Unicode numbers, so nothing depends on where it's read.
 */
final class RtfWriter {

    /** Word has only these for \highlight. Any other is written as shading behind the text. */
    private static final List<Integer> HIGHLIGHTS = List.of(0x000000, 0x0000FF, 0x00FFFF, 0x00FF00, 0xFF00FF, 0xFF0000, 0xFFFF00, 0xFFFFFF,
            0x000080, 0x008080, 0x008000, 0x800080, 0x800000, 0x808000, 0x808080, 0xC0C0C0);

    private final Doc doc;
    private final Map<String, Integer> fonts = new LinkedHashMap<>();
    private final Map<Integer, Integer> colours = new LinkedHashMap<>();
    /** Each list's mark at each level it has. */
    private final Map<Integer, Map<Integer, ListItem>> lists = new TreeMap<>();
    private final OutputStream out;
    private final StringBuilder text = new StringBuilder(1 << 12);

    private RtfWriter(Doc doc, OutputStream out) {
        this.doc = doc;
        this.out = out;
    }

    static void write(Doc doc, OutputStream out) throws IOException {
        new RtfWriter(doc, out).all();
    }

    private void all() throws IOException {
        for (Style style : Style.values()) {
            font(doc.styles().look(style).font());
            colour(doc.styles().look(style).colour());
        }
        for (Paragraph paragraph : doc.paragraphs()) {
            if (paragraph.format().list() instanceof ListItem item) {
                lists.computeIfAbsent(item.list(), list -> new TreeMap<>()).putIfAbsent(item.level(), item);
            }
            note(paragraph, paragraph.mark());
            paragraph.runs().forEach(run -> note(paragraph, run.format()));
        }
        text.append("{\\rtf1\\ansi\\ansicpg1252\\uc1\\deff0\n{\\fonttbl");
        fonts.forEach((name, number) -> {
            text.append("{\\f").append(number).append("\\fnil\\fcharset0 ");
            escape(name.replace(";", ""));
            text.append(";}");
        });
        text.append("}\n{\\colortbl;");
        colours.keySet().forEach(colour -> text.append("\\red").append(colour >> 16 & 0xFF).append("\\green").append(colour >> 8 & 0xFF)
                .append("\\blue").append(colour & 0xFF).append(';'));
        text.append("}\n{\\stylesheet");
        for (Style style : Style.values()) {
            StyleLook look = doc.styles().look(style);
            text.append("{\\s").append(style.ordinal()).append(style.heading() ? "\\outlinelevel" + (style.ordinal() - 1) + "\\keepn" : "")
                    .append("\\sb").append(twips(look.before())).append("\\sa").append(twips(look.after()));
            look(doc.styles().look(style, CharFormat.PLAIN));
            text.append(style.heading() ? "\\sbasedon0\\snext0 heading " + style.ordinal() : "\\snext0 Normal").append(";}");
        }
        text.append("}\n");
        listTables();
        PageSetup page = doc.page();
        text.append("{\\*\\generator DVerba;}\\paperw").append(twips(page.width())).append("\\paperh").append(twips(page.height()))
                .append("\\margl").append(twips(page.left())).append("\\margr").append(twips(page.right()))
                .append("\\margt").append(twips(page.top())).append("\\margb").append(twips(page.bottom()))
                .append(page.width() > page.height() ? "\\landscape" : "").append("\\widowctrl\n");
        List<String> marks = doc.marks();
        for (int i = 0; i < doc.paragraphs().size(); i++) {
            paragraph(doc.paragraphs().get(i), marks.get(i));
            flush();
        }
        text.append("}\n");
        flush();
    }

    private void flush() throws IOException {
        out.write(text.toString().getBytes(StandardCharsets.US_ASCII));
        text.setLength(0);
    }

    private void note(Paragraph paragraph, CharFormat format) {
        Look look = doc.styles().look(paragraph.style(), format);
        font(look.font());
        colour(look.colour());
        if (look.highlight() != null) {
            colours.putIfAbsent(look.highlight(), colours.size() + 1);
        }
    }

    private int font(String name) {
        return fonts.computeIfAbsent(name, each -> fonts.size());
    }

    /** Black is written as the usual colour, which every program has. */
    private int colour(int colour) {
        return colour == 0 ? 0 : colours.computeIfAbsent(colour, each -> colours.size() + 1);
    }

    private static long twips(double points) {
        return Math.round(points * 20);
    }

    private void listTables() {
        if (lists.isEmpty()) {
            return;
        }
        text.append("{\\*\\listtable");
        lists.forEach((list, levels) -> {
            text.append("{\\list\\listtemplateid").append(list).append("\\listhybrid");
            for (int level = 0; level <= ListItem.DEEPEST; level++) {
                ParaFormat.Mark first = levels.values().iterator().next().mark();
                ListItem item = levels.getOrDefault(level, new ListItem(list, level, first));
                ParaFormat.Mark mark = item.mark();
                boolean bullet = mark.count() == ParaFormat.Count.BULLET;
                int kind = switch (mark.count()) {
                    case BULLET -> 23;
                    case DECIMAL -> 0;
                    case UPPER_ROMAN -> 1;
                    case LOWER_ROMAN -> 2;
                    case UPPER_LETTER -> 3;
                    case LOWER_LETTER -> 4;
                };
                text.append("{\\listlevel\\levelnfc").append(kind).append("\\levelnfcn").append(kind).append("\\leveljc0\\leveljcn0\\levelfollow0\\levelstartat")
                        .append(mark.start()).append("{\\leveltext");
                String before = bullet ? Marks.bullet(level) : mark.before();
                text.append(String.format("\\'%02x", before.length() + (bullet ? 0 : 1 + mark.after().length())));
                escape(before);
                if (!bullet) {
                    text.append(String.format("\\'%02x", level));
                    escape(mark.after());
                }
                text.append(";}{\\levelnumbers").append(bullet ? "" : String.format("\\'%02x", before.length() + 1)).append(";}\\fi")
                        .append(twips(-ParaFormat.HANG)).append("\\li").append(twips(ParaFormat.STEP * (level + 1))).append('}');
            }
            text.append("{\\listname ;}\\listid").append(list).append("}\n");
        });
        text.append("}\n{\\*\\listoverridetable");
        lists.keySet().forEach(list -> text.append("{\\listoverride\\listid").append(list).append("\\listoverridecount0\\ls").append(list).append('}'));
        text.append("}\n");
    }

    private void paragraph(Paragraph paragraph, String mark) throws IOException {
        ParaFormat format = paragraph.format();
        text.append("\\pard\\plain\\s").append(paragraph.style().ordinal());
        if (paragraph.style().heading()) {
            text.append("\\outlinelevel").append(paragraph.style().ordinal() - 1).append("\\keepn");
        }
        if (format.newPage()) {
            text.append("\\pagebb");
        }
        text.append(switch (format.align()) {
            case LEFT -> "\\ql";
            case CENTRE -> "\\qc";
            case RIGHT -> "\\qr";
            case JUSTIFIED -> "\\qj";
        });
        ParaFormat.Spacing spacing = format.spacing();
        text.append("\\sl").append(switch (spacing.rule()) {
            case TIMES -> Math.round(spacing.amount() * 240) + "\\slmult1";
            case AT_LEAST -> twips(spacing.amount()) + "\\slmult0";
            case EXACTLY -> -twips(spacing.amount()) + "\\slmult0";
        });
        text.append("\\sb").append(twips(format.before())).append("\\sa").append(twips(format.after())).append("\\li").append(twips(format.left()))
                .append("\\ri").append(twips(format.right())).append("\\fi").append(twips(format.first()));
        if (format.list() != null) {
            text.append("\\ls").append(format.list().list()).append("\\ilvl").append(format.list().level()).append("{\\listtext ");
            escape(mark);
            text.append("\\tab}");
        }
        for (Run run : paragraph.runs()) {
            Look look = doc.styles().look(paragraph.style(), run.format());
            String link = run.format().link();
            if (link != null) {
                // Each run has a link of its own, though the next goes to the same place, and its format is around the field
                // as well as in it. LibreOffice muddles the formats of two in one, and forgets the size of one that's only inside.
                text.append('{');
                look(look);
                text.append("{\\field{\\*\\fldinst{HYPERLINK \"");
                escape(link);
                text.append("\"}}{\\fldrslt ");
            }
            text.append('{');
            look(look);
            text.append(' ');
            switch (run) {
                case Run.Text words -> escape(words.text());
                case Run.Picture picture -> picture(picture);
            }
            text.append(link == null ? "}" : "}}}}");
        }
        if (paragraph.runs().isEmpty()) {
            look(doc.styles().look(paragraph.style(), paragraph.mark()));
        }
        text.append("\\par\n");
    }

    private void look(Look look) {
        text.append("\\f").append(font(look.font())).append("\\fs").append(Math.round(look.size() * 2)).append(look.bold() ? "\\b" : "")
                .append(look.italic() ? "\\i" : "").append(look.underline() ? "\\ul" : "").append(look.strike() ? "\\strike" : "")
                .append("\\cf").append(colour(look.colour()));
        if (look.highlight() != null) {
            int number = colours.get(look.highlight());
            text.append("\\chshdng0\\chcbpat").append(number).append("\\cb").append(number);
            if (HIGHLIGHTS.contains(look.highlight())) {
                text.append("\\highlight").append(number);
            }
        }
    }

    private void picture(Run.Picture picture) throws IOException {
        PictureData data = picture.data();
        text.append("{\\*\\shppict{\\pict").append(data.kind() == PictureData.Kind.PNG ? "\\pngblip" : "\\jpegblip").append("\\picw").append(data.width())
                .append("\\pich").append(data.height()).append("\\picwgoal").append(twips(picture.width())).append("\\pichgoal").append(twips(picture.height()))
                .append("\\picscalex100\\picscaley100\n");
        flush();
        byte[] bytes = data.shared();
        for (int i = 0; i < bytes.length; i += 64) {
            text.append(HexFormat.of().formatHex(bytes, i, Math.min(bytes.length, i + 64))).append('\n');
            if (text.length() > 1 << 16) {
                flush();
            }
        }
        text.append("}}");
    }

    private void escape(String words) {
        for (int i = 0; i < words.length(); i++) {
            char c = words.charAt(i);
            switch (c) {
                case '\\', '{', '}' -> text.append('\\').append(c);
                case '\t' -> text.append("\\tab ");
                case Run.LINE -> text.append("\\line ");
                case '\u00A0' -> text.append("\\~");
                case '\u00AD' -> text.append("\\-");
                case '\u2011' -> text.append("\\_");
                default -> {
                    if (c >= ' ' && c < 0x7F) {
                        text.append(c);
                    } else {
                        text.append("\\u").append((int) (short) c).append('?');
                    }
                }
            }
        }
    }

    /** The lists a document has, numbered from 1 as they come, so that reading what's written gives the same. */
    static Doc numbered(Doc doc) {
        Map<Integer, Integer> numbers = new LinkedHashMap<>();
        List<Paragraph> paragraphs = new ArrayList<>();
        boolean same = true;
        for (Paragraph each : doc.paragraphs()) {
            ListItem item = each.format().list();
            if (item != null) {
                int number = numbers.computeIfAbsent(item.list(), list -> numbers.size() + 1);
                same &= number == item.list();
                paragraphs.add(each.withFormat(each.format().withList(new ListItem(number, item.level(), item.mark()))));
            } else {
                paragraphs.add(each);
            }
        }
        return same ? doc : new Doc(doc.page(), doc.styles(), paragraphs);
    }
}
