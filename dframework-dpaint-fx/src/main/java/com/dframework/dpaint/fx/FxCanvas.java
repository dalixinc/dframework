package com.dframework.dpaint.fx;

import com.dframework.dpaint.Area;
import com.dframework.dpaint.Studio;
import javafx.scene.Cursor;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Path;
import javafx.scene.shape.Rectangle;

/**
 * The picture, at whatever zoom, with the part that's marked to keep. JavaFX has its own copy of the pixels, in squares,
 * as a graphics card can't always hold a large picture as one.
 */
final class FxCanvas extends Region {

    /** The side of each square. */
    private static final int SIDE = 1024;

    private final Studio studio;
    private final Pane sheet = new Pane();
    private final Rectangle paper = new Rectangle();
    private final Rectangle light = new Rectangle();
    private final Rectangle dark = new Rectangle();
    private final Path rest = new Path();
    private ImageView[][] squares = {};
    private int zoom = 100;

    FxCanvas(Studio studio) {
        this.studio = studio;
        getChildren().add(sheet);
        sheet.setManaged(false);
        paper.setFill(checks());
        paper.setStroke(Color.GRAY);
        for (Rectangle line : new Rectangle[] {light, dark}) {
            line.setFill(null);
            line.setStroke(line == light ? Color.WHITE : Color.BLACK);
        }
        dark.getStrokeDashArray().setAll(4.0, 4.0);
        rest.setFill(Color.rgb(0, 0, 0, 0.35));
        rest.setStroke(null);
        rest.setFillRule(javafx.scene.shape.FillRule.EVEN_ODD);
        setCursor(Cursor.CROSSHAIR);
        setFocusTraversable(true);
        setAccessibleText("Picture");
        resized();
    }

    /** Shows through where the picture is see-through. */
    private static LinearGradient checks() {
        Color grey = Color.web("#d5d5d5");
        return new LinearGradient(0, 0, 8, 8, false, CycleMethod.REPEAT, new Stop(0, Color.WHITE), new Stop(0.5, Color.WHITE),
                new Stop(0.5, grey), new Stop(1, grey));
    }

    int zoom() {
        return zoom;
    }

    void setZoom(int percent) {
        zoom = percent;
        place();
    }

    private double scale() {
        return zoom / 100.0;
    }

    /** The picture is a different size: a new one, or cropped, or scaled. */
    void resized() {
        int across = (studio.width() + SIDE - 1) / SIDE;
        int down = (studio.height() + SIDE - 1) / SIDE;
        squares = new ImageView[down][across];
        sheet.getChildren().setAll(paper);
        for (int row = 0; row < down; row++) {
            for (int column = 0; column < across; column++) {
                squares[row][column] = new ImageView(new WritableImage(Math.min(SIDE, studio.width() - column * SIDE),
                        Math.min(SIDE, studio.height() - row * SIDE)));
                sheet.getChildren().add(squares[row][column]);
            }
        }
        sheet.getChildren().addAll(rest, light, dark);
        show(studio.all());
        place();
    }

    /** These pixels have changed. */
    void show(Area area) {
        for (int row = area.y() / SIDE; !area.isEmpty() && row * SIDE < area.y() + area.height(); row++) {
            for (int column = area.x() / SIDE; column * SIDE < area.x() + area.width(); column++) {
                int left = Math.max(area.x(), column * SIDE);
                int top = Math.max(area.y(), row * SIDE);
                Area part = new Area(left, top, Math.min(area.x() + area.width(), (column + 1) * SIDE) - left,
                        Math.min(area.y() + area.height(), (row + 1) * SIDE) - top);
                ((WritableImage) squares[row][column].getImage()).getPixelWriter().setPixels(left - column * SIDE,
                        top - row * SIDE, part.width(), part.height(), PixelFormat.getIntArgbInstance(), studio.pixels(part),
                        0, part.width());
            }
        }
    }

    /** Puts every square where the zoom has it, and marks what's to be kept. */
    private void place() {
        double wide = studio.width() * scale();
        double high = studio.height() * scale();
        paper.setWidth(wide);
        paper.setHeight(high);
        for (int row = 0; row < squares.length; row++) {
            for (int column = 0; column < squares[row].length; column++) {
                ImageView square = squares[row][column];
                square.setSmooth(zoom < 100);
                square.setX(column * SIDE * scale());
                square.setY(row * SIDE * scale());
                square.setFitWidth(square.getImage().getWidth() * scale());
                square.setFitHeight(square.getImage().getHeight() * scale());
            }
        }
        mark();
        setMinSize(wide + 2, high + 2);
        setPrefSize(wide + 2, high + 2);
        requestLayout();
    }

    /** Draws a line round what's marked. For a crop, it darkens what would be taken away. */
    void mark() {
        Area marked = studio.marked();
        boolean any = !marked.isEmpty();
        rest.setVisible(any && !studio.isSelection());
        light.setVisible(any);
        dark.setVisible(any);
        rest.getElements().clear();
        if (any) {
            double x = marked.x() * scale();
            double y = marked.y() * scale();
            double wide = marked.width() * scale();
            double high = marked.height() * scale();
            for (Rectangle line : new Rectangle[] {light, dark}) {
                line.setX(x + 0.5);
                line.setY(y + 0.5);
                line.setWidth(Math.max(0, wide - 1));
                line.setHeight(Math.max(0, high - 1));
            }
            outline(0, 0, studio.width() * scale(), studio.height() * scale());
            outline(x, y, wide, high);
        }
    }

    private void outline(double x, double y, double wide, double high) {
        rest.getElements().addAll(new javafx.scene.shape.MoveTo(x, y), new javafx.scene.shape.LineTo(x + wide, y),
                new javafx.scene.shape.LineTo(x + wide, y + high), new javafx.scene.shape.LineTo(x, y + high),
                new javafx.scene.shape.ClosePath());
    }

    @Override
    protected void layoutChildren() {
        sheet.relocate(corner(getWidth(), studio.width()), corner(getHeight(), studio.height()));
    }

    /** Where the picture starts: in the middle, when there's room to spare. */
    private double corner(double room, int side) {
        return Math.max(1, Math.floor((room - side * scale()) / 2));
    }

    /** A place on this node, in the picture's pixels. */
    double[] inPicture(double x, double y) {
        return new double[] {(x - corner(getWidth(), studio.width())) / scale(),
            (y - corner(getHeight(), studio.height())) / scale()};
    }

    /** A place in the picture, on this node. */
    double[] onScreen(double x, double y) {
        return new double[] {x * scale() + corner(getWidth(), studio.width()),
            y * scale() + corner(getHeight(), studio.height())};
    }

    /** The pixel JavaFX is showing, for tests. */
    int argb(int x, int y) {
        return squares[y / SIDE][x / SIDE].getImage().getPixelReader().getArgb(x % SIDE, y % SIDE);
    }
}
