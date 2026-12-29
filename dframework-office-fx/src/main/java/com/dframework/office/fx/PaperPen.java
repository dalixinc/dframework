package com.dframework.office.fx;

import com.dframework.office.verba.Look;
import com.dframework.office.verba.PageLayout;
import com.dframework.office.verba.PageSetup;
import com.dframework.office.verba.Pen;
import com.dframework.office.verba.PictureCache;
import com.dframework.office.verba.PictureData;
import com.dframework.office.verba.Typeface;
import java.awt.image.BufferedImage;
import java.util.List;
import javafx.scene.Group;
import javafx.scene.image.ImageView;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Text;
import javafx.scene.transform.Shear;

/** Makes a page out of nodes, which is what JavaFX prints. The words stay words, so they're as sharp as the printer is. */
final class PaperPen implements Pen {

    /** How many pixels a point of a picture is printed with: 300 an inch. */
    private static final double FINE = 300 / 72.0;

    private final Group page = new Group();

    private PaperPen() {
    }

    static Group page(PageLayout layout, int number) {
        PaperPen pen = new PaperPen();
        PageSetup setup = layout.doc().page();
        Rectangle paper = new Rectangle(setup.width(), setup.height(), CanvasPen.colour(0xFFFFFF));   // so that the page is as large as the paper
        pen.page.getChildren().add(paper);
        layout.draw(number, pen);
        return pen.page;
    }

    @Override
    public void words(List<Word> words, Typeface face, Look look, double base) {
        for (Word word : words) {
            if (!word.text().isBlank()) {
                add(word, face, look, word.x(), base);
                if (face.thicken()) {
                    add(word, face, look, word.x() + look.size() / 30, base);
                }
            }
        }
    }

    private void add(Word word, Typeface face, Look look, double x, double base) {
        Text text = new Text(x, base, word.text());
        text.setFont(FxFonts.font(face, look.size()));
        text.setFill(CanvasPen.colour(look.colour()));
        if (face.lean()) {
            text.getTransforms().add(new Shear(-0.2, 0, x, base));
        }
        page.getChildren().add(text);
    }

    @Override
    public void box(double x, double y, double wide, double high, int colour) {
        Rectangle box = new Rectangle(x, y, wide, high);
        box.setFill(CanvasPen.colour(colour));
        page.getChildren().add(box);
    }

    @Override
    public boolean picture(PictureData data, double x, double y, double wide, double high) {
        BufferedImage image = PictureCache.once(data, wide * FINE, high * FINE);
        if (image == null) {
            return false;
        }
        ImageView view = new ImageView(FxFonts.image(image));
        view.setX(x);
        view.setY(y);
        view.setFitWidth(wide);
        view.setFitHeight(high);
        page.getChildren().add(view);
        return true;
    }
}
