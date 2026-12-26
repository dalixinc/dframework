package com.dframework.gravity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.offset;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.dframework.gravity.GravityPlace.Part;
import com.dframework.relativity.Pen;

/** The pictures, drawn with a pen that records what it draws, at sizes from small to large. */
class GravityDrawingsTest {

    static final class Recording implements Pen {
        final double width;
        final double height;
        final List<String> words = new ArrayList<>();
        final List<String> outside = new ArrayList<>();
        /** The middle of each star drawn, a polygon of 10 points, top to bottom as y. */
        final List<Double> stars = new ArrayList<>();
        int lines;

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
            lines++;
            inside("line", x1, y1);
            inside("line", x2, y2);
        }

        @Override
        public void polyline(double[] xs, double[] ys, double lineWidth) {
            lines++;
            for (int i = 0; i < xs.length; i++) {
                inside("polyline", xs[i], ys[i]);
            }
        }

        @Override
        public void polygon(double[] xs, double[] ys, boolean fill) {
            if (xs.length == 10) {
                stars.add(java.util.Arrays.stream(ys).average().orElseThrow());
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
        public void text(String text, double x, double y, boolean isBold) {
            words.add(text);
            inside("\"" + text + "\"", x, y - ascent());
            inside("\"" + text + "\"", x + textWidth(text, isBold), y);
        }

        @Override
        public double textWidth(String text, boolean isBold) {
            return text.length() * 6.5;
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


    private static final double[][] SIZES = {{200, 150}, {300, 200}, {400, 280}, {480, 300}, {900, 400}};

    private static List<GravityPlace> everyChoice() {
        List<GravityPlace> places = new ArrayList<>();
        for (Lift lift : Lift.values()) {
            GravityPlace place = new GravityPlace();
            place.lift(lift);
            places.add(place);
        }
        for (Body body : Body.values()) {
            GravityPlace place = new GravityPlace();
            place.choose(Part.CURVED_SPACETIME);
            place.body(body);
            places.add(place);
        }
        for (double closest : new double[] {1, 1.3, 2.5, 5, 9.9, 10}) {
            GravityPlace place = new GravityPlace();
            place.choose(Part.LIGHT_BENDING);
            place.closest(closest);
            places.add(place);
        }
        for (double height : new double[] {0, 100_000, 400_000, 20_200_000, 35_786_000, 44_000_000, 100_000_000}) {
            GravityPlace place = new GravityPlace();
            place.choose(Part.TIME_DILATION);
            place.height(height);
            places.add(place);
        }
        return places;
    }

    private static String describe(GravityPlace place) {
        return place.part() + " " + place.lift() + " " + place.body() + " " + place.closest() + " " + place.height();
    }

    @Test
    void everythingStaysInsideItsBox() {
        for (GravityPlace place : everyChoice()) {
            for (double[] size : SIZES) {
                Recording left = new Recording(size[0], size[1]);
                GravityDrawings.left(left, size[0], size[1], place);
                assertThat(left.outside).as("left, %s, %s", describe(place), size[0]).isEmpty();
                Recording right = new Recording(size[0], size[1]);
                GravityDrawings.right(right, size[0], size[1], place);
                assertThat(right.outside).as("right, %s, %s", describe(place), size[0]).isEmpty();
            }
        }
    }

    @Test
    void theLiftLooksTheSameInsideEitherWay() {
        GravityPlace place = new GravityPlace();
        Recording onEarth = new Recording(400, 280);
        GravityDrawings.right(onEarth, 400, 280, place);
        place.lift(Lift.IN_ROCKET);
        Recording inRocket = new Recording(400, 280);
        GravityDrawings.right(inRocket, 400, 280, place);
        assertThat(inRocket.words).isEqualTo(onEarth.words).contains(GravityText.INSIDE_HEADING, GravityText.LET_GO);
        assertThat(inRocket.lines).isEqualTo(onEarth.lines);

        Recording outside = new Recording(400, 280);
        GravityDrawings.left(outside, 400, 280, place);
        assertThat(outside.words).contains(GravityText.outsideHeading(Lift.IN_ROCKET));
        assertThat(String.join(" ", outside.words)).contains(GravityText.ROCKET_PUSHES);
        place.lift(Lift.ON_EARTH);
        Recording ground = new Recording(400, 280);
        GravityDrawings.left(ground, 400, 280, place);
        assertThat(ground.words).contains(GravityText.EARTH);
        assertThat(String.join(" ", ground.words)).contains(GravityText.GRAVITY_PULLS);
    }

    @Test
    void eachPartSaysWhatItShows() {
        GravityPlace place = new GravityPlace();
        place.choose(Part.CURVED_SPACETIME);
        place.body(Body.SUN);
        Recording flat = new Recording(400, 280);
        GravityDrawings.left(flat, 400, 280, place);
        assertThat(flat.words).contains(GravityText.FLAT_HEADING, GravityText.FLAT_CAPTION);
        Recording dipped = new Recording(400, 280);
        GravityDrawings.right(dipped, 400, 280, place);
        assertThat(dipped.words).contains(GravityText.curvedHeading(Body.SUN), GravityText.curvedCaption(Body.SUN));

        place.choose(Part.LIGHT_BENDING);
        Recording ray = new Recording(400, 280);
        GravityDrawings.left(ray, 400, 280, place);
        assertThat(ray.words).contains(GravityText.RAY_HEADING, GravityText.THE_SUN, GravityText.TRUE_STAR,
                GravityText.SEEN_STAR, GravityText.EARTH, GravityText.RAY_CAPTION);
        Recording bend = new Recording(400, 280);
        GravityDrawings.right(bend, 400, 280, place);
        assertThat(bend.words).contains(GravityText.BEND_HEADING, GravityText.BEND_AXIS, GravityText.CLOSEST_AXIS,
                "1.75").doesNotContain(GravityText.atTheEdge());
        place.closest(3);
        Recording further = new Recording(400, 280);
        GravityDrawings.right(further, 400, 280, place);
        assertThat(further.words).contains(GravityText.atTheEdge(), "0.58");
        place.closest(1);

        place.choose(Part.TIME_DILATION);
        Recording clocks = new Recording(400, 280);
        GravityDrawings.left(clocks, 400, 280, place);
        assertThat(clocks.words).contains(GravityText.CLOCKS_HEADING, GravityText.SURFACE_CLOCK,
                GravityText.highClock(GravityPlace.SATNAV_HEIGHT));
        Recording gain = new Recording(400, 280);
        GravityDrawings.right(gain, 400, 280, place);
        assertThat(gain.words).contains(GravityText.GAIN_HEADING, GravityText.GAIN_AXIS, GravityText.HEIGHT_AXIS,
                GravityText.SATNAV);
    }

    @Test
    void starlightPassingCloserIsDrawnBentMore() {
        for (double[] size : SIZES) {
            double last = Double.MAX_VALUE;
            for (double closest : new double[] {1, 1.5, 2.5, 5, 10}) {
                GravityPlace place = new GravityPlace();
                place.choose(Part.LIGHT_BENDING);
                place.closest(closest);
                Recording ray = new Recording(size[0], size[1]);
                GravityDrawings.left(ray, size[0], size[1], place);
                assertThat(ray.stars).as("%s at %s", closest, size[0]).hasSize(2);
                // How far the star appears from where it really is.
                double moved = ray.stars.get(0) - ray.stars.get(1);
                assertThat(moved).as("%s at %s", closest, size[0]).isPositive().isLessThan(last);
                last = moved;
            }
        }
        // At the Sun's edge, both stars are far enough apart to be named.
        GravityPlace edge = new GravityPlace();
        edge.choose(Part.LIGHT_BENDING);
        Recording ray = new Recording(400, 235);
        GravityDrawings.left(ray, 400, 235, edge);
        assertThat(ray.words).contains(GravityText.TRUE_STAR, GravityText.SEEN_STAR);
    }

    @Test
    void moreMassMakesADeeperDipAndABiggerCurve() {
        assertThat(GravityDrawings.depth(Body.MOON)).isCloseTo(GravityDrawings.SHALLOWEST, offset(1e-9));
        assertThat(GravityDrawings.depth(Body.SUN)).isCloseTo(1, offset(1e-9));
        double turned = -1;
        double deepest = -1;
        for (Body body : Body.values()) {
            double depth = GravityDrawings.depth(body);
            assertThat(depth).as(body.label()).isGreaterThan(deepest);
            deepest = depth;
            List<double[]> path = GravityDrawings.objectPath(depth);
            double[] a = path.get(path.size() - 2);
            double[] b = path.get(path.size() - 1);
            double angle = Math.abs(Math.atan2(b[1] - a[1], b[0] - a[0]));
            assertThat(angle).as("%s turns the path more", body.label()).isGreaterThan(turned);
            turned = angle;
        }
        List<double[]> straight = GravityDrawings.objectPath(0);
        assertThat(straight).allSatisfy(p -> assertThat(p[1]).isEqualTo(GravityDrawings.PATH_OFFSET));
        assertThat(straight.get(straight.size() - 1)[0]).isGreaterThan(1);
    }
}
