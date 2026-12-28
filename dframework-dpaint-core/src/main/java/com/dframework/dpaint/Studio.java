package com.dframework.dpaint;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Collections;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.function.Consumer;

/**
 * The picture that's open, and everything that's done to it. The screen passes on where the pointer is, in the picture's
 * own pixels: {@link #press}, {@link #drag}, then {@link #release} or {@link #cancel}. Each answers with the area to show
 * again, so a line or shape is seen as it's drawn. Drawing goes on one layer, in one frame. Use it from one thread.
 */
public final class Studio {

    /** What a new picture's size is, until another is chosen. */
    public static final int USUAL_WIDTH = 800;
    /** What a new picture's size is, until another is chosen. */
    public static final int USUAL_HEIGHT = 600;
    /** A new picture's colour, and what rubbing it out leaves. */
    public static final int PAPER = 0xFFFFFF;
    /** The most pixels kept for undo. The last change can always be undone. */
    private static final long MOST_KEPT = 60_000_000;
    /** Far enough outside any picture. */
    private static final double FAR = 30_000;

    /** What's being worked on. */
    private record State(Picture picture, int layer, int frame) {
    }

    /** What part of one layer, in one frame, was before. */
    private record Part(int[] pixels, Tiles before) {
    }

    /** A change that can be undone: either to parts of one layer, or to what the picture is made of. */
    private static final class Change {
        private final int layer;
        private final int frame;
        private final List<Part> parts;
        private State whole;
        /** What makes the next change part of this one, or null if nothing does. */
        private final Object like;
        private final long size;

        Change(int layer, int frame, List<Part> parts) {
            this.layer = layer;
            this.frame = frame;
            this.parts = parts;
            this.like = null;
            this.size = parts.stream().mapToLong(part -> part.before().size()).sum();
        }

        Change(State whole, Object like, long size) {
            this.layer = whole.layer();
            this.frame = whole.frame();
            this.parts = null;
            this.whole = whole;
            this.like = like;
            this.size = size;
        }
    }

    /** A part of the picture that has been picked up, or some words, still on the move. */
    private static final class Floating {
        private BufferedImage drawn;
        /** Where it was picked up from, or nowhere if it's words. */
        private final Area hole;
        /** Which of those pixels were picked up, or null for all of them. */
        private final Mask holeMask;
        private final Tiles before;
        /** What the last change to it began from, for undo: the same as before for the first, or null if it was pasted. */
        private Tiles step;
        private int x;
        private int y;
        private Change change;

        Floating(BufferedImage drawn, Area hole, Mask holeMask, Tiles before, int x, int y) {
            this.drawn = drawn;
            this.hole = hole;
            this.holeMask = holeMask;
            this.before = before;
            this.step = before;
            this.x = x;
            this.y = y;
        }

        Area area() {
            return new Area(x, y, drawn.getWidth(), drawn.getHeight());
        }
    }

    /** A way to change pixels, in an area. */
    @FunctionalInterface
    private interface Look {
        void on(int[] pixels, Area area);
    }

    /** The part on the move as it was before a shadow was tried on it. */
    private record Shading(BufferedImage plain, Mask mask, int x, int y, boolean picked, Tiles step, Change change) {
    }

    private Picture picture;
    private int layer;
    private int frame;
    /** The pixels of the layer that's being drawn on. */
    private int[] pixels;
    /** What's seen: all the layers together. If there's only one, and it's plain, it's that. */
    private BufferedImage image;
    private boolean mixed;

    private final Deque<Change> undo = new ArrayDeque<>();
    private final Deque<Change> redo = new ArrayDeque<>();
    /** The last change when it was saved, or null if that was before any. */
    private Change savedAt;
    /** Whether what was saved can still be reached by undo or redo. */
    private boolean savedKept = true;

    /** What's being drawn with, or null when nothing is. */
    private Brush brush;
    private Ink ink;
    private Tiles drawing;
    private double startX;
    private double startY;
    private double lastX;
    private double lastY;
    private Area shape = Area.NONE;
    /** How far the spray has gone since its last burst. */
    private double sprayed;
    private final Random random = new Random();

    /** What's marked, some of which can be outside the picture once it's been moved. */
    private Area marked = Area.NONE;
    /** Which pixels of that rectangle are marked, or null for all of them. */
    private Mask mask;
    /** The lasso's line so far, as x, y, x, y, or null. */
    private double[] lasso;
    private int lassoed;
    private boolean selecting;
    private Floating floating;
    /** Whether the marked part is being dragged, and where it was before that. */
    private boolean moving;
    /** Whether the pointer has moved since it went down on the marked part. */
    private boolean dragged;
    private int fromX;
    private int fromY;

    /** What's being tried on the layer, or null for no change. */
    private Look look;
    private Tiles unfiltered;
    /** Whether that's a shadow, rather than filters. */
    private boolean shadowing;
    /** A shadow that's being tried on the selected part, or null. */
    private Shading shading;

    /** A blank picture of the usual size. */
    public Studio() {
        show(new State(Picture.of(blank(USUAL_WIDTH, USUAL_HEIGHT)), 0, 0));
    }

    private static BufferedImage blank(int width, int height) {
        BufferedImage blank = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Arrays.fill(Picture.pixels(blank), 0xFF000000 | PAPER);
        return blank;
    }

    private Area show(State now) {
        picture = now.picture();
        layer = Math.min(now.layer(), picture.layers().size() - 1);
        frame = Math.min(now.frame(), picture.frames() - 1);
        pixels = Picture.pixels(drawnOn());
        unmark();
        brush = null;
        drawing = null;
        unfiltered = null;
        boolean was = mixed;
        mixed = picture.layers().size() > 1 || !picture.layers().getFirst().isPlain();
        if (!mixed) {
            image = drawnOn();
        } else {
            if (!was || image.getWidth() != width() || image.getHeight() != height()) {
                image = new BufferedImage(width(), height(), BufferedImage.TYPE_INT_ARGB);
            }
            seen(all());
        }
        return all();
    }

    private void unmark() {
        marked = Area.NONE;
        mask = null;
        lasso = null;
        floating = null;
        shading = null;
        moving = false;
    }

    private BufferedImage drawnOn() {
        return picture.layers().get(layer).picture(frame);
    }

    /** Brings what's seen up to date with the layers, here. */
    private Area seen(Area changed) {
        Area area = changed.within(width(), height());
        if (mixed && !area.isEmpty()) {
            picture.flatten(picture.layers(), frame, Picture.pixels(image), area);
        }
        return area;
    }

    // ---- the picture ------------------------------------------------------------------------

    /** All the layers and frames. They change as they're drawn on. */
    public Picture picture() {
        return picture;
    }

    /** What's seen. It changes as it's drawn on, and is another one after a crop or a scale. */
    public BufferedImage image() {
        return image;
    }

    public int width() {
        return picture.width();
    }

    public int height() {
        return picture.height();
    }

    /** All of it. */
    public Area all() {
        return new Area(0, 0, width(), height());
    }

    /** What's seen in an area, row by row, each pixel as alpha, red, green and blue. */
    public int[] pixels(Area area) {
        return copy(Picture.pixels(image), area.within(width(), height()));
    }

    private int[] copy(int[] from, Area part) {
        int[] copy = new int[part.width() * part.height()];
        for (int row = 0; row < part.height(); row++) {
            System.arraycopy(from, (part.y() + row) * width() + part.x(), copy, row * part.width(), part.width());
        }
        return copy;
    }

    /** Starts a blank picture. */
    public void start(int width, int height) throws PaintException {
        start(width, height, false);
    }

    /** Starts a blank picture, or an animation with one blank frame. */
    public void start(int width, int height, boolean animation) throws PaintException {
        PictureFile.check(width, height);
        Picture blank = Picture.of(blank(width, height));
        begin(animation ? blank.withTiming(List.of(Timing.USUAL), 0) : blank);
    }

    /** Puts a picture that's been opened in place of this one. */
    public void open(PictureFile.Opened opened) {
        begin(opened.picture());
    }

    private void begin(Picture now) {
        undo.clear();
        redo.clear();
        savedAt = null;
        savedKept = true;
        show(new State(now, now.layers().size() - 1, 0));
    }

    /** Whether it's changed since it was started, opened or saved. */
    public boolean isChanged() {
        return !savedKept || undo.peek() != savedAt;
    }

    /** It's just been saved. */
    public void saved() {
        savedAt = undo.peek();
        savedKept = true;
    }

    /** Something to know about where drawing goes, or empty. */
    public String hint() {
        Layer on = picture.layers().get(layer);
        return !on.visible() ? on.name() + " is hidden, so it can't be changed."
                : picture.frames() > 1 && !on.isAnimated() ? on.name() + " is there in every frame." : "";
    }

    private void checkVisible() throws PaintException {
        if (!picture.layers().get(layer).visible()) {
            throw new PaintException(hint() + " Show it first.");
        }
    }

    // ---- drawing ----------------------------------------------------------------------------

    /** The pointer goes down here. Nothing can be drawn on a hidden layer. */
    public Area press(Brush with, double x, double y) {
        if (with.tool().canMove() && holds(x, y)) {
            if (picture.layers().get(layer).visible()) {
                brush = with;
                startX = near(x);
                startY = near(y);
                moving = true;
                dragged = false;
                fromX = marked.x();
                fromY = marked.y();
            }
            return Area.NONE;
        }
        Area again = cancel();
        brush = with;
        startX = lastX = near(x);
        startY = lastY = near(y);
        shape = Area.NONE;
        sprayed = 0;
        if (with.tool() == Tool.CROP || with.tool() == Tool.SELECT || with.tool() == Tool.LASSO) {
            selecting = with.tool() != Tool.CROP;
            if (with.tool() == Tool.LASSO) {
                lasso = new double[256];
                lassoed = 0;
                draw(startX, startY);
            }
            return again;
        }
        if (with.tool() == Tool.TEXT || with.tool() == Tool.PICK || !picture.layers().get(layer).visible()) {
            brush = null;
            return again;
        }
        if (with.tool() == Tool.WAND) {
            return again.and(wand());
        }
        drawing = new Tiles(width(), height());
        if (with.tool() == Tool.FILL) {
            Area filled = fill();
            brush = null;
            return again.and(filled);
        }
        ink = switch (with.tool()) {
            case ERASER -> picture.layers().get(layer).paper() ? Ink.paint(PAPER) : Ink.clear();
            case RECOLOUR -> Ink.recolour(with.colour(), with.matching() ? start() : null);
            default -> Ink.paint(with.colour());
        };
        return again.and(draw(startX, startY));
    }

    /** The pixel where the pointer went down, or null if that's outside the picture. */
    private Integer start() {
        int x = (int) Math.floor(startX);
        int y = (int) Math.floor(startY);
        return x < 0 || y < 0 || x >= width() || y >= height() ? null : (Integer) pixels[y * width() + x];
    }

    /** The pointer moves, still down, through these places: x, y, x, y and so on. */
    public Area drag(double... places) {
        if (brush == null || places.length < 2) {
            return Area.NONE;
        }
        double x = near(places[places.length - 2]);
        double y = near(places[places.length - 1]);
        if (moving) {
            dragged = true;
            return moveTo(fromX + (int) (Math.floor(x) - Math.floor(startX)), fromY + (int) (Math.floor(y) - Math.floor(startY)));
        }
        if (!brush.tool().isFreehand()) {
            return draw(x, y);
        }
        Area drawn = Area.NONE;
        for (int i = 0; i + 1 < places.length; i += 2) {
            drawn = drawn.and(draw(near(places[i]), near(places[i + 1])));
        }
        return drawn;
    }

    /** The pointer comes up: what was drawn is now part of the picture. */
    public void release() {
        if (moving) {
            moving = false;
            keepMove();
            if (brush.tool() == Tool.WAND && !dragged) {
                wand();   // a click where something is marked already chooses again
            }
        } else if (lasso != null) {
            tieLasso();
        } else if (drawing != null) {
            commit();
        }
        brush = null;
        drawing = null;
    }

    /** Forgets what's being drawn or tried, and unmarks what's marked. What's been moved stays where it is. */
    public Area cancel() {
        Area again = shading == null ? Area.NONE : unshade();
        again = again.and(marked.within(width(), height()));
        if (floating != null && floating.change == null) {   // it's being moved for the first time, or words are being tried
            again = again.and(floating.before.swap(pixels));
        } else if (moving && floating != null) {
            again = again.and(moveTo(fromX, fromY));
        }
        if (drawing != null) {
            again = again.and(drawing.swap(pixels));
        }
        if (unfiltered != null) {
            again = again.and(unfiltered.swap(pixels));
        }
        unmark();
        brush = null;
        drawing = null;
        unfiltered = null;
        return seen(again);
    }

    private void commit() {
        drawing.finish();
        if (drawing.differs(pixels)) {
            did(new Change(layer, frame, List.of(new Part(pixels, drawing))));
        }
        drawing = null;
    }

    private static double near(double place) {
        return Double.isNaN(place) ? 0 : Math.clamp(place, -FAR, FAR);
    }

    private Area draw(double x, double y) {
        Area drawn = switch (brush.tool()) {
            case PENCIL, SOFT, ERASER, RECOLOUR -> stroke(lastX, lastY, x, y, ink);
            case SPRAY -> spray(lastX, lastY, x, y);
            case LINE -> {
                drawing.restore(pixels);
                Area was = shape;
                shape = stroke(startX, startY, x, y, ink);
                yield was.and(shape);
            }
            case RECTANGLE, ROUNDED, ELLIPSE, ARROW -> {
                drawing.restore(pixels);
                Area was = shape;
                shape = brush.tool() == Tool.ARROW ? arrow(startX, startY, x, y) : shape(Area.between(startX, startY, x, y));
                yield was.and(shape);
            }
            case CROP, SELECT -> {
                marked = Area.between(startX, startY, x, y).within(width(), height());
                yield Area.NONE;
            }
            case LASSO -> {
                if (lassoed == lasso.length) {
                    lasso = Arrays.copyOf(lasso, 2 * lassoed);
                }
                lasso[lassoed++] = x;
                lasso[lassoed++] = y;
                yield Area.NONE;
            }
            case FILL, TEXT, PICK, WAND -> Area.NONE;
        };
        lastX = x;
        lastY = y;
        return seen(drawn);
    }

    /** A straight line with round ends. Each pixel is covered by how near its middle is. The soft brush fades to its edge. */
    private Area stroke(double x1, double y1, double x2, double y2, Ink ink) {
        // A line one pixel thick goes from the middle of one pixel to the middle of another, so that it's sharp.
        double shift = brush.thickness() == 1 ? 0.5 : 0;
        double ax = shift == 0 ? x1 : Math.floor(x1) + shift;
        double ay = shift == 0 ? y1 : Math.floor(y1) + shift;
        double bx = shift == 0 ? x2 : Math.floor(x2) + shift;
        double by = shift == 0 ? y2 : Math.floor(y2) + shift;
        double reach = brush.thickness() / 2.0 + 0.5;
        boolean soft = brush.tool() == Tool.SOFT;
        Area area = Area.between(Math.min(ax, bx) - reach, Math.min(ay, by) - reach, Math.max(ax, bx) + reach,
                Math.max(ay, by) + reach).within(width(), height());
        double dx = bx - ax;
        double dy = by - ay;
        double length = dx * dx + dy * dy;
        for (int y = area.y(); y < area.y() + area.height(); y++) {
            // Only the part of the line near this row can reach it.
            double from = 0;
            double to = 1;
            if (dy != 0) {
                double one = (y + 0.5 - reach - ay) / dy;
                double other = (y + 0.5 + reach - ay) / dy;
                from = Math.clamp(Math.min(one, other), 0, 1);
                to = Math.clamp(Math.max(one, other), 0, 1);
            }
            int first = Math.max(area.x(), (int) Math.floor(Math.min(ax + from * dx, ax + to * dx) - reach));
            int last = Math.min(area.x() + area.width() - 1, (int) Math.ceil(Math.max(ax + from * dx, ax + to * dx) + reach));
            if (first > last) {
                continue;
            }
            drawing.keep(pixels, new Area(first, y, last - first + 1, 1));
            for (int x = first; x <= last; x++) {
                double px = x + 0.5 - ax;
                double py = y + 0.5 - ay;
                double along = length == 0 ? 0 : Math.clamp((px * dx + py * dy) / length, 0, 1);
                double away = Math.hypot(px - along * dx, py - along * dy);
                int amount = soft ? soft(1 - away / reach) : (int) Math.round(255 * Math.clamp(reach - away, 0, 1));
                if (amount > 0) {
                    drawing.cover(pixels, x, y, amount, ink);
                }
            }
        }
        return area;
    }

    /** How much the soft brush covers: from 0 at its edge to its full strength in the middle, with no sharp step. */
    private int soft(double in) {
        double part = Math.clamp(in, 0, 1);
        return (int) Math.round(2.55 * brush.strength() * part * part * (3 - 2 * part));
    }

    /** Scatters dots along here, as many for each pixel it goes, however fast that is. Where it starts there's one burst. */
    private Area spray(double x1, double y1, double x2, double y2) {
        double reach = 2 * brush.thickness() + 4.0;
        double step = reach / 3;
        double far = Math.hypot(x2 - x1, y2 - y1);
        if (far == 0) {
            return burst(x2, y2, reach);
        }
        Area drawn = Area.NONE;
        double next = step - sprayed;
        for (; next <= far; next += step) {
            drawn = drawn.and(burst(x1 + (x2 - x1) * next / far, y1 + (y2 - y1) * next / far, reach));
        }
        sprayed = far - (next - step);
        return drawn;
    }

    private Area burst(double x, double y, double reach) {
        Area area = Area.between(x - reach, y - reach, x + reach, y + reach).within(width(), height());
        if (area.isEmpty()) {
            return area;
        }
        drawing.keep(pixels, area);
        int amount = (int) Math.round(2.55 * brush.strength());
        for (long dots = Math.round(0.04 * Math.PI * reach * reach); dots > 0; dots--) {
            double way = random.nextDouble() * 2 * Math.PI;
            double out = reach * Math.pow(random.nextDouble(), 0.7);   // a little thicker in the middle
            int dotX = (int) Math.floor(x + out * Math.cos(way));
            int dotY = (int) Math.floor(y + out * Math.sin(way));
            if (dotX >= 0 && dotY >= 0 && dotX < width() && dotY < height()) {
                drawing.cover(pixels, dotX, dotY, amount, ink);
            }
        }
        return area;
    }

    /** An arrow, whose point is where the pointer is. Its head grows with its thickness, but is never longer than all of it. */
    private Area arrow(double x1, double y1, double x2, double y2) {
        double length = Math.hypot(x2 - x1, y2 - y1);
        if (length < 1) {
            return Area.NONE;
        }
        double alongX = (x2 - x1) / length;
        double alongY = (y2 - y1) / length;
        double head = Math.min(length, 3.5 * brush.thickness() + 6);
        double half = Math.min(brush.thickness() / 2.0, 0.2 * head);
        double wide = 0.45 * head;
        double neckX = x2 - alongX * head;
        double neckY = y2 - alongY * head;
        Path2D arrow = new Path2D.Double();
        arrow.moveTo(x2, y2);
        arrow.lineTo(neckX - alongY * wide, neckY + alongX * wide);
        arrow.lineTo(neckX - alongY * half, neckY + alongX * half);
        arrow.lineTo(x1 - alongY * half, y1 + alongX * half);
        arrow.lineTo(x1 + alongY * half, y1 - alongX * half);
        arrow.lineTo(neckX + alongY * half, neckY - alongX * half);
        arrow.lineTo(neckX + alongY * wide, neckY - alongX * wide);
        arrow.closePath();
        java.awt.geom.Rectangle2D box = arrow.getBounds2D();
        Area area = Area.between(box.getMinX() - 1, box.getMinY() - 1, box.getMaxX() + 1, box.getMaxY() + 1)
                .within(width(), height());
        if (!area.isEmpty()) {
            drawing.keep(pixels, area);
            Graphics2D g = smooth();
            g.fill(arrow);
            g.dispose();
        }
        return area;
    }

    /** Draws on the layer in the brush's colour, with smooth edges. */
    private Graphics2D smooth() {
        Graphics2D g = drawnOn().createGraphics();
        g.setColor(new Color(brush.colour()));
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        return g;
    }

    /** A rectangle or an ellipse that just fits in this space. Its outline is inside it. */
    private Area shape(Area space) {
        Area area = space.within(width(), height());
        if (area.isEmpty()) {
            return area;
        }
        drawing.keep(pixels, area);
        int thick = brush.thickness();
        boolean solid = brush.filled() || 2 * thick >= Math.min(space.width(), space.height());
        Graphics2D g = smooth();
        if (brush.tool() == Tool.RECTANGLE) {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
            if (solid) {
                g.fillRect(space.x(), space.y(), space.width(), space.height());
            } else {
                g.fillRect(space.x(), space.y(), space.width(), thick);
                g.fillRect(space.x(), space.y() + space.height() - thick, space.width(), thick);
                g.fillRect(space.x(), space.y(), thick, space.height());
                g.fillRect(space.x() + space.width() - thick, space.y(), thick, space.height());
            }
        } else {
            Path2D outline = new Path2D.Double(Path2D.WIND_EVEN_ODD);
            outline.append(round(space, 0), false);
            if (!solid) {
                outline.append(round(space, thick), false);
            }
            g.fill(outline);
        }
        g.dispose();
        return area;
    }

    /** The ellipse or the rounded rectangle that fits this far inside a space. */
    private java.awt.Shape round(Area space, int in) {
        double wide = space.width() - 2.0 * in;
        double high = space.height() - 2.0 * in;
        if (brush.tool() == Tool.ELLIPSE) {
            return new Ellipse2D.Double(space.x() + in, space.y() + in, wide, high);
        }
        double least = Math.min(space.width(), space.height());
        double across = 2 * Math.max(0, Math.min(least / 2, 6 + 1.5 * brush.thickness() + least / 12) - in);
        return new RoundRectangle2D.Double(space.x() + in, space.y() + in, wide, high, across, across);
    }

    private Area fill() {
        Integer from = start();
        if (from == null || from == (0xFF000000 | brush.colour())) {
            return Area.NONE;   // it's outside, or it's that colour already
        }
        Filler filler = new Filler(pixels, width(), height(), (int) Math.floor(startX), (int) Math.floor(startY),
                Filler.NEAR);
        drawing.keep(pixels, filler.area());
        filler.fill(brush.colour());
        commit();
        return seen(filler.area());
    }

    // ---- a marked part ----------------------------------------------------------------------

    /** Marks the area of one colour that the pointer went down on. */
    private Area wand() {
        int tolerance = brush.tolerance();
        Area again = cancel();
        if (start() != null) {
            selecting = true;
            mark(new Filler(pixels, width(), height(), (int) Math.floor(startX), (int) Math.floor(startY),
                    (int) Math.round(2.55 * tolerance)).inside());
        }
        return again;
    }

    /** Marks what's inside the lasso's line, which is joined up from its end to its start. */
    private void tieLasso() {
        BitSet inside = Mask.inside(Arrays.copyOf(lasso, lassoed), width(), height());
        lasso = null;
        mark(inside);
    }

    private void mark(BitSet inPicture) {
        marked = Mask.box(inPicture, width());
        mask = marked.isEmpty() ? null : Mask.of(inPicture, width(), marked);
    }

    /**
     * Closed lines round what's marked, or along the lasso so far, each as x, y, x, y, in the picture's pixels. There can be
     * several, as a part can have holes. The finest detail of a very ragged one is left out.
     */
    public List<double[]> outlines() {
        if (lasso != null) {
            return List.of(Mask.thinned(Arrays.copyOf(lasso, lassoed), Mask.MOST_CORNERS));
        }
        if (mask != null) {
            return mask.outlines().stream().map(line -> {
                double[] here = line.clone();
                for (int i = 0; i < here.length; i++) {
                    here[i] += i % 2 == 0 ? marked.x() : marked.y();
                }
                return here;
            }).toList();
        }
        Area box = marked();
        double right = box.x() + (double) box.width();
        double bottom = box.y() + (double) box.height();
        return box.isEmpty() ? List.of()
                : List.of(new double[] {box.x(), box.y(), right, box.y(), right, bottom, box.x(), bottom});
    }

    /** Whether the marked rectangle's pixel here is really marked. */
    private boolean isIn(int x, int y) {
        return mask == null || mask.has(x - marked.x(), y - marked.y());
    }

    /** What's been moved stays where it is, as part of the picture. What's left of the mark is inside the picture. */
    private void settle() {
        Area left = marked();
        if (mask != null) {
            mask = left.isEmpty() ? null : mask.part(new Area(left.x() - marked.x(), left.y() - marked.y(), left.width(), left.height()));
        }
        marked = left;
        floating = null;
    }

    /** The smallest rectangle that holds the part that's marked, to keep or to move, or {@link Area#NONE}. */
    public Area marked() {
        return marked.within(width(), height());
    }

    /** Whether what's marked is to move or change, rather than to crop to. */
    public boolean isSelection() {
        return selecting && !marked.isEmpty();
    }

    /** Whether this place is in the part that can be moved. */
    public boolean holds(double x, double y) {
        return isSelection() && x >= marked.x() && y >= marked.y() && x < marked.x() + marked.width()
                && y < marked.y() + marked.height() && isIn((int) Math.floor(x), (int) Math.floor(y));
    }

    private Area moveTo(int x, int y) {
        if (floating == null) {
            if (x == marked.x() && y == marked.y()) {
                return Area.NONE;
            }
            pickUp();
        }
        return put(floating.drawn, x, y);
    }

    /** Lifts the marked part off the layer, though it stays where it is for now. */
    private void pickUp() {
        Tiles before = new Tiles(width(), height());
        before.keep(pixels, marked);
        floating = new Floating(lifted(marked), marked, mask, before, marked.x(), marked.y());
    }

    /** A copy of the marked pixels here, and nothing where the rest are. */
    private BufferedImage lifted(Area area) {
        BufferedImage lifted = part(pixels, area);
        int[] to = Picture.pixels(lifted);
        for (int i = 0; mask != null && i < to.length; i++) {
            if (!isIn(area.x() + i % area.width(), area.y() + i / area.width())) {
                to[i] = 0;
            }
        }
        return lifted;
    }

    private BufferedImage part(int[] from, Area area) {
        BufferedImage part = new BufferedImage(area.width(), area.height(), BufferedImage.TYPE_INT_ARGB);
        int[] copy = copy(from, area);
        System.arraycopy(copy, 0, Picture.pixels(part), 0, copy.length);
        return part;
    }

    /** Puts this in place of what's on the move, here. */
    private Area put(BufferedImage drawn, int x, int y) {
        Area was = floating.area().within(width(), height()).and(floating.hole);
        floating.drawn = drawn;
        floating.x = Math.clamp(x, -(int) FAR, (int) FAR);
        floating.y = Math.clamp(y, -(int) FAR, (int) FAR);
        marked = floating.area();
        if (floating.step != null && floating.step != floating.before) {
            floating.step.keep(pixels, was);
            floating.step.keep(pixels, floating.area().within(width(), height()));
        }
        return seen(was.and(putDown()));
    }

    /** What's done next to the part on the move is another change, with its own undo. */
    private void nextStep() {
        if (floating.change != null) {
            floating.step = new Tiles(width(), height());
            floating.change = null;
        }
    }

    /** Draws what's on the move where it is now, on the picture as it was before. */
    private Area putDown() {
        floating.before.restore(pixels);
        empty(floating.hole, floating.holeMask);
        Area here = floating.area().within(width(), height());
        floating.before.keep(pixels, here);
        int[] from = Picture.pixels(floating.drawn);
        for (int y = here.y(); y < here.y() + here.height(); y++) {
            for (int x = here.x(); x < here.x() + here.width(); x++) {
                int top = from[(y - floating.y) * floating.drawn.getWidth() + x - floating.x];
                int at = y * width() + x;
                pixels[at] = Ink.over(pixels[at], top, top >>> 24);
            }
        }
        return here;
    }

    /** Takes away what's here, or only what the mask has. */
    private void empty(Area area, Mask only) {
        int nothing = picture.layers().get(layer).paper() ? 0xFF000000 | PAPER : 0;
        for (int y = area.y(); y < area.y() + area.height(); y++) {
            for (int x = area.x(); x < area.x() + area.width(); x++) {
                if (only == null || only.has(x - area.x(), y - area.y())) {
                    pixels[y * width() + x] = nothing;
                }
            }
        }
    }

    /** However often one part is moved, it's one change. */
    private void keepMove() {
        if (floating == null || floating.x == fromX && floating.y == fromY && floating.change != null) {
            return;
        }
        if (floating.change == null) {
            floating.change = new Change(layer, frame, List.of(new Part(pixels, floating.step)));
            did(floating.change);
        } else if (savedAt == floating.change) {
            savedKept = false;   // what was saved had it somewhere else
        }
    }

    /** Takes away what's in the marked part. */
    public Area clear() throws PaintException {
        checkVisible();
        if (marked().isEmpty() || !selecting || brush != null) {
            return Area.NONE;
        }
        Area again = marked();
        if (floating != null) {
            again = again.and(floating.hole);
            nextStep();
            floating.step.keep(pixels, again);
            floating.before.restore(pixels);
            empty(floating.hole, floating.holeMask);
            keepMove();
        } else {
            drawing = new Tiles(width(), height());
            drawing.keep(pixels, again);
            empty(again, mask);
            commit();
        }
        again = seen(again);
        cancel();
        return again;
    }

    // ---- copying and pasting ----------------------------------------------------------------

    /** A copy of the selected part of this layer, or of all of the layer if nothing is selected. */
    public BufferedImage copied() throws PaintException {
        checkVisible();
        Area from = toCopy();
        return isSelection() ? lifted(from) : part(pixels, from);
    }

    private Area toCopy() throws PaintException {
        if (!isSelection()) {
            return all();
        }
        if (marked().isEmpty()) {
            throw new PaintException("The selected part is outside the picture.");
        }
        return marked();
    }

    /** Takes away what {@link #copied} copies. An emptied layer stays. */
    public Area cut() throws PaintException {
        checkVisible();
        if (isSelection()) {
            return clear();
        }
        Area again = cancel();
        drawing = new Tiles(width(), height());
        drawing.keep(pixels, all());
        empty(all(), null);
        commit();
        return again.and(seen(all()));
    }

    /** What to ask before this is pasted, if it's larger than the picture, or empty. */
    public String tooLarge(BufferedImage image) {
        int w = image.getWidth();
        int h = image.getHeight();
        return w <= width() && h <= height() ? "" : "What you're pasting is " + Document.size(w, h) + ", and the picture is "
                + Document.size(width(), height()) + ". Make the picture larger, so that it all fits?";
    }

    /**
     * Pastes this as a new layer above this one, as near to this place as it can be with all of it in the picture. It can
     * be moved until something else is done.
     *
     * @param grow whether to make the picture larger if that's needed for it to fit
     */
    public Area paste(BufferedImage image, double x, double y, boolean grow) throws PaintException {
        BufferedImage drawn = Picture.argb(image);
        int wide = grow ? Math.max(width(), drawn.getWidth()) : width();
        int high = grow ? Math.max(height(), drawn.getHeight()) : height();
        PictureFile.check(wide, high);
        checkLayers();
        Picture.checkHeld((picture.held() / width() / height() + 1) * wide * high);
        cancel();
        String name = "Pasted";
        for (int number = 2; named(name); number++) {
            name = "Pasted " + number;
        }
        Picture now = wide == width() && high == height() ? picture : picture.enlarged(wide, high);
        List<Layer> layers = new ArrayList<>(now.layers());
        layers.add(layer + 1, new Layer(name, true, 100, false,
                List.of(new BufferedImage(wide, high, BufferedImage.TYPE_INT_ARGB))));
        rebuild(now.withLayers(layers), layer + 1, null);
        selecting = true;
        floating = new Floating(drawn, Area.NONE, null, new Tiles(wide, high),
                (int) Math.clamp(near(x) - drawn.getWidth() / 2.0, 0, Math.max(0, wide - drawn.getWidth())),
                (int) Math.clamp(near(y) - drawn.getHeight() / 2.0, 0, Math.max(0, high - drawn.getHeight())));
        floating.step = null;
        floating.change = undo.peek();   // moving it straight away is part of pasting it
        marked = floating.area();
        seen(putDown());
        return all();
    }

    // ---- turning ----------------------------------------------------------------------------

    /**
     * Turns the picture, a layer or the selected part. A layer or a part turns about its own middle. A part keeps what
     * goes past the picture's edge until it's put down, but a layer that's too wide or too high for the picture doesn't.
     */
    public Area turn(Turn how, Turn.What what) throws PaintException {
        if (what == Turn.What.PICTURE) {
            cancel();
            return how.isSideways() ? rebuild(picture.each(height(), width(), how::of), layer, null)
                    : rebuild(picture.each(width(), height(), how::of), layer, null);
        }
        checkVisible();
        if (what == Turn.What.LAYER) {
            cancel();
            return turnLayer(how);
        }
        if (!isSelection()) {
            throw new PaintException("Select a part first, with Select, Lasso or Wand.");
        }
        if (brush != null || drawing != null) {
            return Area.NONE;
        }
        if (floating == null) {
            pickUp();
        }
        nextStep();
        Area to = how.of(floating.area());
        mask = mask == null ? null : mask.turned(how);
        Area again = put(how.of(floating.drawn), to.x(), to.y());
        keepMove();
        return again;
    }

    private Area turnLayer(Turn how) {
        Layer on = picture.layers().get(layer);
        Area from = on.paper() ? all() : Area.NONE;
        for (BufferedImage each : on.paper() ? List.<BufferedImage>of() : on.pictures()) {
            from = from.and(drawnIn(Picture.pixels(each)));
        }
        if (from.isEmpty()) {
            return Area.NONE;
        }
        Area box = from;
        Area to = how.of(box);
        int left = to.width() > width() ? to.x() : Math.clamp(to.x(), 0, width() - to.width());
        int top = to.height() > height() ? to.y() : Math.clamp(to.y(), 0, height() - to.height());
        List<BufferedImage> turned = on.pictures().stream().map(each -> {
            BufferedImage one = new BufferedImage(width(), height(), BufferedImage.TYPE_INT_ARGB);
            int[] pixelsOf = Picture.pixels(one);
            if (on.paper()) {
                Arrays.fill(pixelsOf, 0xFF000000 | PAPER);
            }
            BufferedImage part = how.of(part(Picture.pixels(each), box));
            Area here = new Area(left, top, part.getWidth(), part.getHeight()).within(width(), height());
            for (int y = here.y(); y < here.y() + here.height(); y++) {
                System.arraycopy(Picture.pixels(part), (y - top) * part.getWidth() + here.x() - left, pixelsOf,
                        y * width() + here.x(), here.width());
            }
            return one;
        }).toList();
        List<Layer> layers = new ArrayList<>(picture.layers());
        layers.set(layer, on.withPictures(turned));
        return rebuild(picture.withLayers(layers), layer, null);
    }

    /** The smallest area that holds everything that isn't see-through. */
    private Area drawnIn(int[] from) {
        int left = width();
        int right = -1;
        int top = height();
        int bottom = -1;
        for (int y = 0; y < height(); y++) {
            for (int x = 0; x < width(); x++) {
                if (from[y * width() + x] >>> 24 != 0) {
                    left = Math.min(left, x);
                    right = Math.max(right, x);
                    top = Math.min(top, y);
                    bottom = y;
                }
            }
        }
        return right < 0 ? Area.NONE : new Area(left, top, right - left + 1, bottom - top + 1);
    }

    // ---- words, and picking a colour --------------------------------------------------------

    /** The colour that's seen here, as 0xRRGGBB, or -1 if there's none. */
    public int colourAt(double x, double y) {
        if (!(x >= 0 && y >= 0 && x < width() && y < height())) {
            return -1;
        }
        int pixel = Picture.pixels(image)[(int) y * width() + (int) x];
        return pixel >>> 24 == 0 ? -1 : pixel & 0xFFFFFF;
    }

    /** Puts words on the picture, with their top left corner here. They can be moved until something else is done. */
    public Area write(Words words, int colour, double x, double y) throws PaintException {
        Area again = putWords(words, colour, x, y);
        keepMove();
        return again;
    }

    /**
     * Shows how {@link #write} would look, until that or {@link #cancel}. Words that can't be drawn, such as none at all,
     * aren't shown.
     */
    public Area tryWords(Words words, int colour, double x, double y) {
        try {
            return putWords(words, colour, x, y);
        } catch (PaintException e) {
            return cancel();   // write says why
        }
    }

    private Area putWords(Words words, int colour, double x, double y) throws PaintException {
        checkVisible();
        BufferedImage drawn = words.draw(colour);
        Area again = cancel();
        selecting = true;
        floating = new Floating(drawn, Area.NONE, null, new Tiles(width(), height()), (int) Math.floor(near(x)), (int) Math.floor(near(y)));
        marked = floating.area();
        return again.and(seen(putDown()));
    }

    // ---- filters ----------------------------------------------------------------------------

    /** Shows how the layer, or the marked part of it, looks with these, until {@link #keepFilters} or {@link #cancel}. */
    public Area filter(Filters now) throws PaintException {
        checkVisible();
        Area again = brush == null ? Area.NONE : cancel();
        if (shading != null) {
            again = again.and(unshade());
        }
        if (now.isNone() && unfiltered == null) {
            return again;   // so words that are still separate stay so
        }
        shadowing = false;
        return again.and(attempt(now.isNone() ? null : (on, area) -> now.apply(on, width(), height(), area)));
    }

    private Area attempt(Look now) {
        Area area = marked().isEmpty() ? all() : marked();
        if (unfiltered == null) {
            settle();
            unfiltered = new Tiles(width(), height());
            unfiltered.keep(pixels, area);
        } else {
            unfiltered.restore(pixels);
        }
        look = now;
        if (now != null) {
            apply(now, pixels, area);
        }
        return seen(area);
    }

    /** Changes this area, or only what's marked in it. */
    private void apply(Look what, int[] on, Area area) {
        int[] was = mask == null ? null : copy(on, area);
        what.on(on, area);
        for (int i = 0; was != null && i < was.length; i++) {
            int x = area.x() + i % area.width();
            int y = area.y() + i / area.width();
            if (!isIn(x, y)) {
                on[y * width() + x] = was[i];
            }
        }
    }

    /** Keeps what {@link #filter} shows, and does the same to the layer's other frames if asked. */
    public void keepFilters(boolean everyFrame) {
        if (unfiltered == null) {
            return;
        }
        Area area = marked().isEmpty() ? all() : marked();
        if (look != null) {
            List<Part> parts = new ArrayList<>(List.of(new Part(pixels, unfiltered)));
            for (BufferedImage each : everyFrame ? picture.layers().get(layer).pictures() : List.<BufferedImage>of()) {
                int[] other = Picture.pixels(each);
                if (other != pixels) {
                    Tiles before = new Tiles(width(), height());
                    before.keep(other, area);
                    apply(look, other, area);
                    parts.add(new Part(other, before));
                }
            }
            did(new Change(layer, frame, List.copyOf(parts)));
        }
        unfiltered = null;
    }

    // ---- a shadow ---------------------------------------------------------------------------

    /**
     * Shows a shadow below the selected part, such as words just written, or below what's on the layer if nothing is
     * selected, until {@link #keepShadow} or {@link #cancel}. The selected part and its shadow then move as one.
     *
     * @param how or null for none
     */
    public Area shadow(Shadow how) throws PaintException {
        checkVisible();
        if (brush != null || drawing != null) {
            return Area.NONE;
        }
        Area again = Area.NONE;
        if (unfiltered != null && !shadowing) {
            again = seen(unfiltered.swap(pixels));
            unfiltered = null;
        }
        if (shading != null || isSelection()) {
            return again.and(shade(how));
        }
        if (how == null) {
            return unfiltered == null ? again : again.and(attempt(null));
        }
        if (unfiltered == null) {
            if (Arrays.stream(pixels).allMatch(pixel -> pixel >>> 24 == 0)) {
                throw new PaintException("There's nothing on this layer to have a shadow.");
            }
            if (Arrays.stream(pixels).allMatch(pixel -> pixel >>> 24 == 255)) {
                throw new PaintException("This layer fills the picture, so its shadow wouldn't show. Select a part of it, or "
                        + "choose a layer with see-through parts.");
            }
            again = again.and(cancel());
            shadowing = true;
        }
        return again.and(attempt((on, area) -> how.apply(on, width(), height())));
    }

    private Area shade(Shadow how) throws PaintException {
        if (how == null) {
            return shading == null ? Area.NONE : unshade();
        }
        if (shading == null) {
            if (marked().isEmpty()) {
                throw new PaintException("The selected part is outside the picture.");
            }
            BufferedImage thing = floating == null ? lifted(marked()) : floating.drawn;
            if (Arrays.stream(Picture.pixels(thing)).allMatch(pixel -> pixel >>> 24 == 0)) {
                throw new PaintException("There's nothing in the selected part to have a shadow.");
            }
            boolean picked = floating == null;
            if (picked) {
                settle();
                pickUp();
            }
            shading = new Shading(floating.drawn, mask, floating.x, floating.y, picked, floating.step, floating.change);
            nextStep();
        }
        Shadow.Cast cast = how.under(shading.plain());
        mask = shading.mask() == null ? null : Mask.drawn(cast.image());
        return put(cast.image(), shading.x() - cast.left(), shading.y() - cast.up());
    }

    /** Takes a shadow that's being tried away again. What it was on is still selected. */
    private Area unshade() {
        Shading was = shading;
        shading = null;
        mask = was.mask();
        Area again;
        if (was.picked()) {
            again = floating.area().within(width(), height()).and(seen(floating.before.swap(pixels)));
            marked = new Area(was.x(), was.y(), was.plain().getWidth(), was.plain().getHeight());
            floating = null;
        } else {
            again = put(was.plain(), was.x(), was.y());
            floating.step = was.step();
            floating.change = was.change();
        }
        return again;
    }

    /** Keeps what {@link #shadow} shows. If it's on a layer, it does the same to the layer's other frames if asked. */
    public void keepShadow(boolean everyFrame) {
        if (shading != null) {
            keepMove();
            shading = null;
        } else {
            keepFilters(everyFrame);
        }
    }

    // ---- a gradient -------------------------------------------------------------------------

    /** Fills the picture, the layer or the selected part with a blend of two colours. The selected part stays selected. */
    public Area blend(Gradient how) throws PaintException {
        if (brush != null || unfiltered != null) {
            cancel();
        }
        if (how.where() == Gradient.Where.PICTURE) {
            BufferedImage blended = new BufferedImage(width(), height(), BufferedImage.TYPE_INT_ARGB);
            String name = "Gradient";
            for (int number = 2; named(name); number++) {
                name = "Gradient " + number;
            }
            checkRoom(1);
            cancel();
            blend(how, Picture.pixels(blended), all());
            List<Layer> layers = new ArrayList<>(picture.layers());
            layers.add(new Layer(name, true, 100, false, List.of(blended)));
            return rebuild(picture.withLayers(layers), layers.size() - 1, null);
        }
        checkVisible();
        Area again = Area.NONE;
        if (how.where() == Gradient.Where.LAYER) {
            again = cancel();
        } else if (!isSelection()) {
            throw new PaintException("Select a part first, with Select, Lasso or Wand.");
        } else if (marked().isEmpty()) {
            throw new PaintException("The selected part is outside the picture.");
        } else {
            settle();
        }
        Area area = marked.isEmpty() ? all() : marked;
        drawing = new Tiles(width(), height());
        drawing.keep(pixels, area);
        blend(how, pixels, area);
        commit();
        return again.and(seen(area));
    }

    private void blend(Gradient how, int[] on, Area area) {
        int[] steps = how.steps(how.down() ? area.height() : area.width());
        for (int y = 0; y < area.height(); y++) {
            for (int x = 0; x < area.width(); x++) {
                if (isIn(area.x() + x, area.y() + y)) {
                    on[(area.y() + y) * width() + area.x() + x] = steps[how.down() ? y : x];
                }
            }
        }
    }

    // ---- layers -----------------------------------------------------------------------------

    /** Which layer is drawn on, counting from 0 at the bottom. */
    public int layer() {
        return layer;
    }

    /** Draws on this one from now on. */
    public Area choose(int which) {
        Area again = cancel();
        layer = Math.clamp(which, 0, picture.layers().size() - 1);
        pixels = Picture.pixels(drawnOn());
        return again;
    }

    /** Adds an empty layer above this one. */
    public Area addLayer() throws PaintException {
        int number = picture.layers().size() + 1;
        while (named("Layer " + number)) {
            number++;
        }
        return add(new Layer("Layer " + number, true, 100, false,
                List.of(new BufferedImage(width(), height(), BufferedImage.TYPE_INT_ARGB))));
    }

    private boolean named(String name) {
        return picture.layers().stream().anyMatch(each -> each.name().equals(name));
    }

    /** Adds a copy of this layer, above it. */
    public Area copyLayer() throws PaintException {
        cancel();
        Layer from = picture.layers().get(layer);
        checkRoom(from.pictures().size());
        return add(new Layer(from.name() + " copy", from.visible(), from.opacity(), false,
                from.pictures().stream().map(Picture::copy).toList()));
    }

    private void checkRoom(int pictures) throws PaintException {
        checkLayers();
        Picture.checkHeld(picture.held() + (long) pictures * width() * height());
    }

    private void checkLayers() throws PaintException {
        if (picture.layers().size() >= Picture.MOST_LAYERS) {
            throw new PaintException("A picture can have " + Picture.MOST_LAYERS + " layers at most.");
        }
    }

    private Area add(Layer added) throws PaintException {
        checkRoom(added.pictures().size());
        List<Layer> layers = new ArrayList<>(picture.layers());
        layers.add(layer + 1, added);
        return rebuild(picture.withLayers(layers), layer + 1, null);
    }

    /** Takes this layer away. */
    public Area removeLayer() throws PaintException {
        if (picture.layers().size() == 1) {
            throw new PaintException("It's the only layer, and a picture needs one.");
        }
        List<Layer> layers = new ArrayList<>(picture.layers());
        layers.remove(layer);
        return rebuild(picture.withLayers(layers), Math.max(0, layer - 1), null);
    }

    /** Moves this layer up, or down if it's less than 0. */
    public Area moveLayer(int by) {
        int to = layer + Integer.signum(by);
        if (to == layer || to < 0 || to >= picture.layers().size()) {
            return Area.NONE;
        }
        List<Layer> layers = new ArrayList<>(picture.layers());
        Collections.swap(layers, layer, to);
        return rebuild(picture.withLayers(layers), to, null);
    }

    /** Makes this layer and the one below it into one, which looks the same. */
    public Area mergeDown() throws PaintException {
        if (layer == 0) {
            throw new PaintException("There's no layer below this one.");
        }
        Layer below = picture.layers().get(layer - 1);
        Layer above = picture.layers().get(layer);
        if (!below.visible() || !above.visible()) {
            throw new PaintException("One of the two layers is hidden. Show them both first.");
        }
        cancel();
        List<BufferedImage> merged = new ArrayList<>();
        for (int i = 0; i < Math.max(below.pictures().size(), above.pictures().size()); i++) {
            BufferedImage one = new BufferedImage(width(), height(), BufferedImage.TYPE_INT_ARGB);
            picture.flatten(List.of(below, above), i, Picture.pixels(one), all());
            merged.add(one);
        }
        List<Layer> layers = new ArrayList<>(picture.layers());
        layers.remove(layer);
        layers.set(layer - 1, new Layer(below.name(), true, 100, below.paper() && below.opacity() == 100, merged));
        return rebuild(picture.withLayers(layers), layer - 1, null);
    }

    public Area nameLayer(int which, String name) {
        return change(which, picture.layers().get(which).withName(name), "name " + which);
    }

    public Area showLayer(int which, boolean visible) {
        return change(which, picture.layers().get(which).withVisible(visible), "show " + which);
    }

    /** As a percentage. Changing it again straight away is the same change. */
    public Area fadeLayer(int which, int opacity) {
        return change(which, picture.layers().get(which).withOpacity(opacity), "fade " + which);
    }

    private Area change(int which, Layer now, Object like) {
        if (now.equals(picture.layers().get(which))) {
            return Area.NONE;
        }
        List<Layer> layers = new ArrayList<>(picture.layers());
        layers.set(which, now);
        return rebuild(picture.withLayers(layers), layer, like);
    }

    private Area rebuild(Picture now, int which, Object like) {
        return rebuild(now, which, frame, like);
    }

    private Area rebuild(Picture now, int which, int whichFrame, Object like) {
        cancel();
        Change last = undo.peek();
        if (like == null || last == null || !like.equals(last.like) || last == savedAt || !redo.isEmpty()) {
            Set<BufferedImage> kept = Collections.newSetFromMap(new IdentityHashMap<>());
            now.layers().forEach(each -> kept.addAll(each.pictures()));
            long gone = picture.layers().stream().flatMap(each -> each.pictures().stream()).filter(each -> !kept.contains(each))
                    .count();
            did(new Change(new State(picture, layer, frame), like, gone * width() * height()));
        }
        return show(new State(now, which, whichFrame));
    }

    // ---- frames -----------------------------------------------------------------------------

    /** Which frame is seen, counting from 0. */
    public int frame() {
        return frame;
    }

    /** Shows this frame. After the last comes the first again. */
    public Area showFrame(int which) {
        cancel();
        return show(new State(picture, layer, Math.floorMod(which, picture.frames())));
    }

    /**
     * Adds an empty frame after this one, and shows it. Each layer that changes from frame to frame has a new picture in
     * it. If none does yet, the layer that's being drawn on does from now on. The rest are still there in every frame.
     */
    public Area addFrame() throws PaintException {
        return insertFrame(false);
    }

    /** Adds a copy of this frame after it, and shows it. Layers are treated as {@link #addFrame} does. */
    public Area copyFrame() throws PaintException {
        return insertFrame(true);
    }

    private Area insertFrame(boolean copied) throws PaintException {
        int frames = picture.frames();
        long moving = picture.layers().stream().filter(Layer::isAnimated).count();
        Picture.checkHeld(picture.held() + (moving == 0 ? frames : moving) * width() * height());
        cancel();
        List<Layer> layers = new ArrayList<>();
        for (Layer each : picture.layers()) {
            if (moving == 0 ? layers.size() != layer : !each.isAnimated()) {
                layers.add(each);
                continue;
            }
            List<BufferedImage> pictures = new ArrayList<>(each.pictures());
            while (pictures.size() < frames) {
                pictures.add(Picture.copy(each.picture(0)));   // so that drawing on one leaves the others
            }
            pictures.add(frame + 1, copied ? Picture.copy(each.picture(frame)) : each.paper() ? blank(width(), height())
                    : new BufferedImage(width(), height(), BufferedImage.TYPE_INT_ARGB));
            layers.add(each.withPictures(pictures));
        }
        List<Integer> times = new ArrayList<>(picture.isAnimation() ? picture.delays() : List.of(Timing.USUAL));
        times.add(frame + 1, times.get(frame));
        return rebuild(picture.withFrames(layers, times), layer, frame + 1, null);
    }

    /** Takes this frame away. The next one is shown, or the one before if it was the last. */
    public Area removeFrame() throws PaintException {
        if (picture.frames() == 1) {
            throw new PaintException("It's the only frame, and a picture needs one.");
        }
        return reframe(frame, pictures -> pictures.remove(frame));
    }

    /** Moves this frame this many places later, or earlier if it's less than 0. It goes no further than either end. */
    public Area moveFrame(int by) {
        int to = Math.clamp((long) frame + by, 0, picture.frames() - 1);
        if (to == frame) {
            return Area.NONE;
        }
        return reframe(to, all -> shift(all, to));
    }

    private <T> void shift(List<T> all, int to) {
        all.add(to, all.remove(frame));
    }

    /** Does the same to the pictures of each layer that changes from frame to frame, and to the times. */
    private Area reframe(int shown, Consumer<List<?>> change) {
        List<Layer> layers = picture.layers().stream().map(each -> {
            if (!each.isAnimated()) {
                return each;
            }
            List<BufferedImage> pictures = new ArrayList<>(each.pictures());
            change.accept(pictures);
            return each.withPictures(pictures);
        }).toList();
        List<Integer> times = new ArrayList<>(picture.delays());
        change.accept(times);
        return rebuild(picture.withFrames(layers, times), layer, shown, null);
    }

    /** Changes how long frames are shown, and how often it's all played. It's one change. */
    public Area time(Timing timing) throws PaintException {
        if (!picture.isAnimation()) {
            throw new PaintException("It isn't an animation yet. Add a frame first.");
        }
        Picture now = timing.on(picture, frame);
        return now.delays().equals(picture.delays()) && now.loops() == picture.loops() ? Area.NONE
                : rebuild(now, layer, null);
    }

    // ---- the whole picture ------------------------------------------------------------------

    /** Keeps only the marked part, of every layer and frame. */
    public Area crop() throws PaintException {
        Area keep = marked();
        if (keep.isEmpty()) {
            throw new PaintException("Mark the part to keep first: choose Crop, and drag across the picture.");
        }
        cancel();
        return rebuild(picture.each(keep.width(), keep.height(), each -> part(Picture.pixels(each), keep)), layer, null);
    }

    /** Makes the picture this size, smoothly. */
    public Area scale(int width, int height) throws PaintException {
        PictureFile.check(width, height);
        Picture.checkHeld(picture.held() / width() / height() * width * height);
        cancel();
        if (width == width() && height == height()) {
            return Area.NONE;
        }
        return rebuild(picture.each(width, height, each -> scaled(each, width, height)), layer, null);
    }

    private static BufferedImage scaled(BufferedImage from, int width, int height) {
        // Halving first, as often as it takes, counts every pixel. One big step would skip some.
        BufferedImage now = from;
        while (now.getWidth() > 2 * width || now.getHeight() > 2 * height) {
            now = resized(now, Math.max(width, (now.getWidth() + 1) / 2), Math.max(height, (now.getHeight() + 1) / 2),
                    BufferedImage.TYPE_INT_ARGB_PRE, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        }
        return resized(now, width, height, BufferedImage.TYPE_INT_ARGB, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
    }

    private static BufferedImage resized(BufferedImage from, int width, int height, int type, Object how) {
        BufferedImage to = new BufferedImage(width, height, type);
        Graphics2D g = to.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, how);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(from, 0, 0, width, height, null);
        g.dispose();
        return to;
    }

    // ---- undo and redo ----------------------------------------------------------------------

    private void did(Change change) {
        if (redo.contains(savedAt)) {
            savedKept = false;
        }
        redo.clear();
        undo.push(change);
        long kept = undo.stream().mapToLong(each -> each.size).sum();
        while (kept > MOST_KEPT && undo.size() > 1) {
            Change oldest = undo.removeLast();
            kept -= oldest.size;
            if (savedAt == null) {
                savedKept = false;   // it was saved before a change that can no longer be undone
            } else if (savedAt == oldest) {
                savedAt = null;      // undoing everything that's left now comes back to it
            }
        }
    }

    public boolean canUndo() {
        return !undo.isEmpty();
    }

    public boolean canRedo() {
        return !redo.isEmpty();
    }

    /** Takes back the last change. */
    public Area undo() {
        return swap(undo, redo);
    }

    /** Makes the last change that was taken back again. */
    public Area redo() {
        return swap(redo, undo);
    }

    private Area swap(Deque<Change> from, Deque<Change> to) {
        Area again = cancel();
        Change change = from.poll();
        if (change == null) {
            return again;
        }
        to.push(change);
        if (change.parts == null) {
            State now = new State(picture, layer, frame);
            show(change.whole);
            change.whole = now;
            return all();
        }
        Area area = Area.NONE;
        for (Part part : change.parts) {
            area = area.and(part.before().swap(part.pixels()));
        }
        if (layer != change.layer || frame != change.frame) {   // so that what's changed is seen
            return show(new State(picture, change.layer, change.frame));
        }
        return again.and(seen(area));
    }
}
