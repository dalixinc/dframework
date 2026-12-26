package com.dframework.processor;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.dframework.processor.ProcessorDrawings.Box;
import com.dframework.relativity.Pen;

/** The picture, drawn with a pen that records what it draws, for every choice and step at several sizes. */
class ProcessorDrawingsTest {

    /** The sizes the picture has on screen, from a small window to a big one. */
    private static final double[][] SIZES = {{806, 270}, {736, 250}, {876, 300}, {1076, 330}, {806, 236}};

    /** Records the words and checks every mark stays inside the box. Text is 6.5 wide a letter, 7 in bold. */
    static final class Recording implements Pen {
        final double width;
        final double height;
        final List<String> words = new ArrayList<>();
        final List<String> outside = new ArrayList<>();
        final List<Ink> fills = new ArrayList<>();
        private Ink ink = Ink.TEXT;

        Recording(double width, double height) {
            this.width = width;
            this.height = height;
        }

        private void inside(String what, double x, double y) {
            if (x < -0.5 || x > width + 0.5 || y < -0.5 || y > height + 0.5) {
                outside.add(what + " at " + Math.round(x) + ", " + Math.round(y));
            }
        }

        @Override
        public void ink(Ink ink) {
            this.ink = ink;
        }

        @Override
        public void line(double x1, double y1, double x2, double y2, double lineWidth, boolean dashed) {
            inside("line", x1, y1);
            inside("line", x2, y2);
        }

        @Override
        public void polyline(double[] xs, double[] ys, double lineWidth) {
            for (int i = 0; i < xs.length; i++) {
                inside("polyline", xs[i], ys[i]);
            }
        }

        @Override
        public void polygon(double[] xs, double[] ys, boolean fill) {
            if (fill) {
                fills.add(ink);
            }
            for (int i = 0; i < xs.length; i++) {
                inside("polygon", xs[i], ys[i]);
            }
        }

        @Override
        public void oval(double x, double y, double w, double h, boolean fill) {
            inside("oval", x, y);
            inside("oval", x + w, y + h);
        }

        @Override
        public void text(String text, double x, double y, boolean bold) {
            words.add(text);
            inside('"' + text + '"', x, y - ascent());
            inside('"' + text + '"', x + textWidth(text, bold), y);
        }

        @Override
        public double textWidth(String text, boolean bold) {
            return text.length() * (bold ? 7 : 6.5);
        }

        @Override
        public double lineHeight() {
            return 16;
        }

        @Override
        public double ascent() {
            return 12;
        }
    }

    @Test
    void everyStepFitsWithNothingCutShortAtEverySize() {
        for (double[] size : SIZES) {
            for (Processor.Choice choice : Processor.choices()) {
                for (int i = 0; i < choice.steps().size(); i++) {
                    Recording pen = new Recording(size[0], size[1]);
                    int cut = ProcessorDrawings.picture(pen, size[0], size[1], choice.step(i));
                    String where = choice.name() + " step " + (i + 1) + " at " + size[0] + " × " + size[1];
                    assertThat(cut).as(where + ": " + pen.words).isZero();
                    assertThat(pen.outside).as(where).isEmpty();
                }
            }
        }
    }

    @Test
    void showsTheWholeInstructionInMemoryAndTheStepsValues() {
        Processor.Step add = Processor.choices().get(2).step(3);
        Recording pen = new Recording(806, 270);
        ProcessorDrawings.picture(pen, 806, 270, add);
        assertThat(pen.words).contains("Subtract address 11 from register B", "Store register B in address 13", "Stop",
                "Fetch", "Decode", "Execute", "Move on", "Processor", "Memory, 0 to 7", "Memory, 8 to 15",
                "Program counter", "Register A", "10", "6 + 4 = 10", "Arithmetic unit");
        assertThat(pen.words).anyMatch(w -> w.startsWith("Moving now: 4, from address 9"));
    }

    @Test
    void lightsThePartsAtWork() {
        Processor.Step fetch = Processor.choices().get(0).step(1);
        Recording pen = new Recording(806, 270);
        ProcessorDrawings.picture(pen, 806, 270, fetch);
        // The Fetch stage, the program counter, the instruction register and address 0 are lit.
        assertThat(pen.fills).filteredOn(ink -> ink == Pen.Ink.ACCENT_FILL).hasSize(4);
        Recording ready = new Recording(806, 270);
        ProcessorDrawings.picture(ready, 806, 270, Processor.choices().get(0).step(0));
        assertThat(ready.fills).filteredOn(ink -> ink == Pen.Ink.ACCENT_FILL).isEmpty();
    }

    @Test
    void arrowsCrossOnlyTheSpaceBetweenParts() {
        for (double[] size : SIZES) {
            Recording pen = new Recording(size[0], size[1]);
            ProcessorDrawings.Layout layout = ProcessorDrawings.layout(pen, size[0], size[1], Processor.program());
            List<Box> boxes = new ArrayList<>(layout.units().values());
            boxes.addAll(layout.cells());
            for (Processor.Choice choice : Processor.choices()) {
                for (Processor.Step step : choice.steps()) {
                    for (Processor.Arrow arrow : step.arrows()) {
                        double[] path = ProcessorDrawings.path(layout, arrow, step.address());
                        assertThat(path).as(arrow.toString()).isNotNull();
                        for (int i = 0; i + 3 < path.length; i += 2) {
                            for (Box box : boxes) {
                                assertThat(crosses(path[i], path[i + 1], path[i + 2], path[i + 3], box))
                                        .as(arrow + " at " + step.stage() + " " + step.at() + " crosses " + box).isFalse();
                            }
                        }
                    }
                }
            }
        }
    }

    /** Whether the segment passes through the inside of {@code box}, more than a pixel in from its edges. */
    private static boolean crosses(double x1, double y1, double x2, double y2, Box box) {
        double left = box.x() + 1;
        double right = box.right() - 1;
        double top = box.y() + 1;
        double bottom = box.bottom() - 1;
        for (int i = 0; i <= 200; i++) {
            double t = i / 200.0;
            double x = x1 + (x2 - x1) * t;
            double y = y1 + (y2 - y1) * t;
            if (x > left && x < right && y > top && y < bottom) {
                return true;
            }
        }
        return false;
    }
}
