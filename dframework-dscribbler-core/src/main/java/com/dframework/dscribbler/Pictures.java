package com.dframework.dscribbler;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;

/**
 * Pictures on a page. Each is its own PNG or GIF file beside the page's, named after it, and the page's text has a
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
            Pattern.compile("\\[picture: ([^\\[\\]/\\\\\\r\\n]+)-picture-(\\d{1,9})\\.(png|gif)]");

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

    /** "png" or "gif", from how the data starts, whatever its file was called; {@code null} for anything else. */
    static String kind(byte[] data) {
        if (startsWith(data, 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n')) {
            return "png";
        }
        return startsWith(data, 'G', 'I', 'F', '8') ? "gif" : null;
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
