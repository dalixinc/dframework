package com.dframework.office.swing;

import com.dframework.office.verba.Look;
import com.dframework.office.verba.Pen;
import com.dframework.office.verba.PictureCache.Ready;
import com.dframework.office.verba.PictureData;
import com.dframework.office.verba.Typeface;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Draws a page with Swing, on the screen or on paper, in the fonts' own files, so that it's as it is in a PDF. */
final class SwingPen implements Pen {

    /** Where pictures come from. */
    interface Pictures {
        /** Null if it isn't ready yet. */
        Ready<BufferedImage> at(PictureData data, double wide, double high);
    }

    private static final Map<Typeface, Font> FONTS = new ConcurrentHashMap<>();

    private final Graphics2D g;
    private final Pictures pictures;

    /** @param g in points, from the top left of the page */
    SwingPen(Graphics2D g, Pictures pictures) {
        this.g = g;
        this.pictures = pictures;
        if (Toolkit.getDefaultToolkit().getDesktopProperty("awt.font.desktophints") instanceof Map<?, ?> hints) {
            g.addRenderingHints(hints);   // as the rest of the desktop has it
        } else {
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        }
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
    }

    private static Font font(Typeface face) {
        return FONTS.computeIfAbsent(face, each -> {
            Font font;
            try {
                Font[] all;
                if (each.file().isPresent()) {
                    all = Font.createFonts(each.file().get());
                } else {
                    try (InputStream in = each.stream()) {
                        all = Font.createFonts(in);
                    }
                }
                font = all[Math.min(each.index(), all.length - 1)];
            } catch (IOException | FontFormatException e) {
                font = new Font(each.family(), Font.PLAIN, 1);
            }
            return each.lean() ? font.deriveFont(AffineTransform.getShearInstance(-0.2, 0)) : font;
        });
    }

    @Override
    public void words(List<Word> words, Typeface face, Look look, double base) {
        g.setColor(new Color(look.colour()));
        g.setFont(font(face).deriveFont((float) look.size()));
        for (Word word : words) {
            if (!word.text().isBlank()) {
                g.drawString(word.text(), (float) word.x(), (float) base);
                if (face.thicken()) {
                    g.drawString(word.text(), (float) (word.x() + look.size() / 30), (float) base);
                }
            }
        }
    }

    @Override
    public void box(double x, double y, double wide, double high, int colour) {
        g.setColor(new Color(colour));
        g.fill(new Rectangle2D.Double(x, y, wide, high));
    }

    @Override
    public boolean picture(PictureData data, double x, double y, double wide, double high) {
        Ready<BufferedImage> ready = pictures.at(data, wide, high);
        if (ready == null) {
            box(x, y, wide, high, 0xEDEDED);   // it's being read
            return true;
        }
        if (ready.damaged()) {
            return false;
        }
        BufferedImage picture = ready.picture();
        g.drawImage(picture, new AffineTransform(wide / picture.getWidth(), 0, 0, high / picture.getHeight(), x, y), null);
        return true;
    }
}
