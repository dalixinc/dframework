package com.dframework.sig.fx;

import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.stage.Window;

import com.dframework.fx.table.DTableView;
import com.dframework.sig.Gpg;
import com.dframework.sig.GpgKey;
import com.dframework.sig.GpgKeyring;
import com.dframework.sig.GpgListener;
import com.dframework.sig.GpgReport;

/**
 * A key, opened from the Keys tab: its details, and, for a public key, the key
 * itself as text, which can be copied to give to someone. A private key's
 * window says it's never shown.
 */
final class KeyWindow extends Stage {

    private final TextArea armour = new TextArea();
    private final Button copy = new Button("Copy key");

    private KeyWindow(Window owner, SigView view, Gpg gpg, GpgKey key, ZoneId zone) {
        if (owner != null) {
            initOwner(owner);
        }
        setTitle(key.kind().label() + ": " + key.owner());
        Label title = new Label(key.owner(), SigView.icon(KeysTab.iconId(key)));
        title.setStyle("-fx-font-size: 1.3em; -fx-font-weight: bold;");

        List<Map.Entry<String, String>> rows = GpgReport.keyDetails(key, zone);
        DTableView<Map.Entry<String, String>> details = new DTableView<>();
        TableColumn<Map.Entry<String, String>, String> field = DTableView.column("Field", Map.Entry::getKey);
        field.setPrefWidth(110);
        TableColumn<Map.Entry<String, String>, String> value = DTableView.column("Value", Map.Entry::getValue);
        value.setPrefWidth(480);
        details.getColumns().add(field);
        details.getColumns().add(value);
        details.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_LAST_COLUMN);
        details.getSourceItems().setAll(rows);
        details.setFixedCellSize(28);
        details.setPrefHeight(Math.min(320, 46 + rows.size() * 28));

        VBox content = new VBox(8, title, details);
        content.setPadding(new Insets(10));
        armour.setEditable(false);
        armour.setStyle("-fx-font-family: monospace;");
        armour.setPrefRowCount(12);
        armour.setPrefColumnCount(66);
        if (key.kind() == GpgKey.Kind.PUBLIC) {
            Label about = new Label("The public key, as text: safe to give to anyone who should check your signatures.");
            about.setWrapText(true);
            content.getChildren().addAll(about, armour);
            VBox.setVgrow(armour, Priority.ALWAYS);
            armour.setText("Getting the key from gpg…");
            copy.setDisable(true);
            copy.setGraphic(SigView.icon("copy"));
            copy.setOnAction(e -> view.copy(armour.getText(), "Copied " + key.owner() + "'s public key"));
            fetch(view, gpg, key);
        } else {
            Label note = new Label(GpgReport.PRIVATE_NOT_SHOWN, SigView.icon(KeysTab.PRIVATE_ICON));
            note.setWrapText(true);
            note.setMinHeight(Region.USE_PREF_SIZE);
            content.getChildren().add(note);
            copy.setVisible(false);
            copy.setManaged(false);
        }
        Button close = new Button("Close");
        close.setDefaultButton(true);
        close.setOnAction(e -> close());
        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        HBox buttons = new HBox(6, gap, copy, close);
        buttons.setAlignment(Pos.CENTER_RIGHT);
        content.getChildren().add(buttons);
        setScene(new Scene(content));
    }

    private void fetch(SigView view, Gpg gpg, GpgKey key) {
        Task<GpgKeyring.Shown> task = new Task<>() {
            @Override
            protected GpgKeyring.Shown call() {
                return GpgKeyring.show(gpg, view.setup.runner(), key, view.auditing(GpgListener.NONE));
            }
        };
        task.setOnSucceeded(e -> {
            GpgKeyring.Shown s = task.getValue();
            armour.setText(s.problem().isEmpty() ? s.armour() : s.problem());
            copy.setDisable(!s.problem().isEmpty());
        });
        task.setOnFailed(e -> armour.setText("Couldn't get the key: " + task.getException()));
        SigView.background(task, "dframework-sig-key");
    }

    String keyText() {
        return armour.getText();
    }

    /** Opens a key's window beside Signature Manager. */
    static KeyWindow open(SigView view, Gpg gpg, GpgKey key, ZoneId zone) {
        KeyWindow w = build(view, gpg, key, zone);
        w.show();
        return w;
    }

    /** For tests: the window, built but not shown. */
    static KeyWindow build(SigView view, Gpg gpg, GpgKey key, ZoneId zone) {
        return new KeyWindow(view.getScene() == null ? null : view.getScene().getWindow(), view, gpg, key, zone);
    }
}
