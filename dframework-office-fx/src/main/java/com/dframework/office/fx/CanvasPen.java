package com.dframework.office.fx;

import com.dframework.office.verba.Look;
import com.dframework.office.verba.Pen;
import com.dframework.office.verba.PictureCache.Ready;
import com.dframework.office.verba.PictureData;
import com.dframework.office.verba.Typeface;
import java.util.List;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;

/** Draws a page on the screen. */
final class CanvasPen implements Pen {

    /** Where pictures come from. */
    interface Pictures {
        /** Null if it isn't ready yet. */
        Ready<Image> at(PictureData data, double wide, double high);
    }

    private final GraphicsContext g;
    private final Pictures pictures;

    /** @param g in points, from the top left of the page */
    CanvasPen(GraphicsContext g, Pictures pictures) {
        this.g = g;
        this.pictures = pictures;
    }

    static Color colour(int rgb) {
        return Color.rgb(rgb >> 16 & 0xFF, rgb >> 8 & 0xFF, rgb & 0xFF);
    }

    @Override
    public void words(List<Word> words, Typeface face, Look look, double base) {
        g.setFill(colour(look.colour()));
        g.setFont(FxFonts.font(face, look.size()));
        for (Word word : words) {
            if (word.text().isBlank()) {
                continue;
            }
            if (face.lean()) {
                g.save();
                g.transform(1, 0, -0.2, 1, word.x(), base);
                g.fillText(word.text(), 0, 0);
                g.restore();
            } else {
                g.fillText(word.text(), word.x(), base);
            }
            if (face.thicken()) {
                g.fillText(word.text(), word.x() + look.size() / 30, base);
            }
        }
    }

    @Override
    public void box(double x, double y, double wide, double high, int colour) {
        g.setFill(colour(colour));
        g.fillRect(x, y, wide, high);
    }

    @Override
    public boolean picture(PictureData data, double x, double y, double wide, double high) {
        Ready<Image> ready = pictures.at(data, wide, high);
        if (ready == null) {
            box(x, y, wide, high, 0xEDEDED);   // it's being read
            return true;
        }
        if (ready.damaged()) {
            return false;
        }
        g.drawImage(ready.picture(), x, y, wide, high);
        return true;
    }
}
