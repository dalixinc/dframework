package com.dframework.office.verba;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Pictures as large as the screen shows them, ready to draw. Only the ones near what's on the screen are kept, as a small
 * file can have many pictures that would fill the memory. A large one is read in the background, so that nothing waits for
 * it. Everything but that reading is for the screen's own thread.
 *
 * @param <T> a toolkit's own kind of picture
 */
public final class PictureCache<T> {

    /** One that's ready, or damaged if there's no picture. */
    public record Ready<T>(T picture) {
        public boolean damaged() {
            return picture == null;
        }
    }

    /** A picture this large, in pixels, is read in the background. */
    private static final int LARGE = 1_000_000;

    private record Size(PictureData data, int width, int height) {
    }

    /** One at a time, as each can need a lot of memory while it's read. */
    private static final ExecutorService READING = reading();

    private final Function<BufferedImage, T> make;
    private final Consumer<Runnable> onScreen;
    private final Runnable arrived;
    /** Null for one that's being read. */
    private final Map<Size, Ready<T>> kept = new HashMap<>();
    private volatile Set<PictureData> near = Set.of();
    private double scale;

    /**
     * @param onScreen runs something on the screen's thread
     * @param arrived  draws the screen again, as there's a picture that wasn't ready before
     */
    public PictureCache(Function<BufferedImage, T> make, Consumer<Runnable> onScreen, Runnable arrived) {
        this.make = make;
        this.onScreen = onScreen;
        this.arrived = arrived;
    }

    private static ExecutorService reading() {
        ThreadPoolExecutor one = new ThreadPoolExecutor(1, 1, 5, TimeUnit.SECONDS, new LinkedBlockingQueue<>(), work -> {
            Thread thread = new Thread(work, "dverba-pictures");
            thread.setDaemon(true);
            return thread;
        });
        one.allowCoreThreadTimeOut(true);
        return one;
    }

    /** Says which pictures are near what's shown, and how large everything is. The rest are let go. */
    public void near(Set<PictureData> now, double scaleNow) {
        near = Set.copyOf(now);
        kept.keySet().removeIf(size -> scale != scaleNow || !near.contains(size.data()));
        scale = scaleNow;
    }

    int size() {
        return kept.size();
    }

    /** The picture this many pixels large, or null if it isn't ready yet. It's no larger than it really is, so it can have to be stretched. */
    public Ready<T> at(PictureData data, double wide, double high) {
        Size size = size(data, wide, high);
        if (kept.containsKey(size)) {
            return kept.get(size);
        }
        if ((long) data.width() * data.height() < LARGE) {
            Ready<T> ready = read(size);
            kept.put(size, ready);
            return ready;
        }
        kept.put(size, null);
        READING.execute(() -> {
            if (!near.contains(data)) {
                onScreen.accept(() -> kept.remove(size, null));   // it's gone by already
                return;
            }
            Ready<T> ready = read(size);
            onScreen.accept(() -> {
                if (kept.containsKey(size)) {
                    kept.put(size, ready);
                    arrived.run();
                }
            });
        });
        return null;
    }

    private static Size size(PictureData data, double wide, double high) {
        double scale = Math.min(1, Math.max(wide / data.width(), high / data.height()));
        return new Size(data, Math.max(1, (int) Math.round(data.width() * scale)), Math.max(1, (int) Math.round(data.height() * scale)));
    }

    private Ready<T> read(Size size) {
        BufferedImage image = scaled(size.data(), size.width(), size.height());
        return new Ready<>(image == null ? null : make.apply(image));
    }

    /** A picture this large, for printing, or null if it's damaged. */
    public static BufferedImage once(PictureData data, double wide, double high) {
        Size size = size(data, wide, high);
        return scaled(data, size.width(), size.height());
    }

    private static BufferedImage scaled(PictureData data, int width, int height) {
        BufferedImage now = data.read(width, height);
        // Halving it as often as it takes keeps fine lines, which one large step would lose.
        while (now != null && (now.getWidth() != width || now.getHeight() != height || now.getType() != BufferedImage.TYPE_INT_ARGB_PRE)) {
            int w = Math.max(width, now.getWidth() / 2);
            int h = Math.max(height, now.getHeight() / 2);
            BufferedImage next = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB_PRE);
            Graphics2D g = next.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(now, 0, 0, w, h, null);
            g.dispose();
            now = next;
        }
        return now;
    }
}
