package com.dframework.fx.plugin;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.prefs.Preferences;

import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.VPos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import com.dframework.core.plugin.InstalledPlugins;
import com.dframework.core.plugin.PluginInfo;
import com.dframework.core.plugin.PluginManagerText;
import com.dframework.core.plugin.PluginSetting;
import com.dframework.fx.FxIcons;
import com.dframework.fx.button.DToggleSwitch;
import com.dframework.fx.field.DTextField;
import com.dframework.fx.notify.DToast;
import com.dframework.fx.table.DTablePane;
import com.dframework.fx.table.DTableView;

/**
 * The Plugin Manager: the JavaFX twin of Swing's {@code DPluginManager}. Every installed plugin, with its version, where
 * it came from and how it's getting on, a switch to turn it on or off, and its settings. Everything it shows and does is
 * the {@link InstalledPlugins} of its host.
 *
 * <pre>{@code
 * FxPluginHost host = new FxPluginHost();
 * host.addInstalled(bar, this::show);
 * FxPluginManager manager = new FxPluginManager(host);
 * }</pre>
 *
 * <p>It looks at the plugins again each time its {@code visible} property turns true, which is how most applications
 * switch screens. Otherwise, call {@link #refresh}.
 */
public final class FxPluginManager extends BorderPane {

    private final InstalledPlugins<FxPlugin, FxPluginPane> plugins;

    private final DTableView<PluginInfo> table = new DTableView<>();
    private final Label summary = wrapped("");
    private final Label title = new Label();
    private final Label about = wrapped("");
    private final DToggleSwitch on = new DToggleSwitch("On");
    private final Button open = new Button("Open");
    private final Label effect = wrapped("");
    private final GridPane form = new GridPane();
    private final VBox details;
    private final ScrollPane scroller = new ScrollPane();
    /** The controls of the form now showing, by the setting's name. */
    private final Map<String, Node> fields = new HashMap<>();
    private String showing;
    private boolean refreshing;

    /** @throws IllegalStateException if {@code host} hasn't had {@link FxPluginHost#addInstalled} called */
    public FxPluginManager(FxPluginHost host) {
        this.plugins = host.getInstalled().orElseThrow(() -> new IllegalStateException("Call addInstalled on the host first"));
        setPadding(new Insets(10));

        table.setEmptyText(PluginManagerText.EMPTY);
        TableColumn<PluginInfo, String> name = DTableView.column("Plugin", PluginInfo::name);
        name.setPrefWidth(180);
        name.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(String text, boolean empty) {
                super.updateItem(text, empty);
                PluginInfo plugin = empty || getTableRow() == null ? null : getTableRow().getItem();
                setText(empty ? null : text);
                setGraphic(plugin == null ? null : FxIcons.view(icon(plugin, 16), 16));
                setGraphicTextGap(8);
            }
        });
        TableColumn<PluginInfo, String> version = DTableView.column("Version", PluginInfo::version);
        version.setPrefWidth(75);
        TableColumn<PluginInfo, String> now = DTableView.column("Now", plugin -> plugin.state().label());
        now.setPrefWidth(105);
        table.getColumns().setAll(List.of(name, version, now));
        table.getSelectionModel().selectedItemProperty().addListener((o, was, is) -> {
            if (!refreshing) {
                showDetails();
            }
        });

        title.setStyle("-fx-font-weight: bold; -fx-font-size: 1.2em;");
        title.setGraphicTextGap(8);
        on.setOnAction(e -> turn(on.isSelected()));
        open.setOnAction(e -> selected().ifPresent(plugin -> host.open(plugin.id(), Map.of())));
        open.setTooltip(new Tooltip("Go to this plugin"));
        HBox buttons = new HBox(16, on, open);
        buttons.setAlignment(Pos.CENTER_LEFT);
        form.setHgap(12);
        form.setVgap(4);
        details = new VBox(10, title, about, buttons, effect, form);
        details.setPadding(new Insets(4, 8, 8, 12));
        scroller.setContent(details);
        scroller.setFitToWidth(true);
        scroller.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        SplitPane split = new SplitPane(new DTablePane<>(table, PluginManagerText.FILTER), scroller);
        split.setDividerPositions(0.45);
        setMargin(summary, new Insets(0, 0, 8, 0));
        setTop(summary);
        setCenter(split);

        FxIcons.onChange(this::applyIcons);
        // A plugin may have started, or had its settings changed, while something else was on screen.
        visibleProperty().addListener((o, was, is) -> {
            if (is) {
                refresh();
            }
        });
        refresh();
    }

    /** Looks at the plugins again. Called whenever this becomes visible. */
    public void refresh() {
        String id = selected().map(PluginInfo::id).orElse(showing);
        List<PluginInfo> now = plugins.list();
        refreshing = true;
        try {
            table.setSourceItems(FXCollections.observableArrayList(now));
            if (id == null) {
                table.getSelectionModel().selectFirst();
            } else {
                table.getItems().stream().filter(plugin -> plugin.id().equals(id)).findFirst()
                        .ifPresent(table.getSelectionModel()::select);
            }
        } finally {
            refreshing = false;
        }
        summary.setText(PluginManagerText.summary(now, plugins.skipped()));
        showDetails();
    }

    private Optional<PluginInfo> selected() {
        return Optional.ofNullable(table.getSelectionModel().getSelectedItem());
    }

    private void turn(boolean nowOn) {
        selected().ifPresent(plugin -> {
            if (!plugins.setOn(plugin.id(), nowOn)) {
                DToast.warning(this, PluginManagerText.GONE);
            }
            refresh();
        });
    }

    private void showDetails() {
        Optional<PluginInfo> selected = selected();
        details.setVisible(selected.isPresent());
        selected.ifPresent(plugin -> {
            title.setText(plugin.name());
            about.setText(PluginManagerText.about(plugin));
            on.setSelected(plugin.isOn());
            open.setDisable(!plugin.isOn());
            effect.setText(plugin.isOn() ? PluginManagerText.TURN_OFF : PluginManagerText.OFF);
            showSettings(plugin);
            if (!plugin.id().equals(showing)) {
                scroller.setVvalue(0);   // start at its name
            }
            showing = plugin.id();
        });
        applyIcons();
    }

    private void showSettings(PluginInfo plugin) {
        form.getChildren().clear();
        fields.clear();
        Label heading = new Label("Settings");
        heading.setStyle("-fx-font-weight: bold;");
        form.add(heading, 0, 0, 2, 1);
        if (plugin.changeable().isEmpty()) {
            form.add(wrapped(PluginManagerText.NO_SETTINGS), 0, 1, 2, 1);
        }
        Preferences saved = plugins.settings(plugin.id());
        int row = 1;
        for (PluginSetting setting : plugin.changeable()) {
            Region field = field(plugin.id(), setting, setting.read(saved));
            fields.put(setting.name(), field);
            Label label = new Label(setting.label());
            label.setMinWidth(Region.USE_PREF_SIZE);
            label.setLabelFor(field);
            GridPane.setValignment(label, VPos.CENTER);
            GridPane.setHgrow(field, Priority.ALWAYS);
            GridPane.setMargin(field, new Insets(6, 0, 0, 0));
            form.addRow(row++, label, field);
            form.add(wrapped(setting.plain()), 1, row++);
        }
    }

    /** A control for {@code setting} that saves each change that's allowed as it's made. */
    private Region field(String id, PluginSetting setting, String value) {
        if (setting.kind() instanceof PluginSetting.Choice choice) {
            List<String> words = List.copyOf(choice.options().keySet());
            ComboBox<String> box = new ComboBox<>(FXCollections.observableArrayList(choice.options().values()));
            box.getSelectionModel().select(words.indexOf(value));
            box.getSelectionModel().selectedIndexProperty().addListener((o, was, now) ->
                    plugins.change(id, setting, words.get(now.intValue())));
            return box;
        }
        DTextField field = new DTextField(value);
        field.setMaxWidth(setting.kind() instanceof PluginSetting.Whole ? 90 : 280);
        field.setValidator(setting::typedProblem);
        field.textProperty().addListener((o, was, now) -> plugins.change(id, setting, now));
        return field;
    }

    private void applyIcons() {
        table.refresh();
        open.setGraphic(FxIcons.view(FxIcons.small("open", 16), 16));
        title.setGraphic(FxIcons.view(selected().flatMap(plugin -> icon(plugin, 24)), 24));
    }

    private static Optional<Image> icon(PluginInfo plugin, int size) {
        return Optional.ofNullable(plugin.iconId()).flatMap(id -> FxIcons.small(id, size)).or(() -> FxIcons.small("plugins", size));
    }

    private static Label wrapped(String words) {
        Label label = new Label(words);
        label.setWrapText(true);
        label.setMinHeight(Region.USE_PREF_SIZE);
        return label;
    }

    /** For tests. */
    DTableView<PluginInfo> table() {
        return table;
    }

    /** For tests. */
    DToggleSwitch onSwitch() {
        return on;
    }

    /** For tests. */
    Node field(String setting) {
        return fields.get(setting);
    }

    /** For tests. */
    String words() {
        return summary.getText() + "\n" + title.getText() + "\n" + about.getText();
    }
}
