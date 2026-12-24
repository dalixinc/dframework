package com.dframework.fx.ai;

import java.util.List;
import java.util.Optional;

import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.geometry.Pos;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import com.dframework.core.ai.AiModel;
import com.dframework.core.ai.AiModelChoice;
import com.dframework.core.ai.AiModelList;

/**
 * The Model row of an explain pane, for an assistant that offers a choice of
 * models: a dropdown of them, and a box beside it that narrows the dropdown to
 * the models whose id or name has every word typed. The current choice always
 * stays first, so narrowing never changes it; picking from the dropdown does.
 * The twin of the Swing pane's.
 */
final class ModelPicker extends VBox {

    private final AiModelChoice choice;
    private final ComboBox<AiModel> box = new ComboBox<>();
    private final TextField filter = new TextField();
    private final Label note = new Label();
    private List<AiModel> models = List.of();
    private boolean adjusting;

    ModelPicker(AiModelChoice choice, Runnable onChosen) {
        super(2);
        this.choice = choice;

        box.setId("model");
        box.setAccessibleText("Model");
        box.setTooltip(new Tooltip("Which model answers"));
        box.setVisibleRowCount(16);
        box.setPrefWidth(280);
        box.setMinWidth(160);
        box.setCellFactory(list -> new ModelCell());
        box.setButtonCell(new ModelCell());
        box.valueProperty().addListener((obs, old, picked) -> {
            if (!adjusting && picked != null && !picked.id().equals(choice.chosen())) {
                choice.choose(picked.id());
                onChosen.run();
            }
        });
        // Once a model is picked, show the whole list again.
        box.setOnHidden(e -> {
            if (!filter.getText().isEmpty()) {
                filter.clear();
            }
        });

        filter.setId("modelFilter");
        filter.setAccessibleText("Narrow the model list");
        filter.setPromptText("Type to narrow");
        filter.setTooltip(new Tooltip("Type part of a model's name, e.g. \"opus\" or \"gemini\""));
        filter.setPrefColumnCount(12);
        filter.textProperty().addListener((obs, old, text) -> refill());
        // Enter or Down in the box opens the narrowed list.
        filter.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER || e.getCode() == KeyCode.DOWN) {
                box.requestFocus();
                box.show();
                e.consume();
            }
        });

        Label label = new Label("_Model:");
        label.setMnemonicParsing(true);
        label.setLabelFor(box);
        label.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        HBox row = new HBox(6, label, box, filter);
        row.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(box, Priority.SOMETIMES);

        note.setId("modelNote");
        note.setOpacity(0.65);
        note.setWrapText(true);
        note.setVisible(false);
        note.managedProperty().bind(note.visibleProperty());
        getChildren().addAll(row, note);

        refill();
        load();
    }

    /** Loads the list off the JavaFX thread; until then the dropdown holds only the current choice. */
    private void load() {
        Task<AiModelList> task = new Task<>() {
            @Override
            protected AiModelList call() {
                return choice.load();
            }
        };
        task.setOnSucceeded(e -> loaded(task.getValue()));
        task.setOnFailed(e -> loaded(new AiModelList(List.of(), Optional.of("The model list couldn't be loaded."))));
        Thread thread = new Thread(task, "dframework-model-list");
        thread.setDaemon(true);
        thread.start();
    }

    private void loaded(AiModelList list) {
        models = list.models();
        note.setText(list.problem().orElse(""));
        note.setVisible(list.problem().isPresent());
        refill();
    }

    /** Shows the models that match the box, the current choice first and selected. */
    private void refill() {
        adjusting = true;
        try {
            box.setItems(FXCollections.observableArrayList(AiModel.narrow(models, filter.getText(), choice.chosen())));
            if (!box.getItems().isEmpty()) {
                box.setValue(box.getItems().get(0));
            }
        } finally {
            adjusting = false;
        }
    }

    /** Shows a model's id, with its name as the tooltip. */
    private static final class ModelCell extends ListCell<AiModel> {
        @Override
        protected void updateItem(AiModel model, boolean empty) {
            super.updateItem(model, empty);
            setText(empty || model == null ? null : model.id());
            setTooltip(empty || model == null || model.name().equals(model.id()) ? null : new Tooltip(model.name()));
        }
    }

    // For tests.

    ComboBox<AiModel> box() {
        return box;
    }

    TextField filter() {
        return filter;
    }

    String noteText() {
        return note.isVisible() ? note.getText() : "";
    }
}
