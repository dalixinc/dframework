package com.dframework.gravity;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.dframework.escape.EscapeText;
import com.dframework.relativity.Drawings;
import com.dframework.relativity.Pen;
import com.dframework.relativity.Pen.Ink;

/**
 * General Relativity's pictures, two for each part, drawn with Special Relativity's {@link Pen} into a box from
 * (0, 0) to (width, height). The first is on the left, the second on the right:
 * <ol>
 * <li>the lift seen from outside, standing on Earth or in a rocket; and inside it, the ball falling, the same in
 * both;</li>
 * <li>a flat grid with an object going straight; and the grid dipped around the mass, the same object curving;</li>
 * <li>starlight bending past the Sun, with where the star really is and where it appears; and a graph of the bend
 * against how close the light passes;</li>
 * <li>a clock at Earth's surface and one higher up; and a graph of the time the higher one gains in a day against
 * its height.</li>
 * </ol>
 * Each keeps inside its box at any size, and says what it shows in words.
 */
public final class GravityDrawings {

    private static final double GAP = 6;

    /** How deep the Moon's dip is drawn, as a share of the deepest, the Sun's. */
    static final double SHALLOWEST = 0.2;

    /** Where the moving object crosses the grid, in front of the mass, as a share of the grid's half-width. */
    static final double PATH_OFFSET = -0.42;

    private GravityDrawings() {
    }

    /** The part's first picture. */
    public static void left(Pen pen, double width, double height, GravityPlace place) {
        switch (place.part()) {
            case EQUIVALENCE -> outside(pen, width, height, place.lift());
            case CURVED_SPACETIME -> grid(pen, width, height, null);
            case LIGHT_BENDING -> ray(pen, width, height, place.closest());
            case TIME_DILATION -> clocks(pen, width, height, place.height());
        }
    }

    /** The part's second picture. */
    public static void right(Pen pen, double width, double height, GravityPlace place) {
        switch (place.part()) {
            case EQUIVALENCE -> inside(pen, width, height);
            case CURVED_SPACETIME -> grid(pen, width, height, place.body());
            case LIGHT_BENDING -> bendGraph(pen, width, height, place.closest());
            case TIME_DILATION -> gainGraph(pen, width, height, place.height());
        }
    }

    // ---------------------------------------------------------------- 1. the lift

    /** The lift seen from outside: on Earth's surface with gravity pulling down, or on a rocket among the stars. */
    static void outside(Pen pen, double width, double height, Lift lift) {
        double top = heading(pen, GravityText.outsideHeading(lift), width) + GAP;
        double bottom = caption(pen, GravityText.outsideCaption(lift), width, height) - GAP;
        double room = bottom - top;
        if (room < 60 || width < 80) {
            return;
        }
        double liftH = Math.min(room * 0.55, width * 0.5);
        double liftW = liftH * 0.7;
        double cx = width / 2;
        double liftTop;
        if (lift == Lift.ON_EARTH) {
            // The ground: the top of a large planet, its curve just showing.
            double groundY = bottom - Math.max(pen.lineHeight() + 8, room * 0.22);
            liftTop = groundY - liftH;
            double r = width * 2.2;
            double[][] dome = arc(cx, groundY + r, r, width, bottom);
            pen.ink(Ink.ACCENT_FILL);
            pen.polygon(dome[0], dome[1], true);
            pen.ink(Ink.ACCENT);
            pen.polyline(open(dome[0]), open(dome[1]), 1.5);
            pen.ink(Ink.TEXT);
            centred(pen, GravityText.EARTH, cx, Math.min(bottom - 2, groundY + 4 + pen.ascent() + (bottom - groundY
                    - pen.lineHeight()) / 2), width);
            arrowLabel(pen, cx + liftW / 2 + 16, liftTop + liftH * 0.2, liftTop + liftH * 0.8, GravityText.GRAVITY_PULLS,
                    width);
        } else {
            // Stars, then the lift on a rocket's engine, with its flame below.
            pen.ink(Ink.MUTED);
            for (int i = 0; i < 26; i++) {
                double x = 2 + (i * 73.13 % 1) * (width - 4);
                double y = top + 2 + ((i * 41.71 + 0.37) % 1) * (room - 4);
                pen.oval(x - 1.2, y - 1.2, 2.4, 2.4, true);
            }
            double engineH = liftH * 0.22;
            double flameH = Math.min(liftH * 0.3, room - liftH - engineH - 4);
            liftTop = top + (room - liftH - engineH - Math.max(0, flameH)) / 2;
            double engineTop = liftTop + liftH;
            pen.ink(Ink.TEXT);
            pen.polygon(new double[] {cx - liftW * 0.3, cx + liftW * 0.3, cx + liftW * 0.42, cx - liftW * 0.42},
                    new double[] {engineTop, engineTop, engineTop + engineH, engineTop + engineH}, true);
            if (flameH > 4) {
                pen.ink(Ink.ACCENT);
                pen.polygon(new double[] {cx - liftW * 0.34, cx + liftW * 0.34, cx},
                        new double[] {engineTop + engineH, engineTop + engineH, engineTop + engineH + flameH}, true);
            }
            arrowLabel(pen, cx + liftW / 2 + 16, liftTop + liftH * 0.8, liftTop + liftH * 0.2,
                    GravityText.ROCKET_PUSHES, width);
        }
        // The lift itself, closed, with a small figure inside.
        pen.ink(Ink.TEXT);
        pen.polygon(new double[] {cx - liftW / 2, cx + liftW / 2, cx + liftW / 2, cx - liftW / 2},
                new double[] {liftTop, liftTop, liftTop + liftH, liftTop + liftH}, false);
        figure(pen, cx - liftW * 0.15, liftTop + liftH, liftH * 0.6);
        pen.ink(Ink.MUTED);
        centred(pen, GravityText.LIFT, cx, liftTop + pen.ascent() + 3, width);
    }

    /** Inside the lift: the person, and the ball every tenth of a second from their hand to the floor. */
    static void inside(Pen pen, double width, double height) {
        double top = heading(pen, GravityText.INSIDE_HEADING, width) + GAP;
        double bottom = caption(pen, GravityText.INSIDE_CAPTION, width, height) - GAP;
        double room = bottom - top;
        if (room < 60 || width < 80) {
            return;
        }
        double liftH = room;
        double liftW = Math.min(width, liftH * 1.3);
        double left = (width - liftW) / 2;
        double floor = top + liftH;
        pen.ink(Ink.TEXT);
        pen.polygon(new double[] {left, left + liftW, left + liftW, left},
                new double[] {top, top, floor, floor}, false);
        pen.line(left, floor, left + liftW, floor, 2.5, false);

        // The lift is 2.5 metres tall inside; the person and the hand they let go from are to that scale.
        double metre = liftH / 2.5;
        double personX = left + liftW * 0.3;
        double person = Math.min(1.75 * metre, liftH - 4);
        figure(pen, personX, floor, person);
        double handY = floor - Spacetime.DROP_HEIGHT * metre;
        double ballX = personX + person * 0.32;
        double ball = Math.max(4, Math.min(12, metre * 0.12));
        pen.ink(Ink.TEXT);
        pen.line(personX, handY, ballX - ball / 2, handY, 2, false);
        int marks = (int) Math.floor(Spacetime.dropTime() * 10);
        for (int i = 0; i <= marks + 1; i++) {
            double t = Math.min(i / 10.0, Spacetime.dropTime());
            double y = floor - Spacetime.ballHeight(t) * metre - ball / 2;
            boolean last = i == marks + 1;
            pen.ink(last ? Ink.ACCENT : Ink.MUTED);
            pen.oval(ballX - ball / 2, y - ball / 2, ball, ball, last);
        }
        pen.ink(Ink.MUTED);
        double labelX = ballX + ball;
        if (labelX + pen.textWidth(GravityText.LET_GO, false) < left + liftW - 2) {
            pen.text(GravityText.LET_GO, labelX + 4, handY + pen.ascent() / 2 - 1, false);
            String floorWords = GravityText.FLOOR + ", " + String.format(Locale.UK, "%.2f",
                    Spacetime.dropTime()) + " seconds";
            if (labelX + 4 + pen.textWidth(floorWords, false) < left + liftW - 2) {
                pen.text(floorWords, labelX + 4, floor - 6, false);
            }
        }
    }

    /** A stick figure standing on {@code floor}, {@code tall} high, centred on {@code x}. */
    private static void figure(Pen pen, double x, double floor, double tall) {
        double head = tall * 0.14;
        pen.ink(Ink.TEXT);
        pen.oval(x - head / 2, floor - tall, head, head, false);
        double neck = floor - tall + head;
        double hip = floor - tall * 0.48;
        pen.line(x, neck, x, hip, 2, false);
        pen.line(x, hip, x - tall * 0.12, floor, 2, false);
        pen.line(x, hip, x + tall * 0.12, floor, 2, false);
        pen.line(x, neck + tall * 0.1, x - tall * 0.14, neck + tall * 0.32, 2, false);
    }

    /** An arrow from {@code fromY} to {@code toY} at {@code x}, with words beside it if they fit. */
    private static void arrowLabel(Pen pen, double x, double fromY, double toY, String words, double width) {
        pen.ink(Ink.ACCENT);
        pen.line(x, fromY, x, toY, 2.5, false);
        double dir = Math.signum(toY - fromY);
        pen.polygon(new double[] {x - 6, x + 6, x}, new double[] {toY - dir * 9, toY - dir * 9, toY + dir * 2}, true);
        pen.ink(Ink.TEXT);
        List<String> lines = Drawings.wrap(pen, words, Math.max(10, width - x - 10));
        double y = (fromY + toY) / 2 - (lines.size() - 1) * pen.lineHeight() / 2 + pen.ascent() / 2;
        if (width - x - 10 >= pen.textWidth("Gravity", false)) {
            for (int i = 0; i < lines.size(); i++) {
                pen.text(lines.get(i), x + 10, y + i * pen.lineHeight(), false);
            }
        }
    }

    // ---------------------------------------------------------------- 2. curved spacetime

    /** How deep a body's dip is drawn, from {@link #SHALLOWEST} for the Moon to 1 for the Sun, by its mass. */
    public static double depth(Body body) {
        double low = Math.log10(Body.MOON.mass());
        double high = Math.log10(Body.SUN.mass());
        return SHALLOWEST + (1 - SHALLOWEST) * (Math.log10(body.mass()) - low) / (high - low);
    }

    /** How far the grid dips at ({@code x}, {@code z}), each from −1 to 1, for a dip {@code depth} deep at its centre. */
    static double dip(double x, double z, double depth) {
        double s = 0.2;
        double edge = 1 / Math.sqrt(2 + s * s);
        double here = 1 / Math.sqrt(x * x + z * z + s * s);
        return depth * Math.max(0, here - edge) / (1 / s - edge);
    }

    /**
     * The moving object's path across the grid, from the left edge, as (x, z) points: straight with no mass, and
     * pulled towards the centre more, the deeper the dip.
     */
    public static List<double[]> objectPath(double depth) {
        List<double[]> points = new ArrayList<>();
        double x = -1;
        double z = PATH_OFFSET;
        double vx = 1;
        double vz = 0;
        double pull = 0.17 * depth;
        double dt = 0.002;
        points.add(new double[] {x, z});
        for (int i = 0; i < 4000 && Math.abs(x) <= 1 && Math.abs(z) <= 1; i++) {
            double r2 = x * x + z * z + 0.02;
            double r3 = r2 * Math.sqrt(r2);
            vx -= pull * x / r3 * dt;
            vz -= pull * z / r3 * dt;
            x += vx * dt;
            z += vz * dt;
            if (i % 10 == 9) {
                points.add(new double[] {x, z});
            }
        }
        return points;
    }

    /**
     * A grid seen from above at an angle: flat, with the object going straight, when {@code body} is null; dipped
     * around the body, with the object's path curving round it, otherwise.
     */
    static void grid(Pen pen, double width, double height, Body body) {
        String headingWords = body == null ? GravityText.FLAT_HEADING : GravityText.curvedHeading(body);
        String captionWords = body == null ? GravityText.FLAT_CAPTION : GravityText.curvedCaption(body);
        double top = heading(pen, headingWords, width) + GAP;
        double bottom = caption(pen, captionWords, width, height) - GAP;
        double room = bottom - top;
        if (room < 60 || width < 80) {
            return;
        }
        double depth = body == null ? 0 : depth(body);
        Sheet sheet = new Sheet(width, top, room);

        int lines = 10;
        int samples = 40;
        pen.ink(Ink.MUTED);
        for (int i = 0; i <= lines; i++) {
            double fixed = -1 + 2.0 * i / lines;
            double[] ax = new double[samples + 1];
            double[] ay = new double[samples + 1];
            double[] bx = new double[samples + 1];
            double[] by = new double[samples + 1];
            for (int j = 0; j <= samples; j++) {
                double run = -1 + 2.0 * j / samples;
                ax[j] = sheet.x(run, fixed);
                ay[j] = sheet.y(run, fixed, dip(run, fixed, depth));
                bx[j] = sheet.x(fixed, run);
                by[j] = sheet.y(fixed, run, dip(fixed, run, depth));
            }
            pen.polyline(ax, ay, 1);
            pen.polyline(bx, by, 1);
        }
        if (body != null) {
            double size = 8 + 18 * depth;
            double mx = sheet.x(0, 0);
            double my = sheet.y(0, 0, depth);
            pen.ink(Ink.ACCENT_FILL);
            pen.oval(mx - size / 2, my - size, size, size, true);
            pen.ink(Ink.ACCENT);
            pen.oval(mx - size / 2, my - size, size, size, false);
        }
        List<double[]> path = objectPath(depth);
        double[] px = new double[path.size()];
        double[] py = new double[path.size()];
        for (int i = 0; i < path.size(); i++) {
            double[] p = path.get(i);
            double cx = Math.max(-1, Math.min(1, p[0]));
            double cz = Math.max(-1, Math.min(1, p[1]));
            px[i] = sheet.x(cx, cz);
            py[i] = sheet.y(cx, cz, dip(cx, cz, depth));
        }
        pen.ink(Ink.ACCENT);
        pen.polyline(px, py, 2.5);
        int n = px.length;
        if (n >= 2) {
            arrow(pen, px[n - 1], py[n - 1], px[n - 1] - px[n - 2], py[n - 1] - py[n - 2]);
            pen.ink(Ink.TEXT);
            pen.oval(px[0] - 4, py[0] - 4, 8, 8, true);
        }
    }

    /** The grid's corners and the way down, on screen: x from −1 to 1 across, z from −1 at the front to 1 at the back. */
    private record Sheet(double width, double top, double room) {

        double x(double gx, double gz) {
            return width / 2 + gx * width * 0.42 + gz * width * 0.06;
        }

        double y(double gx, double gz, double down) {
            double flat = top + room * 0.36 - gz * room * 0.3;
            return flat + down * room * 0.6;
        }
    }

    // ---------------------------------------------------------------- 3. light bending

    /**
     * The Sun, the starlight passing {@code closest} Sun radii from its centre and bending towards it, Earth, and the
     * star where it really is and where it appears. The bend is drawn far larger than it is.
     */
    static void ray(Pen pen, double width, double height, double closest) {
        double top = heading(pen, GravityText.RAY_HEADING, width) + GAP;
        double bottom = caption(pen, GravityText.RAY_CAPTION, width, height) - GAP;
        double room = bottom - top;
        double line = pen.lineHeight();
        if (room < 80 || width < 120) {
            return;
        }
        // The light passes at the same height whatever the distance, with room above for where the star appears
        // and below for its ends, which bend down most when it passes closest. The Sun is below it, as far as
        // chosen, and small enough that 10 of its radii, and its name under it, still fit.
        double passY = top + 2 * line + 0.3 * (room - 2 * line);
        double sunR = Math.max(3, Math.min(width * 0.08, (bottom - line - 2 - passY) / (GravityPlace.FURTHEST + 1)));
        double sunX = width * 0.5;
        double sunY = passY + closest * sunR;
        double starX = 8;
        double earthX = width - 10;

        // The path: a hyperbola, closest to the Sun at its middle, turning by the bend, much exaggerated.
        double room2 = passY - top - 2 * line;
        // Room above for where the star appears, and below for where it is and for Earth, each with its words.
        double below = bottom - 2 * line - 8 - passY;
        // The most that fits, at the Sun's edge, then less in proportion further out, as the real bend is.
        double slope = Math.max(0, Math.min(0.22, Math.min(room2, below) / Math.max(earthX - sunX, sunX - starX)))
                / closest;
        double c = sunR * 1.2;
        int n = 80;
        double[] xs = new double[n + 1];
        double[] ys = new double[n + 1];
        for (int i = 0; i <= n; i++) {
            double x = starX + (earthX - starX) * i / n;
            xs[i] = x;
            ys[i] = passY + slope * (Math.sqrt((x - sunX) * (x - sunX) + c * c) - c);
        }
        double starY = ys[0];
        double earthY = ys[n];
        // Seen from Earth, the light seems to come straight along the way it arrives.
        double arriving = (ys[n] - ys[n - 1]) / (xs[n] - xs[n - 1]);
        double seenY = earthY - arriving * (earthX - starX);

        pen.ink(Ink.ACCENT_FILL);
        pen.oval(sunX - sunR, sunY - sunR, 2 * sunR, 2 * sunR, true);
        pen.ink(Ink.ACCENT);
        pen.oval(sunX - sunR, sunY - sunR, 2 * sunR, 2 * sunR, false);
        pen.ink(Ink.TEXT);
        centred(pen, GravityText.THE_SUN, sunX, Math.min(bottom, sunY + sunR + pen.ascent() + 2), width);

        pen.ink(Ink.MUTED);
        pen.line(earthX, earthY, starX, seenY, 1.5, true);
        pen.ink(Ink.ACCENT);
        pen.polyline(xs, ys, 2.5);
        arrow(pen, xs[n], ys[n], xs[n] - xs[n - 1], ys[n] - ys[n - 1]);

        // The star where it is, and where it appears, each with its words; and Earth.
        star(pen, starX, starY, Ink.TEXT, true);
        star(pen, starX, seenY, Ink.MUTED, false);
        pen.ink(Ink.TEXT);
        double gap = Math.abs(starY - seenY);
        if (gap >= line) {
            pen.text(fit(pen, GravityText.TRUE_STAR, width - starX - 10), starX + 8, starY + pen.ascent() + 4, false);
            pen.ink(Ink.MUTED);
            pen.text(fit(pen, GravityText.SEEN_STAR, width - starX - 10), starX + 8, seenY - 6, false);
        }
        pen.ink(Ink.TEXT);
        pen.oval(earthX - 5, earthY - 5, 10, 10, true);
        String earth = GravityText.EARTH;
        pen.text(earth, earthX - pen.textWidth(earth, false), earthY + pen.ascent() + 7, false);
    }

    private static String fit(Pen pen, String words, double width) {
        return pen.textWidth(words, false) <= width ? words : "";
    }

    private static void star(Pen pen, double x, double y, Ink ink, boolean fill) {
        pen.ink(ink);
        double r = 5;
        double[] xs = new double[10];
        double[] ys = new double[10];
        for (int i = 0; i < 10; i++) {
            double a = Math.PI / 2 + i * Math.PI / 5;
            double rr = i % 2 == 0 ? r : r * 0.45;
            xs[i] = x + rr * Math.cos(a);
            ys[i] = y - rr * Math.sin(a);
        }
        pen.polygon(xs, ys, fill);
    }

    /** The bend in seconds of arc against how close the light passes, from the Sun's edge out to 10 Sun radii. */
    static void bendGraph(Pen pen, double width, double height, double closest) {
        double top = heading(pen, GravityText.BEND_HEADING, width) + GAP;
        double yMax = 2;
        double yStep = 0.5;
        Axes axes = axes(pen, width, height, top, GravityText.BEND_AXIS, GravityText.CLOSEST_AXIS, 0, yMax, yStep,
                0, GravityPlace.FURTHEST, 1, true);
        if (axes == null) {
            return;
        }
        int n = 180;
        double[] xs = new double[n + 1];
        double[] ys = new double[n + 1];
        for (int i = 0; i <= n; i++) {
            double b = GravityPlace.CLOSEST + (GravityPlace.FURTHEST - GravityPlace.CLOSEST) * i / n;
            xs[i] = axes.x(b);
            ys[i] = axes.y(Spacetime.sunBendArcseconds(b));
        }
        pen.ink(Ink.ACCENT);
        pen.polyline(xs, ys, 2.5);
        String edge = GravityText.atTheEdge();
        pen.ink(Ink.MUTED);
        double ex = xs[0] + 8;
        // Only when the mark is away from the edge: near it, the mark's own number says the same.
        if (closest >= 2 && ex + pen.textWidth(edge, false) <= axes.right()) {
            pen.text(edge, ex, ys[0] + pen.ascent() / 2, false);
        }
        double x = axes.x(closest);
        double y = axes.y(Spacetime.sunBendArcseconds(closest));
        pen.ink(Ink.TEXT);
        pen.oval(x - 4.5, y - 4.5, 9, 9, true);
        mark(pen, String.format(Locale.UK, "%.2f", Spacetime.sunBendArcseconds(closest)), x, y, axes);
    }

    // ---------------------------------------------------------------- 4. clocks and gravity

    /** Earth, a clock at its surface and a clock {@code height} metres up, each saying whether it's slower or faster. */
    static void clocks(Pen pen, double width, double height, double metres) {
        double top = heading(pen, GravityText.CLOCKS_HEADING, width) + GAP;
        double bottom = caption(pen, GravityText.clocksCaption(metres), width, height) - GAP;
        double room = bottom - top;
        double line = pen.lineHeight();
        if (room < 80 || width < 100) {
            return;
        }
        double clock = Math.max(10, Math.min(28, room * 0.14));
        double groundY = bottom - Math.max(line + 6, room * 0.16);
        double cx = width * 0.3;
        double r = width * 2.2;
        double[][] dome = arc(width / 2, groundY + r, r, width, bottom);
        pen.ink(Ink.ACCENT_FILL);
        pen.polygon(dome[0], dome[1], true);
        pen.ink(Ink.ACCENT);
        pen.polyline(open(dome[0]), open(dome[1]), 1.5);
        pen.ink(Ink.TEXT);
        centred(pen, GravityText.EARTH, width / 2, Math.min(bottom - 2, groundY + (bottom - groundY) / 2
                + pen.ascent() / 2 + 2), width);

        // Heights on a square-root scale, so low and high clocks both have room: 0 at the ground, the most at the top.
        double most = Math.max(40_000_000, metres);
        double highest = groundY - clock - (top + clock + line);
        double up = metres <= 0 ? 0 : highest * Math.sqrt(metres / most);
        double lowY = groundY - clock;
        double highY = lowY - Math.max(up, metres > 0 ? 2 * clock + 4 : 0);
        if (metres > 0) {
            pen.ink(Ink.MUTED);
            pen.line(cx, lowY - clock, cx, highY + clock, 1.5, true);
            face(pen, cx, highY, clock);
            label(pen, GravityText.highClock(metres), cx + clock + 8, highY, width);
        }
        face(pen, cx, lowY, clock);
        label(pen, metres > 0 ? GravityText.SURFACE_CLOCK : GravityText.AT_SURFACE, cx + clock + 8, lowY, width);
    }

    /** A clock face, {@code r} in radius, at ten past ten. */
    private static void face(Pen pen, double x, double y, double r) {
        pen.ink(Ink.ACCENT_FILL);
        pen.oval(x - r, y - r, 2 * r, 2 * r, true);
        pen.ink(Ink.TEXT);
        pen.oval(x - r, y - r, 2 * r, 2 * r, false);
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6;
            pen.line(x + Math.sin(a) * r * 0.82, y - Math.cos(a) * r * 0.82, x + Math.sin(a) * r * 0.95,
                    y - Math.cos(a) * r * 0.95, 1, false);
        }
        double hour = (10 + 10 / 60.0) * Math.PI / 6;
        double minute = 10 * Math.PI / 30;
        pen.line(x, y, x + Math.sin(hour) * r * 0.5, y - Math.cos(hour) * r * 0.5, 2, false);
        pen.line(x, y, x + Math.sin(minute) * r * 0.78, y - Math.cos(minute) * r * 0.78, 1.5, false);
    }

    private static void label(Pen pen, String words, double x, double y, double width) {
        pen.ink(Ink.TEXT);
        List<String> lines = Drawings.wrap(pen, words, Math.max(10, width - x));
        double start = y - (lines.size() - 1) * pen.lineHeight() / 2 + pen.ascent() / 2 - 1;
        for (int i = 0; i < lines.size(); i++) {
            if (pen.textWidth(lines.get(i), false) <= width - x) {
                pen.text(lines.get(i), x, start + i * pen.lineHeight(), false);
            }
        }
    }

    /** The highest height {@link #gainGraph} shows for a clock {@code metres} up, in kilometres. */
    static double gainGraphKilometres(double metres) {
        double km = Math.max(40_000, metres / 1000 * 1.1);
        double step = EscapeText.step(km);
        return Math.min(GravityPlace.MAX_HEIGHT / 1000, Math.ceil(km / step) * step);
    }

    /** Microseconds a day the higher clock gains against its height, with satellite navigation's height marked. */
    static void gainGraph(Pen pen, double width, double height, double metres) {
        double top = heading(pen, GravityText.GAIN_HEADING, width) + GAP;
        double xMax = gainGraphKilometres(metres);
        double xStep = EscapeText.step(xMax / 1.0);
        double most = Spacetime.microsecondsADay(xMax * 1000) * 1.1;
        double yStep = EscapeText.step(most);
        double yMax = Math.ceil(most / yStep) * yStep;
        Axes axes = axes(pen, width, height, top, GravityText.GAIN_AXIS, GravityText.HEIGHT_AXIS, 0, yMax, yStep, 0,
                xMax, xStep, false);
        if (axes == null) {
            return;
        }
        double satnav = GravityPlace.SATNAV_HEIGHT / 1000;
        double sx = axes.x(satnav);
        pen.ink(Ink.MUTED);
        pen.line(sx, axes.top(), sx, axes.bottom(), 1.5, true);
        String words = GravityText.SATNAV;
        double w = pen.textWidth(words, false);
        if (w + 6 <= axes.right() - axes.left()) {
            pen.text(words, Math.min(sx + 4, axes.right() - w), axes.top() + pen.ascent(), false);
        }
        int n = 180;
        double[] xs = new double[n + 1];
        double[] ys = new double[n + 1];
        for (int i = 0; i <= n; i++) {
            double km = xMax * i / n;
            xs[i] = axes.x(km);
            ys[i] = axes.y(Spacetime.microsecondsADay(km * 1000));
        }
        pen.ink(Ink.ACCENT);
        pen.polyline(xs, ys, 2.5);
        double x = axes.x(metres / 1000);
        double y = axes.y(Spacetime.microsecondsADay(metres));
        pen.ink(Ink.TEXT);
        pen.oval(x - 4.5, y - 4.5, 9, 9, true);
        mark(pen, GravityText.microsecondsNumber(Spacetime.microsecondsADay(metres)), x, y, axes);
    }

    // ---------------------------------------------------------------- shared pieces

    /** Where a graph's plot is, once its axes are drawn, and how to place a value on it. */
    record Axes(double left, double top, double right, double bottom, double xFrom, double xTo, double yTo) {

        double x(double value) {
            return left + (right - left) * (value - xFrom) / (xTo - xFrom);
        }

        double y(double value) {
            return bottom - (bottom - top) * value / yTo;
        }
    }

    /**
     * A graph's grid, ticks and two axis titles, the y title above the plot and the x title under its ticks; null if
     * there isn't room. With {@code fromOne}, the x axis's ticks start at 1, for distances in Sun radii.
     */
    private static Axes axes(Pen pen, double width, double height, double top, String yTitle, String xTitle,
            double yFrom, double yMax, double yStep, double xFrom, double xMax, double xStep, boolean fromOne) {
        double line = pen.lineHeight();
        double widest = 0;
        for (double v = yFrom; v <= yMax + yStep / 2; v += yStep) {
            widest = Math.max(widest, pen.textWidth(EscapeText.tick(v), false));
        }
        double left = widest + GAP;
        double right = width - pen.textWidth(EscapeText.tick(xMax), false) / 2 - 2;
        double titleY = top + pen.ascent();
        double plotTop = titleY + line * 0.6;
        double plotBottom = height - 2 * line - 2;
        if (plotBottom - plotTop < 30 || right - left < 60) {
            return null;
        }
        double from = fromOne ? GravityPlace.CLOSEST : xFrom;
        Axes axes = new Axes(left, plotTop, right, plotBottom, from, xMax, yMax);
        pen.ink(Ink.MUTED);
        pen.text(fitOr(pen, yTitle, width), 0, titleY, false);
        for (double v = yFrom; v <= yMax + yStep / 2; v += yStep) {
            double y = axes.y(v);
            pen.ink(Ink.GRID);
            pen.line(left, y, right, y, 1, false);
            pen.ink(Ink.MUTED);
            String label = EscapeText.tick(v);
            pen.text(label, left - GAP - pen.textWidth(label, false), y + pen.ascent() / 2 - 1, false);
        }
        double start = fromOne ? GravityPlace.CLOSEST : xFrom;
        for (double v = start; v <= xMax + 1e-9; v += xStep) {
            double x = axes.x(v);
            pen.ink(Ink.GRID);
            pen.line(x, plotTop, x, plotBottom, 1, false);
            pen.ink(Ink.MUTED);
            centred(pen, EscapeText.tick(v), x, plotBottom + pen.ascent() + 2, width);
        }
        pen.ink(Ink.MUTED);
        centred(pen, fitOr(pen, xTitle, width), left + (right - left) / 2, plotBottom + line + pen.ascent() + 2,
                width);
        return axes;
    }

    private static String fitOr(Pen pen, String words, double width) {
        if (pen.textWidth(words, false) <= width) {
            return words;
        }
        int comma = words.indexOf(',');
        return comma > 0 && pen.textWidth(words.substring(0, comma), false) <= width ? words.substring(0, comma) : "";
    }

    /** The value at the point chosen, in bold, above and to the right of it, kept inside the plot. */
    private static void mark(Pen pen, String value, double x, double y, Axes axes) {
        double w = pen.textWidth(value, true);
        double tx = x + 8 + w <= axes.right() ? x + 8 : x - 8 - w;
        double ty = Math.max(axes.top() + pen.ascent(), y - 8);
        pen.ink(Ink.TEXT);
        pen.text(value, Math.max(axes.left() + 2, tx), ty, true);
    }

    /** The top of a circle of radius {@code r} centred at ({@code cx}, {@code cy}), across the box and down to {@code bottom}. */
    private static double[][] arc(double cx, double cy, double r, double width, double bottom) {
        int n = 48;
        List<double[]> points = new ArrayList<>();
        for (int i = 0; i <= n; i++) {
            double x = width * i / n;
            double dx = x - cx;
            double y = cy - Math.sqrt(Math.max(0, r * r - dx * dx));
            points.add(new double[] {x, Math.min(bottom, y)});
        }
        points.add(new double[] {width, bottom});
        points.add(new double[] {0, bottom});
        double[] xs = new double[points.size()];
        double[] ys = new double[points.size()];
        for (int i = 0; i < points.size(); i++) {
            xs[i] = points.get(i)[0];
            ys[i] = points.get(i)[1];
        }
        return new double[][] {xs, ys};
    }

    /** The arc's curve alone, without the two corners that close it. */
    private static double[] open(double[] closed) {
        double[] out = new double[closed.length - 2];
        System.arraycopy(closed, 0, out, 0, out.length);
        return out;
    }

    private static void arrow(Pen pen, double x, double y, double dx, double dy) {
        double length = Math.hypot(dx, dy);
        if (length == 0) {
            return;
        }
        double ux = dx / length;
        double uy = dy / length;
        double size = 9;
        pen.polygon(new double[] {x, x - ux * size - uy * size * 0.5, x - ux * size + uy * size * 0.5},
                new double[] {y, y - uy * size + ux * size * 0.5, y - uy * size - ux * size * 0.5}, true);
    }

    private static double heading(Pen pen, String heading, double width) {
        pen.ink(Ink.TEXT);
        List<String> lines = Drawings.wrap(pen, heading, width);
        for (int i = 0; i < lines.size(); i++) {
            pen.text(lines.get(i), 0, i * pen.lineHeight() + pen.ascent(), true);
        }
        return lines.size() * pen.lineHeight();
    }

    private static double caption(Pen pen, String words, double width, double height) {
        List<String> lines = Drawings.wrap(pen, words, width);
        double start = height - lines.size() * pen.lineHeight();
        pen.ink(Ink.TEXT);
        for (int i = 0; i < lines.size(); i++) {
            pen.text(lines.get(i), 0, start + i * pen.lineHeight() + pen.ascent(), false);
        }
        return start;
    }

    private static void centred(Pen pen, String text, double centre, double baseline, double to) {
        double w = pen.textWidth(text, false);
        pen.text(text, Math.max(0, Math.min(centre - w / 2, to - w)), baseline, false);
    }
}
