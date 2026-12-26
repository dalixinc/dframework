package com.dframework.processor;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import com.dframework.relativity.Pen;
import com.dframework.relativity.Pen.Ink;

/**
 * How a Processor Works' picture, drawn with Special Relativity's {@link Pen}, so Swing, JavaFX and DFramework Web
 * draw the same. Along the top, the stages of the cycle, the one shown lit. Under them, memory's program on the
 * left, the processor in the middle and memory's numbers on the right, so everything that moves between memory and
 * the processor crosses the open space between them. The parts at work are lit, with arrows for what moved, and the
 * line under the picture says what moved.
 */
public final class ProcessorDrawings {

    /** Space between the picture and the line under it. */
    private static final double KEY_GAP = 4;
    /** Space inside a box, around its words. */
    private static final double INSIDE = 4;
    /** Space between the boxes in a column of the processor. */
    private static final double BOX_GAP = 6;
    /** Space between the instruction register and the control unit, for the arrow between them. */
    private static final double DECODE_GAP = 22;
    /** Space between the processor's two columns, for the arrow from the arithmetic unit to a register. */
    private static final double COLUMN_GAP = 20;
    private static final String CUT = "…";

    private ProcessorDrawings() {
    }

    /** Where something is drawn. */
    public record Box(double x, double y, double width, double height) {

        public double right() {
            return x + width;
        }

        public double bottom() {
            return y + height;
        }

        public double centreX() {
            return x + width / 2;
        }

        public double centreY() {
            return y + height / 2;
        }
    }

    /**
     * Where everything goes in a {@code width} by {@code height} picture.
     *
     * @param stages the stages along the top, in order
     * @param processor the processor's frame
     * @param units each of the processor's parts
     * @param cells each address in memory, from 0
     * @param programTitle where memory's program is named
     * @param numbersTitle where memory's numbers are named
     */
    public record Layout(List<Box> stages, Box processor, Map<Processor.Unit, Box> units, List<Box> cells,
            Box programTitle, Box numbersTitle) {
    }

    /**
     * Draws {@code step} in a {@code width} by {@code height} box.
     *
     * @return how many of its words had to be cut short or left out to fit, 0 when everything fitted
     */
    public static int picture(Pen pen, double width, double height, Processor.Step step) {
        int[] cuts = {0};
        Layout layout = layout(pen, width, height, step.memory(), cuts);
        double line = pen.lineHeight();

        stages(pen, layout, step);

        Box frame = layout.processor();
        pen.ink(Ink.GRID);
        outline(pen, frame, 1, true);
        pen.ink(Ink.MUTED);
        pen.text(fit(pen, ProcessorText.PROCESSOR, frame.width() - 12, false, cuts), frame.x() + 6,
                frame.y() + pen.ascent() + 2, false);

        title(pen, ProcessorText.PROGRAM_MEMORY, layout.programTitle(), cuts);
        title(pen, ProcessorText.NUMBERS_MEMORY, layout.numbersTitle(), cuts);
        for (int address = 0; address < layout.cells().size(); address++) {
            cell(pen, layout.cells().get(address), address, step, cuts);
        }

        for (Processor.Unit unit : layout.units().keySet()) {
            unit(pen, layout.units().get(unit), unit, step, cuts);
        }

        for (Processor.Arrow arrow : step.arrows()) {
            double[] path = path(layout, arrow, step.address());
            if (path != null) {
                arrow(pen, path);
            }
        }

        double baseline = height - (line - pen.ascent()) - 1;
        double r = Math.min(4, line / 4);
        if (!step.arrows().isEmpty()) {
            pen.ink(Ink.ACCENT);
            pen.oval(2, baseline - pen.ascent() / 2 - r, 2 * r, 2 * r, true);
        }
        pen.ink(Ink.TEXT);
        pen.text(fit(pen, step.moving(), width - 4 * r - 6, false, cuts), 4 * r + 4, baseline, false);
        return cuts[0];
    }

    /** Where everything goes, for {@code memory} in a {@code width} by {@code height} picture. */
    public static Layout layout(Pen pen, double width, double height, List<Processor.Cell> memory) {
        return layout(pen, width, height, memory, new int[1]);
    }

    private static Layout layout(Pen pen, double width, double height, List<Processor.Cell> memory, int[] cuts) {
        double line = pen.lineHeight();
        double stripHeight = line + 6;
        List<Box> stages = stageBoxes(pen, width, stripHeight, cuts);
        double top = stripHeight + 6;
        double bottom = Math.max(top, height - line - KEY_GAP - 2);

        double gap = Math.max(24, Math.min(60, width * 0.05));
        double available = Math.max(0, width - 2 * gap);
        double addressWidth = pen.textWidth("15", false) + 2 * INSIDE;
        double widest = 0;
        for (Processor.Cell cell : memory.subList(0, Processor.NUMBERS_FROM)) {
            widest = Math.max(widest, pen.textWidth(cell.words(), false));
        }
        double programWidth = Math.max(available * 0.3, Math.min(available * 0.46, widest + addressWidth + 3 * INSIDE));
        double numbersWidth = Math.min(available * 0.22, Math.max(available * 0.15,
                pen.textWidth(ProcessorText.NUMBERS_MEMORY, false) + 4));
        double processorWidth = Math.max(0, available - programWidth - numbersWidth);
        double processorX = programWidth + gap;
        double numbersX = processorX + processorWidth + gap;

        List<Box> cells = new ArrayList<>();
        cells.addAll(column(0, programWidth, top, bottom, line, Processor.NUMBERS_FROM));
        cells.addAll(column(numbersX, numbersWidth, top, bottom, line, memory.size() - Processor.NUMBERS_FROM));

        Box frame = new Box(processorX, top, processorWidth, bottom - top);
        double innerX = processorX + 8;
        double innerY = top + line + 2;
        double innerWidth = Math.max(0, processorWidth - 16);
        double innerHeight = Math.max(0, bottom - 6 - innerY);
        Processor.Unit[] right = {Processor.Unit.PROGRAM_COUNTER, Processor.Unit.REGISTER_A,
            Processor.Unit.ARITHMETIC_UNIT, Processor.Unit.REGISTER_B};
        // The right-hand parts hold only short words, so their column is just wide enough for them, and the
        // instruction register and control unit, which hold sentences, have the rest.
        double shortWords = pen.textWidth(ProcessorText.NOT_IN_USE, false);
        for (Processor.Unit unit : right) {
            shortWords = Math.max(shortWords, pen.textWidth(unit.title(), true));
        }
        double rightWidth = Math.max(0, Math.min((innerWidth - COLUMN_GAP) / 2, shortWords + 2 * INSIDE + 6));
        double columnWidth = Math.max(0, innerWidth - COLUMN_GAP - rightWidth);
        double rightX = innerX + columnWidth + COLUMN_GAP;
        double half = Math.max(0, (innerHeight - DECODE_GAP) / 2);
        double row = Math.max(0, (innerHeight - 3 * BOX_GAP) / 4);
        Map<Processor.Unit, Box> units = new EnumMap<>(Processor.Unit.class);
        units.put(Processor.Unit.INSTRUCTION_REGISTER, new Box(innerX, innerY, columnWidth, half));
        units.put(Processor.Unit.CONTROL_UNIT, new Box(innerX, innerY + half + DECODE_GAP, columnWidth, half));
        for (int i = 0; i < right.length; i++) {
            units.put(right[i], new Box(rightX, innerY + i * (row + BOX_GAP), rightWidth, row));
        }
        return new Layout(stages, frame, units, List.copyOf(cells), new Box(0, top, programWidth, line),
                new Box(numbersX, top, numbersWidth, line));
    }

    /** One side of memory: {@code count} addresses under a title. */
    private static List<Box> column(double x, double width, double top, double bottom, double line, int count) {
        double rowsTop = top + line + 2;
        double row = Math.max(0, (bottom - rowsTop) / count);
        List<Box> cells = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            cells.add(new Box(x, rowsTop + i * row + 1, width, Math.max(0, row - 2)));
        }
        return cells;
    }

    /** The stages along the top, centred: Fetch → Decode → Execute → Move on → then again. */
    private static List<Box> stageBoxes(Pen pen, double width, double height, int[] cuts) {
        Processor.Stage[] shown = cycle();
        double arrow = pen.textWidth(" → ", false);
        double total = arrow + pen.textWidth(ProcessorText.AGAIN, false);
        for (Processor.Stage stage : shown) {
            total += pen.textWidth(stage.title(), true) + 16;
        }
        total += arrow * (shown.length - 1);
        if (total > width) {
            cuts[0]++;
        }
        double x = Math.max(0, (width - total) / 2);
        List<Box> boxes = new ArrayList<>();
        for (Processor.Stage stage : shown) {
            double w = pen.textWidth(stage.title(), true) + 16;
            boxes.add(new Box(x, 1, w, height - 2));
            x += w + arrow;
        }
        return List.copyOf(boxes);
    }

    private static Processor.Stage[] cycle() {
        return new Processor.Stage[] {Processor.Stage.FETCH, Processor.Stage.DECODE, Processor.Stage.EXECUTE,
            Processor.Stage.MOVE_ON};
    }

    private static void stages(Pen pen, Layout layout, Processor.Step step) {
        Processor.Stage[] shown = cycle();
        for (int i = 0; i < shown.length; i++) {
            Box box = layout.stages().get(i);
            boolean lit = step.stage() == shown[i];
            if (lit) {
                pen.ink(Ink.ACCENT_FILL);
                fill(pen, box);
            }
            pen.ink(lit ? Ink.ACCENT : Ink.GRID);
            outline(pen, box, lit ? 2 : 1, false);
            pen.ink(lit ? Ink.TEXT : Ink.MUTED);
            double baseline = box.y() + (box.height() - pen.lineHeight()) / 2 + pen.ascent();
            pen.text(shown[i].title(), box.centreX() - pen.textWidth(shown[i].title(), true) / 2, baseline, true);
            pen.ink(Ink.MUTED);
            String after = i < shown.length - 1 ? " → " : " → " + ProcessorText.AGAIN;
            pen.text(after, box.right(), baseline, false);
        }
    }

    private static void title(Pen pen, String text, Box at, int[] cuts) {
        pen.ink(Ink.MUTED);
        pen.text(fit(pen, text, at.width(), false, cuts), at.x(), at.y() + pen.ascent(), false);
    }

    /** One address in memory: its number, then what it holds. */
    private static void cell(Pen pen, Box at, int address, Processor.Step step, int[] cuts) {
        boolean lit = step.lights(Processor.Unit.MEMORY) && step.address() == address;
        boolean changed = step.changedAddress() == address;
        if (lit) {
            pen.ink(Ink.ACCENT_FILL);
            fill(pen, at);
        }
        pen.ink(lit ? Ink.ACCENT : Ink.GRID);
        outline(pen, at, lit ? 2 : 1, false);
        double addressWidth = pen.textWidth("15", false) + 2 * INSIDE;
        pen.ink(Ink.GRID);
        pen.line(at.x() + addressWidth, at.y(), at.x() + addressWidth, at.bottom(), 1, false);
        if (at.height() < pen.lineHeight()) {
            cuts[0]++;
            return;
        }
        double baseline = at.y() + (at.height() - pen.lineHeight()) / 2 + pen.ascent();
        String number = Integer.toString(address);
        pen.ink(Ink.MUTED);
        pen.text(number, at.x() + addressWidth - INSIDE - pen.textWidth(number, false), baseline, false);
        // A changed number is bold, in the text's colour, which reads on a lit box in every theme.
        pen.ink(changed && !lit ? Ink.ACCENT : Ink.TEXT);
        pen.text(fit(pen, step.memory().get(address).words(), at.width() - addressWidth - 2 * INSIDE, changed, cuts),
                at.x() + addressWidth + INSIDE, baseline, changed);
    }

    /** One part of the processor: its name, then what it holds. */
    private static void unit(Pen pen, Box at, Processor.Unit unit, Processor.Step step, int[] cuts) {
        boolean lit = step.lights(unit);
        boolean changed = step.changed().contains(unit);
        if (lit) {
            pen.ink(Ink.ACCENT_FILL);
            fill(pen, at);
        }
        pen.ink(lit ? Ink.ACCENT : Ink.MUTED);
        outline(pen, at, lit ? 2 : 1, false);
        double line = pen.lineHeight();
        double words = at.width() - 2 * INSIDE;
        List<String> names = wrap(pen, unit.title(), words, true);
        List<String> lines = wrap(pen, ProcessorText.value(step, unit), words, changed);
        int fits = (int) Math.max(0, Math.floor((at.height() - 2) / line));
        int shownNames = Math.min(names.size(), fits);
        int shown = Math.max(0, Math.min(lines.size(), fits - shownNames));
        cuts[0] += names.size() - shownNames + lines.size() - shown;
        double baseline = at.centreY() - (shownNames + shown) * line / 2 + pen.ascent();
        pen.ink(Ink.TEXT);
        for (int i = 0; i < shownNames; i++, baseline += line) {
            String name = fit(pen, names.get(i), words, true, cuts);
            pen.text(name, at.centreX() - pen.textWidth(name, true) / 2, baseline, true);
        }
        // A changed value is bold, in the text's colour, which reads on a lit box in every theme.
        pen.ink(changed && !lit ? Ink.ACCENT : lit ? Ink.TEXT : Ink.MUTED);
        for (int i = 0; i < shown; i++, baseline += line) {
            String text = fit(pen, lines.get(i), words, changed, cuts);
            pen.text(text, at.centreX() - pen.textWidth(text, changed) / 2, baseline, changed);
        }
    }

    /**
     * The points an arrow goes through: from memory to the processor and back, across the space between them; from
     * the instruction register down to the control unit; and from the arithmetic unit round into a register.
     */
    static double[] path(Layout layout, Processor.Arrow arrow, int address) {
        Map<Processor.Unit, Box> units = layout.units();
        if (arrow.from() == Processor.Unit.MEMORY || arrow.to() == Processor.Unit.MEMORY) {
            if (address < 0 || address >= layout.cells().size()) {
                return null;
            }
            Box cell = layout.cells().get(address);
            Box unit = units.get(arrow.from() == Processor.Unit.MEMORY ? arrow.to() : arrow.from());
            boolean program = cell.x() < unit.x();
            double cellX = program ? cell.right() + 3 : cell.x() - 3;
            double unitX = program ? unit.x() - 3 : unit.right() + 3;
            return arrow.from() == Processor.Unit.MEMORY
                    ? new double[] {cellX, cell.centreY(), unitX, unit.centreY()}
                    : new double[] {unitX, unit.centreY(), cellX, cell.centreY()};
        }
        Box from = units.get(arrow.from());
        Box to = units.get(arrow.to());
        if (arrow.from() == Processor.Unit.ARITHMETIC_UNIT) {
            // Out into the space between the columns, far enough that the way back in has room for its head.
            double side = from.x() - COLUMN_GAP + 4;
            return new double[] {from.x() - 2, from.centreY(), side, from.centreY(), side, to.centreY(), to.x() - 2,
                to.centreY()};
        }
        boolean down = to.y() > from.y();
        return new double[] {from.centreX(), down ? from.bottom() + 2 : from.y() - 2, to.centreX(),
            down ? to.y() - 2 : to.bottom() + 2};
    }

    /** An arrow along {@code path}, a list of x, y pairs, with a dot on a straight one. */
    private static void arrow(Pen pen, double[] path) {
        int points = path.length / 2;
        double[] xs = new double[points];
        double[] ys = new double[points];
        for (int i = 0; i < points; i++) {
            xs[i] = path[2 * i];
            ys[i] = path[2 * i + 1];
        }
        pen.ink(Ink.ACCENT);
        pen.polyline(xs, ys, 2.5);
        double x1 = xs[points - 2];
        double y1 = ys[points - 2];
        double x2 = xs[points - 1];
        double y2 = ys[points - 1];
        double dx = x2 - x1;
        double dy = y2 - y1;
        double length = Math.hypot(dx, dy);
        if (length >= 10) {
            double ux = dx / length;
            double uy = dy / length;
            double back = Math.min(9, length * 0.7);
            double side = 4.5;
            pen.polygon(new double[] {x2, x2 - ux * back - uy * side, x2 - ux * back + uy * side},
                    new double[] {y2, y2 - uy * back + ux * side, y2 - uy * back - ux * side}, true);
        }
        if (points == 2 && length >= 40) {
            double r = 5;
            pen.oval((x1 + x2) / 2 - r, (y1 + y2) / 2 - r, 2 * r, 2 * r, true);
        }
    }

    private static void fill(Pen pen, Box at) {
        pen.polygon(new double[] {at.x(), at.right(), at.right(), at.x()},
                new double[] {at.y(), at.y(), at.bottom(), at.bottom()}, true);
    }

    private static void outline(Pen pen, Box at, double width, boolean dashed) {
        pen.line(at.x(), at.y(), at.right(), at.y(), width, dashed);
        pen.line(at.right(), at.y(), at.right(), at.bottom(), width, dashed);
        pen.line(at.right(), at.bottom(), at.x(), at.bottom(), width, dashed);
        pen.line(at.x(), at.bottom(), at.x(), at.y(), width, dashed);
    }

    /** {@code text} broken into lines no wider than {@code width}, at spaces; a word too wide has a line of its own. */
    static List<String> wrap(Pen pen, String text, double width, boolean bold) {
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            String tried = line.isEmpty() ? word : line + " " + word;
            if (line.isEmpty() || pen.textWidth(tried, bold) <= width) {
                line.setLength(0);
                line.append(tried);
            } else {
                lines.add(line.toString());
                line.setLength(0);
                line.append(word);
            }
        }
        if (!line.isEmpty()) {
            lines.add(line.toString());
        }
        return lines;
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
