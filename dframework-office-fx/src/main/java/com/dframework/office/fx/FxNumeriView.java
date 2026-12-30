package com.dframework.office.fx;

import static com.dframework.office.fx.FxBars.bar;
import static com.dframework.office.fx.FxBars.below;
import static com.dframework.office.fx.FxBars.compact;
import static com.dframework.office.fx.FxBars.gap;
import static com.dframework.office.fx.FxBars.glyph;
import static com.dframework.office.fx.FxBars.item;
import static com.dframework.office.fx.FxBars.small;

import com.dframework.fx.FxIcons;
import com.dframework.fx.menu.DContextMenu;
import com.dframework.kb.fx.FxHelpWindow;
import com.dframework.office.Help;
import com.dframework.office.Recovering;
import com.dframework.office.numeri.BookCommands;
import com.dframework.office.numeri.BookCommands.Command;
import com.dframework.office.numeri.BookDesk;
import com.dframework.office.numeri.BookEditor;
import com.dframework.office.numeri.BookPages;
import com.dframework.office.numeri.CellFormat;
import com.dframework.office.numeri.Seek;
import com.dframework.office.numeri.Sheet;
import com.dframework.office.numeri.Workbook;
import com.dframework.office.recovery.Found;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.Tooltip;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/** DNumeri's screen: the workbooks in tabs, the bars, the formula, the cells, and the sheets along the bottom. */
final class FxNumeriView extends BorderPane implements BookCommands.Screen {

    private final BookDesk desk;
    private final BookCommands commands;
    private final Map<Command, KeyCombination> keys = new HashMap<>();
    final TextField place = new TextField();
    final TextField formula = new TextField();
    final FxGridView grid;
    final TabPane tabs = new TabPane();
    final FlowPane sheets = bar();
    final ComboBox<String> shape = new ComboBox<>();
    final Map<Command, ButtonBase> buttons = new HashMap<>();
    final FlowPane finding = new FlowPane(5, 4);
    final TextField findWords = new TextField();
    final TextField replaceWith = new TextField();
    final CheckBox matchCase = new CheckBox("Match case");
    final CheckBox whole = new CheckBox("Whole cell");
    final Label status = new Label();
    final Label note = new Label();
    /** What has no recovery copy, if anything. */
    final Label sign = new Label();
    private final Button percent = new Button("100%");
    private final Set<BookEditor> watched = new HashSet<>();
    private List<String> sheetsShown = List.of();
    /** Whether the bars are being set to what's in the cell, rather than by a person. */
    private boolean refreshing;

    /** @param asks shows its notes here, or null if something else answers */
    FxNumeriView(BookDesk desk, FxAsks asks) {
        this.desk = desk;
        this.commands = new BookCommands(desk, this);
        this.grid = new FxGridView(desk, formula, files -> {
            if (grid().finish()) {
                files.forEach(file -> desk.open(file.toPath()));
            }
        });
        if (asks != null) {
            asks.showNotes(this::say);
        }
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.ALL_TABS);
        tabs.setMinHeight(Region.USE_PREF_SIZE);
        tabs.setFocusTraversable(false);
        setTop(new VBox(actionBar(), formatBar(), findBar(), tabs, formulaBar()));
        setCenter(grid);
        setBottom(new VBox(sheets, statusBar()));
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
        DContextMenu.addItems(grid, target -> menuItems());
        tabs.getSelectionModel().selectedIndexProperty().addListener((all, was, now) -> {
            if (!refreshing && now.intValue() >= 0) {
                BookDesk.Tab chosen = desk.tabs().get(now.intValue());
                if (grid.finish()) {
                    desk.show(chosen);
                    Platform.runLater(grid::requestFocus);
                } else {
                    Platform.runLater(this::deskChanged);   // what's typed has to be put right first
                }
            }
        });
        desk.onChange(this::deskChanged);
        if (desk.recovery() != null) {
            desk.recovery().onChange(() -> Platform.runLater(this::showSign));
        }
        deskChanged();
        Platform.runLater(grid::requestFocus);
    }

    private FxGridView grid() {
        return grid;
    }

    BookDesk desk() {
        return desk;
    }

    BookCommands commands() {
        return commands;
    }

    private BookEditor editor() {
        return desk.shown().editor();
    }

    /** What's being typed is put in its cell first, so that it's saved, printed or counted too. */
    void run(Command command) {
        if (grid.finish()) {
            command.run().run();
        }
    }

    /** Opens a recovery copy, once what's being typed is in its cell. */
    boolean recover(Found found) {
        return grid.finish() && desk.recover(found);
    }

    /** Whether the program can close. */
    boolean mayLeave() {
        return grid.finish() && desk.mayLeave();
    }

    private void key(KeyEvent e) {
        for (Command each : commands.all()) {
            KeyCombination on = keys.get(each);
            if (on != null && on.match(e) && (!each.inGrid() || e.getTarget() == grid)) {
                e.consume();
                // Another sheet can be looked at in the middle of a formula, to point at its cells.
                if (grid.canPointElsewhere() && each.keys().contains("PAGE_")) {
                    each.run().run();
                    return;
                }
                run(each);
                if (each.inGrid() && each != commands.find && !each.keys().equals("Shortcut+A")) {
                    grid.reveal();
                }
                return;
            }
        }
    }

    // ---- laying it out ----------------------------------------------------------------------

    private Node actionBar() {
        FlowPane bar = bar();
        for (Command each : List.of(commands.startNew, commands.open, commands.save, commands.print, commands.savePdf)) {
            bar.getChildren().add(button(each));
        }
        bar.getChildren().addAll(gap(), button(commands.undo), button(commands.redo), gap());
        for (Command each : List.of(commands.find, commands.sort, commands.freeze)) {
            Button button = button(each);
            button.setText(each == commands.find ? "Find" : each.words().replace("\u2026", ""));
            bar.getChildren().add(button);
        }
        Button cells = compact(new Button("Rows and Columns \u25be"), "Insert, delete, fill and fit rows and columns");
        cells.setOnAction(e -> below(cells, commands.cells.stream().map(this::menuItem).toList()));
        Button out = compact(new Button("\u2212"), commands.zoomOut.tip());
        Button in = compact(new Button("+"), commands.zoomIn.tip());
        out.setOnAction(e -> zoom(-1));
        in.setOnAction(e -> zoom(1));
        compact(percent, "Choose how large it's shown").setPrefWidth(56);
        percent.setOnAction(e -> below(percent, BookCommands.ZOOMS.stream().map(each -> item(each + "%", () -> zoomTo(each))).toList()));
        Button help = compact(new Button("Help"), Help.HINT);
        help.setOnAction(e -> FxHelpWindow.open(getScene().getWindow(), Help.DECK));
        bar.getChildren().addAll(cells, gap(), out, percent, in, gap(), help);
        return bar;
    }

    private Button button(Command command) {
        Button button = compact(new Button(), command.tip());
        if (command.icon() == null) {
            button.setText(command.words());
        } else {
            Runnable set = () -> button.setGraphic(FxIcons.view(FxIcons.small(command.icon(), 16), 16));
            set.run();
            FxIcons.onChange(set);
        }
        named(button, command);
        return button;
    }

    private void named(ButtonBase button, Command command) {
        button.setAccessibleText(command.words());
        button.setOnAction(e -> {
            run(command);
            refresh();   // a button that stays down only does so if the cell is that way
            if (command != commands.find && !grid.typing()) {
                grid.requestFocus();
            }
        });
        buttons.put(command, button);
    }

    private ButtonBase toggle(Command command) {
        ButtonBase button = compact(command.on() == null ? new Button() : new ToggleButton(), command.tip());
        button.setGraphic(glyph(command.glyph(), button));
        button.setStyle("-fx-padding: 1 3 1 3;");
        named(button, command);
        return button;
    }

    private Node formatBar() {
        FlowPane bar = bar();
        BookCommands.SHAPES.forEach(each -> shape.getItems().add(each.words()));
        shape.setTooltip(new Tooltip("How numbers are shown"));
        shape.setAccessibleText("How numbers are shown");
        shape.setVisibleRowCount(24);
        shape.setPrefWidth(190);
        shape.setFocusTraversable(false);
        shape.setOnAction(e -> {
            int chosen = shape.getSelectionModel().getSelectedIndex();
            if (!refreshing && chosen >= 0) {
                look(look -> look.with(BookCommands.SHAPES.get(chosen).format()));
            }
        });
        bar.getChildren().add(shape);
        commands.decimals.forEach(each -> bar.getChildren().add(toggle(each)));
        bar.getChildren().add(gap());
        commands.effects.forEach(each -> bar.getChildren().add(toggle(each)));
        Button lines = compact(new Button(), "Lines round the cells");
        lines.setGraphic(glyph(BookCommands.BORDERS, lines));
        lines.setStyle("-fx-padding: 1 3 1 3;");
        lines.setAccessibleText("Lines round the cells");
        lines.setOnAction(e -> below(lines, commands.borders.stream().map(this::menuItem).toList()));
        bar.getChildren().addAll(
                FxBars.colours(BookCommands.COLOUR, "Text colour", "Black", BookCommands.COLOURS, colour -> look(look -> look.withColour(colour))),
                FxBars.colours(BookCommands.FILL, "Fill colour", "None", BookCommands.FILLS, colour -> look(look -> look.withFill(colour))), lines, gap());
        commands.aligns.forEach(each -> bar.getChildren().add(toggle(each)));
        return bar;
    }

    private void look(UnaryOperator<CellFormat> how) {
        if (grid.finish()) {
            editor().format(how);
            Platform.runLater(grid::requestFocus);
        }
    }

    private Node formulaBar() {
        place.setId("place");
        place.setPrefColumnCount(8);
        place.setFocusTraversable(false);
        place.setTooltip(new Tooltip("The cell that's selected. Type another, such as B7 or B7:C9, and press Enter to go there"));
        place.setAccessibleText("Selected cell");
        place.setOnAction(e -> {
            String to = place.getText();
            if (editor().goTo(to)) {
                grid.reveal();
                grid.requestFocus();
            } else {
                say("There's no cell called \u201c" + to.strip() + "\u201d.");
                refresh();
            }
        });
        place.focusedProperty().addListener((all, was, now) -> {
            if (now && grid.typing()) {
                Platform.runLater(() -> {
                    if (grid.finish()) {
                        place.requestFocus();
                        place.selectAll();
                    }
                });
            }
        });
        formula.setId("formula");
        formula.setFocusTraversable(false);
        formula.setTooltip(new Tooltip("What's in the cell. A formula starts with ="));
        formula.setAccessibleText("Formula");
        HBox.setHgrow(formula, Priority.ALWAYS);
        HBox bar = new HBox(4, place, formula);
        bar.setPadding(new Insets(3, 4, 3, 4));
        return bar;
    }

    private MenuItem menuItem(Command command) {
        MenuItem item = item(command.words(), () -> {
            run(command);
            if (!grid.typing()) {
                grid.requestFocus();
            }
        });
        if (keys.containsKey(command)) {
            item.setAccelerator(keys.get(command));
        }
        return item;
    }

    List<MenuItem> menuItems() {
        return commands.menu().stream().map(this::menuItem).toList();
    }

    private Node statusBar() {
        status.setId("status");
        note.setId("note");
        note.setMaxWidth(Double.MAX_VALUE);
        note.setAlignment(Pos.CENTER_RIGHT);
        HBox.setHgrow(note, Priority.ALWAYS);
        HBox bar = new HBox(12, status, note, sign);
        sign.setId("sign");
        sign.setMinWidth(Region.USE_PREF_SIZE);
        bar.setPadding(new Insets(3, 8, 3, 8));
        return bar;
    }

    // ---- showing what's there ---------------------------------------------------------------

    private void deskChanged() {
        List<BookDesk.Tab> open = desk.tabs();
        watched.retainAll(open.stream().map(BookDesk.Tab::editor).collect(Collectors.toSet()));
        for (BookDesk.Tab each : open) {
            if (watched.add(each.editor())) {
                each.editor().onChange(() -> {
                    if (desk.shown() == each) {
                        refresh();
                    }
                });
            }
        }
        refreshing = true;
        tabs.getTabs().removeIf(tab -> !open.contains(book(tab)));
        for (int i = 0; i < open.size(); i++) {
            BookDesk.Tab each = open.get(i);
            if (i == tabs.getTabs().size() || book(tabs.getTabs().get(i)) != each) {
                Tab tab = new Tab();
                tab.setUserData(each);
                tab.setOnCloseRequest(e -> {
                    e.consume();   // the desk asks first, and then it goes
                    if (grid.finish()) {
                        desk.close(each);
                    }
                });
                tabs.getTabs().add(i, tab);
            }
            name(tabs.getTabs().get(i));
        }
        tabs.getSelectionModel().select(open.indexOf(desk.shown()));
        refreshing = false;
        refresh();
    }

    private static BookDesk.Tab book(Tab tab) {
        return (BookDesk.Tab) tab.getUserData();
    }

    private static void name(Tab tab) {
        BookDesk.Tab book = book(tab);
        String words = book.title();
        if (!words.equals(tab.getText())) {
            tab.setText(words);
            tab.setTooltip(new Tooltip(book.file() == null ? "Not saved yet" : book.file().toString()));
        }
    }

    /** Shows how the cell is on the bars, and what's selected. */
    void refresh() {
        refreshing = true;
        BookEditor editor = editor();
        CellFormat look = editor.look();
        shape.getSelectionModel().select(BookCommands.shape(look.number()));
        buttons.forEach((command, button) -> {
            if (button instanceof ToggleButton toggle) {
                toggle.setSelected(command.on().test(look));
            }
        });
        buttons.get(commands.undo).setDisable(!editor.book().canUndo());
        buttons.get(commands.redo).setDisable(!editor.book().canRedo());
        int at = tabs.getSelectionModel().getSelectedIndex();
        if (at >= 0) {
            name(tabs.getTabs().get(at));
        }
        place.setText(BookCommands.place(editor));
        status.setText(BookCommands.status(desk.shown()));
        showSheets();
        grid.refresh();
        refreshing = false;
    }

    private void showSheets() {
        List<String> names = editor().book().book().sheets().stream().map(Sheet::name).toList();
        if (!names.equals(sheetsShown)) {
            sheetsShown = names;
            sheets.getChildren().clear();
            for (int i = 0; i < names.size(); i++) {
                int which = i;
                ToggleButton button = compact(new ToggleButton(names.get(i)), "Double-click to rename it. Right-click for more");
                button.setMnemonicParsing(false);   // a name can have a _ in it
                button.setOnAction(e -> goToSheet(which));
                button.setOnMouseClicked(e -> {
                    if (e.getClickCount() == 2 && e.getButton() == MouseButton.PRIMARY && grid.finish()) {
                        desk.renameSheet();
                    }
                });
                DContextMenu.addItems(button, target -> {
                    goToSheet(which);
                    return commands.sheets.stream().map(this::menuItem).toList();
                });
                sheets.getChildren().add(button);
            }
            Button add = compact(new Button("+"), commands.sheets.getFirst().tip());
            add.setAccessibleText(commands.sheets.getFirst().words());
            add.setOnAction(e -> {
                run(commands.sheets.getFirst());
                grid.requestFocus();
            });
            sheets.getChildren().add(add);
        }
        for (int i = 0; i < names.size(); i++) {
            ((ToggleButton) sheets.getChildren().get(i)).setSelected(i == editor().sheet());
        }
    }

    private void goToSheet(int which) {
        if (grid.canPointElsewhere() || grid.finish()) {
            editor().showSheet(which);
            if (!grid.typing()) {
                grid.requestFocus();
            }
        }
        refresh();
    }

    /** Shows, for as long as it's so, that something open has no recovery copy, and says why once. */
    private void showSign() {
        String now = Recovering.sign(desk.recovery());
        if (!now.equals(sign.getText())) {
            sign.setText(now);
            sign.setTooltip(now.isEmpty() ? null : new Tooltip(Recovering.why(desk.recovery())));
            say(now.isEmpty() ? Recovering.AGAIN : Recovering.why(desk.recovery()));
        }
    }

    private void say(String words) {
        note.setText(words);
        note.setTooltip(words.isEmpty() ? null : new Tooltip(words));
    }

    // ---- what only a screen can do ----------------------------------------------------------

    private void put(String text) {
        ClipboardContent content = new ClipboardContent();
        content.putString(text);
        if (!Clipboard.getSystemClipboard().setContent(content)) {
            editor().letGo();
            say("Another program is using the clipboard. Try again in a moment.");
        }
    }

    @Override
    public void copy() {
        put(editor().copy());
    }

    @Override
    public void cut() {
        put(editor().cut());
    }

    @Override
    public void paste(Workbook.Paste what) {
        desk.paste(Clipboard.getSystemClipboard().getString(), what);
    }

    @Override
    public void edit() {
        grid.edit();
    }

    @Override
    public void fit() {
        editor().fit(editor().area().left(), editor().area().right());
    }

    @Override
    public void zoom(int step) {
        List<Integer> all = BookCommands.ZOOMS;
        int now = grid.percent();
        zoomTo(step == 0 ? 100 : step > 0 ? all.stream().filter(each -> each > now).findFirst().orElse(all.getLast())
                : all.reversed().stream().filter(each -> each < now).findFirst().orElse(all.getFirst()));
    }

    private void zoomTo(int now) {
        if (grid.finish()) {
            grid.zoom(now);
            percent.setText(now + "%");
        }
    }

    @Override
    public void print() {
        BookPages pages = desk.pages();
        if (pages != null) {
            FxPrinting.print(pages, desk.shown().name(), getScene().getWindow(), this::say);
        }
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
                whole, new Label("Replace with"), replaceWith, small("Replace", this::replace), small("Replace All", this::replaceAll), small("Done", this::endFind));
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

    @Override
    public void find() {
        finding.setVisible(true);
        findWords.requestFocus();
        findWords.selectAll();
    }

    private void endFind() {
        finding.setVisible(false);
        grid.requestFocus();
    }

    private Seek seek() {
        return new Seek(findWords.getText(), matchCase.isSelected(), whole.isSelected());
    }

    @Override
    public void findNext(boolean forward) {
        if (findWords.getText().isEmpty()) {
            find();
            return;
        }
        say(editor().find(seek(), forward) ? "" : BookCommands.notFound(findWords.getText()));
        grid.reveal();
    }

    void replace() {
        if (!findWords.getText().isEmpty()) {
            say(editor().replace(seek(), replaceWith.getText()) ? "" : BookCommands.NOT_HERE);
            grid.reveal();
        }
    }

    void replaceAll() {
        if (!findWords.getText().isEmpty()) {
            Workbook.Done done = editor().replaceAll(seek(), replaceWith.getText());
            if (done != null) {
                say(BookCommands.replaced(done));
            }
        }
    }
}
