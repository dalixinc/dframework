package com.dframework.spring;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import com.dframework.relativity.Pen;
import org.junit.jupiter.api.Test;

/** The picture, drawn with a pen that records what it draws, for every part and step at several sizes. */
class SpringDrawingsTest {

    /** Records the words and checks every mark stays inside the box. Text is 6.5 wide a letter, 7 in bold. */
    static final class Recording implements Pen {
        final double width;
        final double height;
        final List<String> words = new ArrayList<>();
        final List<String> outside = new ArrayList<>();
        int dots;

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
            for (int i = 0; i < xs.length; i++) {
                inside("polygon", xs[i], ys[i]);
            }
        }

        @Override
        public void oval(double x, double y, double w, double h, boolean fill) {
            dots++;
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
    void everyStepKeepsInsideItsBox() {
        for (SpringTour.Part part : SpringTour.parts()) {
            for (SpringTour.Step step : part.steps()) {
                for (double[] size : new double[][] {{240, 140}, {420, 200}, {700, 260}, {1200, 480}}) {
                    Recording pen = new Recording(size[0], size[1]);
                    SpringDrawings.picture(pen, size[0], size[1], part, step);
                    assertThat(pen.outside).as(part.id() + ", " + step.title() + " at " + size[0] + " × " + size[1])
                            .isEmpty();
                }
            }
        }
    }

    @Test
    void atTheScreensSizeNothingIsCutShort() {
        for (SpringTour.Part part : SpringTour.parts()) {
            for (SpringTour.Step step : part.steps()) {
                Recording pen = new Recording(700, 250);
                int cuts = SpringDrawings.picture(pen, 700, 250, part, step);
                assertThat(cuts).as(part.id() + ", " + step.title()).isZero();
                for (SpringTour.Box box : part.boxes()) {
                    assertThat(String.join(" ", pen.words).replace("- ", "-")).contains(box.name().split(" ")[0]);
                }
            }
        }
    }

    @Test
    void aMoveDrawsTheDotAndSaysWhatItCarries() {
        SpringTour.Part spring = SpringTour.part("spring");
        Recording pen = new Recording(700, 260);
        SpringDrawings.picture(pen, 700, 260, spring, spring.step(3));
        assertThat(pen.dots).isEqualTo(2);
        assertThat(pen.words).contains("Moving now: GET /orders/42");

        Recording still = new Recording(700, 260);
        SpringDrawings.picture(still, 700, 260, spring, spring.step(1));
        assertThat(still.dots).isZero();
    }

    @Test
    void breaksALongNameAfterItsHyphen() {
        Recording pen = new Recording(100, 100);
        int[] cuts = {0};
        assertThat(SpringDrawings.wrap(pen, "Auto-configuration", 100, true, cuts))
                .containsExactly("Auto-", "configuration");
        assertThat(cuts[0]).isZero();
        assertThat(SpringDrawings.wrap(pen, "Unbreakablewordthatisfartoolong", 70, true, cuts)).singleElement()
                .satisfies(w -> assertThat(w).endsWith("…"));
        assertThat(cuts[0]).isEqualTo(1);
    }
}
