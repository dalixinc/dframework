package com.dframework.dpaint;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;

/**
 * The picture that's open, and everything that's done to it. The screen passes on where the pointer is, in the picture's
 * own pixels: {@link #press}, {@link #drag}, then {@link #release} or {@link #cancel}. Each answers with the area to show
 * again, so a line or shape is seen as it's drawn. Use it from one thread.
 */
public final class Studio {

    /** What a new picture's size is, until another is chosen. */
    public static final int USUAL_WIDTH = 800;
    /** What a new picture's size is, until another is chosen. */
    public static final int USUAL_HEIGHT = 600;
    /** The eraser's colour, and a new picture's. */
    public static final int PAPER = 0xFFFFFF;
    /** The most pixels kept for undo. The last change can always be undone. */
    private static final long MOST_KEPT = 60_000_000;
    /** Far enough outside any picture. */
    private static final double FAR = 30_000;

    /** A change that can be undone: either part of the picture, or a whole one of another size. */
    private static final class Change {
        private final Tiles part;
        private BufferedImage whole;

        Change(Tiles part, BufferedImage whole) {
            this.part = part;
            this.whole = whole;
        }

        long size() {
            return part != null ? part.size() : (long) whole.getWidth() * whole.getHeight();
        }
    }

    private BufferedImage image;
    private int[] pixels;
    private final Deque<Change> undo = new ArrayDeque<>();
    private final Deque<Change> redo = new ArrayDeque<>();
    /** The last change when it was saved, or null if that was before any. */
    private Change savedAt;
    /** Whether what was saved can still be reached by undo or redo. */
    private boolean savedKept = true;

    /** What's being drawn with, or null when nothing is. */
    private Brush brush;
    private Tiles drawing;
    private double startX;
    private double startY;
    private double lastX;
    private double lastY;
    private Area shape = Area.NONE;
    private Area marked = Area.NONE;

    /** A blank picture of the usual size. */
    public Studio() {
        show(blank(USUAL_WIDTH, USUAL_HEIGHT));
    }

    private static BufferedImage blank(int width, int height) {
        BufferedImage blank = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Arrays.fill(((DataBufferInt) blank.getRaster().getDataBuffer()).getData(), 0xFF000000 | PAPER);
        return blank;
    }

    private void show(BufferedImage now) {
        image = now;
        pixels = ((DataBufferInt) now.getRaster().getDataBuffer()).getData();
        marked = Area.NONE;
        brush = null;
        drawing = null;
    }

    // ---- the picture ------------------------------------------------------------------------

    /** The picture. It changes as it's drawn on, and is another one after a crop or a scale. */
    public BufferedImage image() {
        return image;
    }

    public int width() {
        return image.getWidth();
    }

    public int height() {
        return image.getHeight();
    }

    /** All of it. */
    public Area all() {
        return new Area(0, 0, width(), height());
    }

    /** An area's pixels, row by row, each as alpha, red, green and blue. */
    public int[] pixels(Area area) {
        Area part = area.within(width(), height());
        int[] copy = new int[part.width() * part.height()];
        for (int row = 0; row < part.height(); row++) {
            System.arraycopy(pixels, (part.y() + row) * width() + part.x(), copy, row * part.width(), part.width());
        }
        return copy;
    }

    /** Starts a blank picture. */
    public void start(int width, int height) throws PaintException {
        PictureFile.check(width, height);
        begin(blank(width, height));
    }

    /** Puts a picture that's been opened in place of this one. */
    public void open(PictureFile.Opened opened) {
        begin(opened.image());
    }

    private void begin(BufferedImage picture) {
        BufferedImage own = picture;
        if (picture.getType() != BufferedImage.TYPE_INT_ARGB) {
            own = new BufferedImage(picture.getWidth(), picture.getHeight(), BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = own.createGraphics();
            g.drawImage(picture, 0, 0, null);
            g.dispose();
        }
        undo.clear();
        redo.clear();
        savedAt = null;
        savedKept = true;
        show(own);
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

    // ---- drawing ----------------------------------------------------------------------------

    /** The pointer goes down here. */
    public Area press(Brush with, double x, double y) {
        Area again = cancel();
        brush = with;
        startX = lastX = near(x);
        startY = lastY = near(y);
        shape = Area.NONE;
        if (with.tool() == Tool.CROP) {
            marked = Area.NONE;
            return again;
        }
        drawing = new Tiles(width(), height());
        if (with.tool() == Tool.FILL) {
            Area filled = fill();
            brush = null;
            return again.and(filled);
        }
        return again.and(draw(startX, startY));
    }

    /** The pointer moves, still down, through these places: x, y, x, y and so on. */
    public Area drag(double... places) {
        if (brush == null || places.length < 2) {
            return Area.NONE;
        }
        if (brush.tool() != Tool.PENCIL && brush.tool() != Tool.ERASER) {
            return draw(near(places[places.length - 2]), near(places[places.length - 1]));
        }
        Area drawn = Area.NONE;
        for (int i = 0; i + 1 < places.length; i += 2) {
            drawn = drawn.and(draw(near(places[i]), near(places[i + 1])));
        }
        return drawn;
    }

    /** The pointer comes up: what was drawn is now part of the picture. */
    public void release() {
        if (brush != null && brush.tool() != Tool.CROP) {
            commit();
        }
        brush = null;
        drawing = null;
    }

    /** Forgets what's being drawn, or the part that's marked. */
    public Area cancel() {
        Area again = Area.NONE;
        if (brush != null && drawing != null) {
            again = drawing.swap(pixels);
        }
        marked = Area.NONE;
        brush = null;
        drawing = null;
        return again;
    }

    private void commit() {
        drawing.finish();
        if (drawing.differs(pixels)) {
            did(new Change(drawing, null));
        }
        drawing = null;
    }

    private static double near(double place) {
        return Double.isNaN(place) ? 0 : Math.clamp(place, -FAR, FAR);
    }

    private Area draw(double x, double y) {
        Area drawn = switch (brush.tool()) {
            case PENCIL -> stroke(lastX, lastY, x, y, brush.colour());
            case ERASER -> stroke(lastX, lastY, x, y, PAPER);
            case LINE -> {
                drawing.restore(pixels);
                Area was = shape;
                shape = stroke(startX, startY, x, y, brush.colour());
                yield was.and(shape);
            }
            case RECTANGLE, ELLIPSE -> {
                drawing.restore(pixels);
                Area was = shape;
                shape = shape(Area.between(startX, startY, x, y));
                yield was.and(shape);
            }
            case CROP -> {
                marked = Area.between(startX, startY, x, y).within(width(), height());
                yield Area.NONE;
            }
            case FILL -> Area.NONE;
        };
        lastX = x;
        lastY = y;
        return drawn;
    }

    /** A straight line with round ends. Each pixel is covered by how near its middle is. */
    private Area stroke(double x1, double y1, double x2, double y2, int colour) {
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
                    drawing.cover(pixels, x, y, amount, colour);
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
        Graphics2D g = image.createGraphics();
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
        int x = (int) Math.floor(startX);
        int y = (int) Math.floor(startY);
        if (x < 0 || y < 0 || x >= width() || y >= height()) {
            return Area.NONE;
        }
        if (pixels[y * width() + x] == (0xFF000000 | brush.colour())) {
            return Area.NONE;   // it's that colour already
        }
        Filler filler = new Filler(pixels, width(), height(), x, y);
        drawing.keep(pixels, filler.area());
        filler.fill(brush.colour());
        commit();
        return filler.area();
    }

    // ---- the whole picture ------------------------------------------------------------------

    /** The part that's marked to keep, or {@link Area#NONE}. */
    public Area marked() {
        return marked;
    }

    /** Keeps only the marked part. */
    public Area crop() throws PaintException {
        Area keep = marked;
        if (keep.isEmpty()) {
            throw new PaintException("Mark the part to keep first: choose Crop, and drag across the picture.");
        }
        cancel();
        BufferedImage part = new BufferedImage(keep.width(), keep.height(), BufferedImage.TYPE_INT_ARGB);
        int[] to = ((DataBufferInt) part.getRaster().getDataBuffer()).getData();
        System.arraycopy(pixels(keep), 0, to, 0, to.length);
        return replace(part);
    }

    /** Makes the picture this size, smoothly. */
    public Area scale(int width, int height) throws PaintException {
        PictureFile.check(width, height);
        cancel();
        if (width == width() && height == height()) {
            return Area.NONE;
        }
        // Halving first, as often as it takes, counts every pixel. One big step would skip some.
        BufferedImage now = image;
        while (now.getWidth() > 2 * width || now.getHeight() > 2 * height) {
            now = resized(now, Math.max(width, (now.getWidth() + 1) / 2), Math.max(height, (now.getHeight() + 1) / 2),
                    BufferedImage.TYPE_INT_ARGB_PRE, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        }
        return replace(resized(now, width, height, BufferedImage.TYPE_INT_ARGB, RenderingHints.VALUE_INTERPOLATION_BICUBIC));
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

    private Area replace(BufferedImage with) {
        did(new Change(null, image));
        show(with);
        return all();
    }

    // ---- undo and redo ----------------------------------------------------------------------

    private void did(Change change) {
        if (redo.contains(savedAt)) {
            savedKept = false;
        }
        redo.clear();
        undo.push(change);
        long kept = undo.stream().mapToLong(Change::size).sum();
        while (kept > MOST_KEPT && undo.size() > 1) {
            Change oldest = undo.removeLast();
            kept -= oldest.size();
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
        if (change.part != null) {
            return again.and(change.part.swap(pixels));
        }
        BufferedImage now = image;
        show(change.whole);
        change.whole = now;
        return all();
    }
}
