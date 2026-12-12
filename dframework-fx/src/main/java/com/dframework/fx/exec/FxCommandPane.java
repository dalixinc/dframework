package com.dframework.fx.exec;

import java.util.Objects;
import java.util.function.Consumer;

import javafx.application.Platform;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import com.dframework.core.audit.AuditLog;
import com.dframework.core.exec.CommandHistory;
import com.dframework.fx.notify.DToast;

/**
 * The "Under the hood" view of a tool: the exact command that will run, a
 * Copy button, and the commands run this session, read from the audit log.
 * The JavaFX twin of Swing's {@code DCommandPane}; both draw their history
 * from {@link CommandHistory}.
 *
 * <pre>{@code
 * FxCommandPane pane = new FxCommandPane(context.auditLog(), context.plugin().id(), "run");
 * pane.setCommand("dig example.com A");
 * // ... when the tool closes
 * pane.dispose();
 * }</pre>
 */
public class FxCommandPane extends VBox {

    /** The history table's minimum height: its header and one row. */
    static final double HISTORY_MIN_HEIGHT = 72;

    private final AuditLog log;
    private final CommandHistory rules;
    private final Label caption = new Label("This is the command that runs:");
    private final TextField command = new TextField();
    private final Button copy = new Button("Copy");
    private final TableView<AuditLog.Entry> history = new TableView<>();
    private final Consumer<AuditLog.Entry> listener;

    /**
     * @param log     where commands are recorded
     * @param source  the tool's audit source, usually its plugin id
     * @param actions the audit actions that count as commands, e.g. "run"
     */
    public FxCommandPane(AuditLog log, String source, String... actions) {
        super(6);
        this.log = Objects.requireNonNull(log, "log");
        this.rules = new CommandHistory(Objects.requireNonNull(source, "source"), actions);

        command.setEditable(false);
        command.setStyle("-fx-font-family: monospace;");
        command.setAccessibleText("Command");
        HBox.setHgrow(command, Priority.ALWAYS);
        copy.setTooltip(new Tooltip("Copy the command, to run it in a terminal yourself"));
        copy.setOnAction(e -> copyCommand());
        HBox commandRow = new HBox(6, command, copy);
        commandRow.setAlignment(Pos.CENTER_LEFT);

        for (String name : rules.columns()) {
            TableColumn<AuditLog.Entry, String> column = new TableColumn<>(name);
            column.setCellValueFactory(row -> new ReadOnlyStringWrapper(CommandHistory.cell(row.getValue(), name)));
            column.setSortable(false);
            if (!"Command".equals(name)) {
                int width = CommandHistory.preferredWidth(name);
                column.setPrefWidth(width);
                column.setMaxWidth(width);   // the command column gets the rest
            }
            history.getColumns().add(column);
        }
        history.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_LAST_COLUMN);
        history.setPlaceholder(new Label(CommandHistory.EMPTY));
        history.setPrefHeight(110);   // about three rows; the split lets people drag for more
        // A fixed minimum: a table's own grows once it has rows (and is too small before it's first
        // laid out), and a minimum that changes underneath a split let the audit note cover the rows.
        history.setMinHeight(HISTORY_MIN_HEIGHT);
        history.setRowFactory(table -> new TableRow<>() {
            @Override
            protected void updateItem(AuditLog.Entry entry, boolean empty) {
                super.updateItem(entry, empty);
                setTooltip(empty || entry == null ? null : new Tooltip(CommandHistory.cell(entry, "Command")));
            }
        });
        VBox.setVgrow(history, Priority.ALWAYS);

        Label auditNote = new Label(CommandHistory.auditNote(log));
        auditNote.setOpacity(0.65);
        auditNote.setWrapText(true);

        getChildren().addAll(caption, commandRow, new Label("Run this session:"), history, auditNote);

        rules.existing(log).forEach(entry -> history.getItems().add(0, entry));
        listener = entry -> {
            if (rules.includes(entry)) {
                Platform.runLater(() -> history.getItems().add(0, entry));
            }
        };
        log.addListener(listener);
    }

    /** Shows the command that will run next. */
    public void setCommand(String commandLine) {
        command.setText(commandLine);
    }

    public String getCommand() {
        return command.getText();
    }

    /** The sentence above the command, e.g. "This is the command that runs when you press Dig:". */
    public void setCaption(String text) {
        caption.setText(text);
    }

    /** Copies the command to the clipboard and says so. */
    public void copyCommand() {
        ClipboardContent content = new ClipboardContent();
        content.putString(command.getText());
        Clipboard.getSystemClipboard().setContent(content);
        if (getScene() != null && getScene().getWindow() != null && getScene().getWindow().isShowing()) {
            DToast.info(this, CommandHistory.COPIED);
        }
    }

    /** The commands listed, newest first. */
    public TableView<AuditLog.Entry> getHistoryTable() {
        return history;
    }

    /** Stops following the audit log. Call it when the tool closes. */
    public void dispose() {
        log.removeListener(listener);
    }
}
