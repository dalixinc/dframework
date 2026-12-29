package com.dframework.office.verba;

import java.util.List;
import java.util.stream.Stream;

/** The paper and its margins, in points. It's for printing and PDFs. */
public record PageSetup(double width, double height, double top, double right, double bottom, double left) {

    /** A size of paper with a name. */
    public enum Paper {
        A4("A4", 595.3, 841.9), A5("A5", 419.55, 595.3), A3("A3", 841.9, 1190.55), LETTER("US Letter", 612, 792), LEGAL("US Legal", 612, 1008);

        private final String label;
        private final double width;
        private final double height;

        Paper(String label, double width, double height) {
            this.label = label;
            this.width = width;
            this.height = height;
        }

        public String label() {
            return label;
        }

        public double width() {
            return width;
        }

        public double height() {
            return height;
        }
    }

    public static final PageSetup A4 = new PageSetup(595.3, 841.9, 72, 72, 72, 72);

    private static final double LEAST = 72;
    /** The least room there has to be for text, each way. */
    private static final double ROOM = 36;

    public PageSetup {
        width = ParaFormat.points(width, LEAST, ParaFormat.MOST);
        height = ParaFormat.points(height, LEAST, ParaFormat.MOST);
        left = ParaFormat.points(left, 0, width - ROOM);
        right = ParaFormat.points(right, 0, width - ROOM - left);
        top = ParaFormat.points(top, 0, height - ROOM);
        bottom = ParaFormat.points(bottom, 0, height - ROOM - top);
    }

    /** The same margins on this paper. */
    public PageSetup on(Paper paper, boolean sideways) {
        return new PageSetup(sideways ? paper.height() : paper.width(), sideways ? paper.width() : paper.height(), top, right, bottom, left);
    }

    private static final double CM = 72 / 2.54;

    /** The paper it's on, or null if it has no name here. */
    public Paper paper() {
        for (Paper each : Paper.values()) {
            PageSetup on = on(each, sideways());
            if (Math.abs(on.width - width) < 2 && Math.abs(on.height - height) < 2) {
                return each;
            }
        }
        return null;
    }

    public boolean sideways() {
        return width > height;
    }

    /** The top, bottom, left and right margins in centimetres, as a person would say them. */
    public List<Double> margins() {
        return Stream.of(top, bottom, left, right).map(PageSetup::centimetres).toList();
    }

    private static double centimetres(double points) {
        return Math.clamp(Math.round(points / CM * 10) / 10.0, 0, 20);
    }

    /** With these margins, in centimetres. One that says what's there already stays just as it is. */
    public PageSetup margins(List<Double> now) {
        return new PageSetup(width, height, margin(now.get(0), top), margin(now.get(3), right), margin(now.get(1), bottom), margin(now.get(2), left));
    }

    private static double margin(double now, double was) {
        return Math.abs(now - centimetres(was)) < 0.01 ? was : now * CM;
    }

    /** How wide the text is. */
    public double textWidth() {
        return width - left - right;
    }

    public double textHeight() {
        return height - top - bottom;
    }
}
