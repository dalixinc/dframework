package com.dframework.dpaint;

import com.dframework.dpaint.PictureFile.Opened;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.List;

/** The clipboard, as each desktop toolkit has it. Tests have their own. */
public interface Clip {

    /** What to say when there's nothing to paste. */
    String NO_PICTURE = "There's no picture on the clipboard. Copy one first, or open a file instead.";

    /** Puts a picture there, for DPaint and for other programs. */
    void put(BufferedImage image) throws PaintException;

    /** The pictures there: usually one, or more if several files were copied. It says why if there are none. */
    List<Opened> take() throws PaintException;

    /** A picture that isn't from a file. */
    static Opened picture(BufferedImage image) throws PaintException {
        PictureFile.check(image.getWidth(), image.getHeight());
        BufferedImage own = Picture.argb(image);
        int[] pixels = Picture.pixels(own);
        if (Arrays.stream(pixels).allMatch(pixel -> pixel >>> 24 == 0) && Arrays.stream(pixels).anyMatch(pixel -> pixel != 0)) {
            // Some Windows programs leave out how solid it is, which would make a screenshot invisible.
            BufferedImage solid = new BufferedImage(own.getWidth(), own.getHeight(), BufferedImage.TYPE_INT_ARGB);
            Arrays.setAll(Picture.pixels(solid), at -> 0xFF000000 | pixels[at]);
            own = solid;
        }
        return new Opened(Picture.of(own), "");
    }

    /** How to give it to other programs. On Windows, see-through parts can come out black, so there they're white. */
    static BufferedImage forOthers(BufferedImage image, boolean windows) {
        if (!windows || Picture.isSolid(Picture.argb(image))) {
            return image;
        }
        BufferedImage white = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = white.createGraphics();
        g.drawImage(image, 0, 0, Color.WHITE, null);
        g.dispose();
        return white;
    }

    /** Whether this computer runs Windows. */
    static boolean isWindows() {
        return System.getProperty("os.name", "").startsWith("Windows");
    }
}
