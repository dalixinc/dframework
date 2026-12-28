package com.dframework.dpaint;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;

/** Changes to how a picture looks, all made together. Each is 0 to leave it as it is. */
public record Filters(Map<Filters.Kind, Integer> amounts) {

    /** No change. */
    public static final Filters NONE = new Filters(Map.of());

    /** Something about the picture that can be changed. */
    public enum Kind implements Amount {
        BRIGHTNESS("Brightness", -100, 100),
        CONTRAST("Contrast", -100, 100),
        /** At the least there's no colour left: black and white. */
        COLOUR("Colour", -100, 100),
        /** In pixels. */
        BLUR("Blur", 0, 30),
        SHARPEN("Sharpen", 0, 100),
        /** Blocks this many pixels wide, each of one colour. */
        PIXELATE("Pixelate", 0, 100),
        /** Brown, like an old photo. */
        SEPIA("Sepia", 0, 100);

        private final String label;
        private final int least;
        private final int most;

        Kind(String label, int least, int most) {
            this.label = label;
            this.least = least;
            this.most = most;
        }

        @Override
        public String label() {
            return label;
        }

        @Override
        public int least() {
            return least;
        }

        @Override
        public int most() {
            return most;
        }

        /** Which changes nothing. */
        @Override
        public int first() {
            return 0;
        }
    }

    public Filters {
        Map<Kind, Integer> tidy = new EnumMap<>(Kind.class);
        amounts.forEach((kind, amount) -> {
            int within = Math.clamp(amount, kind.least(), kind.most());
            if (within != 0 && !(kind == Kind.PIXELATE && within == 1)) {   // blocks of one pixel change nothing
                tidy.put(kind, within);
            }
        });
        amounts = Map.copyOf(tidy);
    }

    public int amount(Kind kind) {
        return amounts.getOrDefault(kind, 0);
    }

    public Filters with(Kind kind, int amount) {
        Map<Kind, Integer> now = new EnumMap<>(Kind.class);
        now.putAll(amounts);
        now.put(kind, amount);
        return new Filters(now);
    }

    /** Whether it leaves everything as it is. */
    public boolean isNone() {
        return amounts.isEmpty();
    }

    /** Changes this area, which is inside the picture. */
    void apply(int[] pixels, int width, int height, Area area) {
        if (amount(Kind.BLUR) > 0) {
            int[] soft = blurred(pixels, width, height, area, amount(Kind.BLUR));
            Picture.rows(area, y -> System.arraycopy(soft, (y - area.y()) * area.width(), pixels, y * width + area.x(),
                    area.width()));
        }
        if (amount(Kind.SHARPEN) > 0) {
            int[] soft = blurred(pixels, width, height, area, 1);
            double more = amount(Kind.SHARPEN) / 50.0;
            Picture.rows(area, y -> {
                for (int x = 0; x < area.width(); x++) {
                    int at = y * width + area.x() + x;
                    int one = pixels[at];
                    int other = soft[(y - area.y()) * area.width() + x];
                    int sharp = one >>> 24;
                    for (int shift = 16; shift >= 0; shift -= 8) {
                        int value = one >> shift & 0xFF;
                        sharp = sharp << 8 | whole(value + more * (value - (other >> shift & 0xFF)));
                    }
                    pixels[at] = sharp;
                }
            });
        }
        if (amount(Kind.PIXELATE) > 0) {
            pixelate(pixels, width, area, amount(Kind.PIXELATE));
        }
        if (amount(Kind.BRIGHTNESS) != 0 || amount(Kind.CONTRAST) != 0 || amount(Kind.COLOUR) != 0) {
            tone(pixels, width, area);
        }
        if (amount(Kind.SEPIA) > 0) {
            sepia(pixels, width, area, amount(Kind.SEPIA) / 100.0);
        }
    }

    /** Each block becomes the average of its pixels. See-through ones count for less. */
    private static void pixelate(int[] pixels, int width, Area area, int side) {
        for (int top = area.y(); top < area.y() + area.height(); top += side) {
            int bottom = Math.min(top + side, area.y() + area.height());
            for (int left = area.x(); left < area.x() + area.width(); left += side) {
                int right = Math.min(left + side, area.x() + area.width());
                long alpha = 0;
                long red = 0;
                long green = 0;
                long blue = 0;
                for (int y = top; y < bottom; y++) {
                    for (int at = y * width + left; at < y * width + right; at++) {
                        int one = pixels[at] >>> 24;
                        alpha += one;
                        red += (long) one * (pixels[at] >> 16 & 0xFF);
                        green += (long) one * (pixels[at] >> 8 & 0xFF);
                        blue += (long) one * (pixels[at] & 0xFF);
                    }
                }
                long count = (long) (bottom - top) * (right - left);
                int block = alpha == 0 ? 0 : (int) ((alpha + count / 2) / count << 24 | (red + alpha / 2) / alpha << 16
                        | (green + alpha / 2) / alpha << 8 | (blue + alpha / 2) / alpha);
                for (int y = top; y < bottom; y++) {
                    Arrays.fill(pixels, y * width + left, y * width + right, block);
                }
            }
        }
    }

    private static void sepia(int[] pixels, int width, Area area, double much) {
        Picture.rows(area, y -> {
            for (int at = y * width + area.x(); at < y * width + area.x() + area.width(); at++) {
                int pixel = pixels[at];
                int red = pixel >> 16 & 0xFF;
                int green = pixel >> 8 & 0xFF;
                int blue = pixel & 0xFF;
                // The usual sums for sepia.
                double newRed = Math.min(255, 0.393 * red + 0.769 * green + 0.189 * blue);
                double newGreen = Math.min(255, 0.349 * red + 0.686 * green + 0.168 * blue);
                double newBlue = Math.min(255, 0.272 * red + 0.534 * green + 0.131 * blue);
                pixels[at] = pixel & 0xFF000000 | whole(red + much * (newRed - red)) << 16
                        | whole(green + much * (newGreen - green)) << 8 | whole(blue + much * (newBlue - blue));
            }
        });
    }

    private static int whole(double value) {
        return Math.clamp(Math.round(value), 0, 255);
    }

    private void tone(int[] pixels, int width, Area area) {
        double contrast = Math.pow(1 + amount(Kind.CONTRAST) / 100.0, 2);
        double brighter = 1.5 * amount(Kind.BRIGHTNESS);
        double colour = 1 + amount(Kind.COLOUR) / 100.0;
        Picture.rows(area, y -> {
            for (int at = y * width + area.x(); at < y * width + area.x() + area.width(); at++) {
                int pixel = pixels[at];
                double grey = Ink.light(pixel);
                int now = pixel >>> 24;
                for (int shift = 16; shift >= 0; shift -= 8) {
                    double value = grey + colour * ((pixel >> shift & 0xFF) - grey);
                    now = now << 8 | whole((value - 127.5) * contrast + 127.5 + brighter);
                }
                pixels[at] = now;
            }
        });
    }

    // ---- blurring ---------------------------------------------------------------------------

    /**
     * The area, blurred. Each pixel becomes the average of those around it, three times over, which is close to a true
     * blur and takes no longer for a large one. The picture just outside the area is counted too.
     */
    static int[] blurred(int[] pixels, int width, int height, Area area, int reach) {
        int pad = 3 * reach;
        Area wide = new Area(area.x() - pad, area.y() - pad, area.width() + 2 * pad, area.height() + 2 * pad)
                .within(width, height);
        // Across the rows, turned on its side as it goes; then the same again, which turns it back.
        int[] turned = across(pixels, wide.y() * width + wide.x(), width, wide.width(), wide.height(), reach, true);
        int[] soft = across(turned, 0, wide.height(), wide.height(), wide.width(), reach, false);
        int[] part = new int[area.width() * area.height()];
        for (int y = 0; y < area.height(); y++) {
            System.arraycopy(soft, (y + area.y() - wide.y()) * wide.width() + area.x() - wide.x(), part, y * area.width(),
                    area.width());
        }
        return part;
    }

    /** See-through pixels count for less, so in between the two passes each colour is multiplied by its alpha. */
    private static int[] across(int[] from, int start, int step, int length, int rows, int reach, boolean first) {
        int[] turned = new int[length * rows];
        Picture.rows(new Area(0, 0, length, rows), row -> {
            int[][] channels = new int[4][length];
            int[] spare = new int[length];
            for (int i = 0; i < length; i++) {
                int pixel = from[start + row * step + i];
                int alpha = pixel >>> 24;
                channels[0][i] = alpha << 6;   // six more bits, so that rounding doesn't show
                for (int channel = 1; channel < 4; channel++) {
                    int value = pixel >> 24 - 8 * channel & 0xFF;
                    channels[channel][i] = first ? ((value * alpha << 6) + 127) / 255 : value << 6;
                }
            }
            for (int[] channel : channels) {
                average(channel, spare, reach);
                average(spare, channel, reach);
                average(channel, spare, reach);
                System.arraycopy(spare, 0, channel, 0, length);
            }
            for (int i = 0; i < length; i++) {
                int pixel = channels[0][i] + 32 >> 6;
                for (int channel = 1; channel < 4; channel++) {
                    int value = first || channels[0][i] == 0 ? channels[channel][i] + 32 >> 6
                            : Math.min(255, (int) ((channels[channel][i] * 255L + channels[0][i] / 2) / channels[0][i]));
                    pixel = pixel << 8 | value;
                }
                turned[i * rows + row] = pixel;
            }
        });
        return turned;
    }

    private static void average(int[] from, int[] to, int reach) {
        int last = from.length - 1;
        int count = 2 * reach + 1;
        long sum = 0;
        for (int i = -reach; i <= reach; i++) {
            sum += from[Math.clamp(i, 0, last)];
        }
        for (int i = 0; i <= last; i++) {
            to[i] = (int) ((sum + reach) / count);
            sum += from[Math.min(last, i + reach + 1)] - from[Math.max(0, i - reach)];
        }
    }
}
