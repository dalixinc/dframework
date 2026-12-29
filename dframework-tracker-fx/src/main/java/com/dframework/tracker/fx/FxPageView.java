package com.dframework.tracker.fx;

import com.dframework.fx.table.DTablePane;
import com.dframework.fx.table.DTableView;
import com.dframework.kb.fx.FxHelpWindow;
import com.dframework.tracker.Help;
import com.dframework.tracker.data.Choice;
import com.dframework.tracker.page.Action;
import com.dframework.tracker.page.Column;
import com.dframework.tracker.page.Field;
import com.dframework.tracker.page.Formats;
import com.dframework.tracker.page.Kind;
import com.dframework.tracker.page.Outcome;
import com.dframework.tracker.page.Page;
import com.dframework.tracker.page.Row;
import com.dframework.tracker.page.Section;
import com.dframework.tracker.page.Table;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Control;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputControl;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

/**
 * Draws one of Tracker Three's {@link Page}s in JavaFX: its heading, its fields in sections, its tables, its buttons
 * and a line for messages. The Swing view draws the same page.
 */
public final class FxPageView extends BorderPane {

    private final Page page;
    private final Consumer<Outcome> after;
    private final Map<String, Widget> widgets = new LinkedHashMap<>();
    private final Map<String, TableWidget> tables = new LinkedHashMap<>();
    private final Map<String, Button> buttons = new LinkedHashMap<>();
    private final Label intro = new Label();
    private final Label message = new Label(" ");
    private boolean refreshing;

    /**
     * @param after told every outcome after it's shown here, to open another screen or show a report
     */
    public FxPageView(Page page, Consumer<Outcome> after) {
        this.page = Objects.requireNonNull(page);
        this.after = Objects.requireNonNull(after);
        setPadding(new Insets(10, 14, 10, 14));

        Label title = new Label(page.title());
        title.setStyle("-fx-font-size: 1.45em; -fx-font-weight: bold;");
        intro.setWrapText(true);
        Region space = new Region();
        HBox.setHgrow(space, Priority.ALWAYS);
        HBox head = new HBox(6, title, space, FxHelpWindow.button(Help.DECK));
        head.setAlignment(Pos.CENTER_LEFT);
        VBox top = new VBox(3, head, intro);
        for (Section section : page.header()) {
            top.getChildren().add(section(section));
        }
        top.setPadding(new Insets(0, 0, 6, 0));
        setTop(top);

        List<Page.Tab> tabs = page.tabs();
        if (tabs.size() == 1) {
            setCenter(tab(tabs.get(0)));
        } else {
            TabPane pane = new TabPane();
            pane.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
            for (Page.Tab tab : tabs) {
                pane.getTabs().add(new Tab(tab.title(), tab(tab)));
            }
            setCenter(pane);
        }

        HBox row = new HBox(6);
        for (Action action : page.actions()) {
            Button button = new Button(action.label());
            button.setId(action.key());
            button.setOnAction(e -> run(action.key()));
            if (action.style() == Action.Style.PRIMARY && buttons.values().stream().noneMatch(Button::isDefaultButton)) {
                button.setDefaultButton(true);
            }
            if (action.style() == Action.Style.DANGER) {
                button.getStyleClass().add("danger");
            }
            row.getChildren().add(button);
            buttons.put(action.key(), button);
        }
        message.setId("message");
        message.setWrapText(true);
        VBox bottom = new VBox(4, message, row);
        bottom.setPadding(new Insets(6, 0, 0, 0));
        setBottom(bottom);
    }

    public Page page() {
        return page;
    }

    /** Fills the page in, the first time it's shown. */
    public void start() {
        guarded(() -> {
            page.opened();
            return Outcome.NOTHING;
        }, false);
    }

    /** Passes on another screen's request, such as {@code {"call": 12}}. */
    public void request(Map<String, Object> request) {
        guarded(() -> page.request(request), false);
    }

    /** Presses a button, as a click would. */
    public void run(String key) {
        Action action = page.actions().stream().filter(a -> a.key().equals(key)).findFirst().orElse(null);
        if (action == null || buttons.get(key).isDisabled()) {
            return;
        }
        if (!action.confirm().isEmpty()) {
            Alert ask = new Alert(Alert.AlertType.CONFIRMATION, action.confirm(), ButtonType.YES, ButtonType.NO);
            ask.setHeaderText(null);
            ask.setTitle(page.title());
            if (getScene() != null) {
                ask.initOwner(getScene().getWindow());
            }
            if (ask.showAndWait().orElse(ButtonType.NO) != ButtonType.YES) {
                return;
            }
        }
        Cursor old = getCursor();
        setCursor(Cursor.WAIT);
        try {
            guarded(() -> action.run().run(page.values()), true);
        } finally {
            setCursor(old);
        }
    }

    /** For the tests and the app: a field's control, by its key. */
    public Control field(String key) {
        Widget widget = widgets.get(key);
        return widget == null ? null : widget.control;
    }

    /** For the tests: a table, by its key. */
    public DTableView<Row> table(String key) {
        TableWidget widget = tables.get(key);
        return widget == null ? null : widget.table;
    }

    /** For the tests: a button, by its action's key. */
    public Button button(String key) {
        return buttons.get(key);
    }

    /** What the message line says. */
    public String message() {
        return message.getText().strip();
    }

    /** Shows everything again from the page. */
    public void refresh() {
        refreshing = true;
        try {
            for (TableWidget table : tables.values()) {
                table.reload();
            }
            Set<String> locked = page.locked();
            for (Widget widget : widgets.values()) {
                if (widget.field.kind() == Kind.CHOICE) {
                    widget.choices(widget.field.choices().choices(page.values()));
                }
                widget.show(page.values().get(widget.field.key()));
                widget.lock(locked.contains(widget.field.key()));
            }
            Set<String> disabled = page.disabled();
            for (Action action : page.actions()) {
                Button button = buttons.get(action.key());
                if (button != null) {
                    button.setText(action.label());
                    button.setDisable(disabled.contains(action.key()));
                }
            }
            intro.setText(page.intro());
        } catch (Exception e) {
            say(Outcome.failed("Something went wrong: " + e.getMessage()));
        } finally {
            refreshing = false;
        }
    }

    /** Puts the focus in the first field that can be typed in. */
    public void focusFirst() {
        Platform.runLater(() -> widgets.values().stream()
                .filter(w -> !w.control.isDisabled() && w.control.isFocusTraversable()
                        && !(w.control instanceof TextInputControl t && !t.isEditable()))
                .findFirst().ifPresent(w -> w.control.requestFocus()));
    }

    // ---------------------------------------------------------------- drawing

    private Node tab(Page.Tab tab) {
        VBox sections = new VBox(6);
        for (Section section : tab.sections()) {
            sections.getChildren().add(section(section));
        }
        if (tab.tables().isEmpty()) {
            sections.setPadding(new Insets(6, 4, 4, 0));
            ScrollPane scroll = new ScrollPane(sections);
            scroll.setFitToWidth(true);
            scroll.setStyle("-fx-background-color: transparent; -fx-background: transparent;");
            return scroll;
        }
        VBox box = new VBox(6, sections);
        box.setPadding(new Insets(6, 0, 0, 0));
        for (Table table : tab.tables()) {
            TableWidget widget = new TableWidget(table);
            tables.put(table.key(), widget);
            VBox.setVgrow(widget.node, Priority.ALWAYS);
            box.getChildren().add(widget.node);
        }
        return box;
    }

    private Node section(Section section) {
        GridPane grid = new GridPane();
        grid.setHgap(8);
        grid.setVgap(4);
        for (int i = 0; i < section.columns(); i++) {
            ColumnConstraints label = new ColumnConstraints();
            ColumnConstraints value = new ColumnConstraints();
            value.setHgrow(Priority.ALWAYS);
            value.setFillWidth(true);
            grid.getColumnConstraints().addAll(label, value);
        }
        int y = 0;
        if (!section.title().isEmpty()) {
            Label heading = new Label(section.title());
            heading.setStyle("-fx-font-weight: bold;");
            Separator line = new Separator();
            HBox.setHgrow(line, Priority.ALWAYS);
            HBox head = new HBox(6, heading, line);
            head.setAlignment(Pos.CENTER_LEFT);
            grid.add(head, 0, y++, section.columns() * 2, 1);
        }
        int column = 0;
        for (Field field : section.fields()) {
            if (field.isSpace()) {
                if (++column >= section.columns()) {
                    column = 0;
                    y++;
                }
                continue;
            }
            Widget widget = new Widget(field);
            widgets.put(field.key(), widget);
            boolean wide = field.kind() == Kind.LONG_TEXT;
            if (wide && column > 0) {
                column = 0;
                y++;
            }
            if (field.kind() != Kind.CHECK) {
                Label label = new Label(field.label().isEmpty() ? "" : field.label() + (field.mandatory() ? " *" : ""));
                label.setLabelFor(widget.control);
                label.setMinWidth(Control.USE_PREF_SIZE);
                if (wide) {
                    GridPane.setValignment(label, javafx.geometry.VPos.TOP);
                }
                grid.add(label, column * 2, y);
            }
            widget.control.setMaxWidth(Double.MAX_VALUE);
            grid.add(widget.control, column * 2 + 1, y, wide ? section.columns() * 2 - 1 : 1, 1);
            if (wide || ++column >= section.columns()) {
                column = 0;
                y++;
            }
        }
        return grid;
    }

    // ---------------------------------------------------------------- running

    @FunctionalInterface
    private interface Step {
        Outcome run() throws Exception;
    }

    private void guarded(Step step, boolean pressed) {
        Outcome outcome;
        try {
            outcome = step.run();
        } catch (Exception e) {
            outcome = Outcome.failed("Something went wrong: " + (e.getMessage() == null ? e.toString() : e.getMessage()));
        }
        refresh();
        if (pressed || !outcome.message().isEmpty()) {
            say(outcome);
        }
        if (outcome.open() != null || outcome.report() != null) {
            after.accept(outcome);
        }
    }

    private void changed(String key) {
        if (!refreshing) {
            guarded(() -> page.changed(key), false);
        }
    }

    private void say(Outcome outcome) {
        message.setText(outcome.message().isEmpty() ? " " : outcome.message());
        message.setStyle(switch (outcome.tone()) {
            case SUCCESS -> "-fx-text-fill: #2E7D32;";
            case WARNING -> "-fx-text-fill: #B85C00;";
            case ERROR -> "-fx-text-fill: #C62828;";
            case INFO -> "";
        });
    }

    // ---------------------------------------------------------------- fields

    /** One field's control, and how it shows and gives back its value. */
    private final class Widget {
        final Field field;
        final Control control;
        private List<Choice> choices = List.of();
        private boolean bad;

        Widget(Field field) {
            this.field = field;
            switch (field.kind()) {
                case LONG_TEXT -> {
                    TextArea area = new TextArea();
                    area.setPrefRowCount(3);
                    area.setWrapText(true);
                    listen(area);
                    control = area;
                }
                case PASSWORD -> {
                    PasswordField password = new PasswordField();
                    password.textProperty().addListener((o, was, now) -> {
                        if (!refreshing) {
                            page.values().put(field.key(), now.toCharArray());
                        }
                    });
                    control = password;
                }
                case CHOICE -> {
                    ComboBox<Choice> box = new ComboBox<>();
                    box.setConverter(new StringConverter<>() {
                        @Override
                        public String toString(Choice choice) {
                            return choice == null ? "" : choice.text();
                        }

                        @Override
                        public Choice fromString(String text) {
                            return null;
                        }
                    });
                    box.valueProperty().addListener((o, was, now) -> {
                        if (!refreshing && now != null) {
                            page.values().put(field.key(), now.id());
                            changed(field.key());
                        }
                    });
                    control = box;
                }
                case CHECK -> {
                    CheckBox check = new CheckBox(field.label());
                    check.selectedProperty().addListener((o, was, now) -> {
                        if (!refreshing) {
                            page.values().put(field.key(), now);
                            changed(field.key());
                        }
                    });
                    control = check;
                }
                default -> {
                    TextField text = new TextField();
                    if (field.kind() == Kind.SHOWN) {
                        text.setEditable(false);
                        text.setFocusTraversable(false);
                    } else {
                        listen(text);
                        text.setOnAction(e -> changed(field.key()));
                    }
                    control = text;
                }
            }
            control.setId(field.key());
            if (!field.hint().isEmpty()) {
                if (control instanceof TextInputControl text) {
                    text.setPromptText(field.hint());
                }
                control.setTooltip(new Tooltip(field.hint()));
            }
        }

        private void listen(TextInputControl text) {
            text.textProperty().addListener((o, was, now) -> typed(now));
            text.focusedProperty().addListener((o, was, now) -> {
                if (!now) {
                    changed(field.key());
                }
            });
        }

        private void typed(String text) {
            if (refreshing) {
                return;
            }
            try {
                page.values().put(field.key(), Formats.read(field.kind(), text));
                mark(false, field.hint());
            } catch (IllegalArgumentException e) {
                page.values().put(field.key(), null);
                mark(true, e.getMessage());
            }
        }

        private void mark(boolean wrong, String tip) {
            bad = wrong;
            control.pseudoClassStateChanged(javafx.css.PseudoClass.getPseudoClass("danger"), wrong);
            control.setStyle(wrong ? "-fx-border-color: #C62828; -fx-border-radius: 3;" : "");
            control.setTooltip(tip == null || tip.isEmpty() ? null : new Tooltip(tip));
        }

        @SuppressWarnings("unchecked")
        void choices(List<Choice> fresh) {
            if (fresh.equals(choices)) {
                return;
            }
            choices = List.copyOf(fresh);
            ((ComboBox<Choice>) control).setItems(FXCollections.observableArrayList(choices));
        }

        @SuppressWarnings("unchecked")
        void show(Object value) {
            switch (control) {
                case ComboBox<?> any -> {
                    ComboBox<Choice> box = (ComboBox<Choice>) any;
                    int id = value instanceof Integer i ? i : 0;
                    Choice chosen = choices.stream().filter(choice -> choice.id() == id).findFirst()
                            .orElse(choices.isEmpty() ? null : choices.get(0));
                    box.setValue(chosen);
                    if (chosen != null && !Objects.equals(value, chosen.id())) {
                        page.values().put(field.key(), chosen.id());
                    }
                }
                case CheckBox check -> check.setSelected(Boolean.TRUE.equals(value));
                case PasswordField password -> {
                    if (value == null && !password.getText().isEmpty()) {
                        password.clear();
                    }
                }
                case TextInputControl text -> {
                    if (bad && value == null) {
                        return;
                    }
                    String shown = value instanceof String s ? s : Formats.show(value);
                    if (!shown.equals(text.getText())) {
                        text.setText(shown);
                    }
                    mark(false, field.hint());
                }
                default -> {
                }
            }
        }

        void lock(boolean locked) {
            if (control instanceof TextInputControl text && field.kind() != Kind.SHOWN) {
                text.setEditable(!locked);
                text.setFocusTraversable(!locked);
                text.setOpacity(locked ? 0.75 : 1);
            } else {
                control.setDisable(locked);
            }
        }
    }

    // ---------------------------------------------------------------- tables

    /** A table, with its search box and count, and the rows it shows. */
    private final class TableWidget {
        final Table definition;
        final DTableView<Row> table = new DTableView<>();
        final Node node;

        TableWidget(Table definition) {
            this.definition = definition;
            table.setId(definition.key());
            table.setEmptyText(definition.empty());
            table.setColumnResizePolicy(javafx.scene.control.TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
            for (Column column : definition.columns()) {
                TableColumn<Row, Object> col = DTableView.column(column.title(), row -> row.get(column.key()));
                col.setPrefWidth(column.width() * 7.0);
                col.setComparator(ORDER);
                col.setCellFactory(c -> new TableCell<>() {
                    @Override
                    protected void updateItem(Object item, boolean empty) {
                        super.updateItem(item, empty);
                        setText(empty ? null : Formats.show(item));
                    }
                });
                table.getColumns().add(col);
            }
            table.setRowFactory(t -> {
                TableRow<Row> row = new TableRow<>() {
                    @Override
                    protected void updateItem(Row item, boolean empty) {
                        super.updateItem(item, empty);
                        StringBuilder style = new StringBuilder();
                        if (!empty && item != null) {
                            if (item.bold()) {
                                style.append("-fx-font-weight: bold;");
                            }
                            if (!item.colour().isEmpty()) {
                                style.append("-fx-text-background-color: ").append(item.colour()).append(';');
                            }
                        }
                        setStyle(style.toString());
                    }
                };
                row.setOnMouseClicked(e -> {
                    if (e.getClickCount() == 2 && !row.isEmpty() && !definition.opens().isEmpty()) {
                        run(definition.opens());
                    }
                });
                return row;
            });
            table.getSelectionModel().selectedItemProperty().addListener((o, was, now) -> {
                if (!refreshing) {
                    int id = now == null ? 0 : now.id();
                    if (page.values().id(definition.key()) != id) {
                        page.values().put(definition.key(), id);
                        changed(definition.key());
                    }
                }
            });
            table.setOnKeyPressed(e -> {
                if (e.getCode() == KeyCode.ENTER && !definition.opens().isEmpty()
                        && table.getSelectionModel().getSelectedItem() != null) {
                    run(definition.opens());
                    e.consume();
                }
            });
            DTablePane<Row> pane = new DTablePane<>(table, "Search");
            if (definition.title().isEmpty()) {
                node = pane;
            } else {
                Label heading = new Label(definition.title());
                heading.setStyle("-fx-font-weight: bold;");
                VBox box = new VBox(2, heading, pane);
                VBox.setVgrow(pane, Priority.ALWAYS);
                node = box;
            }
        }

        void reload() throws Exception {
            List<Row> rows = new ArrayList<>(definition.rows().rows(page.values()));
            table.setSourceItems(FXCollections.observableArrayList(rows));
            int chosen = page.values().id(definition.key());
            Row match = chosen == 0 ? null : rows.stream().filter(r -> r.id() == chosen).findFirst().orElse(null);
            if (match == null) {
                table.getSelectionModel().clearSelection();
                if (chosen != 0) {
                    page.values().put(definition.key(), 0);
                }
            } else {
                table.getSelectionModel().select(match);
                table.scrollTo(match);
            }
        }
    }

    /** Numbers, dates and times as themselves, text without regard to case, blanks last. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static final Comparator<Object> ORDER = (a, b) -> {
        boolean aBlank = a == null || "".equals(a), bBlank = b == null || "".equals(b);
        if (aBlank || bBlank) {
            return Boolean.compare(aBlank, bBlank);
        }
        if (a.getClass() == b.getClass() && a instanceof Comparable c && !(a instanceof String)) {
            return c.compareTo(b);
        }
        return Formats.show(a).compareToIgnoreCase(Formats.show(b));
    };
}
