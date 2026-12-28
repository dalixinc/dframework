package com.dframework.dpaint;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.font.LineMetrics;
import java.awt.font.TextLayout;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Text to put on a picture.
 *
 * @param font          a family's name, from {@link #fonts}
 * @param size          of the letters, in the picture's pixels
 * @param outline       how thick the line round each letter is, in pixels, or 0 for none
 * @param outlineColour as 0xRRGGBB
 */
public record Words(String text, String font, int size, boolean bold, boolean italic, int outline, int outlineColour) {

    /** The smallest letters. */
    public static final int SMALLEST = 6;
    /** The largest letters. */
    public static final int LARGEST = 500;
    /** The thickest line round them. */
    public static final int THICKEST_OUTLINE = 50;
    /** What's offered first. */
    public static final Words FIRST = new Words("", Font.SANS_SERIF, 36, false, false);

    private static final int LONGEST = 5_000;
    /** Java's own, which every computer has. */
    private static final List<String> ALWAYS = List.of(Font.SANS_SERIF, Font.SERIF, Font.MONOSPACED);

    public Words {
        text = text.replace("\r\n", "\n").replace('\r', '\n').replace("\t", "    ");
        size = Math.clamp(size, SMALLEST, LARGEST);
        outline = Math.clamp(outline, 0, THICKEST_OUTLINE);
        outlineColour &= 0xFFFFFF;
    }

    /** Words with no outline. If they're given one, it's red to begin with. */
    public Words(String text, String font, int size, boolean bold, boolean italic) {
        this(text, font, size, bold, italic, 0, 0xC62828);
    }

    /** The fonts on this computer. The first time takes a moment. */
    public static List<String> fonts() {
        List<String> fonts = new ArrayList<>(ALWAYS);
        for (String family : GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames(Locale.ENGLISH)) {
            if (!fonts.contains(family) && !family.equals(Font.DIALOG) && !family.equals(Font.DIALOG_INPUT)) {
                fonts.add(family);
            }
        }
        return fonts;
    }

    /** The font itself, at this size. */
    public Font asFont(float points) {
        return new Font(font, (bold ? Font.BOLD : 0) | (italic ? Font.ITALIC : 0), 1).deriveFont(points);
    }

    /** The words on nothing, just large enough for them. */
    BufferedImage draw(int colour) throws PaintException {
        if (text.isBlank()) {
            throw new PaintException("Type some words first.");
        }
        if (text.length() > LONGEST) {
            throw new PaintException(String.format(Locale.ROOT, "That's too long. The most is %,d letters.", LONGEST));
        }
        Font font = asFont(size);
        FontRenderContext how = new FontRenderContext(null, true, true);
        LineMetrics line = font.getLineMetrics("Ag", how);
        List<TextLayout> lines = new ArrayList<>();
        Rectangle2D space = null;
        String[] each = text.stripTrailing().split("\n");
        for (int i = 0; i < each.length; i++) {
            TextLayout layout = each[i].isBlank() ? null : new TextLayout(each[i], font, how);
            lines.add(layout);
            if (layout != null) {
                Rectangle2D ink = layout.getBounds();
                Rectangle2D here = new Rectangle2D.Double(Math.min(0, ink.getX()), i * line.getHeight() + Math.min(0,
                        line.getAscent() + ink.getY()), Math.max(layout.getAdvance(), ink.getMaxX()) - Math.min(0, ink.getX()),
                        Math.max(line.getHeight(), ink.getHeight()));
                space = space == null ? here : space.createUnion(here);
            }
        }
        int left = (int) Math.floor(space.getX()) - 1 - outline;
        int top = (int) Math.floor(space.getY()) - 1 - outline;
        long wide = (long) Math.ceil(space.getMaxX()) + 1 + outline - left;
        long high = (long) Math.ceil(space.getMaxY()) + 1 + outline - top;
        if (wide * high > PictureFile.MOST_PIXELS) {
            throw new PaintException("Those words take up too much room at that size.");
        }
        BufferedImage drawn = new BufferedImage((int) wide, (int) high, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = drawn.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        if (outline > 0) {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            g.setColor(new Color(outlineColour));
            g.setStroke(new BasicStroke(2f * outline, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            for (int i = 0; i < lines.size(); i++) {
                if (lines.get(i) != null) {   // half of the line is under the letters, which are drawn next
                    g.draw(lines.get(i).getOutline(AffineTransform.getTranslateInstance(-left,
                            -top + i * line.getHeight() + line.getAscent())));
                }
            }
        }
        g.setColor(new Color(colour));
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i) != null) {
                lines.get(i).draw(g, -left, -top + i * line.getHeight() + line.getAscent());
            }
        }
        g.dispose();
        return drawn;
    }
}
