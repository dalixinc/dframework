package com.dframework.builder.fx;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Orientation;
import javafx.geometry.Side;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.SplitPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.ToolBar;
import javafx.scene.control.Tooltip;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.DataFormat;
import javafx.scene.input.DragEvent;
import javafx.scene.input.Dragboard;
import javafx.scene.input.KeyCode;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

import com.dframework.builder.BuilderInfo;
import com.dframework.builder.CartridgeDesign;
import com.dframework.builder.CartridgeEngine;
import com.dframework.builder.Connector;
import com.dframework.builder.ConnectorKind;
import com.dframework.builder.DesignCheck;
import com.dframework.builder.DesignDraft;
import com.dframework.builder.DesignException;
import com.dframework.builder.DesignFile;
import com.dframework.builder.DesignStore;
import com.dframework.builder.Examples;
import com.dframework.builder.Property;
import com.dframework.builder.Widget;
import com.dframework.builder.WidgetKind;
import com.dframework.fx.FxIcons;
import com.dframework.fx.layout.DCollapsiblePane;
import com.dframework.fx.plugin.FxPluginContext;

/**
 * Cartridge Builder's screen, for JavaFX. On the Design tab: the palette of widgets on the left, the page in the
 * middle, where they're dropped and dragged into order, and on the right what can be set on the selected widget, the
 * connectors and the Cartridge itself. Under the page, what's left to finish. The Try it tab runs what's been built.
 * The Swing builder's {@code BuilderView}, for JavaFX, sharing its draft, checks and files.
 */
final class BuilderView extends BorderPane {

    /** What's dragged: {@code new:field} from the palette, or {@code move:3} on the page. Only DFramework reads it. */
    static final DataFormat WIDGET = dataFormat();

    /** The name property, which widgets and connectors have as well as their own. */
    private static final Property NAME = new Property("id", "Name", Property.Type.TEXT, "", List.of(),
            "What connectors and buttons call it. Press Enter to rename it, and everything that uses it.");

    /** How tall tables and outputs are drawn on the page, so it fits. */
    private static final double SHORT = 84;

    /** Asks whether unsaved changes may be thrown away; tests answer for the person. */
    interface Confirm {
        boolean discard(Node owner, String question);
    }

    private final FxPluginContext context;
    private final DesignStore store;
    private final CartridgeEngine engine;
    private final DesignDraft draft = new DesignDraft(Examples.bookFinder());
    /** The design as it was last opened from or saved to its file, or {@code null} if it hasn't been. */
    private CartridgeDesign lastSaved;
    private Confirm confirm = BuilderView::ask;
    private Path file;

    private final TabPane modes = new TabPane();
    private final Tab designTab = new Tab("Design");
    private final Tab tryTab = new Tab("Try it");
    private final ListView<WidgetKind> palette = new ListView<>(FXCollections.observableArrayList(WidgetKind.values()));
    private final ObservableList<Widget> pageItems = FXCollections.observableArrayList();
    private final ListView<Widget> page = new ListView<>(pageItems);
    private final ObservableList<Connector> connectorItems = FXCollections.observableArrayList();
    private final ListView<Connector> connectors = new ListView<>(connectorItems);
    private final PropertySheet widgetSheet = new PropertySheet();
    private final PropertySheet connectorSheet = new PropertySheet();
    private final PropertySheet cartridgeSheet = new PropertySheet();
    private final TabPane sheets = new TabPane();
    private final TextArea problems = new TextArea();
    private final Label saved = new Label();
    private final BorderPane tryIt = new BorderPane();
    private final Map<Widget, Node> drawn = new HashMap<>();
    private double labelWidth = 60;
    private CartridgeView running;
    private boolean syncing;
    /** The toolbar's buttons, each with its icon's id, so the icons can follow the theme. */
    private final List<Button> iconButtons = new ArrayList<>();

    BuilderView(FxPluginContext context, DesignStore store, CartridgeEngine engine) {
        this.context = context;
        this.store = store;
        this.engine = engine;

        setTop(toolbar());

        palette.setCellFactory(list -> new PaletteCell());
        palette.setAccessibleText("Widgets");
        palette.setOnMouseClicked(e -> {
            if (e.getClickCount() == 2) {
                addSelected();
            }
        });
        palette.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER) {
                addSelected();
                e.consume();
            }
        });
        palette.setOnDragDetected(e -> {
            WidgetKind kind = palette.getSelectionModel().getSelectedItem();
            if (kind != null) {
                Dragboard board = palette.startDragAndDrop(TransferMode.COPY);
                ClipboardContent content = new ClipboardContent();
                content.put(WIDGET, dragged(kind));
                board.setContent(content);
                e.consume();
            }
        });

        page.setCellFactory(list -> new PageCell());
        page.setAccessibleText("The page");
        page.getSelectionModel().selectedIndexProperty().addListener((o, was, now) -> {
            if (!syncing) {
                showWidget();
            }
        });
        page.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.DELETE) {
                removeSelected();
                e.consume();
            } else if (e.isAltDown() && e.getCode() == KeyCode.UP) {
                moveSelected(-1);
                e.consume();
            } else if (e.isAltDown() && e.getCode() == KeyCode.DOWN) {
                moveSelected(1);
                e.consume();
            }
        });
        // Dropped below the last widget, or on an empty page: at the end.
        page.setOnDragOver(e -> {
            if (e.getDragboard().hasContent(WIDGET)) {
                e.acceptTransferModes(TransferMode.COPY_OR_MOVE);
            }
            e.consume();
        });
        page.setOnDragDropped(e -> drop(e, draft.design().widgets().size()));
        page.widthProperty().addListener((o, was, now) -> drawn.clear());

        problems.setEditable(false);
        problems.setWrapText(true);
        problems.setPrefRowCount(3);
        problems.setAccessibleText("What's left to finish");
        Label hint = new Label("The page. Drag widgets here from the left, and drag them into order.");
        hint.setOpacity(0.65);
        VBox middle = new VBox(4, hint, page, problems);
        VBox.setVgrow(page, Priority.ALWAYS);
        middle.setPadding(new Insets(4));
        middle.setMinWidth(260);

        VBox left = new VBox(4, new Label("Widgets"), palette);
        VBox.setVgrow(palette, Priority.ALWAYS);
        left.setPadding(new Insets(4, 0, 4, 4));
        left.setMinWidth(120);

        sheets.getTabs().addAll(sheetTab("Widget", widgetSheet), connectorsTab(), sheetTab("Cartridge",
                cartridgeSheet));
        sheets.getTabs().forEach(t -> t.setClosable(false));
        sheets.setMinWidth(220);
        sheets.setPrefWidth(285);

        SplitPane design = new SplitPane(left, middle, sheets);
        design.setDividerPositions(0.15, 0.7);
        SplitPane.setResizableWithParent(left, false);
        SplitPane.setResizableWithParent(sheets, false);
        // The palette and the sheets start as wide as they need; the page has the rest, and grows with the window.
        design.widthProperty().addListener(new javafx.beans.value.ChangeListener<>() {
            @Override
            public void changed(javafx.beans.value.ObservableValue<? extends Number> o, Number was, Number now) {
                double w = now.doubleValue();
                if (w > 0) {
                    design.widthProperty().removeListener(this);
                    design.setDividerPositions(150 / w, Math.max(0.4, (w - 295) / w));
                }
            }
        });

        designTab.setContent(design);
        tryTab.setContent(tryIt);
        designTab.setClosable(false);
        tryTab.setClosable(false);
        modes.getTabs().addAll(designTab, tryTab);
        modes.getSelectionModel().selectedItemProperty().addListener((o, was, now) -> {
            if (now == tryTab) {
                tryIt();
            }
        });
        setCenter(modes);

        FxIcons.onChange(this::applyIcons);
        draft.onChange(this::sync);
        sync();
        showConnector();
        showWidget();
    }

    // What the tests and the command palette use.

    DesignDraft draft() {
        return draft;
    }

    ListView<Widget> page() {
        return page;
    }

    ListView<WidgetKind> palette() {
        return palette;
    }

    ListView<Connector> connectors() {
        return connectors;
    }

    PropertySheet widgetSheet() {
        return widgetSheet;
    }

    PropertySheet connectorSheet() {
        return connectorSheet;
    }

    String problems() {
        return problems.getText();
    }

    String savedText() {
        return saved.getText();
    }

    Optional<CartridgeView> running() {
        return Optional.ofNullable(running);
    }

    boolean showingTryIt() {
        return modes.getSelectionModel().getSelectedItem() == tryTab;
    }

    void confirmWith(Confirm answer) {
        this.confirm = answer;
    }

    /** Starts a new, empty design, if unsaved changes may be thrown away. */
    void newDesign() {
        if (mayDiscard()) {
            file = null;
            lastSaved = null;
            draft.replace(CartridgeDesign.blank());
            modes.getSelectionModel().select(designTab);
            sheets.getSelectionModel().select(2);
        }
    }

    /** Starts from {@code design}, such as an example, if unsaved changes may be thrown away. */
    void open(CartridgeDesign design, Path from) {
        if (mayDiscard()) {
            file = from;
            lastSaved = from == null ? null : design;
            draft.replace(design);
            select(-1);
            modes.getSelectionModel().select(designTab);
        }
    }

    /** Puts a new widget of {@code kind} on the page at {@code index}, as dropping it there does. */
    void drop(WidgetKind kind, int index) {
        select(draft.add(kind, index));
    }

    /** Moves the widget at {@code from} to {@code index}, as dragging it there does. */
    void dragTo(int from, int index) {
        select(draft.move(from, index));
    }

    /** Saves the design: where it was opened from, or in the Cartridges folder, as its id. */
    Optional<Path> save() {
        CartridgeDesign d = draft.design();
        try {
            Path where;
            if (file != null && !file.toAbsolutePath().getParent().equals(store.folder().toAbsolutePath())) {
                DesignFile.save(d, file);
                where = file;
                Say.success(this, "Saved " + d.name() + " to " + where + ". Only Cartridges saved in "
                        + store.folder() + " go on the Outlook bar.");
            } else {
                boolean wasOnBar = context.canOpen(BuilderInfo.builtId(d.id()));
                where = store.save(d);
                file = where;
                context.findNewPlugins();
                if (!wasOnBar) {
                    Say.success(this, "Saved " + d.name() + ". It's on the Outlook bar, in " + d.group() + ".");
                } else if (lastSaved != null && lastSaved.id().equals(d.id()) && (!lastSaved.name().equals(d.name())
                        || !lastSaved.group().equals(d.group()) || !lastSaved.icon().equals(d.icon()))) {
                    Say.success(this, "Saved " + d.name() + ". Its page on the Outlook bar is up to date; its new "
                            + "name, group or icon shows there when DFramework next starts.");
                } else {
                    Say.success(this, "Saved " + d.name() + ". Its page on the Outlook bar is up to date.");
                }
            }
            lastSaved = d;
            draft.saved();
            return Optional.of(where);
        } catch (DesignException e) {
            Say.error(this, e.getMessage());
            return Optional.empty();
        }
    }

    /** Shows the Try it tab, running what's built. */
    void showTryIt() {
        modes.getSelectionModel().select(tryTab);
    }

    void showDesign() {
        modes.getSelectionModel().select(designTab);
    }

    void dispose() {
        if (running != null) {
            running.dispose();
        }
        engine.close();
    }

    // Building.

    private ToolBar toolbar() {
        Button examples = button("Examples", "showcase", "Start from an example that works with Connectors Demo's "
                + "samples", null);
        examples.setOnAction(e -> {
            ContextMenu menu = new ContextMenu();
            for (CartridgeDesign example : Examples.all()) {
                MenuItem item = new MenuItem(example.name() + ": " + example.description());
                item.setOnAction(a -> open(example, null));
                menu.getItems().add(item);
            }
            menu.show(examples, Side.BOTTOM, 0, 0);
        });
        Button openButton = button("Open", "open", "Open a Cartridge you've saved", null);
        openButton.setOnAction(e -> openMenu(openButton));
        Pane gap = new Pane();
        HBox.setHgrow(gap, Priority.ALWAYS);
        saved.setOpacity(0.65);
        return new ToolBar(
                button("New", "new", "Start a new Cartridge, with nothing on its page", this::newDesign),
                examples, openButton,
                button("Save", "save", "Save it in " + store.folder() + ", named by its id", this::save),
                new Separator(Orientation.VERTICAL),
                button("Remove", "remove", "Take the selected widget off the page (Delete)", this::removeSelected),
                button("Up", "collapse", "Move the selected widget up (Alt+Up)", () -> moveSelected(-1)),
                button("Down", "expand", "Move the selected widget down (Alt+Down)", () -> moveSelected(1)),
                new Separator(Orientation.VERTICAL),
                button("Try it", "run", "Use the Cartridge as it is now", this::showTryIt),
                gap, saved);
    }

    private Button button(String text, String iconId, String tip, Runnable action) {
        Button b = new Button(text);
        b.setUserData(iconId);
        b.setGraphic(FxIcons.view(FxIcons.small(iconId, 16), 16));
        iconButtons.add(b);
        b.setTooltip(new Tooltip(tip));
        b.setFocusTraversable(false);
        if (action != null) {
            b.setOnAction(e -> action.run());
        }
        return b;
    }

    /** Draws the icons again, light or dark, after the theme or the icon set changes. */
    private void applyIcons() {
        iconButtons.forEach(b -> b.setGraphic(FxIcons.view(FxIcons.small((String) b.getUserData(), 16), 16)));
        palette.refresh();
        connectors.refresh();
        showCartridge();
    }

    private void openMenu(Button under) {
        ContextMenu menu = new ContextMenu();
        for (DesignStore.Entry entry : store.list()) {
            MenuItem item = new MenuItem(entry.readable() ? entry.design().name() + " (" + entry.file().getFileName()
                    + ")" : entry.file().getFileName() + " (can't be read)");
            if (entry.readable()) {
                item.setOnAction(a -> open(entry.design(), entry.file()));
            } else {
                item.setOnAction(a -> Say.error(this, entry.problem()));
            }
            menu.getItems().add(item);
        }
        if (!menu.getItems().isEmpty()) {
            menu.getItems().add(new SeparatorMenuItem());
        }
        MenuItem other = new MenuItem("Another file…");
        other.setOnAction(a -> openFile());
        menu.getItems().add(other);
        menu.show(under, Side.BOTTOM, 0, 0);
    }

    private void openFile() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Open a Cartridge");
        if (store.folder().toFile().isDirectory()) {
            chooser.setInitialDirectory(store.folder().toFile());
        }
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Cartridge files (.json)", "*.json"));
        java.io.File chosen = chooser.showOpenDialog(getScene() == null ? null : getScene().getWindow());
        if (chosen == null) {
            return;
        }
        try {
            open(DesignFile.read(chosen.toPath()), chosen.toPath());
        } catch (DesignException e) {
            Say.error(this, e.getMessage());
        }
    }

    private Tab connectorsTab() {
        connectors.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(Connector c, boolean empty) {
                super.updateItem(c, empty);
                setText(empty || c == null ? null : c.id() + " · " + c.kind().label());
                setGraphic(empty || c == null ? null : FxIcons.view(FxIcons.small(c.kind().iconId(), 16), 16));
            }
        });
        connectors.setAccessibleText("Connectors");
        connectors.setPrefHeight(90);
        connectors.setMinHeight(60);
        connectors.getSelectionModel().selectedIndexProperty().addListener((o, was, now) -> {
            if (!syncing) {
                showConnector();
            }
        });
        Button sql = new Button("Add SQL");
        sql.setTooltip(new Tooltip("A query on the sample bookshop or a SQLite file. Built Cartridges only read."));
        sql.setOnAction(e -> selectConnector(draft.addConnector(ConnectorKind.SQL)));
        Button rest = new Button("Add REST");
        rest.setTooltip(new Tooltip("A request to a web API, such as Connectors Demo's sample API"));
        rest.setOnAction(e -> selectConnector(draft.addConnector(ConnectorKind.REST)));
        Button remove = new Button("Remove");
        remove.setOnAction(e -> {
            int i = connectors.getSelectionModel().getSelectedIndex();
            if (i >= 0) {
                draft.removeConnector(i);
                selectConnector(Math.min(i, draft.design().connectors().size() - 1));
            }
        });
        HBox buttons = new HBox(4, sql, rest, remove);
        VBox top = new VBox(4, buttons, connectors);
        top.setPadding(new Insets(6, 4, 0, 4));
        BorderPane tab = new BorderPane(scroll(connectorSheet));
        tab.setTop(top);
        Tab t = new Tab("Connectors", tab);
        t.setClosable(false);
        return t;
    }

    private static Tab sheetTab(String title, PropertySheet sheet) {
        return new Tab(title, scroll(sheet));
    }

    private static ScrollPane scroll(PropertySheet sheet) {
        ScrollPane scroll = new ScrollPane(sheet);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        return scroll;
    }

    // Changing the page.

    private void drop(DragEvent e, int index) {
        boolean done = e.getDragboard().getContent(WIDGET) instanceof String what && accept(what, index);
        e.setDropCompleted(done);
        e.consume();
    }

    /**
     * What a drop on the page does with what's dragged: {@code new:field} from the palette puts a new widget at
     * {@code index}, and {@code move:3} moves the widget that's there. Anything else is refused.
     *
     * @return whether it was one of these
     */
    boolean accept(String what, int index) {
        if (what.startsWith("new:")) {
            Optional<WidgetKind> kind = WidgetKind.of(what.substring(4));
            kind.ifPresent(k -> drop(k, index));
            return kind.isPresent();
        }
        if (what.startsWith("move:")) {
            try {
                int from = Integer.parseInt(what.substring(5));
                if (from >= 0 && from < draft.design().widgets().size()) {
                    dragTo(from, index);
                    return true;
                }
            } catch (NumberFormatException notOurs) {
                return false;
            }
        }
        return false;
    }

    /** What dragging {@code kind} from the palette carries. */
    static String dragged(WidgetKind kind) {
        return "new:" + kind.key();
    }

    private void addSelected() {
        WidgetKind kind = palette.getSelectionModel().getSelectedItem();
        if (kind != null) {
            int after = page.getSelectionModel().getSelectedIndex();
            select(draft.add(kind, after < 0 ? -1 : after + 1));
        }
    }

    private void removeSelected() {
        int i = page.getSelectionModel().getSelectedIndex();
        if (i >= 0) {
            draft.remove(i);
            select(Math.min(i, draft.design().widgets().size() - 1));
        }
    }

    private void moveSelected(int by) {
        int i = page.getSelectionModel().getSelectedIndex();
        int to = i + by;
        if (i >= 0 && to >= 0 && to < draft.design().widgets().size()) {
            select(draft.move(i, by > 0 ? to + 1 : to));
        }
    }

    private void select(int index) {
        if (index >= 0 && index < pageItems.size()) {
            page.getSelectionModel().clearAndSelect(index);
            page.scrollTo(index);
            sheets.getSelectionModel().select(0);
        } else {
            page.getSelectionModel().clearSelection();
        }
        showWidget();
    }

    private void selectConnector(int index) {
        if (index >= 0 && index < connectorItems.size()) {
            connectors.getSelectionModel().clearAndSelect(index);
        } else {
            connectors.getSelectionModel().clearSelection();
        }
        showConnector();
        showWidget();   // its lists of connectors have changed
    }

    // Keeping the screen in step with the draft.

    private void sync() {
        CartridgeDesign d = draft.design();
        syncing = true;
        try {
            double width = Parts.labelWidth(d.widgets());
            if (width != labelWidth) {
                labelWidth = width;
                drawn.clear();
            }
            if (drawn.size() > 300) {
                drawn.clear();
            }
            replaceAll(pageItems, d.widgets(), page);
            replaceAll(connectorItems, d.connectors(), connectors);
        } finally {
            syncing = false;
        }
        List<String> left = DesignCheck.problems(d);
        problems.setText(left.isEmpty() ? "Ready. Press Try it to use it, and Save to keep it."
                : (left.size() == 1 ? "One thing to finish:" : left.size() + " things to finish:") + "\n• "
                        + String.join("\n• ", left));
        saved.setText(draft.isChanged() ? "Not saved" : file == null ? "" : "Saved");
        // The sheet being typed in stays; the others show the change.
        Node focus = getScene() == null ? null : getScene().getFocusOwner();
        if (!within(focus, widgetSheet)) {
            showWidget();
        }
        if (!within(focus, connectorSheet)) {
            showConnector();
        }
        if (!within(focus, cartridgeSheet)) {
            showCartridge();
        }
    }

    private static boolean within(Node node, Parent parent) {
        for (Node n = node; n != null; n = n.getParent()) {
            if (n == parent) {
                return true;
            }
        }
        return false;
    }

    private static <T> void replaceAll(ObservableList<T> items, List<T> fresh, ListView<T> list) {
        int selected = list.getSelectionModel().getSelectedIndex();
        if (items.size() == fresh.size()) {
            for (int i = 0; i < fresh.size(); i++) {
                if (!items.get(i).equals(fresh.get(i))) {
                    items.set(i, fresh.get(i));
                }
            }
            if (selected >= 0) {
                list.getSelectionModel().clearAndSelect(selected);
            }
            return;
        }
        items.setAll(fresh);
        if (selected >= 0 && selected < fresh.size()) {
            list.getSelectionModel().clearAndSelect(selected);
        }
    }

    private void showWidget() {
        int i = page.getSelectionModel().getSelectedIndex();
        List<Widget> widgets = draft.design().widgets();
        if (i < 0 || i >= widgets.size()) {
            widgetSheet.empty(widgets.isEmpty() ? "Drag a widget onto the page to start."
                    : "Select a widget on the page to set it up.");
            return;
        }
        Widget w = widgets.get(i);
        List<Property> shown = new ArrayList<>();
        shown.add(NAME);
        for (Property p : w.kind().properties()) {
            if (DesignCheck.shows(w, p)) {
                shown.add(p);
            }
        }
        widgetSheet.show(w.kind().label() + " " + w.id(), shown, name -> name.equals("id") ? w.id() : w.value(name),
                (name, value) -> {
                    int at = draft.design().widgets().indexOf(draft.design().widget(w.id()).orElse(null));
                    if (at >= 0) {
                        draft.setWidget(at, name, value);
                        if (name.equals("action") || name.equals("id")) {
                            Platform.runLater(this::showWidget);
                        }
                    }
                }, this::choices);
    }

    private List<String> choices(Property p) {
        List<String> out = new ArrayList<>();
        out.add("");
        if (p.type() == Property.Type.CONNECTOR) {
            draft.design().connectors().forEach(c -> out.add(c.id()));
        } else {
            draft.design().widgets().stream().filter(w -> p.choices().contains(w.kind().key()))
                    .forEach(w -> out.add(w.id()));
        }
        return out;
    }

    private void showConnector() {
        int i = connectors.getSelectionModel().getSelectedIndex();
        List<Connector> all = draft.design().connectors();
        if (i < 0 || i >= all.size()) {
            connectorSheet.empty(all.isEmpty() ? "Add a SQL or REST connector for a button to run."
                    : "Select a connector to set it up.");
            return;
        }
        Connector c = all.get(i);
        List<Property> shown = new ArrayList<>();
        shown.add(NAME);
        shown.addAll(c.kind().properties());
        connectorSheet.show(c.kind().label() + " " + c.id(), shown, name -> name.equals("id") ? c.id()
                : c.value(name), (name, value) -> {
                    int at = draft.design().connectors().indexOf(draft.design().connector(c.id()).orElse(null));
                    if (at >= 0) {
                        draft.setConnector(at, name, value);
                        if (name.equals("id")) {
                            Platform.runLater(this::showConnector);
                        }
                    }
                }, this::choices);
    }

    private void showCartridge() {
        CartridgeDesign d = draft.design();
        cartridgeSheet.show("This Cartridge", CartridgeDesign.PROPERTIES, d::value,
                (name, value) -> draft.setCartridge(name, value), this::choices);
    }

    private void tryIt() {
        if (running != null) {
            running.dispose();
        }
        CartridgeDesign d = draft.design();
        List<String> left = DesignCheck.problems(d);
        if (left.isEmpty()) {
            tryIt.setTop(null);
        } else {
            Label note = new Label((left.size() == 1 ? "One thing" : left.size() + " things")
                    + " still to finish, on the Design tab. What's done works.");
            note.setGraphic(FxIcons.view(FxIcons.small("warning", 16), 16));
            note.setPadding(new Insets(8, 14, 0, 14));
            tryIt.setTop(note);
        }
        running = new CartridgeView(d, engine, context);
        tryIt.setCenter(running);
    }

    private boolean mayDiscard() {
        return !draft.isChanged() || confirm.discard(this, "Your changes to " + draft.design().name()
                + " aren't saved. Throw them away?");
    }

    private static boolean ask(Node owner, String question) {
        Alert alert = new Alert(Alert.AlertType.WARNING, question, ButtonType.YES, ButtonType.NO);
        alert.setTitle(BuilderInfo.NAME);
        alert.setHeaderText(null);
        if (owner.getScene() != null) {
            alert.initOwner(owner.getScene().getWindow());
        }
        return alert.showAndWait().filter(b -> b == ButtonType.YES).isPresent();
    }

    /** How a widget looks on the page: its kind and name above it, drawn as it will look, but not usable. */
    private Node draw(Widget w) {
        Label tag = new Label(w.kind().label() + " · " + w.id());
        tag.setOpacity(0.6);
        tag.setStyle("-fx-font-size: 0.9em;");
        Node row = Parts.build(w, labelWidth, () -> new DCollapsiblePane("Under the hood",
                new Label("What the buttons ran, and this session's history."), false)).row();
        if ((w.kind() == WidgetKind.TABLE || w.kind() == WidgetKind.OUTPUT) && row instanceof Region r) {
            r.setPrefHeight(SHORT);
            r.setMaxHeight(SHORT);
            r.setMinHeight(SHORT);
        }
        row.setMouseTransparent(true);
        row.setFocusTraversable(false);
        // A list cell draws the text boxes in it flat, as if they were being edited in place; on the page they
        // should look as they will when the Cartridge runs.
        row.lookupAll(".text-input").forEach(n -> n.setStyle("-fx-background-color: -color-border-default, "
                + "-color-bg-default; -fx-background-insets: 0, 1; -fx-background-radius: 4, 3; -fx-padding: 0.5em 0.75em;"));
        VBox cell = new VBox(3, tag, row);
        cell.setPadding(new Insets(4, 8, 6, 8));
        cell.getStyleClass().add("d-builder-widget");
        return cell;
    }

    /** A kind of widget in the palette, with its icon, which can be dragged onto the page. */
    private static final class PaletteCell extends ListCell<WidgetKind> {
        @Override
        protected void updateItem(WidgetKind kind, boolean empty) {
            super.updateItem(kind, empty);
            setText(empty || kind == null ? null : kind.label());
            setGraphic(empty || kind == null ? null : FxIcons.view(FxIcons.small(kind.iconId(), 20), 20));
            setTooltip(empty || kind == null ? null : new Tooltip(kind.description()));
        }
    }

    /** A widget on the page: drawn as it will look, dragged to move it, and a place to drop another before it. */
    private final class PageCell extends ListCell<Widget> {

        PageCell() {
            setOnDragDetected(e -> {
                if (!isEmpty()) {
                    Dragboard board = startDragAndDrop(TransferMode.MOVE);
                    ClipboardContent content = new ClipboardContent();
                    content.put(WIDGET, "move:" + getIndex());
                    board.setContent(content);
                    e.consume();
                }
            });
            setOnDragOver(e -> {
                if (e.getDragboard().hasContent(WIDGET)) {
                    e.acceptTransferModes(TransferMode.COPY_OR_MOVE);
                    setStyle(isEmpty() ? "" : "-fx-border-color: -color-accent-emphasis transparent transparent "
                            + "transparent; -fx-border-width: 2 0 0 0;");
                }
                e.consume();
            });
            setOnDragExited(e -> setStyle(""));
            setOnDragDropped(e -> {
                setStyle("");
                drop(e, isEmpty() ? draft.design().widgets().size() : getIndex());
            });
        }

        @Override
        protected void updateItem(Widget w, boolean empty) {
            super.updateItem(w, empty);
            setText(null);
            if (empty || w == null) {
                setGraphic(null);
                return;
            }
            Node cell = drawn.computeIfAbsent(w, BuilderView.this::draw);
            if (cell.getParent() != null && cell.getParent() != this && cell.getParent() instanceof ListCell<?> other) {
                other.setGraphic(null);
            }
            if (cell instanceof Region r) {
                r.prefWidthProperty().unbind();
                r.setMaxWidth(Double.MAX_VALUE);
            }
            setGraphic(cell);
            setPrefWidth(0);
            setMaxWidth(Double.MAX_VALUE);
        }
    }

    private static DataFormat dataFormat() {
        String id = "application/x-dframework-widget";
        DataFormat existing = DataFormat.lookupMimeType(id);
        return existing != null ? existing : new DataFormat(id);
    }
}
