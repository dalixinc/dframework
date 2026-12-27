package com.dframework.dscribbler;

import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;

/**
 * Pictures on a page. Each is its own PNG, GIF or JPEG file beside the page's, named after it, and the page's text has a
 * marker where the picture goes:
 *
 * <pre>
 * 20261227-101500-002.txt              Bring this: [picture: 20261227-101500-002-picture-1.png] and a coat.
 * 20261227-101500-002-picture-1.png
 * </pre>
 *
 * <p>A marker counts only on the page its file is named after. Anything else in brackets is text.
 */
public final class Pictures {

    /** What a screen puts in its text where a picture is: Unicode's "object replacement character". */
    public static final char PLACE = '\uFFFC';

    private static final Pattern MARKER =
            Pattern.compile("\\[picture: ([^\\[\\]/\\\\\\r\\n]+)-picture-(\\d{1,9})\\.(png|gif|jpg)]");

    /** A piece of a page: some text, or the name of a picture's file. The other is {@code null}. */
    public record Piece(String text, String picture) {
    }

    private Pictures() {
    }

    /** What stands for this picture in a page's text. */
    public static String marker(String picture) {
        return "[picture: " + picture + "]";
    }

    /** The name a page's pictures start with: its file's, without the ending. */
    static String stem(Page page) {
        String name = page.path().getFileName().toString();
        return name.substring(0, name.length() - ".txt".length());
    }

    static String name(String stem, int number, String kind) {
        return stem + "-picture-" + number + "." + kind;
    }

    /** The number of this picture of this page, or -1 if the name isn't one of its pictures. */
    static int number(String stem, String file) {
        Matcher m = MARKER.matcher(marker(file));
        return m.matches() && m.group(1).equals(stem) ? Integer.parseInt(m.group(2)) : -1;
    }

    /** The text cut at its pictures, in order. {@code stem} is whose pictures count, or {@code null} for any page's. */
    static List<Piece> pieces(String stem, String text) {
        List<Piece> pieces = new ArrayList<>();
        int from = 0;
        Matcher m = MARKER.matcher(text);
        while (m.find()) {
            if (stem != null && !m.group(1).equals(stem)) {
                continue;
            }
            if (m.start() > from) {
                pieces.add(new Piece(text.substring(from, m.start()), null));
            }
            String marker = m.group();
            pieces.add(new Piece(null, marker.substring("[picture: ".length(), marker.length() - 1)));
            from = m.end();
        }
        if (from < text.length()) {
            pieces.add(new Piece(text.substring(from), null));
        }
        return pieces;
    }

    /** "png", "gif" or "jpg", from how the data starts, whatever its file was called; {@code null} for anything else. */
    static String kind(byte[] data) {
        if (startsWith(data, 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n')) {
            return "png";
        }
        if (startsWith(data, 'G', 'I', 'F', '8')) {
            return "gif";
        }
        return startsWith(data, 0xFF, 0xD8, 0xFF) ? "jpg" : null;
    }

    /**
     * A photo the right way up. A phone often stores one sideways, with a note of how to turn it (its EXIF
     * orientation), which browsers follow and Java doesn't. The file is left as it is.
     *
     * @return the picture turned, or {@code null} if it needs no turning, to be shown from its data
     */
    public static BufferedImage upright(byte[] data) {
        int how = orientation(data);
        if (how < 2 || how > 8) {
            return null;
        }
        BufferedImage stored;
        try {
            stored = ImageIO.read(new ByteArrayInputStream(data));
        } catch (IOException e) {
            return null;   // the screen may still be able to show it
        }
        if (stored == null) {
            return null;
        }
        int w = stored.getWidth();
        int h = stored.getHeight();
        AffineTransform turn = switch (how) {
            case 2 -> new AffineTransform(-1, 0, 0, 1, w, 0);
            case 3 -> new AffineTransform(-1, 0, 0, -1, w, h);
            case 4 -> new AffineTransform(1, 0, 0, -1, 0, h);
            case 5 -> new AffineTransform(0, 1, 1, 0, 0, 0);
            case 6 -> new AffineTransform(0, 1, -1, 0, h, 0);
            case 7 -> new AffineTransform(0, -1, -1, 0, h, w);
            default -> new AffineTransform(0, -1, 1, 0, 0, w);
        };
        BufferedImage turned = new BufferedImage(how < 5 ? w : h, how < 5 ? h : w, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = turned.createGraphics();
        g.drawImage(stored, turn, null);
        g.dispose();
        return turned;
    }

    /** A JPEG's EXIF orientation, 1 to 8, or 1 if it doesn't say. */
    static int orientation(byte[] data) {
        if (!"jpg".equals(kind(data))) {
            return 1;
        }
        try {
            ByteBuffer in = ByteBuffer.wrap(data);
            int at = 2;
            while ((in.get(at) & 0xFF) == 0xFF && (in.get(at + 1) & 0xFF) != 0xDA) {   // DA: the picture itself
                int length = in.getShort(at + 2) & 0xFFFF;
                if ((in.get(at + 1) & 0xFF) == 0xE1 && in.getInt(at + 4) == 0x45786966) {   // "Exif"
                    int start = at + 10;
                    in.order(in.getShort(start) == 0x4949 ? ByteOrder.LITTLE_ENDIAN : ByteOrder.BIG_ENDIAN);
                    int entries = start + in.getInt(start + 4);
                    for (int i = 0; i < (in.getShort(entries) & 0xFFFF); i++) {
                        int entry = entries + 2 + 12 * i;
                        if (in.getShort(entry) == 0x0112) {
                            return in.getShort(entry + 8);
                        }
                    }
                    return 1;
                }
                at += 2 + length;
            }
        } catch (IndexOutOfBoundsException e) {
            // cut short or damaged: it doesn't say
        }
        return 1;
    }

    private static boolean startsWith(byte[] data, int... start) {
        if (data.length < start.length) {
            return false;
        }
        for (int i = 0; i < start.length; i++) {
            if ((data[i] & 0xFF) != start[i]) {
                return false;
            }
        }
        return true;
    }

    /**
     * A picture from the clipboard as a PNG.
     *
     * @param argb its pixels, row by row
     */
    public static byte[] png(int width, int height, int[] argb) throws IOException {
        boolean blank = true;
        for (int pixel : argb) {
            blank &= pixel >>> 24 == 0;
        }
        // Some Windows programs leave every pixel's opacity at 0, and mean a picture that's all there.
        BufferedImage image = new BufferedImage(width, height,
                blank ? BufferedImage.TYPE_INT_RGB : BufferedImage.TYPE_INT_ARGB);
        image.setRGB(0, 0, width, height, argb, 0, width);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        if (!ImageIO.write(image, "png", out)) {
            throw new IOException("This Java can't write PNG pictures.");
        }
        return out.toByteArray();
    }

    /**
     * Whether to paste the clipboard's text when it may hold a picture too. A spreadsheet offers both and means the
     * text; a browser's Copy Image may add the picture's address, and means the picture.
     */
    public static boolean pasteText(String text, boolean pictureToo) {
        return text != null && !text.isEmpty()
                && !(pictureToo && (text.isBlank() || text.strip().matches("(?i)(https?|file|data):\\S+")));
    }

    /** What to ask before a picture, or several, are taken off the page. */
    public static String removeQuestion(int count) {
        return count == 1 ? "Remove this picture from the page?" : "Remove these " + count + " pictures from the page?";
    }
}
