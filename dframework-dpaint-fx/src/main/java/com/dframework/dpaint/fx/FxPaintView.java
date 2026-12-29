package com.dframework.dpaint.fx;

import com.dframework.dpaint.Area;
import com.dframework.dpaint.Brush;
import com.dframework.dpaint.Clip;
import com.dframework.dpaint.Colours;
import com.dframework.dpaint.Document;
import com.dframework.dpaint.Filters;
import com.dframework.dpaint.Gradient;
import com.dframework.dpaint.Help;
import com.dframework.dpaint.NewSize;
import com.dframework.dpaint.PaintException;
import com.dframework.dpaint.PictureFile.Opened;
import com.dframework.core.applet.Recent;
import com.dframework.dpaint.Shadow;
import com.dframework.dpaint.Studio;
import com.dframework.dpaint.Timing;
import com.dframework.dpaint.Tool;
import com.dframework.dpaint.Turn;
import com.dframework.dpaint.Words;
import com.dframework.dpaint.Zoom;
import com.dframework.fx.FxIcons;
import com.dframework.fx.menu.DContextMenu;
import com.dframework.kb.fx.FxHelpWindow;
import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntConsumer;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TextInputControl;
import javafx.scene.Cursor;
import javafx.scene.input.DragEvent;
import javafx.scene.input.TransferMode;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBase;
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
import javafx.scene.input.KeyCombination.Modifier;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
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

    private static final String NO_LAYER = "Can't Change the Layers";
    private static final String NO_SHADOW = "Can't Add a Shadow";
    private static final String NO_FRAME = "Can't Change the Frames";

    /** Something that can be done: a button, a key and a command. */
    record Act(String name, Runnable run) {
    }

    private final Document document;
    private final Studio studio;
    private final Dialogs dialogs;
    private final Clip clip;
    Brush brush = Brush.FIRST;

    final FxCanvas canvas;
    final ScrollPane scroll;
    final Map<Tool, ToggleButton> tools = new EnumMap<>(Tool.class);
    final Slider slider = new Slider(1, Brush.THICKEST, Brush.FIRST.thickness());
    final Spinner<Integer> thickness = new Spinner<>(1, Brush.THICKEST, Brush.FIRST.thickness());
    final CheckBox filled = new CheckBox("Filled in");
    final CheckBox matching = new CheckBox("Similar colours only");
    final Slider strength = new Slider(Brush.FAINTEST, 100, Brush.FIRST.strength());
    final Slider tolerance = new Slider(0, 100, Brush.FIRST.tolerance());
    private final Label strengthIs = new Label();
    private final Label toleranceIs = new Label();
    final Button gradient = new Button("Gradient");
    final ColorPicker colour = new ColorPicker(Color.BLACK);
    final Button undo = known("Undo", "undo", "Undo the last change (Ctrl+Z)", this::undo);
    final Button redo = known("Redo", "redo", "Make it again (Ctrl+Y)", this::redo);
    final Button crop = button("Crop to it", "success", "Keep only the marked part (Enter)", this::crop);
    final ToggleButton layersShown = new ToggleButton("Layers");
    final FxLayersPanel layers;
    final ToggleButton framesShown = new ToggleButton("Frames");
    final FxFramesPanel frames;
    private boolean animated;
    final Label about = new Label();
    final Label place = new Label();
    final Button percent = new Button("100%");
    private final Map<KeyCombination, Runnable> keys = new LinkedHashMap<>();
    private final List<Act> acts;
    private boolean setting;
    private boolean drawing;
    /** What was last picked, in words, or empty. */
    private String picked = "";
    private final MenuButton turns;
    /** Where words will go once the button is let go, or null. */
    private double[] wordsAt;
    private Words lastWords = Words.FIRST;
    private Shadow lastShadow = Shadow.USUAL;
    private Gradient lastGradient = new Gradient(0, Studio.PAPER, false, Gradient.Where.LAYER);

    FxPaintView(Document document, Dialogs dialogs, Clip clip) {
        this.document = document;
        this.studio = document.studio();
        this.dialogs = dialogs;
        this.clip = clip;
        setId(ID);
        canvas = new FxCanvas(studio);
        scroll = new ScrollPane(canvas);
        scroll.setFitToWidth(true);
        scroll.setFitToHeight(true);
        scroll.setStyle("-fx-background-insets: 0; -fx-padding: 0;");

        turns = menu("Turn", "refresh", "Rotate or flip the picture, a layer or the selected part", turnItems());
        HBox top = new HBox(2, known("New", "new", "Start a blank picture (Ctrl+N)", this::startNew),
                known("Open", "open", "Open a PNG, JPEG, GIF or ORA (Ctrl+O)", this::open),
                known("Save", "save", "Save it (Ctrl+S)", this::save),
                button("Save as", "save", "Save it as a PNG, JPEG, GIF or ORA (Ctrl+Shift+S)", this::saveAs), undo, redo,
                menu("Edit", "copy", "Cut, copy and paste", editItems(true)), turns,
                button("Scale", "expand", "Change the picture's width and height", this::scale), crop,
                menu("Effects", "theme", "Blur or pixelate a part to hide it, change its colours, or give it a shadow",
                        effectItems()),
                layersShown, framesShown);
        top.setPadding(new Insets(4));
        for (Node each : top.getChildren()) {   // it all fits in a window 1000 pixels wide
            if (each instanceof Button button) {
                button.setPadding(new Insets(5, 6, 5, 6));
            }
        }
        top.setAlignment(Pos.CENTER_LEFT);
        layersShown.setSelected(true);
        layersShown.setTooltip(new Tooltip("Show or hide the layers"));
        layersShown.setMinWidth(Region.USE_PREF_SIZE);
        layersShown.setPadding(new Insets(5, 6, 5, 6));
        framesShown.setTooltip(new Tooltip("Show or hide the frames, to make or change an animation"));
        framesShown.setMinWidth(Region.USE_PREF_SIZE);
        framesShown.setPadding(new Insets(5, 6, 5, 6));
        layers = new FxLayersPanel(studio, layerActions());
        layers.visibleProperty().bind(layersShown.selectedProperty());
        layers.managedProperty().bind(layersShown.selectedProperty());
        frames = new FxFramesPanel(studio, frameActions());
        frames.visibleProperty().bind(framesShown.selectedProperty());
        frames.managedProperty().bind(framesShown.selectedProperty());
        setTop(top);
        setRight(layers);
        setLeft(left());
        setCenter(scroll);
        setBottom(bottom());

        List<Act> all = new ArrayList<>(List.of(new Act("New Picture", this::startNew), new Act("Open a Picture", this::open),
                new Act("Save the Picture", this::save), new Act("Save the Picture As", this::saveAs),
                new Act(Help.DECK.title(), this::help),
                new Act("Undo", this::undo), new Act("Redo", this::redo), new Act("Scale the Picture", this::scale),
                new Act("Filters", this::filters), new Act("Drop Shadow", this::shadow),
                new Act("Gradient", this::gradient),
                new Act("Add a Layer", () -> layers(studio::addLayer)),
                new Act("Merge the Layer Down", () -> layers(studio::mergeDown)),
                new Act("Add a Frame", this::addFrame), new Act("Copy the Frame", this::copyFrame),
                new Act("Delete the Frame", this::removeFrame), new Act("Speed and Repeats", this::timing),
                new Act("Zoom In", () -> zoom(Zoom.in(canvas.zoom()))),
                new Act("Zoom Out", () -> zoom(Zoom.out(canvas.zoom()))), new Act("Zoom to Fit", this::fit),
                new Act("Copy the Picture or the Selected Part", this::copy),
                new Act("Cut the Picture or the Selected Part", this::cut), new Act("Paste a Picture", this::paste)));
        for (Turn how : Turn.values()) {
            all.add(new Act(how.label(), () -> turn(how, Turn.What.PICTURE)));
        }
        acts = List.copyOf(all);
        DContextMenu.addItems(canvas, target -> {
            List<MenuItem> items = new ArrayList<>(editItems(false));
            Menu turn = new Menu("Turn");
            turn.getItems().addAll(turnItems());
            items.add(turn);
            return items;
        });
        listenToKeys();
        listenToPointer();
        refresh();
    }

    List<Act> actions() {
        return acts;
    }

    // ---- laying it out ----------------------------------------------------------------------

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

    /** A button that's known by its picture alone, which leaves room for the rest in a window 1000 pixels wide. */
    private static Button known(String words, String icon, String hint, Runnable run) {
        Button button = button(words, icon, hint, run);
        button.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        button.setAccessibleText(words);
        return button;
    }

    private static MenuButton menu(String words, String icon, String hint, List<? extends MenuItem> items) {
        MenuButton button = new MenuButton(words);
        button.setTooltip(new Tooltip(hint));
        button.setMinWidth(Region.USE_PREF_SIZE);
        button.getItems().setAll(items);
        button.setPadding(new Insets(1, 0, 1, 0));
        Runnable set = () -> button.setGraphic(FxIcons.view(FxIcons.small(icon, 16), 16));
        set.run();
        FxIcons.onChange(set);
        return button;
    }

    private static MenuItem item(String words, Runnable run) {
        MenuItem item = new MenuItem(words);
        item.setOnAction(e -> run.run());
        return item;
    }

    /** Cut, Copy and Paste. On the right-click menu, their names say how they differ from the ones for text above them. */
    List<MenuItem> editItems(boolean brief) {
        String what = brief ? "" : studio.isSelection() ? " Selected Part" : " Layer";
        return List.of(item("Cut" + what, this::cut), item("Copy" + what, this::copy),
                item(brief ? "Paste" : "Paste Picture", this::paste));
    }

    List<MenuItem> effectItems() {
        return List.of(item(Dialogs.FILTERS, this::filters), item(Dialogs.SHADOW, this::shadow));
    }

    /** What can be turned, each with the ways to turn it. */
    List<Menu> turnItems() {
        return Arrays.stream(Turn.What.values()).map(what -> {
            Menu menu = new Menu(what.label());
            for (Turn how : Turn.values()) {
                menu.getItems().add(item(how.label(), () -> turn(how, what)));
            }
            menu.setDisable(what == Turn.What.PART && !studio.isSelection());
            return menu;
        }).toList();
    }

    /** A tool's picture, in the colour of the words beside it. */
    private static Node glyph(String glyph, ButtonBase on) {
        SVGPath path = new SVGPath();
        path.setContent(glyph);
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
        GridPane choices = new GridPane(2, 2);   // two columns, even when a scroll bar takes some of the room
        ColumnConstraints half = new ColumnConstraints();
        half.setPercentWidth(50);
        choices.getColumnConstraints().addAll(half, half);
        for (Tool tool : Tool.values()) {
            ToggleButton button = new ToggleButton(tool.label());
            compact(button, tool.glyph(), tool.hint());
            button.setToggleGroup(group);
            button.setSelected(tool == brush.tool());
            button.setOnAction(e -> choose(tool));   // which chooses it again if clicking it unchose it
            choices.add(button, tools.size() % 2, tools.size() / 2);
            tools.put(tool, button);
        }

        compact(gradient, Gradient.GLYPH, Gradient.HINT);
        gradient.setOnAction(e -> gradient());
        choices.add(gradient, tools.size() % 2, tools.size() / 2);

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
        filled.setTooltip(new Tooltip("Fill in rectangles, rounded or not, and ellipses"));
        filled.setOnAction(e -> brush = brush.withFilled(filled.isSelected()));
        matching.setSelected(brush.matching());
        matching.setTooltip(new Tooltip("Recolour only what's like the colour where you start"));
        matching.setOnAction(e -> brush = brush.withMatching(matching.isSelected()));

        colour.setAccessibleText("The chosen colour");
        colour.setTooltip(new Tooltip("The chosen colour. Click for any other"));
        colour.setMaxWidth(Double.MAX_VALUE);
        colour.setOnAction(e -> colour(rgb(colour.getValue())));
        TilePane palette = new TilePane(6, 2);   // which leaves no room for a seventh
        palette.setPrefColumns(Colours.ROW);
        Colours.ALL.forEach(each -> palette.getChildren().add(swatch(each)));

        VBox column = new VBox(5, choices, new Label("Thickness"), thick, filled, matching,
                amount(strengthIs, strength, "Strength", "How solid the paint is: less is more see-through",
                        now -> brush = brush.withStrength(now)),
                amount(toleranceIs, tolerance, "Tolerance", "How different a colour can be and still be selected",
                        now -> brush = brush.withTolerance(now)),
                new Label("Colour"), colour, palette);
        column.setPadding(new Insets(4, 6, 6, 6));
        ScrollPane left = new ScrollPane(column);
        left.setFitToWidth(true);
        left.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        left.setPrefWidth(208);
        left.setMinWidth(208);
        left.setStyle("-fx-background-color: transparent; -fx-padding: 0;");
        return left;
    }

    private static void compact(ButtonBase button, String glyph, String hint) {
        button.setGraphic(glyph(glyph, button));
        button.setTooltip(new Tooltip(hint));
        button.setAlignment(Pos.CENTER_LEFT);
        button.setMaxWidth(Double.MAX_VALUE);
        button.setPadding(new Insets(3, 2, 3, 4));
        button.setGraphicTextGap(3);
    }

    /** A slider for a percentage, with its name and what it is now. */
    private HBox amount(Label label, Slider slider, String name, String hint, IntConsumer changed) {
        slider.setAccessibleText(name);
        slider.setTooltip(new Tooltip(hint));
        slider.setBlockIncrement(1);
        slider.setPrefWidth(70);
        slider.valueProperty().addListener((o, was, now) -> {
            changed.accept((int) Math.round(now.doubleValue()));
            refresh();
        });
        label.setMinWidth(Region.USE_PREF_SIZE);
        HBox line = new HBox(4, label, slider);
        line.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(slider, Priority.ALWAYS);
        return line;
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

    private void help() {
        FxHelpWindow.open(getScene().getWindow(), Help.DECK);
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
                plain("Fit", "Show the whole picture", this::fit), plain("Help", Help.HINT, this::help));
        bottom.setAlignment(Pos.CENTER_LEFT);
        bottom.setPadding(new Insets(4, 4, 4, 8));
        return new VBox(frames, bottom);
    }

    static int rgb(Color chosen) {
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
        key(KeyCode.C, this::copy, ctrl);
        key(KeyCode.X, this::cut, ctrl);
        key(KeyCode.V, this::paste, ctrl);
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
                was.setOnDragOver(null);
                was.setOnDragDropped(null);
            }
            if (now != null) {
                now.addEventFilter(KeyEvent.KEY_PRESSED, pressed);
                now.setOnDragOver(this::over);
                now.setOnDragDropped(this::dropped);
            }
        });
        canvas.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER && !crop.isDisabled() && !studio.isSelection()) {
                crop();
            } else if ((e.getCode() == KeyCode.DELETE || e.getCode() == KeyCode.BACK_SPACE) && studio.isSelection() && !drawing) {
                change("Can't Delete It", studio::clear);
            } else if (e.getCode() == KeyCode.ESCAPE) {
                cancel();
            }
        });
    }

    private void pressed(KeyEvent e) {
        if (!isSeen() || e.isShortcutDown() && isForWords(e.getCode()) && getScene().getFocusOwner() instanceof TextInputControl) {
            return;
        }
        for (Map.Entry<KeyCombination, Runnable> each : keys.entrySet()) {
            if (each.getKey().match(e)) {
                e.consume();
                each.getValue().run();
                return;
            }
        }
    }

    private boolean isSeen() {
        for (Node node = this; node != null; node = node.getParent()) {
            if (!node.isVisible()) {
                return false;
            }
        }
        return true;
    }

    /** Whether a box that's being typed in has its own use for this key. */
    private static boolean isForWords(KeyCode code) {
        return code == KeyCode.C || code == KeyCode.X || code == KeyCode.V;
    }

    private void over(DragEvent e) {
        if (isSeen() && e.getDragboard().hasFiles()) {
            e.acceptTransferModes(TransferMode.COPY);   // a move could have the file manager delete them
            e.consume();
        }
    }

    private void dropped(DragEvent e) {
        if (isSeen() && e.getDragboard().hasFiles()) {
            List<Path> files = e.getDragboard().getFiles().stream().map(File::toPath).toList();
            e.setDropCompleted(true);
            e.consume();
            Platform.runLater(() -> openDropped(files));   // later, so that a question doesn't hold up the file manager
        }
    }

    private void listenToPointer() {
        canvas.setOnMousePressed(e -> {
            canvas.requestFocus();
            if (e.getButton() == MouseButton.PRIMARY && !drawing) {
                double[] at = middle(e);
                drawing = true;
                frames.stop();
                if (brush.tool().canPick()) {
                    pick(at);
                    return;
                }
                wordsAt = brush.tool() == Tool.TEXT && !studio.holds(at[0], at[1]) ? at : null;
                again(studio.press(brush, at[0], at[1]));
            }
        });
        canvas.setOnMouseDragged(e -> {
            where(e.getX(), e.getY());
            if (drawing && brush.tool().canPick()) {
                pick(middle(e));
            } else if (drawing) {
                again(studio.drag(middle(e)));
            }
        });
        canvas.setOnMouseReleased(e -> {
            if (drawing && e.getButton() == MouseButton.PRIMARY) {
                drawing = false;
                studio.release();
                canvas.mark();
                refresh();
                if (wordsAt != null) {
                    write(wordsAt[0], wordsAt[1]);
                }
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
        canvas.setCursor(brush.tool().canMove() && studio.holds(in[0], in[1]) ? Cursor.MOVE : Cursor.CROSSHAIR);
    }

    private void again(Area area) {
        canvas.show(area);
        canvas.mark();
    }

    // ---- what can be done -------------------------------------------------------------------

    void choose(Tool tool) {
        cancel();
        brush = brush.with(tool);
        picked = "";
        tools.get(tool).setSelected(true);
        refresh();
    }

    void colour(int rgb) {
        brush = brush.withColour(rgb);
        refresh();
    }

    /** Draws with the colour that's here from now on. */
    private void pick(double[] at) {
        int there = studio.colourAt(at[0], at[1]);
        picked = Colours.picked(there);
        if (there >= 0) {
            brush = brush.withColour(there);
        }
        refresh();
    }

    private void thick(int pixels) {
        if (!setting) {
            brush = brush.withThickness(pixels);
            refresh();
        }
    }

    /** Fills the picture, the layer or the selected part with a blend of two colours. */
    void gradient() {
        frames.stop();
        boolean part = studio.isSelection();
        Gradient.Where where = part ? Gradient.Where.PART
                : lastGradient.where() == Gradient.Where.PART ? Gradient.Where.LAYER : lastGradient.where();
        Gradient chosen = dialogs.gradient(new Gradient(brush.colour(), lastGradient.to(), lastGradient.down(), where), part);
        if (chosen != null) {
            lastGradient = chosen;
            change("Can't Fill It", () -> studio.blend(chosen));
        }
    }

    /** Stops the line or shape being drawn, or unmarks what's marked. */
    void cancel() {
        drawing = false;
        frames.stop();
        again(studio.cancel());
        refresh();
    }

    void undo() {
        change("Can't Undo", studio::undo);
    }

    void redo() {
        change("Can't Redo", studio::redo);
    }

    /** Something that changes part of the picture. */
    private interface Change {
        Area run() throws PaintException;
    }

    private boolean change(String title, Change what) {
        drawing = false;
        frames.stop();
        int wide = studio.width();
        int high = studio.height();
        Area[] area = {Area.NONE};
        boolean done = tried(title, () -> area[0] = what.run());
        if (wide != studio.width() || high != studio.height()) {
            canvas.resized();
        } else {
            again(area[0]);
        }
        refresh();
        return done;
    }

    private void layers(Change what) {
        change(NO_LAYER, what);
    }

    /** Tries filters on the picture, or on the part that's marked. */
    void filters() {
        if (!change("Can't Change It", () -> studio.filter(Filters.NONE))) {
            return;
        }
        Boolean everyFrame = dialogs.filters(studio.picture().layers().get(studio.layer()).isAnimated(),
                filters -> change("Can't Change It", () -> studio.filter(filters)));
        change("Can't Change It", () -> {
            Area again = everyFrame == null ? studio.filter(Filters.NONE) : Area.NONE;
            studio.keepFilters(Boolean.TRUE.equals(everyFrame));
            return again;
        });
    }

    /** Tries a shadow of the selected part, or of what's on the layer. */
    void shadow() {
        Shadow[] now = {lastShadow};
        if (drawing || !change(NO_SHADOW, () -> studio.shadow(now[0]))) {
            return;
        }
        boolean part = studio.isSelection();
        Boolean everyFrame = dialogs.shadow(now[0], part, !part && studio.picture().layers().get(studio.layer()).isAnimated(),
                tried -> {
                    now[0] = tried;
                    change(NO_SHADOW, () -> studio.shadow(tried));
                });
        change(NO_SHADOW, () -> {
            Area again = everyFrame == null ? studio.shadow(null) : Area.NONE;
            lastShadow = everyFrame == null ? lastShadow : now[0];
            studio.keepShadow(Boolean.TRUE.equals(everyFrame));
            return again;
        });
    }

    private void write(double x, double y) {
        Words words = studio.hint().contains("hidden") ? lastWords : dialogs.words(lastWords,
                tried -> change("Can't Write There", () -> studio.tryWords(tried, brush.colour(), x, y)));
        if (words == null) {
            change("Can't Write There", studio::cancel);
        } else {
            lastWords = words;
            change("Can't Write There", () -> studio.write(words, brush.colour(), x, y));
        }
    }

    private void showFrame(int which) {
        boolean marked = !studio.marked().isEmpty();
        again(studio.showFrame(which));
        if (marked || !frames.isPlaying()) {
            refresh();
        } else {
            frames.refresh();
        }
    }

    private FxFramesPanel.Actions frameActions() {
        return new FxFramesPanel.Actions() {
            @Override
            public void go(int frame) {
                showFrame(frame);
            }

            @Override
            public void add() {
                addFrame();
            }

            @Override
            public void copy() {
                copyFrame();
            }

            @Override
            public void move(int by) {
                change(NO_FRAME, () -> studio.moveFrame(by));
            }

            @Override
            public void remove() {
                removeFrame();
            }

            @Override
            public void time() {
                timing();
            }
        };
    }

    void addFrame() {
        change(NO_FRAME, studio::addFrame);
    }

    void copyFrame() {
        change(NO_FRAME, studio::copyFrame);
    }

    void removeFrame() {
        change(NO_FRAME, studio::removeFrame);
    }

    /** Asks how fast the animation is to be, and how often it repeats. */
    void timing() {
        frames.stop();
        boolean ready = studio.picture().isAnimation();
        Timing chosen = ready ? dialogs.timing(Timing.of(studio.picture(), studio.frame()), studio.picture().frames() > 1)
                : Timing.of(studio.picture(), 0);   // which says why it can't be
        if (chosen != null) {
            change(NO_FRAME, () -> studio.time(chosen));
        }
    }

    private FxLayersPanel.Actions layerActions() {
        return new FxLayersPanel.Actions() {
            @Override
            public void choose(int layer) {
                layers(() -> studio.choose(layer));
            }

            @Override
            public void name(int layer, String name) {
                layers(() -> studio.nameLayer(layer, name));
            }

            @Override
            public void show(int layer, boolean visible) {
                layers(() -> studio.showLayer(layer, visible));
            }

            @Override
            public void fade(int layer, int opacity) {
                layers(() -> studio.fadeLayer(layer, opacity));
            }

            @Override
            public void add() {
                layers(studio::addLayer);
            }

            @Override
            public void copy() {
                layers(studio::copyLayer);
            }

            @Override
            public void remove() {
                layers(studio::removeLayer);
            }

            @Override
            public void move(int by) {
                layers(() -> studio.moveLayer(by));
            }

            @Override
            public void merge() {
                layers(studio::mergeDown);
            }
        };
    }

    /** Copies the selected part, or else the layer. */
    void copy() {
        if (!drawing) {
            change("Can't Copy", () -> {
                clip.put(studio.copied());
                return Area.NONE;
            });
        }
    }

    /** Copies it, and then takes it away. */
    void cut() {
        if (!drawing) {
            change("Can't Cut", () -> {
                clip.put(studio.copied());
                return studio.cut();
            });
        }
    }

    /** Pastes what's on the clipboard as a new layer, in the middle of what's seen, ready to be moved. */
    void paste() {
        List<Opened> found = new ArrayList<>();
        if (drawing || !tried("Can't Paste", () -> found.addAll(clip.take()))) {
            return;
        }
        for (Opened each : found) {
            String question = studio.tooLarge(each.image());
            Boolean grow = question.isEmpty() ? Boolean.FALSE : dialogs.grow(question);
            double wide = scroll.getViewportBounds().getWidth();
            double high = scroll.getViewportBounds().getHeight();
            double[] middle = canvas.inPicture(left(canvas.getWidth(), wide, scroll.getHvalue()) + wide / 2,
                    left(canvas.getHeight(), high, scroll.getVvalue()) + high / 2);
            if (grow == null || !change("Can't Paste", () -> studio.paste(each.image(), middle[0], middle[1], grow))) {
                return;
            }
            brush = brush.with(Tool.SELECT);   // which moves it
            picked = "";
            tools.get(Tool.SELECT).setSelected(true);
            refresh();
            if (!each.pasteNotice().isEmpty()) {
                dialogs.say("Paste", each.pasteNotice());
            }
        }
    }

    void turn(Turn how, Turn.What what) {
        if (!drawing) {
            change("Can't Turn It", () -> studio.turn(how, what));
        }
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
                && attempt("Can't Start It", () -> document.start(size.pixelsWide(), size.pixelsHigh(), size.isAnimation()))) {
            framesShown.setSelected(size.isAnimation());
            zoom(100);
        }
    }

    void open() {
        if (!mayLeave()) {
            return;
        }
        Path file = dialogs.open();
        if (file != null) {
            load(file, "");
        }
    }

    /** Opens this file, once the picture that's open can go. */
    void open(Path file) {
        if (mayLeave()) {
            load(file, "");
        }
    }

    /** Opens the first of the files that were dropped on the window. */
    void openDropped(List<Path> files) {
        if (!files.isEmpty() && mayLeave()) {
            load(files.getFirst(), Document.onlyFirst(files));
        }
    }

    /** The latest files that were opened or saved. */
    Recent recent() {
        return document.recent();
    }

    private void load(Path file, String more) {
        String[] notice = {""};
        if (attempt("Can't Open " + file.getFileName(), () -> notice[0] = (document.open(file) + " " + more).strip())) {
            framesShown.setSelected(studio.picture().isAnimation());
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

    /** Saving, which can have something to say about what the file doesn't keep. */
    private interface Saving {
        String save() throws PaintException;
    }

    private boolean write(Saving how) {
        String[] notice = {""};
        boolean saved = tried("Can't Save", () -> notice[0] = how.save());
        refresh();
        if (saved && !notice[0].isEmpty()) {
            dialogs.say(document.name(), notice[0]);
        }
        return saved;
    }

    /** Something that puts another picture in place of this one. */
    private boolean attempt(String title, Attempt what) {
        drawing = false;
        frames.stop();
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
        matching.setVisible(brush.tool().canMatch());
        matching.setManaged(brush.tool().canMatch());
        filled.setVisible(!brush.tool().canMatch() && !brush.tool().hasStrength() && !brush.tool().hasTolerance());
        filled.setManaged(filled.isVisible());
        strength.getParent().setVisible(brush.tool().hasStrength());
        strength.getParent().setManaged(brush.tool().hasStrength());
        strengthIs.setText("Strength " + brush.strength() + "%");
        tolerance.getParent().setVisible(brush.tool().hasTolerance());
        tolerance.getParent().setManaged(brush.tool().hasTolerance());
        toleranceIs.setText("Tolerance " + brush.tolerance() + "%");
        colour.setValue(Color.web(Colours.hex(brush.colour())));
        undo.setDisable(!studio.canUndo());
        redo.setDisable(!studio.canRedo());
        Area marked = studio.marked();
        crop.setDisable(marked.isEmpty());
        turns.getItems().getLast().setDisable(!studio.isSelection());
        about.setText(document.describe() + (marked.isEmpty() ? "" : ". Marked: "
                + Document.size(marked.width(), marked.height())) + (studio.hint().isEmpty() ? "" : ". " + studio.hint())
                + (picked.isEmpty() ? "" : ". " + picked));
        layers.refresh();
        boolean now = studio.picture().isAnimation();
        if (now && !animated) {
            framesShown.setSelected(true);
        }
        animated = now;
        frames.refresh();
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
