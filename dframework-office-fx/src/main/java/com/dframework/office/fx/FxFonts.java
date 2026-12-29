package com.dframework.office.fx;

import com.dframework.office.verba.Typeface;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javafx.scene.image.Image;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.text.Font;

/** The shared code's fonts and pictures, as JavaFX has them. */
final class FxFonts {

    private static final Map<Typeface, String> NAMES = new ConcurrentHashMap<>();
    private static final Map<String, Map<Double, Font>> SIZES = new ConcurrentHashMap<>();

    private FxFonts() {
    }

    /** From the font's own file, so that it's as it is in a PDF. */
    static Font font(Typeface face, double size) {
        String name = NAMES.computeIfAbsent(face, FxFonts::load);
        return SIZES.computeIfAbsent(name, each -> new ConcurrentHashMap<>()).computeIfAbsent(size, each -> new Font(name, each));
    }

    private static String load(Typeface face) {
        Font[] all = null;
        if (face.file().isPresent()) {
            all = Font.loadFonts(face.file().get().toURI().toString(), 12);
        } else {
            try (InputStream in = face.stream()) {
                all = Font.loadFonts(in, 12);
            } catch (IOException e) {
                all = null;
            }
        }
        return all == null || all.length == 0 ? face.family() : all[Math.min(face.index(), all.length - 1)].getName();
    }

    static Image image(BufferedImage image) {
        int wide = image.getWidth();
        int high = image.getHeight();
        BufferedImage ready = image;
        if (image.getType() != BufferedImage.TYPE_INT_ARGB_PRE) {
            ready = new BufferedImage(wide, high, BufferedImage.TYPE_INT_ARGB_PRE);
            java.awt.Graphics2D g = ready.createGraphics();
            g.drawImage(image, 0, 0, null);
            g.dispose();
        }
        WritableImage made = new WritableImage(wide, high);
        made.getPixelWriter().setPixels(0, 0, wide, high, PixelFormat.getIntArgbPreInstance(), ((DataBufferInt) ready.getRaster().getDataBuffer()).getData(), 0, wide);
        return made;
    }
}
