package com.dframework.sig.fx;

import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import com.dframework.fx.table.DTableView;
import com.dframework.sig.Gpg;
import com.dframework.sig.GpgKey;
import com.dframework.sig.GpgKeyring;
import com.dframework.sig.GpgListener;
import com.dframework.sig.GpgReport;
import com.dframework.sig.GpgRunner;
import com.dframework.sig.Tone;

/**
 * The Keys tab: every key on this computer's GPG keyring, public keys with a
 * key icon and private keys with a padlock. Double-click (or Enter) opens a
 * key: its details, and for a public key, the key itself as text.
 */
final class KeysTab extends VBox {

    /** Erin's icons: a key for a public key, a padlock for a private one. */
    static final String PUBLIC_ICON = "key";
    static final String PRIVATE_ICON = "lock";

    private final SigView view;
    private final Button refresh = new Button("Refresh");
    private final Button open = new Button("Open key");
    private final Label status = new Label(" ");
    private final DTableView<GpgKey> table = new DTableView<>();

    private Optional<Gpg> gpg = Optional.empty();
    private boolean gpgKnown;
    private boolean shown;
    private GpgRunner runner;
    private Task<GpgKeyring.Listing> running;

    KeysTab(SigView view) {
        super(8);
        this.view = view;
        setPadding(new Insets(10, 6, 6, 6));
        TableColumn<GpgKey, GpgKey> kind = DTableView.column("", k -> k);
        kind.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(GpgKey k, boolean empty) {
                super.updateItem(k, empty);
                setText(null);
                setGraphic(empty || k == null ? null : SigView.icon(iconId(k)));
            }
        });
        kind.setPrefWidth(30);
        kind.setMaxWidth(34);
        kind.setSortable(false);
        table.getColumns().add(kind);
        table.getColumns().add(column("Type", k -> k.kind().label(), 90));
        table.getColumns().add(column("Owner", GpgKey::owner, 300));
        table.getColumns().add(column("Key id", GpgKey::keyId, 150));
        table.getColumns().add(column("Algorithm", GpgKey::algorithm, 90));
        table.getColumns().add(column("State", k -> GpgReport.state(k, ZoneId.systemDefault()), 140));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_LAST_COLUMN);
        table.getSelectionModel().setSelectionMode(SelectionMode.SINGLE);
        table.setEmptyText("No keys yet.");
        table.setFixedCellSize(28);   // as the Certificate Inspector's, so a small window shows a useful number
        table.setRowFactory(t -> {
            TableRow<GpgKey> row = new TableRow<>();
            row.setOnMouseClicked(e -> {
                if (e.getButton() == MouseButton.PRIMARY && e.getClickCount() == 2 && !row.isEmpty()) {
                    openSelected();
                }
            });
            return row;
        });
        table.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER) {
                openSelected();
                e.consume();
            }
        });
        table.getSelectionModel().selectedItemProperty().addListener((o, was, now) -> updateButtons());
        refresh.setTooltip(new Tooltip("List the keyring's keys again"));
        open.setTooltip(new Tooltip("See the key's details, and a public key as text (or double-click it)"));
        refresh.setMinWidth(Region.USE_PREF_SIZE);
        open.setMinWidth(Region.USE_PREF_SIZE);
        status.setWrapText(true);

        HBox top = new HBox(8, refresh, open, status);
        top.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(status, Priority.ALWAYS);
        Label legend = new Label("A key is a public key, which anyone may have. A padlock is a private key, which "
                + "never leaves your keyring.");
        legend.setWrapText(true);
        legend.setDisable(true);
        VBox.setVgrow(table, Priority.ALWAYS);
        getChildren().addAll(top, table, legend);

        refresh.setOnAction(e -> refresh());
        open.setOnAction(e -> openSelected());
        updateButtons();
    }

    private static <V> TableColumn<GpgKey, V> column(String title, java.util.function.Function<GpgKey, V> value,
            double width) {
        TableColumn<GpgKey, V> column = DTableView.column(title, value);
        column.setPrefWidth(width);
        return column;
    }

    void applyIcons() {
        refresh.setGraphic(SigView.icon("refresh"));
        open.setGraphic(SigView.icon("search"));
        table.refresh();
    }

    void gpgFound(Optional<Gpg> found) {
        gpg = found;
        gpgKnown = true;
        if (found.isEmpty()) {
            say(Tone.WARNING, "gpg isn't installed here, so there's no keyring to list.");
        } else if (shown) {
            refresh();
        }
        updateButtons();
    }

    /** Lists the keys the first time the tab is shown, once gpg is found. */
    void firstShown() {
        if (!shown) {
            shown = true;
            if (gpgKnown) {
                refresh();
            } else {
                say(Tone.NEUTRAL, "Looking for gpg…");
            }
        }
    }

    /** Lists the keyring's keys in the background. */
    void refresh() {
        shown = true;
        if (running != null || gpg.isEmpty()) {
            return;
        }
        say(Tone.NEUTRAL, "Listing the keys on your keyring…");
        runner = view.setup.runner();
        GpgRunner r = runner;
        Gpg g = gpg.get();
        GpgListener listener = view.auditing(GpgListener.NONE);
        Task<GpgKeyring.Listing> task = new Task<>() {
            @Override
            protected GpgKeyring.Listing call() {
                return GpgKeyring.list(g, r, view.setup.keyringHome(), listener);
            }
        };
        task.setOnSucceeded(e -> {
            running = null;
            GpgKeyring.Listing listing = task.getValue();
            table.getSourceItems().setAll(listing.keys());
            say(listing.problem().isEmpty() ? Tone.NEUTRAL : Tone.WARNING, GpgReport.keysStatus(listing));
            updateButtons();
        });
        task.setOnFailed(e -> {
            running = null;
            say(Tone.BAD, "Couldn't list the keys: " + task.getException());
            updateButtons();
        });
        running = task;
        updateButtons();
        SigView.background(task, "dframework-sig-keys");
    }

    private void say(Tone tone, String text) {
        status.setStyle(SigView.style(tone));
        status.setText(text);
    }

    String statusText() {
        return status.getText();
    }

    /** Opens the selected key. */
    void openSelected() {
        GpgKey k = table.getSelectionModel().getSelectedItem();
        if (k != null && gpg.isPresent()) {
            KeyWindow.open(view, gpg.get(), k, ZoneId.systemDefault());
        }
    }

    List<GpgKey> keys() {
        return List.copyOf(table.getSourceItems());
    }

    void select(int row) {
        table.getSelectionModel().select(row);
    }

    /** The icon shown for a key: a key for a public key, a padlock for a private one. */
    static String iconId(GpgKey k) {
        return k.kind() == GpgKey.Kind.PUBLIC ? PUBLIC_ICON : PRIVATE_ICON;
    }

    void stop() {
        if (runner != null) {
            runner.cancel();
        }
    }

    boolean isBusy() {
        return running != null;
    }

    private void updateButtons() {
        refresh.setDisable(running != null || gpg.isEmpty());
        open.setDisable(table.getSelectionModel().getSelectedItem() == null);
    }
}
