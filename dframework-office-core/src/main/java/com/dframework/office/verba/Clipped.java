package com.dframework.office.verba;

import java.nio.file.Path;
import java.util.Base64;
import java.util.List;

/**
 * What's on the clipboard, or being dropped, in every form it has. Each is null if it isn't there. All of it is untrusted.
 *
 * @param own     what DVerba copied itself
 * @param rtf     rich text, as word processors give it
 * @param html    as browsers give it
 * @param files   as file managers give them
 * @param picture such as a screenshot
 */
public record Clipped(Doc own, byte[] rtf, String html, List<Path> files, PictureData picture, String text) {

    /** What pasting it puts in the document. */
    record Pasted(Doc doc, String note) {
    }

    /** The best of the forms that can be read, or null. */
    Pasted best() {
        if (own != null) {
            return new Pasted(own, "");
        }
        if (rtf != null && RtfReader.looksLike(rtf) && rtf.length <= DocFile.MOST_BYTES) {
            try {
                Opened opened = RtfReader.read(rtf);
                if (opened.doc().length() > 0) {
                    return new Pasted(trimmed(opened.doc()), opened.lost().isEmpty() ? "" : "Some of what was pasted can't be kept, such as "
                            + opened.lost().getFirst().words() + ".");
                }
            } catch (DocException e) {
                // the next form may do
            }
        }
        if (html != null) {
            HtmlReader.Read read = HtmlReader.read(html);
            if (!read.doc().text().isBlank()) {
                return new Pasted(read.doc(), read.left() == 0 ? "" : (read.left() == 1 ? "A picture was left out, because it's" : read.left()
                        + " pictures were left out, because they're") + " on the web. Copy a picture by itself to paste it.");
            }
        }
        return null;
    }

    /** Without the empty paragraph that some programs end with. */
    private static Doc trimmed(Doc doc) {
        List<Paragraph> all = doc.paragraphs();
        return all.size() > 1 && all.getLast().runs().isEmpty() ? new Doc(doc.page(), doc.styles(), all.subList(0, all.size() - 1)) : doc;
    }

    /** The most that's worth giving other programs as rich text or as a web page. What DVerba copies for itself has no limit. */
    private static final int MOST_PICTURES = 50 << 20;

    private static boolean heavy(Doc doc) {
        return doc.paragraphs().stream().flatMap(each -> each.runs().stream())
                .mapToLong(run -> run instanceof Run.Picture picture ? picture.data().shared().length : 0).sum() > MOST_PICTURES;
    }

    /** What's copied, as rich text for word processors, or null if its pictures are too much for that. */
    public static byte[] rtf(Doc doc) {
        try {
            return heavy(doc) ? null : DocFile.write(doc, DocFile.Kind.RICH, TextForm.USUAL);
        } catch (DocException e) {
            return null;
        }
    }

    /** What's copied, as plain text. */
    public static String text(Doc doc) {
        return doc.text().replace(String.valueOf(Run.PICTURE), "").replace(Run.LINE, '\n');
    }

    /** What's copied, as a web page, for browsers and mail, or null if its pictures are too much for that. */
    public static String html(Doc doc) {
        if (heavy(doc)) {
            return null;
        }
        StringBuilder out = new StringBuilder("<html><body>");
        Marks.Counter numbers = new Marks.Counter();
        for (Paragraph paragraph : doc.paragraphs()) {
            ParaFormat.ListItem item = paragraph.format().list();
            String kind = item == null ? "" : item.mark().count() == ParaFormat.Count.BULLET ? "ul" : "ol";
            int wanted = item == null ? 0 : item.level() + 1;
            String tag = item != null ? "li" : paragraph.style().heading() ? "h" + paragraph.style().ordinal() : "p";
            // Each item is in a list of its own, which starts where it's got to.
            for (int i = 1; i <= wanted; i++) {
                out.append('<').append(kind).append(i == wanted && kind.equals("ol") ? " start=\"" + numbers.next(item) + "\">" : ">");
            }
            out.append('<').append(tag).append(" style=\"text-align:").append(switch (paragraph.format().align()) {
                case LEFT -> "left";
                case CENTRE -> "center";
                case RIGHT -> "right";
                case JUSTIFIED -> "justify";
            }).append("\">");
            for (Run run : paragraph.runs()) {
                run(out, doc.styles().look(paragraph.style(), run.format()), run);
            }
            out.append(paragraph.runs().isEmpty() ? "<br>" : "").append("</").append(tag).append('>');
            out.append(("</" + kind + ">").repeat(wanted));
        }
        return out.append("</body></html>").toString();
    }

    private static void run(StringBuilder out, Look look, Run run) {
        if (look.link() != null) {
            out.append("<a href=\"").append(escape(look.link())).append("\">");
        }
        out.append("<span style=\"font-family:'").append(escape(look.font().replace("'", ""))).append("';font-size:").append(look.size()).append("pt;color:")
                .append(String.format("#%06x", look.colour())).append(look.bold() ? ";font-weight:bold" : ";font-weight:normal")
                .append(look.italic() ? ";font-style:italic" : "")
                .append(look.underline() || look.strike() ? ";text-decoration:" + (look.underline() ? "underline " : "") + (look.strike() ? "line-through" : "") : "")
                .append(look.highlight() != null ? String.format(";background-color:#%06x", look.highlight()) : "").append("\">");
        switch (run) {
            case Run.Text text -> out.append(escape(text.text()).replace("\t", "&nbsp;&nbsp;&nbsp; ").replace(String.valueOf(Run.LINE), "<br>"));
            case Run.Picture picture -> out.append("<img width=\"").append(Math.round(picture.width() / 0.75)).append("\" height=\"")
                    .append(Math.round(picture.height() / 0.75)).append("\" src=\"data:image/")
                    .append(picture.data().kind() == PictureData.Kind.PNG ? "png" : "jpeg").append(";base64,")
                    .append(Base64.getEncoder().encodeToString(picture.data().shared())).append("\">");
        }
        out.append("</span>").append(look.link() != null ? "</a>" : "");
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
