package com.dframework.dpaint;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.Arrays;
import java.util.List;
import java.util.function.UnaryOperator;
import java.util.stream.IntStream;

/**
 * Everything a picture is: its layers, from the bottom one up, and its frames if it's animated.
 *
 * @param delays how long each frame is shown, in hundredths of a second, or empty if it isn't an animation
 * @param loops  how often it's played again after the first time: 0 for ever, and less than 0 never
 */
public record Picture(int width, int height, List<Layer> layers, List<Integer> delays, int loops) {

    /** The most pixels in all its layers and frames together. */
    public static final long MOST_HELD = 150_000_000;
    /** The most layers. */
    public static final int MOST_LAYERS = 50;
    /** What the bottom layer is called to begin with. */
    static final String BACKGROUND = "Background";

    public Picture {
        layers = List.copyOf(layers);
        delays = List.copyOf(delays);
    }

    /** One layer, and no animation. */
    public static Picture of(BufferedImage image) {
        BufferedImage own = argb(image);
        return new Picture(own.getWidth(), own.getHeight(),
                List.of(new Layer(BACKGROUND, true, 100, isSolid(own), List.of(own))), List.of(), 0);
    }

    /** The same image if it's already in the form that layers use, or else a copy that is. */
    static BufferedImage argb(BufferedImage image) {
        if (image.getType() == BufferedImage.TYPE_INT_ARGB) {
            return image;
        }
        BufferedImage own = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = own.createGraphics();
        g.drawImage(image, 0, 0, null);
        g.dispose();
        return own;
    }

    static BufferedImage copy(BufferedImage argb) {
        BufferedImage copy = new BufferedImage(argb.getWidth(), argb.getHeight(), BufferedImage.TYPE_INT_ARGB);
        int[] from = pixels(argb);
        System.arraycopy(from, 0, pixels(copy), 0, from.length);
        return copy;
    }

    static int[] pixels(BufferedImage argb) {
        return ((DataBufferInt) argb.getRaster().getDataBuffer()).getData();
    }

    /** Whether nothing shows through it. */
    static boolean isSolid(BufferedImage argb) {
        for (int pixel : pixels(argb)) {
            if (pixel >>> 24 != 0xFF) {
                return false;
            }
        }
        return true;
    }

    /** Whether it has frames. It can have only one so far. */
    public boolean isAnimation() {
        return !delays.isEmpty();
    }

    /** How many frames it has: 1 if it isn't an animation. */
    public int frames() {
        return Math.max(1, delays.size());
    }

    /** How long to show this frame, in milliseconds. Very short times are played as browsers do, ten a second. */
    public int milliseconds(int frame) {
        int hundredths = delays.isEmpty() ? 10 : delays.get(frame);
        return hundredths < 2 ? 100 : 10 * hundredths;
    }

    /** How many pixels its layers and frames hold. */
    long held() {
        return layers.stream().mapToLong(layer -> layer.pictures().size()).sum() * width * height;
    }

    static void checkHeld(long pixels) throws PaintException {
        if (pixels > MOST_HELD) {
            throw new PaintException("That's too much for one picture. All its layers and frames together can have "
                    + MOST_HELD / 1_000_000 + " million pixels.");
        }
    }

    Picture withFrames(List<Layer> chosen, List<Integer> times) {
        return new Picture(width, height, chosen, times, loops);
    }

    Picture withTiming(List<Integer> times, int repeats) {
        return new Picture(width, height, layers, times, repeats);
    }

    Picture withLayers(List<Layer> chosen) {
        return new Picture(width, height, chosen, delays, loops);
    }

    /** The same, with something done to every layer in every frame, which can change their size. */
    Picture each(int newWidth, int newHeight, UnaryOperator<BufferedImage> change) {
        return new Picture(newWidth, newHeight, layers.stream()
                .map(layer -> layer.withPictures(layer.pictures().stream().map(change).toList())).toList(), delays, loops);
    }

    /** The same, with more room to the right and below: white on paper, and nothing on other layers. */
    Picture enlarged(int wide, int high) {
        return new Picture(wide, high, layers.stream().map(layer -> layer.withPictures(layer.pictures().stream().map(each -> {
            BufferedImage larger = new BufferedImage(wide, high, BufferedImage.TYPE_INT_ARGB);
            int[] to = pixels(larger);
            if (layer.paper()) {
                Arrays.fill(to, 0xFF000000 | Studio.PAPER);
            }
            for (int y = 0; y < height; y++) {
                System.arraycopy(pixels(each), y * width, to, y * wide, width);
            }
            return larger;
        }).toList())).toList(), delays, loops);
    }

    /** What's seen in this frame. It can be the layer's own picture, so it's only to look at. */
    BufferedImage flat(int frame) {
        if (layers.size() == 1 && layers.getFirst().isPlain()) {
            return layers.getFirst().picture(frame);
        }
        BufferedImage flat = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        flatten(layers, frame, pixels(flat), new Area(0, 0, width, height));
        return flat;
    }

    /** Puts what's seen of these layers in this area, which is inside the picture, into these pixels. */
    void flatten(List<Layer> which, int frame, int[] to, Area area) {
        List<Layer> seen = which.stream().filter(layer -> layer.visible() && layer.opacity() > 0).toList();
        int[][] from = seen.stream().map(layer -> pixels(layer.picture(frame))).toArray(int[][]::new);
        int[] opacity = seen.stream().mapToInt(Layer::opacity).toArray();
        rows(area, row -> {
            int start = row * width + area.x();
            for (int at = start; at < start + area.width(); at++) {
                int pixel = 0;
                for (int i = 0; i < from.length; i++) {
                    int top = from[i][at];
                    int alpha = opacity[i] == 100 ? top >>> 24 : ((top >>> 24) * opacity[i] + 50) / 100;
                    pixel = alpha == 0xFF ? top | 0xFF000000 : Ink.over(pixel, top, alpha);
                }
                to[at] = pixel;
            }
        });
    }

    /** Does something to each row of an area: several at once, if there are enough of them to be worth it. */
    static void rows(Area area, java.util.function.IntConsumer row) {
        IntStream rows = IntStream.range(area.y(), area.y() + area.height());
        ((long) area.width() * area.height() > 100_000 ? rows.parallel() : rows).forEach(row);
    }
}
