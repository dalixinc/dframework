package com.dframework.spring;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.dframework.relativity.Pen;
import com.dframework.relativity.Pen.Ink;

/**
 * Spring and Spring Boot's picture, drawn with Special Relativity's {@link Pen}, so Swing and JavaFX draw the same.
 * A part's boxes sit on its grid, with its frames around them and its links between them. The step lights some
 * up and moves a dot along one link, and the line under the picture says what the dot carries.
 */
public final class SpringDrawings {

    /** Space between the picture and the line under it. */
    private static final double KEY_GAP = 4;
    /** Space inside a box, either side of its words. */
    private static final double INSIDE = 4;
    private static final String CUT = "…";

    private SpringDrawings() {
    }

    /** The words in one box, broken into lines to fit. */
    private record Label(List<String> names, List<String> notes) {
    }

    /** Where a box is drawn. */
    private record Place(double x, double y, double width, double height) {

        double centreX() {
            return x + width / 2;
        }

        double centreY() {
            return y + height / 2;
        }
    }

    /**
     * Draws {@code part} at {@code step} in a {@code width} by {@code height} box.
     *
     * @return how many of its words had to be cut short or left out to fit, 0 when everything fitted
     */
    public static int picture(Pen pen, double width, double height, SpringTour.Part part, SpringTour.Step step) {
        int[] cuts = {0};
        double line = pen.lineHeight();
        double area = Math.max(0, height - line - KEY_GAP);
        double cellWidth = width / part.columns();
        double cellHeight = area / part.rows();
        // A line's room at the top of each cell, for the title of a frame around it; the box sits under it.
        double titleRoom = Math.min(line + 4, cellHeight / 3);
        // Boxes a little narrower than their cells leave the links room to show the dot moving. If that wraps the
        // words onto more lines than the boxes can hold, they take all but a small gap instead.
        double boxWidth = 0;
        Map<String, Label> labels = new HashMap<>();
        double needed = 0;
        int[] tried = {0};
        for (double tryWidth : new double[] {Math.min(cellWidth - 14, Math.max(cellWidth * 0.8, 124)), cellWidth - 14}) {
            boxWidth = Math.max(16, tryWidth);
            double words = boxWidth - 2 * INSIDE;
            labels.clear();
            needed = 0;
            tried[0] = 0;
            for (SpringTour.Box box : part.boxes()) {
                Label label = new Label(wrap(pen, box.name(), words, true, tried), wrap(pen, box.note(), words, false, tried));
                labels.put(box.id(), label);
                needed = Math.max(needed, (label.names().size() + label.notes().size()) * line + 2 * INSIDE);
            }
            if (needed <= cellHeight - titleRoom - 2 && tried[0] == 0) {
                break;
            }
        }
        cuts[0] += tried[0];
        double boxHeight = Math.max(Math.min(line + 2 * INSIDE, cellHeight - 2),
                Math.min(needed, cellHeight - titleRoom - 2));

        Map<String, Place> places = new HashMap<>();
        for (SpringTour.Box box : part.boxes()) {
            double top = box.row() * cellHeight + titleRoom;
            places.put(box.id(), new Place((box.column() + 0.5) * cellWidth - boxWidth / 2,
                    Math.min(top + (cellHeight - titleRoom - boxHeight) / 2, (box.row() + 1) * cellHeight - boxHeight - 1),
                    boxWidth, boxHeight));
        }

        for (SpringTour.Frame frame : part.frames()) {
            boolean lit = step.lights(frame.id());
            double x1 = frame.firstColumn() * cellWidth + 3;
            double y1 = frame.firstRow() * cellHeight + 2;
            double x2 = (frame.lastColumn() + 1) * cellWidth - 3;
            double y2 = (frame.lastRow() + 1) * cellHeight - 2;
            pen.ink(lit ? Ink.ACCENT : Ink.GRID);
            outline(pen, x1, y1, x2 - x1, y2 - y1, lit ? 2 : 1, true);
            pen.ink(lit ? Ink.TEXT : Ink.MUTED);
            pen.text(fit(pen, frame.title(), x2 - x1 - 12, lit, cuts), x1 + 6, y1 + pen.ascent() + 1, lit);
        }

        SpringTour.Link active = step.move()
                .flatMap(m -> part.links().stream().filter(l -> l.joins(m.from(), m.to())).findFirst())
                .orElse(null);
        for (SpringTour.Link link : part.links()) {
            if (link != active) {
                double[] ends = ends(places.get(link.from()), places.get(link.to()));
                if (ends != null) {
                    pen.ink(Ink.GRID);
                    pen.line(ends[0], ends[1], ends[2], ends[3], 1.5, false);
                }
            }
        }

        for (SpringTour.Box box : part.boxes()) {
            Place at = places.get(box.id());
            boolean lit = step.lights(box.id());
            if (lit) {
                pen.ink(Ink.ACCENT_FILL);
                pen.polygon(new double[] {at.x(), at.x() + at.width(), at.x() + at.width(), at.x()},
                        new double[] {at.y(), at.y(), at.y() + at.height(), at.y() + at.height()}, true);
            }
            pen.ink(lit ? Ink.ACCENT : Ink.MUTED);
            outline(pen, at.x(), at.y(), at.width(), at.height(), lit ? 2 : 1, box.outside());
            label(pen, labels.get(box.id()), at, lit, cuts);
        }

        step.move().ifPresent(move -> {
            double[] ends = ends(places.get(move.from()), places.get(move.to()));
            if (ends != null) {
                pen.ink(Ink.ACCENT);
                pen.line(ends[0], ends[1], ends[2], ends[3], 2.5, false);
                arrowHead(pen, ends);
                double r = 5;
                pen.oval((ends[0] + ends[2]) / 2 - r, (ends[1] + ends[3]) / 2 - r, 2 * r, 2 * r, true);
            }
            double baseline = height - (line - pen.ascent()) - 1;
            double r = Math.min(4, line / 4);
            pen.ink(Ink.ACCENT);
            pen.oval(2, baseline - pen.ascent() / 2 - r, 2 * r, 2 * r, true);
            pen.ink(Ink.TEXT);
            pen.text(fit(pen, SpringText.moving(step), width - 4 * r - 6, false, cuts), 4 * r + 4, baseline, false);
        });
        return cuts[0];
    }

    /** A box's words, centred in it: its name, then its note, leaving out what doesn't fit. */
    private static void label(Pen pen, Label label, Place at, boolean lit, int[] cuts) {
        double line = pen.lineHeight();
        int fits = (int) Math.max(0, Math.floor((at.height() - INSIDE) / line));
        List<String> names = label.names();
        List<String> notes = label.notes();
        int shownNames = Math.min(names.size(), Math.max(1, fits));
        int shownNotes = Math.max(0, Math.min(notes.size(), fits - shownNames));
        cuts[0] += (names.size() - shownNames) + (notes.size() - shownNotes);
        double top = at.centreY() - (shownNames + shownNotes) * line / 2;
        double baseline = top + pen.ascent();
        pen.ink(Ink.TEXT);
        for (int i = 0; i < shownNames; i++, baseline += line) {
            String text = names.get(i);
            pen.text(text, at.centreX() - pen.textWidth(text, true) / 2, baseline, true);
        }
        pen.ink(lit ? Ink.TEXT : Ink.MUTED);
        for (int i = 0; i < shownNotes; i++, baseline += line) {
            String text = notes.get(i);
            pen.text(text, at.centreX() - pen.textWidth(text, false) / 2, baseline, false);
        }
    }

    private static void outline(Pen pen, double x, double y, double w, double h, double width, boolean dashed) {
        pen.line(x, y, x + w, y, width, dashed);
        pen.line(x + w, y, x + w, y + h, width, dashed);
        pen.line(x + w, y + h, x, y + h, width, dashed);
        pen.line(x, y + h, x, y, width, dashed);
    }

    /** Where a link between two boxes starts and ends: at their edges, a little outside. Null if they touch. */
    static double[] ends(Place from, Place to) {
        double dx = to.centreX() - from.centreX();
        double dy = to.centreY() - from.centreY();
        double leave = edge(from, dx, dy);
        double arrive = edge(to, dx, dy);
        if (leave + arrive >= 1) {
            return null;
        }
        return new double[] {from.centreX() + dx * leave, from.centreY() + dy * leave,
            to.centreX() - dx * arrive, to.centreY() - dy * arrive};
    }

    /** How far along (dx, dy), as a fraction, a line from the box's centre leaves it, with 3 to spare. */
    private static double edge(Place box, double dx, double dy) {
        double across = dx == 0 ? Double.POSITIVE_INFINITY : (box.width() / 2 + 3) / Math.abs(dx);
        double down = dy == 0 ? Double.POSITIVE_INFINITY : (box.height() / 2 + 3) / Math.abs(dy);
        return Math.min(across, down);
    }

    private static void arrowHead(Pen pen, double[] ends) {
        double dx = ends[2] - ends[0];
        double dy = ends[3] - ends[1];
        double length = Math.hypot(dx, dy);
        if (length < 12) {
            return;
        }
        double ux = dx / length;
        double uy = dy / length;
        double back = 9;
        double side = 4.5;
        pen.polygon(new double[] {ends[2], ends[2] - ux * back - uy * side, ends[2] - ux * back + uy * side},
                new double[] {ends[3], ends[3] - uy * back + ux * side, ends[3] - uy * back - ux * side}, true);
    }

    /**
     * {@code text} broken into lines no wider than {@code width}, at spaces, or after a hyphen in a word too wide
     * for a line; a piece still too wide is cut short.
     */
    static List<String> wrap(Pen pen, String text, double width, boolean bold, int[] cuts) {
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String piece : pieces(pen, text, width, bold)) {
            boolean glued = piece.startsWith("\0");
            String fitted = fit(pen, glued ? piece.substring(1) : piece, width, bold, cuts);
            String tried = line.isEmpty() ? fitted : line + (glued ? "" : " ") + fitted;
            if (line.isEmpty() || pen.textWidth(tried, bold) <= width) {
                line.setLength(0);
                line.append(tried);
            } else {
                lines.add(line.toString());
                line.setLength(0);
                line.append(fitted);
            }
        }
        if (!line.isEmpty()) {
            lines.add(line.toString());
        }
        return lines;
    }

    /** The words of {@code text}, a word too wide split after its hyphens; a piece glued on starts with \0. */
    private static List<String> pieces(Pen pen, String text, double width, boolean bold) {
        List<String> pieces = new ArrayList<>();
        for (String word : text.split(" ")) {
            if (pen.textWidth(word, bold) <= width || word.indexOf('-') < 0) {
                pieces.add(word);
                continue;
            }
            int from = 0;
            for (int at = word.indexOf('-'); at >= 0 && at < word.length() - 1; at = word.indexOf('-', at + 1)) {
                pieces.add((from == 0 ? "" : "\0") + word.substring(from, at + 1));
                from = at + 1;
            }
            pieces.add((from == 0 ? "" : "\0") + word.substring(from));
        }
        return pieces;
    }

    /** {@code text}, or as much of it as fits in {@code width} followed by …, counting a cut. */
    static String fit(Pen pen, String text, double width, boolean bold, int[] cuts) {
        if (pen.textWidth(text, bold) <= width) {
            return text;
        }
        cuts[0]++;
        int keep = text.length();
        while (keep > 0 && pen.textWidth(text.substring(0, keep) + CUT, bold) > width) {
            keep--;
        }
        return keep == 0 ? "" : text.substring(0, keep) + CUT;
    }
}
