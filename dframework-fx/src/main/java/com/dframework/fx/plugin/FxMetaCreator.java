package com.dframework.fx.plugin;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Supplier;

import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.SplitPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.Tooltip;
import javafx.scene.control.TreeCell;
import javafx.scene.control.TreeItem;
import javafx.scene.control.TreeView;
import javafx.scene.image.Image;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

import com.dframework.core.applet.AppletCheck;
import com.dframework.core.applet.AppletDraft;
import com.dframework.core.applet.AppletException;
import com.dframework.core.applet.AppletReader;
import com.dframework.core.applet.AppletWriter;
import com.dframework.core.applet.MetaCreatorText;
import com.dframework.core.applet.TestRun;
import com.dframework.core.export.AppDeckExporter;
import com.dframework.core.export.ExportText;
import com.dframework.core.export.WebBuild;
import com.dframework.core.icon.IconColour;
import com.dframework.core.icon.IconSet;
import com.dframework.core.json.Json;
import com.dframework.core.plugin.InstalledPlugins;
import com.dframework.core.plugin.PluginInfo;
import com.dframework.core.plugin.PluginSetting;
import com.dframework.fx.FxIcons;
import com.dframework.fx.button.DToggleSwitch;
import com.dframework.fx.field.DTextField;
import com.dframework.fx.notify.DToast;
import com.dframework.fx.theme.FxTheme;

/**
 * The Meta Creator for JavaFX: builds an applet file, such as {@code applets/disk-doctor.json}, without writing JSON
 * by hand. It's the Swing {@code DMetaCreator} in JavaFX: the same layout, words and behaviour, and the same work done
 * by {@link AppletDraft}, {@link AppletCheck} and {@link AppletWriter} in core.
 *
 * <pre>{@code
 * FxPluginHost host = new FxPluginHost();
 * host.addInstalled(bar, this::show);
 * FxMetaCreator creator = new FxMetaCreator(host);
 * creator.allowTestRun(MyApp.class);   // optional: a Test run button that starts MyApp --applet file
 * creator.allowExport(() -> web);       // optional: Export App Deck…, with where DFramework Web's build is
 * }</pre>
 */
public final class FxMetaCreator extends BorderPane {

    private final InstalledPlugins<FxPlugin, FxPluginPane> plugins;
    private AppletDraft draft = AppletDraft.create("My applet");
    /** Where it was opened from or last saved to, or {@code null} if it hasn't been yet. */
    private Path file;
    private boolean changed;
    /** What's being changed on the right: a group, an item, or {@code null}. */
    private AppletDraft.Part selected;
    /** The part the form on the right was last built for, to know when to scroll to it. */
    private AppletDraft.Part shown;
    private List<AppletCheck.Problem> problems = List.of();
    /** The demo to start for a test run, or {@code null} for no Test run button. */
    private Class<?> testRunMain;
    /** Where DFramework Web's build is, for a web export; {@code null} until {@link #allowExport} is called. */
    private Supplier<WebBuild> exportWeb;
    /** True while the screen is being filled in, so its fields don't count as changes. */
    private boolean filling;

    private final Label status = wrapped("");
    private final TreeView<AppletDraft.Part> tree = new TreeView<>(new TreeItem<>());
    private final ComboBox<String> toAdd = new ComboBox<>();
    private final Button addGroup = new Button("Add group");
    private final Button add = new Button("Add");
    private final Button again = new Button("Add again");
    private final Button remove = new Button("Remove");
    private final Button up = new Button("Up");
    private final Button down = new Button("Down");
    private final Button newApplet = new Button("New");
    private final Button open = new Button("Open…");
    private final Button save = new Button("Save");
    private final Button saveAs = new Button("Save as…");
    private final Button check = new Button("Check");
    private final Button export = new Button(ExportText.BUTTON);
    private final TabPane tabs = new TabPane();
    private final Tab detailsTab = new Tab("Details");
    private final Tab problemsTab = new Tab("Problems");
    private final Tab fileTab = new Tab("File");
    private final Tab runTab = new Tab("Run it");
    private final GridPane appletForm = form();
    private final GridPane partForm = form();
    private final VBox details = new VBox(20, appletForm, partForm);
    private final ScrollPane detailsScroller = new ScrollPane(details);
    private final Label summary = wrapped("");
    private final ListView<AppletCheck.Problem> problemList = new ListView<>();
    private final TextArea preview = new TextArea();
    private final Label commands = wrapped("");
    private final Button copy = new Button("Copy");
    private final Button testRun = new Button("Test run");

    /** @throws IllegalStateException if {@code host} hasn't had {@link FxPluginHost#addInstalled} called */
    public FxMetaCreator(FxPluginHost host) {
        this.plugins = host.getInstalled().orElseThrow(() -> new IllegalStateException("Call addInstalled on the host first"));
        setPadding(new Insets(10));

        newApplet.setOnAction(e -> startNew());
        open.setOnAction(e -> chooseAndOpen());
        save.setOnAction(e -> save());
        saveAs.setOnAction(e -> saveAs());
        check.setOnAction(e -> {
            check();
            tabs.getSelectionModel().select(problemsTab);
        });
        export.setVisible(false);
        export.setManaged(false);
        export.setTooltip(new Tooltip(ExportText.BUTTON_TIP));
        export.setOnAction(e -> startExport());
        HBox toolbar = new HBox(6, newApplet, open, save, saveAs, check, export);
        VBox top = new VBox(6, wrapped(MetaCreatorText.INTRO), toolbar, status);
        top.setPadding(new Insets(0, 0, 8, 0));
        setTop(top);

        SplitPane split = new SplitPane(barPanel(), tabs());
        split.setDividerPositions(0.34);
        setCenter(split);

        FxIcons.onChange(this::applyIcons);
        show(draft, null);
    }

    /**
     * Adds a <em>Test run</em> button that starts a saved applet as a program of its own, with {@code main}: a demo's
     * main class, which must run an applet when given {@code --applet} and a file. See {@link TestRun}.
     */
    public void allowTestRun(Class<?> main) {
        this.testRunMain = main;
        testRun.setVisible(true);
        testRun.setManaged(true);
        showCommands();
    }

    /**
     * Adds an <em>Export App Deck…</em> button, which makes the App Deck into a zip that runs on its own: see
     * {@link AppDeckExporter}. The desktop kinds use this program's own jars, so it suits a demo, which has every
     * Cartridge.
     *
     * @param web where DFramework Web's build is, asked each time a web export is chosen
     */
    public void allowExport(Supplier<WebBuild> web) {
        this.exportWeb = web;
        export.setVisible(true);
        export.setManaged(true);
    }

    private void startExport() {
        if (exportWeb == null || getScene() == null) {
            return;
        }
        if (AppletCheck.hasErrors(check())) {
            tabs.getSelectionModel().select(problemsTab);
            toast(DToast::warning, ExportText.NOT_EXPORTED);
            return;
        }
        Path folder = file == null ? MetaCreatorText.startingFolder() : file.toAbsolutePath().getParent();
        new FxExportDialog(getScene().getWindow(), draft, changed, plugins.plugins(), exportWeb, folder, problem -> {
            check();
            tabs.getSelectionModel().select(problemsTab);
            toast(DToast::warning, problem.getMessage());
        }).show();
    }

    // ---- The bar, on the left

    private Node barPanel() {
        tree.setShowRoot(false);
        tree.setCellFactory(view -> new PartCell());
        tree.getSelectionModel().selectedItemProperty().addListener((o, was, now) -> {
            if (!filling) {
                selected = now == null ? null : now.getValue();
                showPart();
            }
        });
        addGroup.setOnAction(e -> edited(draft.addGroup(newGroupTitle())));
        add.setOnAction(e -> addPlugin());
        again.setOnAction(e -> {
            if (selected instanceof AppletDraft.Item item) {
                edited(draft.addAgain(item, MetaCreatorText.againTitle(draft, item, plugins.list())));
            }
        });
        again.setTooltip(new Tooltip("The same plugin again, with its own settings"));
        remove.setOnAction(e -> removeSelected());
        up.setOnAction(e -> move(-1));
        down.setOnAction(e -> move(1));

        toAdd.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(toAdd, Priority.ALWAYS);
        HBox adding = new HBox(6, toAdd, add);
        FlowPane buttons = new FlowPane(4, 4, addGroup, again, up, down, remove);
        Label heading = new Label("The Outlook bar");
        heading.setStyle("-fx-font-weight: bold;");
        VBox.setVgrow(tree, Priority.ALWAYS);
        VBox panel = new VBox(6, heading, tree, adding, buttons);
        panel.setPadding(new Insets(0, 8, 0, 0));
        return panel;
    }

    /** Puts the plugin chosen below the bar at the end of the chosen group, or of the last group. */
    private void addPlugin() {
        List<PluginInfo> installed = plugins.list();
        int chosen = toAdd.getSelectionModel().getSelectedIndex();
        if (chosen < 0 || chosen >= installed.size()) {
            return;
        }
        AppletDraft.Group group = switch (selected) {
            case AppletDraft.Group g -> g;
            case AppletDraft.Item item -> draft.groupOf(item);
            case null -> draft.groups().isEmpty() ? draft.addGroup("Plugins") : draft.groups().get(draft.groups().size() - 1);
        };
        edited(group.add(installed.get(chosen).id()));
    }

    private void removeSelected() {
        switch (selected) {
            case AppletDraft.Group group -> {
                if (!group.items().isEmpty() && !confirm("Remove the group \"" + group.title() + "\" and everything in it?")) {
                    return;
                }
                draft.remove(group);
            }
            case AppletDraft.Item item -> draft.remove(item);
            case null -> {
                return;
            }
        }
        edited(null);
    }

    private void move(int by) {
        switch (selected) {
            case AppletDraft.Group group -> draft.move(group, by);
            case AppletDraft.Item item -> draft.move(item, by);
            case null -> {
                return;
            }
        }
        edited(selected);
    }

    private String newGroupTitle() {
        List<String> taken = draft.groups().stream().map(AppletDraft.Group::title).toList();
        String title = "Group " + (draft.groups().size() + 1);
        for (int n = draft.groups().size() + 2; taken.contains(title); n++) {
            title = "Group " + n;
        }
        return title;
    }

    /** Builds the tree again after the bar changed shape, choosing {@code part}. */
    private void showBar(AppletDraft.Part part) {
        filling = true;
        try {
            TreeItem<AppletDraft.Part> root = new TreeItem<>();
            TreeItem<AppletDraft.Part> chosen = null;
            for (AppletDraft.Group group : draft.groups()) {
                TreeItem<AppletDraft.Part> node = new TreeItem<>(group);
                node.setExpanded(true);
                chosen = group == part ? node : chosen;
                for (AppletDraft.Item item : group.items()) {
                    TreeItem<AppletDraft.Part> leaf = new TreeItem<>(item);
                    chosen = item == part ? leaf : chosen;
                    node.getChildren().add(leaf);
                }
                root.getChildren().add(node);
            }
            tree.setRoot(root);
            if (chosen != null) {
                tree.getSelectionModel().select(chosen);
                tree.scrollTo(Math.max(0, tree.getRow(chosen) - 2));
            }
            selected = chosen == null ? null : part;
        } finally {
            filling = false;
        }
        showPart();
    }

    private void fillPluginChoices() {
        toAdd.setItems(FXCollections.observableArrayList(plugins.list().stream().map(MetaCreatorText::choice).toList()));
        toAdd.getSelectionModel().selectFirst();
    }

    // ---- The tabs, on the right

    private TabPane tabs() {
        details.setPadding(new Insets(4, 8, 8, 8));
        detailsScroller.setFitToWidth(true);
        detailsScroller.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        detailsTab.setContent(detailsScroller);

        problemList.setCellFactory(view -> new ProblemCell());
        problemList.setOnMouseClicked(e -> {
            if (e.getClickCount() == 2) {
                goTo(problemList.getSelectionModel().getSelectedItem());
            }
        });
        VBox.setVgrow(problemList, Priority.ALWAYS);
        VBox problemsPanel = new VBox(8, summary, problemList, wrapped("Double-click a problem to go to the part it's about."));
        problemsPanel.setPadding(new Insets(8));
        problemsTab.setContent(problemsPanel);

        preview.setEditable(false);
        preview.setStyle("-fx-font-family: monospace;");
        fileTab.setContent(preview);

        copy.setOnAction(e -> {
            if (file != null) {
                ClipboardContent words = new ClipboardContent();
                words.putString(MetaCreatorText.commands(file));
                Clipboard.getSystemClipboard().setContent(words);
                toast(DToast::info, MetaCreatorText.COPIED);
            }
        });
        testRun.setVisible(false);
        testRun.setManaged(false);
        testRun.setTooltip(new Tooltip("Starts the saved file in a window of its own"));
        testRun.setOnAction(e -> startTestRun());
        commands.setStyle("-fx-font-family: monospace;");
        VBox run = new VBox(10, commands, new HBox(8, copy, testRun));
        run.setPadding(new Insets(8));
        runTab.setContent(run);

        tabs.getTabs().setAll(List.of(detailsTab, problemsTab, fileTab, runTab));
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        tabs.getSelectionModel().selectedItemProperty().addListener((o, was, now) -> {
            if (now == problemsTab) {
                check();
            }
        });
        return tabs;
    }

    /** The applet's own settings: name, id, themes, breadcrumbs and icons. */
    private void showAppletForm() {
        appletForm.getChildren().clear();
        int row = 0;
        appletForm.add(heading("The applet"), 0, row++, 3, 1);

        DTextField name = text(draft.name(), 260, draft::setName);
        name.setValidator(text -> text.isBlank() ? Optional.of("It needs a name.") : Optional.empty());
        row = field(appletForm, row, "Name", name, null);
        row = field(appletForm, row, "Id", text(draft.id(), 260, draft::setId), MetaCreatorText.ID_HINT);
        row = field(appletForm, row, "Swing theme", text(draft.swingTheme(), 260, draft::setSwingTheme),
                MetaCreatorText.OTHER_THEME_HINT);
        List<String> themes = new ArrayList<>(List.of(MetaCreatorText.USUAL));
        Arrays.stream(FxTheme.values()).map(FxTheme::displayName).forEach(themes::add);
        row = field(appletForm, row, "JavaFX theme", choice(themes, draft.fxTheme(), draft::setFxTheme), null);

        DToggleSwitch breadcrumbs = new DToggleSwitch("Show the trail above each screen", draft.breadcrumbs());
        breadcrumbs.setOnAction(e -> {
            draft.setBreadcrumbs(breadcrumbs.isSelected());
            edited();
        });
        row = field(appletForm, row, "Breadcrumbs", breadcrumbs, null);

        List<String> sets = new ArrayList<>(List.of(MetaCreatorText.USUAL));
        sets.addAll(MetaCreatorText.ICON_SETS);
        String set = draft.iconSet().map(each -> each.name().toLowerCase(Locale.ROOT)).orElse("");
        field(appletForm, row, "Icons", choice(sets, set, word -> draft.setIconSet(word.isEmpty() ? null
                : IconSet.valueOf(word.toUpperCase(Locale.ROOT)))), null);
    }

    /** The chosen group or item, and the item's settings. */
    private void showPart() {
        partForm.getChildren().clear();
        switch (selected) {
            case AppletDraft.Group group -> {
                partForm.add(heading("Group"), 0, 0, 3, 1);
                field(partForm, 1, "Title", text(group.title(), 260, title -> {
                    group.setTitle(title);
                    tree.refresh();
                }), null);
            }
            case AppletDraft.Item item -> itemForm(item);
            case null -> partForm.add(wrapped(MetaCreatorText.NOTHING_SELECTED), 0, 0, 3, 1);
        }
        again.setDisable(!(selected instanceof AppletDraft.Item));
        remove.setDisable(selected == null);
        up.setDisable(selected == null);
        down.setDisable(selected == null);
        if (selected != shown) {
            // Something else was chosen: show its form from the top, below the applet's own settings.
            shown = selected;
            Platform.runLater(() -> {   // once the new form has been laid out, so its place is known
                double room = details.getHeight() - detailsScroller.getViewportBounds().getHeight();
                double top = partForm.getBoundsInParent().getMinY() - 4;
                detailsScroller.setVvalue(selected == null || room <= 0 ? 0 : Math.min(1, top / room));
            });
        }
    }

    private void itemForm(AppletDraft.Item item) {
        int row = 0;
        partForm.add(heading("Plugin on the bar"), 0, row++, 3, 1);
        List<PluginInfo> installed = plugins.list();
        Optional<PluginInfo> plugin = installed.stream().filter(each -> each.id().equals(item.plugin())).findFirst();

        List<String> names = new ArrayList<>(installed.stream().map(MetaCreatorText::choice).toList());
        if (plugin.isEmpty()) {
            names.add(item.plugin() + " (not installed)");
        }
        ComboBox<String> which = new ComboBox<>(FXCollections.observableArrayList(names));
        which.getSelectionModel().select(plugin.map(installed::indexOf).orElse(installed.size()));
        which.getSelectionModel().selectedIndexProperty().addListener((o, was, now) -> {
            if (now.intValue() >= 0 && now.intValue() < installed.size()) {
                item.setPlugin(installed.get(now.intValue()).id());
                edited(item);   // its settings are another plugin's now
            }
        });
        row = field(partForm, row, "Plugin", which, null);

        DTextField with = text(item.with(), 260, name -> {
            item.setWith(name);
            tree.refresh();
        });
        row = field(partForm, row, "On the bar", text(item.title(), 260, title -> {
            String before = item.with();
            draft.retitle(item, title);
            if (!item.with().equals(before)) {
                with.setText(item.with());
            }
            tree.refresh();
        }), MetaCreatorText.TITLE_HINT);

        ComboBox<String> colour = new ComboBox<>(FXCollections.observableArrayList(
                Arrays.stream(IconColour.values()).map(IconColour::displayName).toList()));
        colour.getSelectionModel().select(item.colour().ordinal());
        colour.getSelectionModel().selectedIndexProperty().addListener((o, was, now) -> {
            item.setColour(IconColour.values()[now.intValue()]);
            tree.refresh();
            edited();
        });
        row = field(partForm, row, "Icon colour", colour, null);
        row = field(partForm, row, "Settings name", with, MetaCreatorText.WITH_HINT);

        List<AppletDraft.Group> groups = draft.groups();
        ComboBox<String> group = new ComboBox<>(FXCollections.observableArrayList(
                groups.stream().map(AppletDraft.Group::title).toList()));
        group.getSelectionModel().select(groups.indexOf(draft.groupOf(item)));
        group.getSelectionModel().selectedIndexProperty().addListener((o, was, now) -> {
            AppletDraft.Group to = groups.get(now.intValue());
            if (to != draft.groupOf(item)) {
                draft.moveTo(item, to);
                edited(item);
            }
        });
        row = field(partForm, row, "In the group", group, null);

        partForm.add(heading("Its settings"), 0, row++, 3, 1);
        if (plugin.isEmpty()) {
            partForm.add(wrapped(MetaCreatorText.NOT_INSTALLED), 0, row++, 3, 1);
        } else if (plugin.get().settings().isEmpty()) {
            partForm.add(wrapped(MetaCreatorText.NO_SETTINGS), 0, row++, 3, 1);
        } else {
            partForm.add(wrapped(MetaCreatorText.NOT_SET + " " + MetaCreatorText.FIXED_HINT), 0, row++, 3, 1);
            for (PluginSetting setting : plugin.get().settings()) {
                row = setting(item, setting, row);
            }
        }
        List<String> others = item.values().keySet().stream()
                .filter(name -> plugin.map(p -> p.settings().stream().noneMatch(s -> s.name().equals(name))).orElse(true)).toList();
        for (String other : others) {
            partForm.add(wrapped("Also in the file: " + other + " = " + MetaCreatorText.typed(item.values().get(other))),
                    0, row++, 3, 1);
        }
    }

    /** A row for one of the plugin's settings: its value, whether it's fixed, and what it is. */
    private int setting(AppletDraft.Item item, PluginSetting setting, int row) {
        CheckBox fixed = new CheckBox("Fixed");
        fixed.setId(setting.name() + " fixed");
        fixed.setSelected(item.fixed().contains(setting.name()));
        fixed.setDisable(!item.values().containsKey(setting.name()));
        fixed.setOnAction(e -> {
            item.setFixed(setting.name(), fixed.isSelected());
            edited();
        });
        Consumer<Object> set = value -> {
            item.set(setting.name(), value);
            fixed.setDisable(value == null);
            fixed.setSelected(item.fixed().contains(setting.name()));
        };
        Region field;
        if (setting.kind() instanceof PluginSetting.Choice choice) {
            List<String> words = new ArrayList<>(List.of(""));
            words.addAll(choice.options().keySet());
            List<String> labels = new ArrayList<>(List.of(MetaCreatorText.USUAL));
            labels.addAll(choice.options().values());
            ComboBox<String> box = new ComboBox<>(FXCollections.observableArrayList(labels));
            box.getSelectionModel().select(Math.max(0, words.indexOf(item.values().get(setting.name()))));
            box.getSelectionModel().selectedIndexProperty().addListener((o, was, now) -> {
                set.accept(now.intValue() <= 0 ? null : words.get(now.intValue()));
                edited();
            });
            field = box;
        } else {
            DTextField text = text(MetaCreatorText.typed(item.values().get(setting.name())),
                    setting.kind() instanceof PluginSetting.Whole ? 90 : 280,
                    typed -> set.accept(MetaCreatorText.value(setting, typed)));
            text.setValidator(typed -> typed.isBlank() ? Optional.empty() : setting.typedProblem(typed.strip()));
            field = text;
        }
        field.setId(setting.name());
        Label label = new Label(setting.label());
        label.setLabelFor(field);
        label.setMinWidth(Region.USE_PREF_SIZE);
        partForm.add(label, 0, row);
        partForm.add(field, 1, row);
        partForm.add(fixed, 2, row++);
        partForm.add(wrapped(MetaCreatorText.about(setting)), 1, row++, 2, 1);
        return row;
    }

    // ---- Opening, checking and saving

    /** Shows {@code applet}, which came from {@code from} ({@code null} if it's new). */
    private void show(AppletDraft applet, Path from) {
        draft = applet;
        file = from;
        changed = false;
        problems = List.of();
        shown = null;
        fillPluginChoices();
        filling = true;
        try {
            showAppletForm();
        } finally {
            filling = false;
        }
        showBar(draft.groups().isEmpty() ? null : draft.groups().get(0));
        detailsScroller.setVvalue(0);
        showProblems();
        refresh();
        tabs.getSelectionModel().select(detailsTab);
    }

    private void startNew() {
        if (leaveChanges()) {
            show(AppletDraft.create("My applet"), null);
        }
    }

    private void chooseAndOpen() {
        if (!leaveChanges()) {
            return;
        }
        File chosen = chooser().showOpenDialog(getScene() == null ? null : getScene().getWindow());
        if (chosen != null) {
            open(chosen.toPath());
        }
    }

    /**
     * Opens an applet file to change.
     *
     * @return whether it could be read; if not, someone has been told why
     */
    boolean open(Path from) {
        try {
            show(AppletDraft.of(AppletReader.read(from)), from);
            if (Json.hasComments(Files.readString(from, StandardCharsets.UTF_8))) {
                toast(DToast::warning, MetaCreatorText.COMMENTS);
            }
            return true;
        } catch (AppletException | IOException e) {
            Alert box = new Alert(Alert.AlertType.ERROR, e.getMessage());
            box.setHeaderText("This applet can't be opened");
            box.showAndWait();
            return false;
        }
    }

    /** Checks the applet, and shows what's wrong on the Problems tab. */
    List<AppletCheck.Problem> check() {
        problems = AppletCheck.check(draft, plugins.plugins());
        showProblems();
        return problems;
    }

    private void save() {
        if (file == null) {
            saveAs();
        } else {
            whereTo(file).ifPresent(this::saveTo);
        }
    }

    private void saveAs() {
        FileChooser chooser = chooser();
        String name = draft.id().isEmpty() ? draft.name() : draft.id();
        chooser.setInitialFileName((name.isBlank() ? "applet" : name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-")) + ".json");
        File picked = chooser.showSaveDialog(getScene() == null ? null : getScene().getWindow());
        if (picked == null) {
            return;
        }
        Path chosen = picked.toPath();
        if (!chosen.getFileName().toString().endsWith(".json")) {
            chosen = chosen.resolveSibling(chosen.getFileName() + ".json");
        }
        // JavaFX's own save dialog has already asked about saving over a file, except one it didn't name.
        whereTo(chosen).ifPresent(this::saveTo);
    }

    /** {@code chosen}, or a copy beside it if it has comments and someone would rather keep them, or empty to stop. */
    private Optional<Path> whereTo(Path chosen) {
        if (!hasComments(chosen)) {
            return Optional.of(chosen);
        }
        ButtonType copyIt = new ButtonType(MetaCreatorText.SAVE_COPY, ButtonBar.ButtonData.YES);
        ButtonType overIt = new ButtonType(MetaCreatorText.SAVE_OVER, ButtonBar.ButtonData.OTHER);
        Alert box = new Alert(Alert.AlertType.WARNING, MetaCreatorText.COMMENTS + "\n\nA copy would be called "
                + MetaCreatorText.copyBeside(chosen).getFileName() + ".", copyIt, overIt, ButtonType.CANCEL);
        box.setHeaderText(MetaCreatorText.TITLE);
        Optional<ButtonType> answer = box.showAndWait();
        if (answer.equals(Optional.of(copyIt))) {
            return Optional.of(MetaCreatorText.copyBeside(chosen));
        }
        return answer.equals(Optional.of(overIt)) ? Optional.of(chosen) : Optional.empty();
    }

    private static boolean hasComments(Path file) {
        try {
            return Files.isRegularFile(file) && Json.hasComments(Files.readString(file, StandardCharsets.UTF_8));
        } catch (IOException unreadable) {
            return false;
        }
    }

    /**
     * Checks the applet, and saves it to {@code to} if nothing is wrong. Asks nothing: the buttons ask first.
     *
     * @return whether it was saved
     */
    boolean saveTo(Path to) {
        if (AppletCheck.hasErrors(check())) {
            tabs.getSelectionModel().select(problemsTab);
            toast(DToast::warning, MetaCreatorText.NOT_SAVED);
            return false;
        }
        try {
            AppletWriter.save(draft, to);
        } catch (IOException e) {
            Alert box = new Alert(Alert.AlertType.ERROR, e.getMessage());
            box.setHeaderText("It couldn't be saved");
            box.showAndWait();
            return false;
        }
        file = to;
        changed = false;
        refresh();
        tabs.getSelectionModel().select(runTab);
        toast(DToast::success, "Saved to " + to.getFileName() + ".");
        return true;
    }

    /** Whether it's all right to leave what's on screen: nothing unsaved, or someone says so. */
    private boolean leaveChanges() {
        return !changed || confirm(MetaCreatorText.DISCARD);
    }

    private static boolean confirm(String question) {
        Alert box = new Alert(Alert.AlertType.CONFIRMATION, question, ButtonType.OK, ButtonType.CANCEL);
        box.setHeaderText(MetaCreatorText.TITLE);
        return box.showAndWait().equals(Optional.of(ButtonType.OK));
    }

    private FileChooser chooser() {
        FileChooser chooser = new FileChooser();
        chooser.setInitialDirectory((file == null ? MetaCreatorText.startingFolder() : file.getParent()).toFile());
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Applet files (.json)", "*.json"));
        return chooser;
    }

    private void startTestRun() {
        if (file == null || testRunMain == null) {
            return;
        }
        try {
            TestRun.start(file, testRunMain);
            toast(DToast::info, MetaCreatorText.TEST_RUN_STARTED);
        } catch (IOException e) {
            toast(DToast::error, "It couldn't be started: " + e.getMessage());
        }
    }

    // ---- Keeping the screen up to date

    /** Something changed the bar's shape: show it again, choosing {@code part}. */
    private void edited(AppletDraft.Part part) {
        showBar(part);
        edited();
    }

    /** Something changed: the file, the status and the problems are out of date. */
    private void edited() {
        if (filling) {
            return;
        }
        changed = true;
        refresh();
    }

    private void refresh() {
        preview.setText(AppletWriter.write(draft));
        status.setText(MetaCreatorText.status(Optional.ofNullable(file), changed));
        showCommands();
        applyIcons();
    }

    private void showCommands() {
        commands.setText(file == null ? MetaCreatorText.NOT_SAVED_YET : MetaCreatorText.commands(file)
                + (changed ? "\n\nThese run the file as it was last saved." : ""));
        copy.setDisable(file == null);
        testRun.setDisable(file == null);
    }

    private void showProblems() {
        problemList.setItems(FXCollections.observableArrayList(problems));
        summary.setText(MetaCreatorText.summary(problems));
        problemsTab.setText(problems.isEmpty() ? "Problems" : "Problems (" + problems.size() + ")");
    }

    private void goTo(AppletCheck.Problem problem) {
        if (problem != null) {
            showBar(problem.part().orElse(null));
            tabs.getSelectionModel().select(detailsTab);
        }
    }

    private void applyIcons() {
        newApplet.setGraphic(FxIcons.view(FxIcons.small("new", 16), 16));
        open.setGraphic(FxIcons.view(FxIcons.small("open", 16), 16));
        save.setGraphic(FxIcons.view(FxIcons.small("save", 16), 16));
        add.setGraphic(FxIcons.view(FxIcons.small("add", 16), 16));
        remove.setGraphic(FxIcons.view(FxIcons.small("remove", 16), 16));
        copy.setGraphic(FxIcons.view(FxIcons.small("copy", 16), 16));
        testRun.setGraphic(FxIcons.view(FxIcons.small("run", 16), 16));
        tree.refresh();
        problemList.refresh();
    }

    /** A toast, if this is in a window to show it in: it isn't while being tested. */
    private void toast(BiFunction<Node, String, DToast> kind, String message) {
        if (getScene() != null && getScene().getWindow() != null && getScene().getWindow().isShowing()) {
            kind.apply(this, message);
        }
    }

    // ---- Small pieces

    /** A text field that gives each change to {@code set}, and counts it as a change. */
    private DTextField text(String value, double width, Consumer<String> set) {
        DTextField field = new DTextField(value);
        field.setMaxWidth(width);
        field.setPrefWidth(width);
        field.textProperty().addListener((o, was, now) -> {
            set.accept(now);
            edited();
        });
        return field;
    }

    /** A list of {@code words}, the first meaning "none", that gives the chosen one (or {@code ""}) to {@code set}. */
    private ComboBox<String> choice(List<String> words, String now, Consumer<String> set) {
        List<String> all = new ArrayList<>(words);
        if (!now.isEmpty() && !all.contains(now)) {
            all.add(now);   // a name this toolkit doesn't know, kept as the file has it
        }
        ComboBox<String> box = new ComboBox<>(FXCollections.observableArrayList(all));
        box.getSelectionModel().select(now.isEmpty() ? 0 : all.indexOf(now));
        box.getSelectionModel().selectedIndexProperty().addListener((o, was, index) -> {
            set.accept(index.intValue() <= 0 ? "" : all.get(index.intValue()));
            edited();
        });
        return box;
    }

    private static GridPane form() {
        GridPane form = new GridPane();
        form.setHgap(12);
        form.setVgap(6);
        ColumnConstraints labels = new ColumnConstraints();
        labels.setMinWidth(Region.USE_PREF_SIZE);
        ColumnConstraints fields = new ColumnConstraints();
        fields.setHgrow(Priority.ALWAYS);
        form.getColumnConstraints().setAll(labels, fields, new ColumnConstraints());
        return form;
    }

    private static Label heading(String text) {
        Label heading = new Label(text);
        heading.setStyle("-fx-font-weight: bold; -fx-font-size: 1.1em;");
        return heading;
    }

    private static Label wrapped(String words) {
        Label label = new Label(words);
        label.setWrapText(true);
        label.setMinHeight(Region.USE_PREF_SIZE);
        return label;
    }

    /** A labelled control, with a line about it underneath if {@code hint} isn't {@code null}. */
    private static int field(GridPane form, int row, String label, Region control, String hint) {
        Label words = new Label(label);
        words.setLabelFor(control);
        words.setMinWidth(Region.USE_PREF_SIZE);
        control.setId(label);
        form.add(words, 0, row);
        form.add(control, 1, row++, 2, 1);
        if (hint != null) {
            form.add(wrapped(hint), 1, row++, 2, 1);
        }
        return row;
    }

    private Optional<Image> icon(AppletDraft.Item item) {
        Optional<PluginInfo> plugin = plugins.list().stream().filter(each -> each.id().equals(item.plugin())).findFirst();
        if (plugin.isEmpty()) {
            return FxIcons.small("warning", 16);
        }
        return Optional.ofNullable(plugin.get().iconId()).flatMap(id -> FxIcons.small(id, 16, item.colour()))
                .or(() -> FxIcons.small("plugins", 16));
    }

    // ---- For tests

    AppletDraft draft() {
        return draft;
    }

    TreeView<AppletDraft.Part> tree() {
        return tree;
    }

    /** The control for a field or setting on the Details tab, by its label or the setting's name. */
    Node field(String name) {
        for (GridPane form : List.of(appletForm, partForm)) {
            for (Node part : form.getChildren()) {
                if (name.equals(part.getId())) {
                    return part;
                }
            }
        }
        throw new IllegalArgumentException("No field called " + name);
    }

    /** Chooses a group or item, as clicking it on the bar would. */
    void select(AppletDraft.Part part) {
        showBar(part);
    }

    String preview() {
        return preview.getText();
    }

    String commands() {
        return commands.getText();
    }

    TabPane tabsForTest() {
        return tabs;
    }

    Map<String, Button> buttons() {
        return Map.of("Add group", addGroup, "Add", add, "Add again", again, "Remove", remove, "Up", up, "Down", down);
    }

    ComboBox<String> toAdd() {
        return toAdd;
    }

    // ---- Cells

    /** A group in bold; an item with its plugin's icon in its colour, and its settings name if it has one. */
    private final class PartCell extends TreeCell<AppletDraft.Part> {

        @Override
        protected void updateItem(AppletDraft.Part part, boolean empty) {
            super.updateItem(part, empty);
            switch (empty ? null : part) {
                case AppletDraft.Group group -> {
                    setText(group.title().isBlank() ? "(no title)" : group.title());
                    setStyle("-fx-font-weight: bold;");
                    setGraphic(FxIcons.view(FxIcons.small("folder", 16), 16));
                }
                case AppletDraft.Item item -> {
                    String label = MetaCreatorText.label(item, plugins.list());
                    setText(item.with().isEmpty() ? label : label + "  ·  " + item.with());
                    setStyle("");
                    setGraphic(FxIcons.view(icon(item), 16));
                }
                case null -> {
                    setText(null);
                    setStyle("");
                    setGraphic(null);
                }
            }
        }
    }

    private static final class ProblemCell extends ListCell<AppletCheck.Problem> {

        @Override
        protected void updateItem(AppletCheck.Problem problem, boolean empty) {
            super.updateItem(problem, empty);
            if (empty || problem == null) {
                setText(null);
                setGraphic(null);
                setTooltip(null);
            } else {
                setText(problem.where() + ": " + problem.message());
                setTooltip(new Tooltip(MetaCreatorText.line(problem)));
                setGraphic(FxIcons.view(FxIcons.small(problem.error() ? "error" : "warning", 16), 16));
                setAlignment(Pos.CENTER_LEFT);
            }
        }
    }
}
