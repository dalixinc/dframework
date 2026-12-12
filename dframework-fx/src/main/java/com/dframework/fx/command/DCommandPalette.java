package com.dframework.fx.command;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

import javafx.application.Platform;
import javafx.beans.InvalidationListener;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.CheckMenuItem;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuItem;
import javafx.scene.control.RadioMenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextField;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Popup;
import javafx.stage.Window;

import com.dframework.core.command.CommandSearch;
import com.dframework.fx.nav.DOutlookBar;
import com.dframework.fx.plugin.FxPluginHost;

/**
 * A searchable list of everything the user can do, opened with
 * <kbd>Ctrl+Shift+P</kbd> (<kbd>Cmd+Shift+P</kbd> on a Mac) or <kbd>F1</kbd>:
 * the JavaFX twin of the Swing {@code DCommandPalette}.
 *
 * <p>Type part of a command's name and it is found by fuzzy matching ("pdark"
 * finds "Theme › Primer Dark"); <kbd>Enter</kbd> runs it. Recently used
 * commands come first. The ranking is core's {@link CommandSearch}, the same
 * as in Swing.
 *
 * <pre>{@code
 * DCommandPalette palette = DCommandPalette.install(stage);   // already knows the menu bar
 * palette.addPluginHost(host);                                // every plugin's commands
 * palette.addOutlookBar(bar);                                // "Go to" every screen
 * palette.addCommand(Command.of("Data", "Refresh", this::refresh));
 * }</pre>
 *
 * <p>Out of the box it includes every enabled item of the window's menu bar,
 * read afresh each time it opens, with menu path and shortcut shown.
 */
public final class DCommandPalette {

    /**
     * Shortcut+Shift+P and F1, VS Code's pair. The second key helps where
     * something else on the system takes the first before the application sees it.
     */
    public static final List<KeyCombination> DEFAULT_SHORTCUTS = List.of(
            new KeyCodeCombination(KeyCode.P, KeyCombination.SHORTCUT_DOWN, KeyCombination.SHIFT_DOWN),
            new KeyCodeCombination(KeyCode.F1));

    private static final Object KEY = DCommandPalette.class;
    private static final double ICON_SIZE = 16;
    private static final double MAX_WIDTH = 640;

    private final Window window;
    private final List<Command> commands = new ArrayList<>();
    private final List<Supplier<? extends Collection<Command>>> sources = new ArrayList<>();
    private final CommandSearch<Command> ranking = new CommandSearch<>(Command::searchText);
    private final List<KeyCombination> shortcuts = new ArrayList<>();
    private boolean includeMenuBar = true;
    private int maxVisibleRows = 10;

    private final Popup popup = new Popup();
    private final StackPane dim = new StackPane();
    private final VBox card = new VBox(6);
    private final TextField search = new TextField();
    private final ListView<CommandSearch.Hit<Command>> list = new ListView<>();
    private final Label empty = new Label("No matching commands");
    private final InvalidationListener follow = o -> place();
    private Node previousFocus;

    private DCommandPalette(Window window, List<KeyCombination> shortcuts) {
        this.window = window;
        setShortcuts(shortcuts);
        window.addEventFilter(KeyEvent.KEY_PRESSED, this::onKey);
        buildOverlay();
    }

    /** Installs a palette on {@code window}, opened with {@link #DEFAULT_SHORTCUTS}. */
    public static DCommandPalette install(Window window) {
        return install(window, DEFAULT_SHORTCUTS);
    }

    /**
     * Installs a palette on {@code window}, opened with any of {@code shortcuts},
     * or returns the one already there (with its shortcuts replaced).
     */
    public static DCommandPalette install(Window window, List<KeyCombination> shortcuts) {
        Objects.requireNonNull(window, "window");
        if (window.getProperties().get(KEY) instanceof DCommandPalette existing) {
            existing.setShortcuts(shortcuts);
            return existing;
        }
        DCommandPalette palette = new DCommandPalette(window, shortcuts);
        window.getProperties().put(KEY, palette);
        return palette;
    }

    /** The palette installed on the window showing {@code node}, if any. */
    public static Optional<DCommandPalette> of(Node node) {
        Scene scene = node.getScene();
        Window window = scene == null ? null : scene.getWindow();
        return window != null && window.getProperties().get(KEY) instanceof DCommandPalette palette
                ? Optional.of(palette) : Optional.empty();
    }

    /**
     * Sets the keys that open (and close) the palette. Each one steps aside
     * when an enabled menu item in the window already uses it, so the
     * application's own shortcuts, such as F1 for Help, keep working.
     */
    public void setShortcuts(List<KeyCombination> shortcuts) {
        if (shortcuts.isEmpty()) {
            throw new IllegalArgumentException("At least one shortcut is required");
        }
        shortcuts.forEach(s -> Objects.requireNonNull(s, "shortcut"));
        this.shortcuts.clear();
        this.shortcuts.addAll(shortcuts);
    }

    public List<KeyCombination> getShortcuts() {
        return List.copyOf(shortcuts);
    }

    public DCommandPalette addCommand(Command command) {
        commands.add(Objects.requireNonNull(command, "command"));
        return this;
    }

    public DCommandPalette addCommands(Collection<Command> commands) {
        commands.forEach(this::addCommand);
        return this;
    }

    /** Adds commands computed each time the palette opens, for lists that change. */
    public DCommandPalette addSource(Supplier<? extends Collection<Command>> source) {
        sources.add(Objects.requireNonNull(source, "source"));
        return this;
    }

    /** Adds the commands that plugins hosted by {@code host} offer, including ones mounted later. */
    public DCommandPalette addPluginHost(FxPluginHost host) {
        return addSource(() -> host.getCommands().stream().map(Command::of).toList());
    }

    /** Adds a "Go to" command for every enabled tab of {@code tabs}. */
    public DCommandPalette addTabPane(TabPane tabs) {
        return addSource(() -> tabCommands(tabs));
    }

    /** Adds a "Go to" command for every item of {@code bar}, named "Go to › group › item". */
    public DCommandPalette addOutlookBar(DOutlookBar bar) {
        return addSource(() -> outlookBarCommands(bar));
    }

    /** Whether the window's menu bar items are included. Default true. */
    public void setIncludeMenuBar(boolean includeMenuBar) {
        this.includeMenuBar = includeMenuBar;
    }

    /** How many results show before scrolling. Default 10. */
    public void setMaxVisibleRows(int rows) {
        if (rows < 1) {
            throw new IllegalArgumentException("rows must be positive");
        }
        maxVisibleRows = rows;
    }

    public boolean isOpen() {
        return popup.isShowing();
    }

    /** Opens the palette with an empty query. */
    public void open() {
        if (isOpen() || !window.isShowing() || window.getScene() == null) {
            return;
        }
        previousFocus = window.getScene().getFocusOwner();
        search.setText("");
        refresh();
        place();
        popup.show(window);
        place();
        window.xProperty().addListener(follow);
        window.yProperty().addListener(follow);
        window.widthProperty().addListener(follow);
        window.heightProperty().addListener(follow);
        search.requestFocus();
    }

    /** Closes the palette without running anything, returning focus to where it was. */
    public void close() {
        popup.hide();   // onHidden tidies up, however the popup came to close
    }

    private void closed() {
        window.xProperty().removeListener(follow);
        window.yProperty().removeListener(follow);
        window.widthProperty().removeListener(follow);
        window.heightProperty().removeListener(follow);
        Node back = previousFocus;
        previousFocus = null;
        if (back != null && back.getScene() == window.getScene()) {
            back.requestFocus();
        }
    }

    /** All current commands: added ones, sources, and the menu bar. */
    List<Command> allCommands() {
        List<Command> all = new ArrayList<>(commands);
        sources.forEach(source -> all.addAll(source.get()));
        if (includeMenuBar) {
            menuBar().ifPresent(bar -> all.addAll(menuBarCommands(bar)));
        }
        return all;
    }

    /** For tests: types {@code query} into the open palette. */
    void setQuery(String query) {
        search.setText(query);
    }

    /** For tests: the commands currently listed, best first. */
    List<CommandSearch.Hit<Command>> visibleResults() {
        return List.copyOf(list.getItems());
    }

    /** For tests: the search box. */
    TextField searchField() {
        return search;
    }

    /** Every enabled, visible leaf item in {@code bar}, named by its menu path. */
    static List<Command> menuBarCommands(MenuBar bar) {
        List<Command> found = new ArrayList<>();
        for (Menu menu : bar.getMenus()) {
            if (menu.isVisible() && !menu.isDisable()) {
                collect(menu, menu.getText(), found);
            }
        }
        return found;
    }

    private static void collect(Menu menu, String path, List<Command> found) {
        for (MenuItem item : menu.getItems()) {
            if (!item.isVisible() || item.isDisable() || item instanceof SeparatorMenuItem) {
                continue;
            }
            if (item instanceof Menu sub) {
                collect(sub, path + Command.SEPARATOR + sub.getText(), found);
            } else if (item.getText() != null && !item.getText().isBlank()) {
                Boolean checked = item instanceof CheckMenuItem check ? Boolean.valueOf(check.isSelected())
                        : item instanceof RadioMenuItem radio ? Boolean.valueOf(radio.isSelected()) : null;
                found.add(new Command(item.getText(), path,
                        item.getGraphic() instanceof ImageView view ? view.getImage() : null,
                        item.getAccelerator(), checked, () -> click(item)));
            }
        }
    }

    /**
     * Does what clicking the item in its menu does. {@code fire()} alone only
     * runs the action: the menu's skin is what ticks a check item or selects a
     * radio item when it is clicked, so that is done here first.
     */
    private static void click(MenuItem item) {
        if (item instanceof CheckMenuItem check) {
            check.setSelected(!check.isSelected());
        } else if (item instanceof RadioMenuItem radio) {
            radio.setSelected(true);
        }
        item.fire();
    }

    static List<Command> tabCommands(TabPane tabs) {
        List<Command> found = new ArrayList<>();
        for (Tab tab : tabs.getTabs()) {
            if (!tab.isDisable() && tab.getText() != null && !tab.getText().isBlank()) {
                found.add(Command.of("Go to", tab.getText(), () -> tabs.getSelectionModel().select(tab)));
            }
        }
        return found;
    }

    static List<Command> outlookBarCommands(DOutlookBar bar) {
        List<Command> found = new ArrayList<>();
        for (DOutlookBar.Group group : bar.getGroups()) {
            for (DOutlookBar.Item item : group.getItems()) {
                found.add(new Command(item.getText().replace('\n', ' '), "Go to" + Command.SEPARATOR + group.getTitle(),
                        item.getPaletteIcon(), null, null, () -> bar.setSelectedItem(item)));
            }
        }
        return found;
    }

    private Optional<MenuBar> menuBar() {
        Scene scene = window.getScene();
        if (scene == null || scene.getRoot() == null) {
            return Optional.empty();
        }
        return scene.getRoot().lookupAll(".menu-bar").stream()
                .filter(MenuBar.class::isInstance).map(MenuBar.class::cast).findFirst();
    }

    private void onKey(KeyEvent e) {
        for (KeyCombination shortcut : shortcuts) {
            if (shortcut.match(e)) {
                if (isOpen()) {
                    close();
                } else if (isMenuAccelerator(shortcut)) {
                    return;   // the application's own menu item has this key
                } else {
                    open();
                }
                e.consume();
                return;
            }
        }
    }

    private boolean isMenuAccelerator(KeyCombination shortcut) {
        return menuBar().map(DCommandPalette::menuBarCommands).orElse(List.of()).stream()
                .anyMatch(c -> shortcut.equals(c.shortcut()));
    }

    private void buildOverlay() {
        search.setPromptText("Type a command…");
        search.setAccessibleText("Command palette search");
        search.textProperty().addListener(o -> refresh());
        search.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            switch (e.getCode()) {
                case UP -> move(-1);
                case DOWN -> move(1);
                case PAGE_UP -> move(-maxVisibleRows);
                case PAGE_DOWN -> move(maxVisibleRows);
                case ENTER -> runSelected();
                case ESCAPE -> close();
                default -> {
                    return;
                }
            }
            e.consume();
        });

        list.setFocusTraversable(false);
        list.setCellFactory(v -> new ResultCell());
        empty.setStyle("-fx-opacity: 0.6; -fx-padding: 2 6 2 6;");

        // A context menu's look, which every theme provides for floating surfaces.
        card.getStyleClass().addAll("context-menu", "d-command-palette");
        card.setPadding(new Insets(8));
        card.setMaxHeight(Region.USE_PREF_SIZE);
        card.getChildren().addAll(search, list, empty);
        card.setOnMousePressed(MouseEvent::consume);

        dim.setStyle("-fx-background-color: rgba(0, 0, 0, 0.16);");
        dim.setAlignment(Pos.TOP_CENTER);
        dim.getChildren().add(card);
        // Clicking the dimmed area outside the card closes the palette.
        dim.setOnMousePressed(e -> close());
        popup.getContent().add(dim);
        popup.setAutoFix(false);
        popup.setOnHidden(e -> closed());
    }

    /** Covers the window's content with the dimmed layer, the card near the top. */
    private void place() {
        Scene scene = window.getScene();
        if (scene == null) {
            return;
        }
        double width = scene.getWidth();
        double height = scene.getHeight();
        dim.setPrefSize(width, height);
        dim.resize(width, height);
        card.setMaxWidth(Math.min(MAX_WIDTH, Math.max(200, width - 40)));
        StackPane.setMargin(card, new Insets(Math.min(48, height / 10), 0, 0, 0));
        popup.setX(window.getX() + scene.getX());
        popup.setY(window.getY() + scene.getY());
    }

    private void refresh() {
        List<CommandSearch.Hit<Command>> hits = ranking.search(search.getText(), allCommands());
        list.getItems().setAll(hits);
        if (!hits.isEmpty()) {
            list.getSelectionModel().select(0);
            list.scrollTo(0);
        }
        double row = list.getFixedCellSize() > 0 ? list.getFixedCellSize() : 30;
        list.setFixedCellSize(row);
        list.setPrefHeight(Math.min(hits.size(), maxVisibleRows) * row + 4);
        list.setVisible(!hits.isEmpty());
        list.setManaged(!hits.isEmpty());
        empty.setVisible(hits.isEmpty());
        empty.setManaged(hits.isEmpty());
    }

    private void move(int delta) {
        int size = list.getItems().size();
        if (size == 0) {
            return;
        }
        int current = list.getSelectionModel().getSelectedIndex();
        int index = Math.abs(delta) > 1
                ? Math.max(0, Math.min(size - 1, current + delta))
                : Math.floorMod(current + delta, size);
        list.getSelectionModel().select(index);
        list.scrollTo(Math.max(0, index - maxVisibleRows / 2));
    }

    /** Runs the selected command, as Enter does. */
    void runSelected() {
        CommandSearch.Hit<Command> selected = list.getSelectionModel().getSelectedItem();
        if (selected != null) {
            run(selected.command());
        }
    }

    /** Runs {@code command} after closing the palette, and remembers it as recent. */
    private void run(Command command) {
        close();
        ranking.remember(command);
        // After the palette has gone, so any dialog the command opens gets focus properly.
        Platform.runLater(command.action());
    }

    /** Icon, "category › name" with the matched letters in bold, and a hint on the right. */
    private final class ResultCell extends ListCell<CommandSearch.Hit<Command>> {

        ResultCell() {
            setOnMouseMoved(e -> {
                if (!isEmpty()) {
                    list.getSelectionModel().select(getIndex());
                }
            });
            setOnMouseClicked(e -> {
                if (!isEmpty()) {
                    list.getSelectionModel().select(getIndex());
                    runSelected();
                }
            });
        }

        @Override
        protected void updateItem(CommandSearch.Hit<Command> hit, boolean empty) {
            super.updateItem(hit, empty);
            setText(null);
            if (empty || hit == null) {
                setGraphic(null);
                setAccessibleText(null);
                return;
            }
            Command command = hit.command();
            HBox row = new HBox(8);
            row.setAlignment(Pos.CENTER_LEFT);
            row.getChildren().add(icon(command));

            HBox name = new HBox();
            name.setAlignment(Pos.CENTER_LEFT);
            String text = command.searchText();
            int nameStart = text.length() - command.name().length();
            addRuns(name, text, 0, nameStart, hit.positions(), true);
            addRuns(name, text, nameStart, text.length(), hit.positions(), false);
            row.getChildren().add(name);

            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);
            row.getChildren().add(spacer);
            String hint = hint(hit);
            if (!hint.isEmpty()) {
                row.getChildren().add(label(hint, false, true));
            }
            setGraphic(row);
            setAccessibleText(text);
        }

        private Node icon(Command command) {
            if (command.icon() == null) {
                Region blank = new Region();
                blank.setMinSize(ICON_SIZE, ICON_SIZE);
                blank.setPrefSize(ICON_SIZE, ICON_SIZE);
                return blank;
            }
            ImageView view = new ImageView(command.icon());
            view.setFitWidth(ICON_SIZE);
            view.setFitHeight(ICON_SIZE);
            view.setPreserveRatio(true);
            view.setSmooth(true);
            return view;
        }

        /** Splits {@code text[from, to)} into plain and bold runs by the matched positions. */
        private void addRuns(HBox into, String text, int from, int to, int[] positions, boolean dimmed) {
            int at = from;
            while (at < to) {
                boolean bold = Arrays.binarySearch(positions, at) >= 0;
                int end = at + 1;
                while (end < to && (Arrays.binarySearch(positions, end) >= 0) == bold) {
                    end++;
                }
                into.getChildren().add(label(text.substring(at, end), bold, dimmed));
                at = end;
            }
        }

        private Label label(String text, boolean bold, boolean dimmed) {
            Label label = new Label(text);
            label.textFillProperty().bind(textFillProperty());
            label.setMinWidth(Region.USE_PREF_SIZE);
            StringBuilder style = new StringBuilder();
            if (bold) {
                style.append("-fx-font-weight: bold;");
                label.getStyleClass().add("d-match");
            }
            if (dimmed) {
                style.append("-fx-opacity: 0.6;");
            }
            label.setStyle(style.toString());
            return label;
        }

        private static String hint(CommandSearch.Hit<Command> hit) {
            StringBuilder hint = new StringBuilder();
            if (Boolean.TRUE.equals(hit.command().checked())) {
                hint.append("✓  ");
            }
            if (hit.recent() && hit.positions().length == 0) {
                hint.append("recently used  ");
            }
            if (hit.command().shortcut() != null) {
                hint.append(hit.command().shortcut().getDisplayText());
            }
            return hint.toString().strip();
        }
    }
}
