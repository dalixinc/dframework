package com.dframework.office.verba;

import com.dframework.office.verba.ParaFormat.Align;
import com.dframework.office.verba.ParaFormat.Count;
import com.dframework.office.verba.ParaFormat.ListItem;
import com.dframework.office.verba.ParaFormat.Mark;
import com.dframework.office.verba.ParaFormat.Rule;
import com.dframework.office.verba.ParaFormat.Spacing;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;

/** Documents for the tests. */
final class Samples {

    static final String WORDS = "Café naïve — “quotes” … Ελληνικά άέή, Русский ёж, Žluťoučký kůň, zł, 100 € {braces} \\ back";

    private Samples() {
    }

    static byte[] file(String format, int width, int height) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D pen = image.createGraphics();
        pen.setColor(Color.ORANGE);
        pen.fillRect(0, 0, width, height);
        pen.setColor(Color.BLUE);
        pen.fillOval(0, 0, width, height);
        pen.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            ImageIO.write(image, format, out);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return out.toByteArray();
    }

    static PictureData picture(String format) {
        try {
            return PictureData.of(file(format, 80, 40));
        } catch (DocException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Paragraph paragraph(Style style, ParaFormat format, Run... runs) {
        return new Paragraph(style, format, List.of(runs), CharFormat.PLAIN);
    }

    private static Run run(String text, CharFormat format) {
        return new Run.Text(text, format);
    }

    /** One of everything. */
    static Doc everything() {
        CharFormat plain = CharFormat.PLAIN;
        ParaFormat usual = ParaFormat.USUAL;
        List<Paragraph> all = new ArrayList<>();
        for (Style style : Style.values()) {
            all.add(Paragraph.EMPTY.withRuns(List.of(run(style.label(), plain))).withStyle(style, Styles.USUAL));
        }
        all.add(paragraph(Style.NORMAL, usual, run(WORDS, plain)));
        all.add(paragraph(Style.NORMAL, usual, run("bold ", plain.withBold(true)), run("italic ", plain.withItalic(true)),
                run("underline ", plain.withUnderline(true)), run("strike ", plain.withStrike(true)), run("red ", plain.withColour(0xCC2200)),
                run("yellow ", plain.withHighlight(0xFFFF00)), run("peach ", plain.withHighlight(0xFFDDBB)), run("serif ", plain.withFont("Times New Roman")),
                run("large", plain.withSize(18.5)), run(" all", plain.withBold(true).withItalic(true).withUnderline(true).withColour(0x007700).withSize(9.0))));
        all.add(paragraph(Style.HEADING_2, usual, run("A heading with a ", plain), run("light", plain.withBold(false)), run(" word", plain)));
        all.add(paragraph(Style.NORMAL, usual, run("See ", plain), run("the ", plain.withLink("https://example.com/a?b=c&d=%20e")),
                run("site", plain.withLink("https://example.com/a?b=c&d=%20e").withBold(true)), run(" or ", plain),
                run("write", plain.withLink("mailto:someone@example.com")), run(".", plain)));
        all.add(paragraph(Style.NORMAL, usual.withAlign(Align.CENTRE).withSpacing(Spacing.times(1.5)), run("centred", plain)));
        all.add(paragraph(Style.NORMAL, usual.withAlign(Align.RIGHT).withSpacing(new Spacing(Rule.EXACTLY, 20)), run("right", plain)));
        all.add(paragraph(Style.NORMAL, usual.withAlign(Align.JUSTIFIED).withSpacing(new Spacing(Rule.AT_LEAST, 15)).withIndents(36, 18, -10).withAround(3, 9.5),
                run("justified ".repeat(30), plain)));
        for (int i = 0; i < 3; i++) {
            all.add(paragraph(Style.NORMAL, usual.inList(new ListItem(1, i % 2, Mark.BULLET)), run("bullet " + i, plain)));
        }
        all.add(Paragraph.EMPTY);
        for (int i = 0; i < 4; i++) {
            Mark mark = i % 3 == 1 ? new Mark(Count.LOWER_LETTER, "(", ")", 1) : new Mark(Count.DECIMAL, "", ".", 4);
            all.add(paragraph(Style.NORMAL, usual.inList(new ListItem(2, i % 3 == 1 ? 1 : 0, mark)), run("number " + i, plain)));
        }
        all.add(paragraph(Style.NORMAL, usual.inList(new ListItem(3, 0, new Mark(Count.UPPER_ROMAN, "", ")", 1))), run("roman", plain)));
        all.add(paragraph(Style.NORMAL, usual, run("Pictures: ", plain), new Run.Picture(picture("png"), 60, 30, plain), run(" and ", plain),
                new Run.Picture(picture("jpg"), 40, 40, plain.withLink("https://example.com/")), run("\tafter a tab" + Run.LINE + "and a line", plain)));
        all.add(new Paragraph(Style.NORMAL, usual, List.of(), plain.withBold(true)));
        all.add(paragraph(Style.NORMAL, usual.withNewPage(true), run("A new page. Emoji 😀 and nb\u00A0sp.", plain)));
        return new Doc(new PageSetup(612, 792, 50, 60, 70, 80), Styles.USUAL, all);
    }

    /** Everything DVerba can do, saying what it should look like, for trying in another program. */
    static Doc forWord() {
        CharFormat plain = CharFormat.PLAIN;
        ParaFormat usual = ParaFormat.USUAL;
        String more = "This goes on for long enough to fill more than one line, so that how the paragraph is set out can be seen. ".repeat(2);
        List<Paragraph> all = new ArrayList<>();
        all.add(heading(Style.HEADING_1, "DVerba sample (heading 1)"));
        all.add(paragraph(Style.NORMAL, usual, run("DVerba wrote this file. Each line says what it should look like. It has two pages, and the second starts at “Page two”.", plain)));
        all.add(heading(Style.HEADING_2, "Characters (heading 2)"));
        all.add(paragraph(Style.NORMAL, usual, run("Bold", plain.withBold(true)), run(", ", plain), run("italic", plain.withItalic(true)), run(", ", plain),
                run("underlined", plain.withUnderline(true)), run(", ", plain), run("struck through", plain.withStrike(true)), run(", ", plain),
                run("all four", plain.withBold(true).withItalic(true).withUnderline(true).withStrike(true)), run(".", plain)));
        all.add(paragraph(Style.NORMAL, usual, run("Red text", plain.withColour(0xCC2200)), run(", ", plain), run("yellow highlight", plain.withHighlight(0xFFFF00)),
                run(", ", plain), run("peach highlight", plain.withHighlight(0xFFDDBB)), run(", ", plain), run("Times New Roman", plain.withFont("Times New Roman")),
                run(", ", plain), run("Courier New", plain.withFont("Courier New")), run(", ", plain), run("20 points", plain.withSize(20.0)), run(", ", plain),
                run("8 points", plain.withSize(8.0)), run(".", plain)));
        all.add(paragraph(Style.NORMAL, usual, run("Accents, Greek and Cyrillic: é ñ ü ő ž ł, Ελληνικά, Русский. An emoji: 😀. Signs: “ ” — … € { } \\", plain)));
        all.add(paragraph(Style.NORMAL, usual, run("A web link: ", plain), run("example.com", plain.withLink("https://example.com/")), run(". An email link: ", plain),
                run("someone@example.com", plain.withLink("mailto:someone@example.com")), run(".", plain)));
        all.add(heading(Style.HEADING_2, "Paragraphs (heading 2)"));
        all.add(paragraph(Style.NORMAL, usual, run("Left. " + more, plain)));
        all.add(paragraph(Style.NORMAL, usual.withAlign(Align.CENTRE), run("Centred.", plain)));
        all.add(paragraph(Style.NORMAL, usual.withAlign(Align.RIGHT), run("Right.", plain)));
        all.add(paragraph(Style.NORMAL, usual.withAlign(Align.JUSTIFIED), run("Justified, straight at both sides. " + more, plain)));
        all.add(paragraph(Style.NORMAL, usual.withSpacing(Spacing.times(2)), run("Double line spacing. " + more, plain)));
        all.add(paragraph(Style.NORMAL, usual.withIndents(72, 36, -36), run("Set in an inch from the left and half an inch from the right, with the first line half an inch further out. " + more, plain)));
        all.add(heading(Style.HEADING_3, "Page two: lists and pictures (heading 3, on a new page)").withFormat(ParaFormat.USUAL.withNewPage(true)));
        String[] bullets = {"A bullet", "A bullet one level further in", "A bullet back at the first level"};
        for (int i = 0; i < bullets.length; i++) {
            all.add(paragraph(Style.NORMAL, usual.inList(new ListItem(1, i % 2, Mark.BULLET)), run(bullets[i], plain)));
        }
        String[] numbers = {"This is 1.", "This is (a), one level further in", "This is (b)", "This is 2.", "This is 3."};
        for (int i = 0; i < numbers.length; i++) {
            boolean in = i == 1 || i == 2;
            all.add(paragraph(Style.NORMAL, usual.inList(new ListItem(2, in ? 1 : 0, in ? new Mark(Count.LOWER_LETTER, "(", ")", 1) : Mark.NUMBER)), run(numbers[i], plain)));
        }
        all.add(paragraph(Style.NORMAL, usual, run("A PNG picture, a blue oval on orange, two inches wide:", plain)));
        all.add(paragraph(Style.NORMAL, usual, new Run.Picture(picture("png"), 144, 72, plain)));
        all.add(paragraph(Style.NORMAL, usual, run("A JPEG in a line of text ", plain), new Run.Picture(picture("jpg"), 48, 24, plain), run(" with a tab here", plain),
                run("\tand a new line" + Run.LINE + "in the same paragraph.", plain)));
        return new Doc(PageSetup.A4, Styles.USUAL, all);
    }

    private static Paragraph heading(Style style, String text) {
        return Paragraph.of(text).withStyle(style, Styles.USUAL);
    }

    /** About this many pages of ordinary writing. */
    static Doc pages(int pages) {
        List<Paragraph> all = new ArrayList<>();
        String sentence = "The quick brown fox jumps over the lazy dog, and nobody who saw it was at all surprised. ";
        for (int i = 0; i < pages * 6; i++) {
            if (i % 12 == 0) {
                all.add(Paragraph.EMPTY.withRuns(List.of(run("Chapter " + (i / 12 + 1), CharFormat.PLAIN))).withStyle(Style.HEADING_1, Styles.USUAL));
            }
            all.add(paragraph(Style.NORMAL, ParaFormat.USUAL, run(sentence.repeat(3), CharFormat.PLAIN), run("Bold words here. ", CharFormat.PLAIN.withBold(true)),
                    run(sentence.repeat(3), CharFormat.PLAIN)));
        }
        return new Doc(PageSetup.A4, Styles.USUAL, all);
    }
}
