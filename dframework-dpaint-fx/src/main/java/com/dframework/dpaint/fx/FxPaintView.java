package com.dframework.dpaint.fx;

import com.dframework.dpaint.Area;
import com.dframework.dpaint.Brush;
import com.dframework.dpaint.Colours;
import com.dframework.dpaint.Document;
import com.dframework.dpaint.NewSize;
import com.dframework.dpaint.PaintException;
import com.dframework.dpaint.Studio;
import com.dframework.dpaint.Tool;
import com.dframework.dpaint.Zoom;
import com.dframework.fx.FxIcons;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ColorPicker;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Slider;
import javafx.scene.control.Spinner;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyCombination.Modifier;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.TilePane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.SVGPath;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;

/** DPaint's one screen: what to do along the top, what to draw with on the left, and the picture. */
final class FxPaintView extends BorderPane {

    /** What the application finds it by, to ask before it closes. */
    static final String ID = "dpaint-view";

    /** Something that can be done: a button, a key and a command. */
    record Act(String name, Runnable run) {
    }

    private final Document document;
    private final Studio studio;
    private final Dialogs dialogs;
    Brush brush = Brush.FIRST;

    final FxCanvas canvas;
    final ScrollPane scroll;
    final Map<Tool, ToggleButton> tools = new EnumMap<>(Tool.class);
    final Slider slider = new Slider(1, Brush.THICKEST, Brush.FIRST.thickness());
    final Spinner<Integer> thickness = new Spinner<>(1, Brush.THICKEST, Brush.FIRST.thickness());
    final CheckBox filled = new CheckBox("Filled in");
    final ColorPicker colour = new ColorPicker(Color.BLACK);
    final Button undo = button("Undo", "undo", "Undo the last change (Ctrl+Z)", this::undo);
    final Button redo = button("Redo", "redo", "Make it again (Ctrl+Y)", this::redo);
    final Button crop = button("Crop to it", "success", "Keep only the marked part (Enter)", this::crop);
    final Label about = new Label();
    final Label place = new Label();
    final Button percent = new Button("100%");
    private final Map<KeyCombination, Runnable> keys = new LinkedHashMap<>();
    private final List<Act> acts;
    private boolean setting;
    private boolean drawing;

    FxPaintView(Document document, Dialogs dialogs) {
        this.document = document;
        this.studio = document.studio();
        this.dialogs = dialogs;
        setId(ID);
        canvas = new FxCanvas(studio);
        scroll = new ScrollPane(canvas);
        scroll.setFitToWidth(true);
        scroll.setFitToHeight(true);
        scroll.setStyle("-fx-background-insets: 0; -fx-padding: 0;");

        HBox top = new HBox(4, button("New", "new", "Start a blank picture (Ctrl+N)", this::startNew),
                button("Open", "open", "Open a PNG, JPEG or GIF (Ctrl+O)", this::open),
                button("Save", "save", "Save it (Ctrl+S)", this::save),
                button("Save as", "save", "Save it as a PNG or JPEG (Ctrl+Shift+S)", this::saveAs), gap(), undo, redo, gap(),
                button("Scale", "expand", "Change the picture's width and height", this::scale), crop);
        top.setPadding(new Insets(4));
        setTop(top);
        setLeft(left());
        setCenter(scroll);
        setBottom(bottom());

        acts = List.of(new Act("New Picture", this::startNew), new Act("Open a Picture", this::open),
                new Act("Save the Picture", this::save), new Act("Save the Picture As", this::saveAs),
                new Act("Undo", this::undo), new Act("Redo", this::redo), new Act("Scale the Picture", this::scale),
                new Act("Zoom In", () -> zoom(Zoom.in(canvas.zoom()))),
                new Act("Zoom Out", () -> zoom(Zoom.out(canvas.zoom()))), new Act("Zoom to Fit", this::fit));
        listenToKeys();
        listenToPointer();
        refresh();
    }

    List<Act> actions() {
        return acts;
    }

    // ---- laying it out ----------------------------------------------------------------------

    private static Region gap() {
        Region gap = new Region();
        gap.setMinWidth(6);
        return gap;
    }

    private static Button button(String words, String icon, String hint, Runnable run) {
        Button button = plain(words, hint, run);
        Runnable set = () -> button.setGraphic(FxIcons.view(FxIcons.small(icon, 16), 16));
        set.run();
        FxIcons.onChange(set);
        return button;
    }

    private static Button plain(String words, String hint, Runnable run) {
        Button button = new Button(words);
        button.setTooltip(new Tooltip(hint));
        button.setMinWidth(Region.USE_PREF_SIZE);
        button.setPadding(new Insets(5, 8, 5, 8));
        button.setOnAction(e -> run.run());
        return button;
    }

    /** A tool's picture, in the colour of the words beside it. */
    private static Node glyph(Tool tool, ToggleButton on) {
        SVGPath path = new SVGPath();
        path.setContent(tool.glyph());
        path.setFill(null);
        path.strokeProperty().bind(on.textFillProperty());
        path.setStrokeWidth(1.4);
        path.setStrokeLineCap(StrokeLineCap.ROUND);
        path.setStrokeLineJoin(StrokeLineJoin.ROUND);
        Rectangle space = new Rectangle(20, 20, Color.TRANSPARENT);
        return new javafx.scene.Group(space, path);
    }

    private Node left() {
        ToggleGroup group = new ToggleGroup();
        VBox choices = new VBox(2);
        for (Tool tool : Tool.values()) {
            ToggleButton button = new ToggleButton(tool.label());
            button.setGraphic(glyph(tool, button));
            button.setTooltip(new Tooltip(tool.hint()));
            button.setAlignment(Pos.CENTER_LEFT);
            button.setMaxWidth(Double.MAX_VALUE);
            button.setPadding(new Insets(3, 8, 3, 8));
            button.setToggleGroup(group);
            button.setSelected(tool == brush.tool());
            button.setOnAction(e -> choose(tool));   // which chooses it again if clicking it unchose it
            choices.getChildren().add(button);
            tools.put(tool, button);
        }

        slider.setAccessibleText("Thickness");
        slider.setBlockIncrement(1);
        slider.setPrefWidth(70);
        slider.valueProperty().addListener((o, was, now) -> thick((int) Math.round(now.doubleValue())));
        thickness.setAccessibleText("Thickness, in pixels");
        thickness.setEditable(true);
        thickness.setPrefWidth(78);
        thickness.setMinWidth(78);
        thickness.valueProperty().addListener((o, was, now) -> {
            if (now != null) {
                thick(now);
            }
        });
        HBox thick = new HBox(4, slider, thickness);
        thick.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(slider, Priority.ALWAYS);
        filled.setTooltip(new Tooltip("Fill in rectangles and ellipses"));
        filled.setOnAction(e -> brush = brush.withFilled(filled.isSelected()));

        colour.setAccessibleText("The chosen colour");
        colour.setTooltip(new Tooltip("The chosen colour. Click for any other"));
        colour.setMaxWidth(Double.MAX_VALUE);
        colour.setOnAction(e -> colour(rgb(colour.getValue())));
        TilePane palette = new TilePane(2, 2);
        palette.setPrefColumns(Colours.ROW);
        Colours.ALL.forEach(each -> palette.getChildren().add(swatch(each)));

        VBox column = new VBox(5, choices, new Label("Thickness"), thick, filled, new Label("Colour"), colour, palette);
        column.setPadding(new Insets(4, 6, 6, 6));
        ScrollPane left = new ScrollPane(column);
        left.setFitToWidth(true);
        left.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        left.setPrefWidth(172);
        left.setMinWidth(172);
        left.setStyle("-fx-background-color: transparent; -fx-padding: 0;");
        return left;
    }

    private Button swatch(int rgb) {
        Rectangle square = new Rectangle(22, 18, Color.web(Colours.hex(rgb)));
        square.setStroke(Color.GRAY);
        Button swatch = new Button(null, square);
        swatch.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        swatch.setPadding(Insets.EMPTY);
        swatch.setMinSize(24, 20);
        swatch.setPrefSize(24, 20);
        swatch.setStyle("-fx-background-color: transparent; -fx-border-width: 0;");
        swatch.setTooltip(new Tooltip(Colours.hex(rgb)));
        swatch.setAccessibleText("Colour " + Colours.hex(rgb));
        swatch.setOnAction(e -> colour(rgb));
        return swatch;
    }

    private Node bottom() {
        percent.setTooltip(new Tooltip("Back to 100% (Ctrl+0)"));
        percent.setOnAction(e -> zoom(100));
        percent.setMinWidth(66);
        HBox.setHgrow(about, Priority.ALWAYS);
        about.setMaxWidth(Double.MAX_VALUE);
        place.setMinWidth(Region.USE_PREF_SIZE);
        HBox bottom = new HBox(4, about, place, plain("\u2212", "Zoom out (Ctrl+minus)", () -> zoom(Zoom.out(canvas.zoom()))),
                percent, plain("+", "Zoom in (Ctrl+plus)", () -> zoom(Zoom.in(canvas.zoom()))),
                plain("Fit", "Show the whole picture", this::fit));
        bottom.setAlignment(Pos.CENTER_LEFT);
        bottom.setPadding(new Insets(4, 4, 4, 8));
        return bottom;
    }

    private static int rgb(Color chosen) {
        return (int) Math.round(chosen.getRed() * 255) << 16 | (int) Math.round(chosen.getGreen() * 255) << 8
                | (int) Math.round(chosen.getBlue() * 255);
    }

    // ---- keys and the pointer ---------------------------------------------------------------

    private void key(KeyCode code, Runnable run, Modifier... with) {
        keys.put(new KeyCodeCombination(code, with), run);
    }

    private void listenToKeys() {
        Modifier ctrl = KeyCombination.SHORTCUT_DOWN;
        Modifier shift = KeyCombination.SHIFT_DOWN;
        key(KeyCode.N, this::startNew, ctrl);
        key(KeyCode.O, this::open, ctrl);
        key(KeyCode.S, this::save, ctrl);
        key(KeyCode.S, this::saveAs, ctrl, shift);
        key(KeyCode.Z, this::undo, ctrl);
        key(KeyCode.Y, this::redo, ctrl);
        key(KeyCode.Z, this::redo, ctrl, shift);
        for (KeyCode plus : List.of(KeyCode.PLUS, KeyCode.EQUALS, KeyCode.ADD)) {
            key(plus, () -> zoom(Zoom.in(canvas.zoom())), ctrl, KeyCombination.SHIFT_ANY);
        }
        for (KeyCode minus : List.of(KeyCode.MINUS, KeyCode.SUBTRACT)) {
            key(minus, () -> zoom(Zoom.out(canvas.zoom())), ctrl);
        }
        key(KeyCode.DIGIT0, () -> zoom(100), ctrl);
        // They work wherever the focus is, as long as this screen is showing.
        javafx.event.EventHandler<KeyEvent> pressed = this::pressed;
        sceneProperty().addListener((o, was, now) -> {
            if (was != null) {
                was.removeEventFilter(KeyEvent.KEY_PRESSED, pressed);
            }
            if (now != null) {
                now.addEventFilter(KeyEvent.KEY_PRESSED, pressed);
            }
        });
        canvas.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER && !crop.isDisabled()) {
                crop();
            } else if (e.getCode() == KeyCode.ESCAPE) {
                cancel();
            }
        });
    }

    private void pressed(KeyEvent e) {
        for (Node node = this; node != null; node = node.getParent()) {
            if (!node.isVisible()) {
                return;
            }
        }
        for (Map.Entry<KeyCombination, Runnable> each : keys.entrySet()) {
            if (each.getKey().match(e)) {
                e.consume();
                each.getValue().run();
                return;
            }
        }
    }

    private void listenToPointer() {
        canvas.setOnMousePressed(e -> {
            canvas.requestFocus();
            if (e.getButton() == MouseButton.PRIMARY && !drawing) {
                double[] at = middle(e);
                drawing = true;
                again(studio.press(brush, at[0], at[1]));
            }
        });
        canvas.setOnMouseDragged(e -> {
            where(e.getX(), e.getY());
            if (drawing) {
                again(studio.drag(middle(e)));
            }
        });
        canvas.setOnMouseReleased(e -> {
            if (drawing && e.getButton() == MouseButton.PRIMARY) {
                drawing = false;
                studio.release();
                refresh();
            }
        });
        canvas.setOnMouseMoved(e -> where(e.getX(), e.getY()));
        canvas.setOnMouseExited(e -> place.setText(""));
        canvas.addEventHandler(ScrollEvent.SCROLL, e -> {
            if (e.isShortcutDown()) {
                e.consume();
                int now = canvas.zoom();
                if (e.getDeltaY() != 0) {
                    zoom(e.getDeltaY() > 0 ? Zoom.in(now) : Zoom.out(now), e.getX(), e.getY());
                }
            }
        });
    }

    /** Where the pointer is in the picture: the middle of its pixel, as in Swing, so that thin lines are as sharp. */
    private double[] middle(MouseEvent e) {
        return canvas.inPicture(Math.floor(e.getX()) + 0.5, Math.floor(e.getY()) + 0.5);
    }

    private void where(double x, double y) {
        double[] in = canvas.inPicture(x, y);
        int column = (int) Math.floor(in[0]);
        int row = (int) Math.floor(in[1]);
        boolean inside = column >= 0 && row >= 0 && column < studio.width() && row < studio.height();
        place.setText(inside ? column + ", " + row : "");
    }

    private void again(Area area) {
        canvas.show(area);
        canvas.mark();
    }

    // ---- what can be done -------------------------------------------------------------------

    void choose(Tool tool) {
        cancel();
        brush = brush.with(tool);
        tools.get(tool).setSelected(true);
        refresh();
    }

    void colour(int rgb) {
        brush = brush.withColour(rgb);
        refresh();
    }

    private void thick(int pixels) {
        if (!setting) {
            brush = brush.withThickness(pixels);
            refresh();
        }
    }

    /** Stops the line or shape being drawn, or unmarks what's marked. */
    void cancel() {
        drawing = false;
        again(studio.cancel());
        refresh();
    }

    void undo() {
        change(studio::undo);
    }

    void redo() {
        change(studio::redo);
    }

    private void change(java.util.function.Supplier<Area> what) {
        drawing = false;
        int wide = studio.width();
        int high = studio.height();
        Area area = what.get();
        if (wide != studio.width() || high != studio.height()) {
            canvas.resized();
        } else {
            again(area);
        }
        refresh();
    }

    void crop() {
        attempt("Can't Crop", studio::crop);
    }

    void scale() {
        NewSize size = new NewSize(studio.width(), studio.height());
        if (dialogs.size("Scale the Picture", size, true)) {
            attempt("Can't Scale", () -> studio.scale(size.pixelsWide(), size.pixelsHigh()));
        }
    }

    void startNew() {
        NewSize size = new NewSize(Studio.USUAL_WIDTH, Studio.USUAL_HEIGHT);
        size.setKept(false);
        if (mayLeave() && dialogs.size("New Picture", size, false)
                && attempt("Can't Start It", () -> document.start(size.pixelsWide(), size.pixelsHigh()))) {
            zoom(100);
        }
    }

    void open() {
        if (!mayLeave()) {
            return;
        }
        Path file = dialogs.open();
        String[] notice = {""};
        if (file != null && attempt("Can't Open " + file.getFileName(), () -> notice[0] = document.open(file))) {
            fit();
            if (!notice[0].isEmpty()) {
                dialogs.say(document.name(), notice[0]);
            }
        }
    }

    /** Saves it, and says whether it's saved now. */
    boolean save() {
        return document.hasFile() ? write(document::save) : saveAs();
    }

    boolean saveAs() {
        cancel();
        Path to = dialogs.saveAs(document);
        return to != null && write(() -> document.saveAs(to));
    }

    /** Whether the picture can go: it's saved, or it doesn't need to be. */
    boolean mayLeave() {
        cancel();
        if (!studio.isChanged()) {
            return true;
        }
        return switch (dialogs.unsaved(document.name())) {
            case SAVE -> save();
            case DISCARD -> true;
            case CANCEL -> false;
        };
    }

    /** Something that might not be possible. */
    private interface Attempt {
        void run() throws PaintException;
    }

    private boolean write(Attempt save) {
        boolean saved = tried("Can't Save", save);
        refresh();
        return saved;
    }

    /** Something that puts another picture in place of this one. */
    private boolean attempt(String title, Attempt what) {
        drawing = false;
        boolean done = tried(title, what);
        if (done) {
            canvas.resized();
        }
        refresh();
        return done;
    }

    private boolean tried(String title, Attempt what) {
        try {
            what.run();
            return true;
        } catch (PaintException e) {
            dialogs.problem(title, e.getMessage());
        } catch (OutOfMemoryError e) {
            dialogs.problem(title, "There isn't enough memory for a picture this large.");
        }
        return false;
    }

    private void refresh() {
        setting = true;
        slider.setValue(brush.thickness());
        thickness.getValueFactory().setValue(brush.thickness());
        setting = false;
        slider.setDisable(!brush.tool().hasThickness());
        thickness.setDisable(!brush.tool().hasThickness());
        filled.setDisable(!brush.tool().canBeFilled());
        colour.setValue(Color.web(Colours.hex(brush.colour())));
        undo.setDisable(!studio.canUndo());
        redo.setDisable(!studio.canRedo());
        Area marked = studio.marked();
        crop.setDisable(marked.isEmpty());
        about.setText(document.describe() + (marked.isEmpty() ? "" : ". Marked: "
                + Document.size(marked.width(), marked.height())));
    }

    // ---- zooming ----------------------------------------------------------------------------

    /** Zooms, and keeps the middle of what's seen in the middle. */
    void zoom(int to) {
        double wide = scroll.getViewportBounds().getWidth();
        double high = scroll.getViewportBounds().getHeight();
        zoom(to, left(canvas.getWidth(), wide, scroll.getHvalue()) + wide / 2,
                left(canvas.getHeight(), high, scroll.getVvalue()) + high / 2);
    }

    private static double left(double whole, double seen, double value) {
        return Math.max(0, whole - seen) * value;
    }

    /** Zooms, and keeps this place on the canvas where it is on the screen. */
    private void zoom(int to, double x, double y) {
        double[] in = canvas.inPicture(x, y);
        double wide = scroll.getViewportBounds().getWidth();
        double high = scroll.getViewportBounds().getHeight();
        double fromLeft = x - left(canvas.getWidth(), wide, scroll.getHvalue());
        double fromTop = y - left(canvas.getHeight(), high, scroll.getVvalue());
        canvas.setZoom(to);
        percent.setText(to + "%");
        applyCss();
        layout();
        double[] now = canvas.onScreen(in[0], in[1]);
        scroll.setHvalue(value(now[0] - fromLeft, canvas.getWidth() - scroll.getViewportBounds().getWidth()));
        scroll.setVvalue(value(now[1] - fromTop, canvas.getHeight() - scroll.getViewportBounds().getHeight()));
    }

    private static double value(double start, double most) {
        return most <= 0 ? 0 : Math.clamp(start / most, 0, 1);
    }

    void fit() {
        zoom(Zoom.fit(studio.width(), studio.height(), Math.max(50, scroll.getWidth() - 6),
                Math.max(50, scroll.getHeight() - 6)));
    }
}
