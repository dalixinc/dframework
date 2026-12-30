package com.dframework.office.fx;

import com.dframework.fx.FxIcons;
import com.dframework.fx.menu.DContextMenu;
import com.dframework.kb.fx.FxHelpWindow;
import com.dframework.office.Help;
import com.dframework.office.verba.Clipped;
import com.dframework.office.verba.Commands;
import com.dframework.office.verba.Commands.Command;
import com.dframework.office.verba.Desk;
import com.dframework.office.verba.Desk.Sheet;
import com.dframework.office.verba.Editor;
import com.dframework.office.verba.Finder;
import com.dframework.office.verba.PageStack;
import com.dframework.office.verba.Style;
import com.dframework.office.verba.Typefaces;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Side;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ColorPicker;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.CustomMenuItem;
import javafx.scene.control.Label;
import javafx.scene.control.Labeled;
import javafx.scene.control.MenuItem;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.Tooltip;
import javafx.scene.input.Clipboard;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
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
import javafx.util.Duration;

/** DVerba's screen: the documents in tabs, one formatting bar, and the page. */
final class FxVerbaView extends BorderPane implements Commands.Screen {

    private static final String TIGHT = "-fx-padding: 3 5 3 5;";

    private final Desk desk;
    private final FxAsks asks;
    private final Commands commands;
    private final Map<Command, KeyCombination> keys = new HashMap<>();
    final FxPageView page;
    final TabPane tabs = new TabPane();
    final ComboBox<String> style = new ComboBox<>();
    final ComboBox<String> font = new ComboBox<>();
    final ComboBox<String> size = new ComboBox<>();
    final Map<Command, ButtonBase> buttons = new HashMap<>();
    final FlowPane finding = new FlowPane(5, 4);
    final TextField findWords = new TextField();
    final TextField replaceWith = new TextField();
    final CheckBox matchCase = new CheckBox("Match case");
    final CheckBox wholeWords = new CheckBox("Whole words");
    final Label status = new Label();
    final Label note = new Label();
    private final Button percent = new Button("100%");
    private final PauseTransition counting = new PauseTransition(Duration.millis(250));
    private final Set<Editor> watched = new HashSet<>();
    private Sheet showing;
    /** Whether the bar is being set to what's at the cursor, rather than by a person. */
    private boolean refreshing;

    /** @param asks shows its notes here, or null if something else answers */
    FxVerbaView(Desk desk, FxAsks asks) {
        this.desk = desk;
        this.asks = asks;
        this.commands = new Commands(desk, this);
        this.showing = desk.shown();
        this.page = new FxPageView(showing.editor(), this::dropped, now -> percent.setText(now + "%"));
        if (asks != null) {
            asks.showNotes(this::say);
        }
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.ALL_TABS);
        tabs.setMinHeight(Region.USE_PREF_SIZE);
        tabs.setFocusTraversable(false);
        setTop(new VBox(actionBar(), formatBar(), findBar(), tabs));
        setCenter(page);
        setBottom(statusBar());
        for (Command each : commands.all()) {
            if (!each.keys().isEmpty()) {
                keys.put(each, KeyCombination.valueOf(each.keys()));
            }
        }
        addEventFilter(KeyEvent.KEY_PRESSED, this::key);
        addEventFilter(ScrollEvent.SCROLL, e -> {
            if (e.isShortcutDown() && e.getDeltaY() != 0) {
                zoom(e.getDeltaY() > 0 ? 1 : -1);
                e.consume();
            }
        });
        DContextMenu.addItems(page, target -> menuItems());
        tabs.getSelectionModel().selectedIndexProperty().addListener((all, was, now) -> {
            if (!refreshing && now.intValue() >= 0) {
                desk.show(desk.sheets().get(now.intValue()));
                Platform.runLater(page::requestFocus);
            }
        });
        counting.setOnFinished(e -> count());
        desk.onChange(this::deskChanged);
        deskChanged();
        Thread.ofVirtual().start(() -> {
            List<String> families = Typefaces.here().families();
            Platform.runLater(() -> fillFonts(families));
        });
        Platform.runLater(page::requestFocus);
    }

    Desk desk() {
        return desk;
    }

    Commands commands() {
        return commands;
    }

    private Editor editor() {
        return desk.shown().editor();
    }

    private void key(KeyEvent e) {
        for (Command each : commands.all()) {
            KeyCombination on = keys.get(each);
            if (on != null && on.match(e) && (!each.inText() || e.getTarget() == page)) {
                e.consume();
                each.run().run();
                return;
            }
        }
    }

    // ---- laying it out ----------------------------------------------------------------------

    private static FlowPane bar() {
        FlowPane bar = new FlowPane(2, 3);
        bar.setPadding(new Insets(2, 6, 2, 6));
        bar.setAlignment(Pos.CENTER_LEFT);
        return bar;
    }

    private static Region gap() {
        Region gap = new Region();
        gap.setPrefWidth(6);
        return gap;
    }

    private static <T extends Labeled> T compact(T button, String tip) {
        button.setFocusTraversable(false);   // so that the page keeps the cursor
        button.setStyle(TIGHT);
        button.setMinWidth(Region.USE_PREF_SIZE);
        button.setTooltip(new Tooltip(tip));
        return button;
    }

    private Node actionBar() {
        FlowPane bar = bar();
        for (Command each : List.of(commands.startNew, commands.open, commands.save, commands.print, commands.savePdf)) {
            bar.getChildren().add(button(each));
        }
        bar.getChildren().addAll(gap(), button(commands.undo), button(commands.redo), gap());
        for (Command each : List.of(commands.picture, commands.link, commands.find)) {
            Button button = button(each);
            button.setText(each == commands.find ? "Find" : each.words().replace("\u2026", ""));
            bar.getChildren().add(button);
        }
        Button out = compact(new Button("\u2212"), commands.zoomOut.tip());
        Button in = compact(new Button("+"), commands.zoomIn.tip());
        out.setOnAction(e -> zoom(-1));
        in.setOnAction(e -> zoom(1));
        compact(percent, "Choose how large it's shown").setPrefWidth(56);
        percent.setOnAction(e -> {
            List<MenuItem> items = new ArrayList<>();
            items.add(item("As large as fits", () -> page.zoom(0)));
            PageStack.ZOOMS.forEach(each -> items.add(item(each + "%", () -> page.zoom(each))));
            below(percent, items);
        });
        Button help = compact(new Button("Help"), "How to write, format and save a document (F1)");
        help.setOnAction(e -> FxHelpWindow.open(getScene().getWindow(), Help.DECK));
        bar.getChildren().addAll(gap(), out, percent, in, gap(), help);
        return bar;
    }

    private Button button(Command command) {
        Button button = compact(new Button(), command.tip());
        Runnable set = () -> button.setGraphic(FxIcons.view(FxIcons.small(command.icon(), 16), 16));
        set.run();
        FxIcons.onChange(set);
        named(button, command);
        return button;
    }

    private void named(ButtonBase button, Command command) {
        button.setAccessibleText(command.words());
        button.setOnAction(e -> {
            command.run().run();
            refresh();   // a button that stays down only does so if the text is that way
            focusPage();
        });
        buttons.put(command, button);
    }

    private void focusPage() {
        if (!finding.isVisible() || !findWords.isFocused()) {
            page.requestFocus();
        }
    }

    private Node formatBar() {
        FlowPane bar = bar();
        for (Style each : Style.values()) {
            style.getItems().add(each.label());
        }
        combo(style, "Style", 128, chosen -> editor().style(Style.values()[style.getSelectionModel().getSelectedIndex()]));
        font.setEditable(true);
        size.setEditable(true);
        Commands.SIZES.forEach(each -> size.getItems().add(Commands.size(each)));
        combo(font, "Font", 155, chosen -> {
            if (!chosen.isBlank()) {
                editor().look(look -> look.withFont(chosen.strip()));
            }
        });
        combo(size, "Size", 70, chosen -> {
            try {
                double points = Double.parseDouble(chosen.strip().replace(',', '.'));
                editor().look(look -> look.withSize(points));
            } catch (NumberFormatException e) {
                refresh();   // it isn't a size, so the old one comes back
            }
        });
        bar.getChildren().addAll(style, font, size, gap());
        commands.effects.forEach(each -> bar.getChildren().add(toggle(each)));
        bar.getChildren().addAll(
                colours(Commands.COLOUR, "Text colour", "Black", Commands.COLOURS, colour -> editor().look(look -> look.withColour(colour == null ? 0 : colour))),
                colours(Commands.HIGHLIGHT, "Highlight", "None", Commands.HIGHLIGHTS, colour -> editor().look(look -> look.withHighlight(colour))), gap());
        commands.aligns.forEach(each -> bar.getChildren().add(toggle(each)));
        Button spacing = compact(new Button(), "Line spacing");
        spacing.setGraphic(glyph(Commands.SPACING, spacing));
        spacing.setAccessibleText("Line spacing");
        spacing.setOnAction(e -> below(spacing, Commands.SPACINGS.stream().map(each -> item(String.valueOf(each), () -> commands.spacing(each))).toList()));
        bar.getChildren().addAll(spacing, gap());
        commands.lists.forEach(each -> bar.getChildren().add(toggle(each)));
        return bar;
    }

    private void combo(ComboBox<String> box, String name, double wide, Consumer<String> chosen) {
        box.setTooltip(new Tooltip(name));
        box.setAccessibleText(name);
        box.setVisibleRowCount(16);
        box.setPrefWidth(wide);
        box.setFocusTraversable(false);
        box.setOnAction(e -> {
            if (!refreshing && box.getValue() != null) {
                chosen.accept(box.getValue());
                Platform.runLater(page::requestFocus);
            }
        });
    }

    private static Node glyph(String shape, Labeled on) {
        SVGPath path = new SVGPath();
        path.setContent(shape);
        path.setFill(null);
        path.strokeProperty().bind(on.textFillProperty());
        path.setStrokeWidth(1.5);
        path.setStrokeLineCap(StrokeLineCap.ROUND);
        path.setStrokeLineJoin(StrokeLineJoin.ROUND);
        // Each is drawn on a square of 20, and keeps its place on it.
        Rectangle square = new Rectangle(20, 20, Color.TRANSPARENT);
        javafx.scene.layout.Pane pane = new javafx.scene.layout.Pane(square, path);
        pane.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        return pane;
    }

    private ButtonBase toggle(Command command) {
        ButtonBase button = compact(command.on() == null ? new Button() : new ToggleButton(), command.tip());
        button.setGraphic(glyph(command.glyph(), button));
        button.setStyle("-fx-padding: 1 3 1 3;");
        named(button, command);
        return button;
    }

    private Button colours(String shape, String name, String none, List<Integer> colours, Consumer<Integer> chosen) {
        Button button = compact(new Button(), name);
        button.setGraphic(glyph(shape, button));
        button.setStyle("-fx-padding: 1 3 1 3;");
        button.setAccessibleText(name);
        button.setOnAction(e -> {
            ContextMenu menu = new ContextMenu();
            Consumer<Integer> choose = colour -> {
                menu.hide();
                chosen.accept(colour);
                page.requestFocus();
            };
            TilePane grid = new TilePane(3, 3);
            grid.setPrefColumns(6);
            for (int colour : colours) {
                Button swatch = compact(new Button(), String.format("#%06X", colour));
                swatch.setGraphic(new Rectangle(18, 18, CanvasPen.colour(colour)));
                swatch.setStyle("-fx-padding: 2;");
                swatch.setOnAction(pressed -> choose.accept(colour));
                grid.getChildren().add(swatch);
            }
            ColorPicker other = new ColorPicker(Color.BLUE);
            other.setOnAction(picked -> {
                Color now = other.getValue();
                choose.accept((int) Math.round(now.getRed() * 255) << 16 | (int) Math.round(now.getGreen() * 255) << 8 | (int) Math.round(now.getBlue() * 255));
            });
            menu.getItems().addAll(new CustomMenuItem(grid, false), item(none, () -> choose.accept(null)),
                    new CustomMenuItem(new HBox(6, new Label("Other"), other), false));
            menu.show(button, Side.BOTTOM, 0, 0);
        });
        return button;
    }

    private static MenuItem item(String words, Runnable run) {
        MenuItem item = new MenuItem(words);
        item.setMnemonicParsing(false);
        item.setOnAction(e -> run.run());
        return item;
    }

    private static void below(Node button, List<MenuItem> items) {
        ContextMenu menu = new ContextMenu();
        menu.getItems().setAll(items);
        menu.show(button, Side.BOTTOM, 0, 0);
    }

    List<MenuItem> menuItems() {
        List<MenuItem> items = new ArrayList<>();
        for (Command each : commands.menu()) {
            MenuItem item = item(each.words(), each.run());
            item.setDisable(!editor().selected() && (each == commands.cut || each == commands.copy));
            if (keys.containsKey(each)) {
                item.setAccelerator(keys.get(each));
            }
            items.add(item);
        }
        return items;
    }

    private Node statusBar() {
        status.setId("status");
        note.setId("note");
        status.setMinWidth(Region.USE_PREF_SIZE);
        note.setMaxWidth(Double.MAX_VALUE);
        note.setAlignment(Pos.CENTER_RIGHT);
        HBox.setHgrow(note, Priority.ALWAYS);
        HBox bar = new HBox(12, status, note);
        bar.setPadding(new Insets(3, 8, 3, 8));
        return bar;
    }

    // ---- showing what's there ---------------------------------------------------------------

    private void fillFonts(List<String> families) {
        refreshing = true;
        String now = font.getValue();
        font.getItems().setAll(families);
        font.setValue(now);
        refreshing = false;
    }

    private void deskChanged() {
        List<Sheet> sheets = desk.sheets();
        Sheet now = desk.shown();
        Set<Editor> open = sheets.stream().map(Sheet::editor).collect(Collectors.toSet());
        if (now != showing) {
            showing = now;
            page.show(now.editor());
        }
        watched.retainAll(open);
        page.forget(open);
        for (Sheet each : sheets) {
            if (watched.add(each.editor())) {
                each.editor().onChange(() -> {
                    if (desk.shown() == each) {
                        refresh();
                    }
                });
            }
        }
        refreshing = true;
        tabs.getTabs().removeIf(tab -> !sheets.contains(sheet(tab)));
        for (int i = 0; i < sheets.size(); i++) {
            Sheet sheet = sheets.get(i);
            if (i == tabs.getTabs().size()) {
                Tab tab = new Tab();
                tab.setUserData(sheet);
                tab.setOnCloseRequest(e -> {
                    e.consume();   // the desk asks first, and then it goes
                    desk.close(sheet);
                });
                tabs.getTabs().add(tab);
            }
            name(tabs.getTabs().get(i));
        }
        tabs.getSelectionModel().select(sheets.indexOf(now));
        refreshing = false;
        refresh();
    }

    private static Sheet sheet(Tab tab) {
        return (Sheet) tab.getUserData();
    }

    private static void name(Tab tab) {
        Sheet sheet = sheet(tab);
        String words = (sheet.editor().unsaved() ? "\u2022 " : "") + sheet.name();
        if (!words.equals(tab.getText())) {
            tab.setText(words);
            tab.setTooltip(new Tooltip(sheet.file() == null ? "Not saved yet" : sheet.file().toString()));
        }
    }

    /** Shows how the text at the cursor is, on the bar. */
    void refresh() {
        refreshing = true;
        Editor.Now now = editor().now();
        style.getSelectionModel().select(now.style().ordinal());
        set(font, now.look().font());
        set(size, Commands.size(now.look().size()));
        buttons.forEach((command, button) -> {
            if (button instanceof ToggleButton toggle) {
                toggle.setSelected(command.on().test(now));
            }
        });
        buttons.get(commands.undo).setDisable(!now.canUndo());
        buttons.get(commands.redo).setDisable(!now.canRedo());
        int at = tabs.getSelectionModel().getSelectedIndex();
        if (at >= 0) {
            name(tabs.getTabs().get(at));
        }
        refreshing = false;
        counting.playFromStart();   // once the typing stops for a moment
    }

    private static void set(ComboBox<String> box, String now) {
        if (!now.equals(box.getValue()) || !now.equals(box.getEditor().getText())) {
            box.setValue(now);
            box.getEditor().setText(now);
        }
    }

    void count() {
        status.setText(Commands.status(desk.shown()));
        status.setTooltip(new Tooltip(Commands.counted(editor().counts())));
    }

    private void say(String words) {
        note.setText(words);
        note.setTooltip(words.isEmpty() ? null : new Tooltip(words));
    }

    // ---- what only a screen can do ----------------------------------------------------------

    @Override
    public void copy() {
        if (editor().selected() && !Clipboard.getSystemClipboard().setContent(FxClips.content(editor().copied()))) {
            say("Another program is using the clipboard. Try again in a moment.");
        }
    }

    @Override
    public void cut() {
        if (editor().selected()) {
            copy();
            editor().delete(true, false);
        }
    }

    @Override
    public void paste() {
        desk.paste(FxClips.read(Clipboard.getSystemClipboard()));
    }

    @Override
    public void pastePlain() {
        desk.pastePlain(FxClips.read(Clipboard.getSystemClipboard()));
    }

    /** The cursor is already where it was dropped. Files that aren't pictures are opened. */
    private void dropped(Clipped clipped) {
        if (clipped.files() != null && !clipped.files().isEmpty()) {
            desk.dropped(clipped.files());
        } else {
            desk.paste(clipped);
        }
        page.requestFocus();
    }

    @Override
    public void zoom(int step) {
        if (step == 0) {
            page.zoom(0);
            return;
        }
        int now = page.percent();
        List<Integer> all = PageStack.ZOOMS;
        page.zoom(step > 0 ? all.stream().filter(each -> each > now).findFirst().orElse(all.getLast())
                : all.reversed().stream().filter(each -> each < now).findFirst().orElse(all.getFirst()));
    }

    @Override
    public void print() {
        FxPrinting.print(editor().layout(), desk.shown().name(), getScene().getWindow(), this::say);
    }

    // ---- finding ----------------------------------------------------------------------------

    private Node findBar() {
        findWords.setAccessibleText("Find");
        replaceWith.setAccessibleText("Replace with");
        findWords.setPrefColumnCount(12);
        replaceWith.setPrefColumnCount(12);
        findWords.setOnAction(e -> findNext(true));
        replaceWith.setOnAction(e -> replace());
        finding.getChildren().addAll(new Label("Find"), findWords, small("Previous", () -> findNext(false)), small("Next", () -> findNext(true)), matchCase,
                wholeWords, new Label("Replace with"), replaceWith, small("Replace", this::replace), small("Replace All", this::replaceAll),
                small("Done", this::endFind));
        finding.setAlignment(Pos.CENTER_LEFT);
        finding.setPadding(new Insets(3, 6, 3, 6));
        finding.managedProperty().bind(finding.visibleProperty());
        finding.setVisible(false);
        finding.addEventHandler(KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == KeyCode.ESCAPE) {
                endFind();
                e.consume();
            }
        });
        return finding;
    }

    private static Button small(String words, Runnable run) {
        Button button = new Button(words);
        button.setFocusTraversable(false);
        button.setStyle(TIGHT);
        button.setMinWidth(Region.USE_PREF_SIZE);
        button.setOnAction(e -> run.run());
        return button;
    }

    @Override
    public void find() {
        String chosen = editor().copied().text();
        if (!chosen.isBlank() && chosen.length() < 100 && chosen.indexOf('\n') < 0) {
            findWords.setText(chosen);
        }
        finding.setVisible(true);
        findWords.requestFocus();
        findWords.selectAll();
    }

    private void endFind() {
        finding.setVisible(false);
        page.requestFocus();
    }

    private Finder finder() {
        return new Finder(findWords.getText(), matchCase.isSelected(), wholeWords.isSelected());
    }

    @Override
    public void findNext(boolean forward) {
        if (findWords.getText().isEmpty()) {
            find();
            return;
        }
        say(editor().find(finder(), forward) ? "" : "There's no \u201c" + findWords.getText() + "\u201d in this document.");
    }

    private void replace() {
        if (!findWords.getText().isEmpty()) {
            say(editor().replace(finder(), replaceWith.getText()) ? "" : "There are no more.");
        }
    }

    private void replaceAll() {
        if (!findWords.getText().isEmpty()) {
            int count = editor().replaceAll(finder(), replaceWith.getText());
            say(count == 0 ? "There are none to replace." : "Replaced " + count + ".");
        }
    }
}
