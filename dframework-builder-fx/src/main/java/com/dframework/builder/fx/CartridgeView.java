package com.dframework.builder.fx;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TextArea;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import com.dframework.builder.BuilderInfo;
import com.dframework.builder.CartridgeDesign;
import com.dframework.builder.CartridgeEngine;
import com.dframework.builder.Connector;
import com.dframework.builder.DesignCheck;
import com.dframework.builder.Widget;
import com.dframework.builder.WidgetKind;
import com.dframework.fx.button.DToggleSwitch;
import com.dframework.fx.exec.FxCommandPane;
import com.dframework.fx.field.DTextField;
import com.dframework.fx.layout.DCollapsiblePane;
import com.dframework.fx.plugin.FxPluginContext;
import com.dframework.fx.table.DTableView;

/**
 * A built Cartridge, working, in JavaFX: its widgets from top to bottom, its buttons running its connectors on a
 * background thread and showing what comes back. Cartridge Builder's Try it tab shows one, and so does a built
 * Cartridge on the Outlook bar. The Swing builder's {@code CartridgeView}, for JavaFX.
 */
final class CartridgeView extends BorderPane {

    private final CartridgeDesign design;
    private final CartridgeEngine engine;
    private final FxPluginContext context;
    private final Map<String, Node> controls = new LinkedHashMap<>();
    private final List<FxCommandPane> hoods = new ArrayList<>();
    private final List<Button> buttons = new ArrayList<>();
    private final Label status = new Label(" ");
    private Task<CartridgeEngine.Result> running;

    CartridgeView(CartridgeDesign design, CartridgeEngine engine, FxPluginContext context) {
        this.design = design;
        this.engine = engine;
        this.context = context;
        setPadding(new Insets(12, 14, 8, 14));

        VBox page = new VBox(8);
        double labelWidth = Parts.labelWidth(design.widgets());
        HBox buttonRow = null;
        DCollapsiblePane hoodPane = null;
        for (Widget w : design.widgets()) {
            Parts.Part part = Parts.build(w, labelWidth, this::hood);
            controls.put(w.id(), part.control());
            if (w.kind() == WidgetKind.UNDER_THE_HOOD) {
                // As in every Cartridge: below the page, in a split that can be dragged.
                if (hoodPane == null && part.control() instanceof DCollapsiblePane pane) {
                    hoodPane = pane;
                }
                continue;
            }
            if (w.kind() == WidgetKind.BUTTON) {
                Button b = (Button) part.control();
                b.setOnAction(e -> press(w));
                buttons.add(b);
                if (buttonRow == null) {
                    buttonRow = new HBox(8);
                    buttonRow.setAlignment(Pos.CENTER_LEFT);
                    page.getChildren().add(buttonRow);
                }
                buttonRow.getChildren().add(b);
                continue;
            }
            buttonRow = null;
            page.getChildren().add(part.row());
            if (w.kind().grows()) {
                VBox.setVgrow(part.row(), Priority.ALWAYS);
            }
        }
        if (design.widgets().isEmpty()) {
            Label empty = new Label("Nothing on the page yet. Drag widgets onto it on the Design tab.");
            empty.setOpacity(0.65);
            setTop(empty);
        }
        setCenter(hoodPane == null ? page : DCollapsiblePane.splitBelow(page, hoodPane));
        status.setOpacity(0.7);
        BorderPane.setMargin(status, new Insets(6, 0, 0, 0));
        setBottom(status);
    }

    /** What's in each widget that has a value, by its name: a field's text, a choice, a switch's true or false. */
    String valueOf(String widgetId) {
        return switch (controls.get(widgetId)) {
            case DToggleSwitch s -> Boolean.toString(s.isSelected());
            case DTextField f -> f.getText();
            case ComboBox<?> box -> box.getValue() == null ? "" : box.getValue().toString();
            case null, default -> "";
        };
    }

    /** The node for a widget, by its name: what holds its value or shows what comes back. */
    Optional<Node> control(String widgetId) {
        return Optional.ofNullable(controls.get(widgetId));
    }

    /** The line under the page, saying how the last run went. */
    String status() {
        return status.getText();
    }

    /** Whether a connector is running. */
    boolean isRunning() {
        return running != null && running.isRunning();
    }

    void dispose() {
        if (running != null) {
            engine.stop();
            running.cancel(true);
        }
        hoods.forEach(FxCommandPane::dispose);
    }

    private Node hood() {
        if (!hoods.isEmpty()) {
            return new Label();   // one is enough; DesignCheck says so
        }
        FxCommandPane pane = new FxCommandPane(context.auditLog(), context.plugin().id(), BuilderInfo.RUN_ACTIONS);
        pane.setCaption("This is what the last button ran:");
        hoods.add(pane);
        return new DCollapsiblePane("Under the hood", pane, false);
    }

    private void press(Widget button) {
        switch (button.value("action")) {
            case "run" -> run(button);
            case "message" -> Say.info(this, button.value("message"));
            case "clear" -> clear();
            case "open" -> {
                String id = button.value("cartridge").strip();
                if (!context.open(id, Map.of()) && !(id.matches(DesignCheck.ID_PATTERN)
                        && context.open(BuilderInfo.builtId(id), Map.of()))) {
                    Say.warning(this, "There's no Cartridge called " + id + " here to open.");
                }
            }
            default -> Say.warning(this, "This button doesn't do anything yet.");
        }
    }

    private void run(Widget button) {
        Optional<Connector> found = design.connector(button.value("connector"));
        Node target = controls.get(button.value("show"));
        if (found.isEmpty() || !(target instanceof DTableView<?> || target instanceof TextArea)) {
            Say.warning(this, "This button isn't finished: it needs a connector to run and a table or output "
                    + "to show what comes back. The Design tab says what's missing.");
            return;
        }
        Connector connector = found.get();
        for (String name : DesignCheck.reads(connector)) {
            if (controls.get(name) instanceof DTextField f && !f.validateInput()) {
                f.requestFocus();
                Say.warning(this, Optional.ofNullable(f.validationMessageProperty().get())
                        .orElse("Check what's typed here."));
                return;
            }
        }
        // Read on this thread, before the work goes to another.
        Map<String, String> typed = new LinkedHashMap<>();
        controls.keySet().forEach(id -> typed.put(id, valueOf(id)));
        Function<String, String> values = id -> typed.getOrDefault(id, "");
        hoods.forEach(h -> h.setCommand(engine.preview(connector, values)));
        buttons.forEach(b -> b.setDisable(true));
        status.setText("Running " + connector.id() + "…");
        running = new Task<>() {
            @Override
            protected CartridgeEngine.Result call() throws Exception {
                return engine.run(connector, values);
            }
        };
        running.setOnSucceeded(e -> {
            buttons.forEach(b -> b.setDisable(false));
            show(running.getValue(), target);
        });
        running.setOnFailed(e -> {
            buttons.forEach(b -> b.setDisable(false));
            Throwable t = running.getException();
            String message = t == null ? "It didn't work." : t.getMessage();
            status.setText(message);
            Say.error(this, message);
        });
        running.setOnCancelled(e -> buttons.forEach(b -> b.setDisable(false)));
        Thread thread = new Thread(running, "Cartridge " + design.id() + " " + connector.id());
        thread.setDaemon(true);
        thread.start();
    }

    @SuppressWarnings("unchecked")
    private void show(CartridgeEngine.Result r, Node target) {
        hoods.forEach(h -> h.setCommand(r.shown()));
        if (target instanceof DTableView<?> any) {
            DTableView<List<String>> table = (DTableView<List<String>>) any;
            table.getColumns().clear();
            for (int c = 0; c < r.columns().size(); c++) {
                int i = c;
                TableColumn<List<String>, String> column = new TableColumn<>(r.columns().get(c));
                column.setCellValueFactory(cell -> new ReadOnlyStringWrapper(
                        i < cell.getValue().size() ? cell.getValue().get(i) : ""));
                column.setPrefWidth(Math.min(320, Math.max(80, r.columns().get(c).length() * 9 + 30)));
                table.getColumns().add(column);
            }
            table.setSourceItems(FXCollections.observableArrayList(r.rows()));
            table.setEmptyText(r.hasRows() ? Parts.TABLE_EMPTY : "What came back isn't rows, so there's nothing to "
                    + "show here. An output shows it as text.");
        } else if (target instanceof TextArea text) {
            text.setText(r.text());
            text.positionCaret(0);
        }
        status.setText(r.summary());
    }

    @SuppressWarnings("unchecked")
    private void clear() {
        for (Widget w : design.widgets()) {
            switch (controls.get(w.id())) {
                case DTextField f -> {
                    f.setText(w.value("value"));
                    f.resetValidation();
                }
                case ComboBox<?> box when !box.getItems().isEmpty() -> box.getSelectionModel().selectFirst();
                case DToggleSwitch s -> s.setSelected(w.isOn("on"));
                case DTableView<?> t -> {
                    t.getColumns().clear();
                    ((DTableView<List<String>>) t).setSourceItems(FXCollections.observableArrayList());
                    t.setEmptyText(Parts.TABLE_EMPTY);
                }
                case TextArea text when w.kind() == WidgetKind.OUTPUT -> text.clear();
                case null, default -> {
                    // nothing to clear
                }
            }
        }
        status.setText(" ");
    }
}
