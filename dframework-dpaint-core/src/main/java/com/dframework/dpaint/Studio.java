package com.dframework.dpaint;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.List;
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
        private final Tiles before;
        /** What the last change to it began from, for undo: the same as before for the first, or null if it was pasted. */
        private Tiles step;
        private int x;
        private int y;
        private Change change;

        Floating(BufferedImage drawn, Area hole, Tiles before, int x, int y) {
            this.drawn = drawn;
            this.hole = hole;
            this.before = before;
            this.step = before;
            this.x = x;
            this.y = y;
        }

        Area area() {
            return new Area(x, y, drawn.getWidth(), drawn.getHeight());
        }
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

    /** What's marked, some of which can be outside the picture once it's been moved. */
    private Area marked = Area.NONE;
    private boolean selecting;
    private Floating floating;
    /** Whether the marked part is being dragged, and where it was before that. */
    private boolean moving;
    private int fromX;
    private int fromY;

    private Filters filters = Filters.NONE;
    private Tiles unfiltered;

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
        marked = Area.NONE;
        floating = null;
        moving = false;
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
        if (with.tool() == Tool.CROP || with.tool() == Tool.SELECT) {
            selecting = with.tool() == Tool.SELECT;
            return again;
        }
        if (with.tool() == Tool.TEXT || with.tool() == Tool.PICK || !picture.layers().get(layer).visible()) {
            brush = null;
            return again;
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
            return moveTo(fromX + (int) (Math.floor(x) - Math.floor(startX)), fromY + (int) (Math.floor(y) - Math.floor(startY)));
        }
        if (brush.tool() != Tool.PENCIL && brush.tool() != Tool.ERASER && brush.tool() != Tool.RECOLOUR) {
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
        } else if (drawing != null) {
            commit();
        }
        brush = null;
        drawing = null;
    }

    /** Forgets what's being drawn or tried, and unmarks what's marked. What's been moved stays where it is. */
    public Area cancel() {
        Area again = marked.within(width(), height());
        if (moving && floating != null) {
            if (floating.change == null) {
                again = again.and(floating.before.swap(pixels));
            } else {
                again = again.and(moveTo(fromX, fromY));
            }
        }
        if (drawing != null) {
            again = again.and(drawing.swap(pixels));
        }
        if (unfiltered != null) {
            again = again.and(unfiltered.swap(pixels));
        }
        marked = Area.NONE;
        floating = null;
        moving = false;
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
            case PENCIL, ERASER, RECOLOUR -> stroke(lastX, lastY, x, y, ink);
            case LINE -> {
                drawing.restore(pixels);
                Area was = shape;
                shape = stroke(startX, startY, x, y, ink);
                yield was.and(shape);
            }
            case RECTANGLE, ELLIPSE -> {
                drawing.restore(pixels);
                Area was = shape;
                shape = shape(Area.between(startX, startY, x, y));
                yield was.and(shape);
            }
            case CROP, SELECT -> {
                marked = Area.between(startX, startY, x, y).within(width(), height());
                yield Area.NONE;
            }
            case FILL, TEXT, PICK -> Area.NONE;
        };
        lastX = x;
        lastY = y;
        return seen(drawn);
    }

    /** A straight line with round ends. Each pixel is covered by how near its middle is. */
    private Area stroke(double x1, double y1, double x2, double y2, Ink ink) {
        // A line one pixel thick goes from the middle of one pixel to the middle of another, so that it's sharp.
        double shift = brush.thickness() == 1 ? 0.5 : 0;
        double ax = shift == 0 ? x1 : Math.floor(x1) + shift;
        double ay = shift == 0 ? y1 : Math.floor(y1) + shift;
        double bx = shift == 0 ? x2 : Math.floor(x2) + shift;
        double by = shift == 0 ? y2 : Math.floor(y2) + shift;
        double reach = brush.thickness() / 2.0 + 0.5;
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
                int amount = (int) Math.round(255 * Math.clamp(reach - away, 0, 1));
                if (amount > 0) {
                    drawing.cover(pixels, x, y, amount, ink);
                }
            }
        }
        return area;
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
        Graphics2D g = drawnOn().createGraphics();
        g.setColor(new Color(brush.colour()));
        if (brush.tool() == Tool.RECTANGLE) {
            if (solid) {
                g.fillRect(space.x(), space.y(), space.width(), space.height());
            } else {
                g.fillRect(space.x(), space.y(), space.width(), thick);
                g.fillRect(space.x(), space.y() + space.height() - thick, space.width(), thick);
                g.fillRect(space.x(), space.y(), thick, space.height());
                g.fillRect(space.x() + space.width() - thick, space.y(), thick, space.height());
            }
        } else {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            Path2D ellipse = new Path2D.Double(Path2D.WIND_EVEN_ODD);
            ellipse.append(new Ellipse2D.Double(space.x(), space.y(), space.width(), space.height()), false);
            if (!solid) {
                ellipse.append(new Ellipse2D.Double(space.x() + thick, space.y() + thick, space.width() - 2.0 * thick,
                        space.height() - 2.0 * thick), false);
            }
            g.fill(ellipse);
        }
        g.dispose();
        return area;
    }

    private Area fill() {
        Integer from = start();
        if (from == null || from == (0xFF000000 | brush.colour())) {
            return Area.NONE;   // it's outside, or it's that colour already
        }
        Filler filler = new Filler(pixels, width(), height(), (int) Math.floor(startX), (int) Math.floor(startY));
        drawing.keep(pixels, filler.area());
        filler.fill(brush.colour());
        commit();
        return seen(filler.area());
    }

    // ---- a marked part ----------------------------------------------------------------------

    /** The part that's marked, to keep or to move, or {@link Area#NONE}. */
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
                && y < marked.y() + marked.height();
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
        floating = new Floating(part(pixels, marked), marked, before, marked.x(), marked.y());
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
        empty(floating.hole);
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

    private void empty(Area area) {
        int nothing = picture.layers().get(layer).paper() ? 0xFF000000 | PAPER : 0;
        for (int y = area.y(); y < area.y() + area.height(); y++) {
            Arrays.fill(pixels, y * width() + area.x(), y * width() + area.x() + area.width(), nothing);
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
            empty(floating.hole);
            keepMove();
        } else {
            drawing = new Tiles(width(), height());
            drawing.keep(pixels, again);
            empty(again);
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
        return part(pixels, toCopy());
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
        empty(all());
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
        floating = new Floating(drawn, Area.NONE, new Tiles(wide, high),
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
            throw new PaintException("Select a part first: choose Select, and drag across the picture.");
        }
        if (brush != null || drawing != null) {
            return Area.NONE;
        }
        if (floating == null) {
            pickUp();
        }
        nextStep();
        Area to = how.of(floating.area());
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
        checkVisible();
        BufferedImage drawn = words.draw(colour);
        Area again = cancel();
        selecting = true;
        floating = new Floating(drawn, Area.NONE, new Tiles(width(), height()), (int) Math.floor(near(x)), (int) Math.floor(near(y)));
        marked = floating.area();
        again = again.and(seen(putDown()));
        keepMove();
        return again;
    }

    // ---- filters ----------------------------------------------------------------------------

    /** Shows how the layer, or the marked part of it, looks with these, until {@link #keepFilters} or {@link #cancel}. */
    public Area filter(Filters now) throws PaintException {
        checkVisible();
        if (brush != null) {
            cancel();
        }
        Area area = marked().isEmpty() ? all() : marked();
        if (unfiltered == null) {
            floating = null;   // it stays where it is, as part of the picture
            marked = marked();
            unfiltered = new Tiles(width(), height());
            unfiltered.keep(pixels, area);
        } else {
            unfiltered.restore(pixels);
        }
        filters = now;
        now.apply(pixels, width(), height(), area);
        return seen(area);
    }

    /** Keeps what {@link #filter} shows, and does the same to the layer's other frames if asked. */
    public void keepFilters(boolean everyFrame) {
        if (unfiltered == null) {
            return;
        }
        Area area = marked().isEmpty() ? all() : marked();
        if (!filters.isNone()) {
            List<Part> parts = new ArrayList<>(List.of(new Part(pixels, unfiltered)));
            for (BufferedImage each : everyFrame ? picture.layers().get(layer).pictures() : List.<BufferedImage>of()) {
                int[] other = Picture.pixels(each);
                if (other != pixels) {
                    Tiles before = new Tiles(width(), height());
                    before.keep(other, area);
                    filters.apply(other, width(), height(), area);
                    parts.add(new Part(other, before));
                }
            }
            did(new Change(layer, frame, List.copyOf(parts)));
        }
        unfiltered = null;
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
