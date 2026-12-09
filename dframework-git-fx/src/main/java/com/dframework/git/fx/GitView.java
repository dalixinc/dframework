package com.dframework.git.fx;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.prefs.Preferences;

import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.CustomMenuItem;
import javafx.scene.control.Label;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.control.Spinner;
import javafx.scene.control.SplitPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableRow;
import javafx.scene.control.TextArea;
import javafx.scene.control.TitledPane;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.DirectoryChooser;

import com.dframework.core.exec.CommandRunner;
import com.dframework.core.graph.GraphCommit;
import com.dframework.fx.ai.FxExplainPane;
import com.dframework.fx.exec.FxCommandPane;
import com.dframework.fx.field.DTextField;
import com.dframework.fx.graph.DCommitGraph;
import com.dframework.fx.layout.Splits;
import com.dframework.fx.nav.DBreadcrumbBar;
import com.dframework.fx.nav.DBreadcrumbBar.Crumb;
import com.dframework.fx.plugin.FxPluginContext;
import com.dframework.fx.table.DTableView;
import com.dframework.git.GitCommands;
import com.dframework.git.GitExplainPrompt;
import com.dframework.git.GitInfo;
import com.dframework.git.GitInput;
import com.dframework.git.GitLog;
import com.dframework.git.GitObjects;
import com.dframework.git.GitPreset;
import com.dframework.git.GitReport;
import com.dframework.git.ObjectChoice;

/**
 * The Git Browser user interface for JavaFX: the repository bar, then
 * Commands, Graph and Objects tabs, with "Under the hood" below. It mirrors
 * the Swing view; what it says and records comes from {@link GitReport}, so
 * the two read and audit alike.
 */
final class GitView extends BorderPane {

    private static final String GOOD = "#27AE60";
    private static final String BAD = "#E0443E";

    private final FxPluginContext context;
    private final boolean gitAvailable;

    // Repository
    private final DTextField repositoryField = new DTextField();
    private final Label repositoryInfo = new Label("No repository open");
    private Path repository;

    // Commands tab
    private final ComboBox<GitPreset> preset = new ComboBox<>(FXCollections.observableArrayList(GitPreset.values()));
    private final DTextField value = new DTextField();
    private final Label valueLabel = new Label("Revision");
    private final Spinner<Integer> limit = new Spinner<>(1, 10_000, 50, 10);
    private final Label description = new Label(" ");
    private final Button run = new Button("Run");
    private final Button stop = new Button("Stop");
    private final Label status = new Label(" ");
    private final TextArea output = new TextArea();

    // Objects tab
    private final DTextField object = new DTextField();
    private final MenuButton objectChoices = new MenuButton();
    private final List<String> recentObjects = new ArrayList<>();
    private List<String> refNames = List.of();
    private final Button inspect = new Button("Inspect");
    private final DBreadcrumbBar trail = new DBreadcrumbBar();
    private final Label objectHeader = new Label(" ");
    private final FlowPane links = new FlowPane(6, 4);
    private final TextArea objectText = new TextArea();
    private final DTableView<GitObjects.TreeEntry> tree = new DTableView<>();
    private final StackPane objectContent = new StackPane();

    // Graph tab
    private final DCommitGraph graph = new DCommitGraph();
    private final CheckBox allBranches = new CheckBox("All branches");
    private final Spinner<Integer> graphLimit = new Spinner<>(1, 10_000, 500, 100);
    private final Button refreshGraph = new Button("Refresh");
    private final Label graphStatus = new Label(" ");
    private Path graphShows;   // the repository the graph was last drawn for

    private final TabPane tabs = new TabPane();
    private final Tab commandsTab;
    private final Tab graphTab;
    private final Tab objectsTab;
    private final Tab explainTab;
    private final Button explain = new Button("Explain with AI");
    private final FxExplainPane explainPane;
    private final FxCommandPane commandPane;
    private final TitledPane underTheHood;

    private CommandRunner runner;
    private boolean busy;
    private LastOutput lastOutput;

    /** The most recent output, for explaining. */
    private record LastOutput(String command, int exitCode, List<String> lines) {
    }

    GitView(FxPluginContext context) {
        this.context = context;
        this.gitAvailable = CommandRunner.locate(GitCommands.EXECUTABLE).isPresent();
        this.explainPane = context.ai()
                .map(ai -> new FxExplainPane(ai, context.auditLog(), context.plugin().id(), context.preferences()))
                .orElse(null);
        this.commandPane = new FxCommandPane(context.auditLog(), context.plugin().id(), GitInfo.ACTIONS);
        setPadding(new Insets(4, 12, 12, 12));

        setTop(repositoryBar());
        commandsTab = new Tab("Commands", commandsTab());
        graphTab = new Tab("Graph", graphTab());
        objectsTab = new Tab("Objects", objectsTab());
        tabs.getTabs().addAll(commandsTab, graphTab, objectsTab);
        if (explainPane != null) {
            explainTab = new Tab("AI explanation", explainPane);
            tabs.getTabs().add(explainTab);
            explainPane.runningProperty().addListener((o, was, now) -> updateButtons());
        } else {
            explainTab = null;
        }
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        tabs.getSelectionModel().selectedItemProperty().addListener((o, was, now) -> {
            updatePreview();
            loadGraphIfNeeded();
        });

        underTheHood = new TitledPane("Under the hood", commandPane);
        underTheHood.setExpanded(context.preferences().getBoolean("underTheHood.expanded", true));
        underTheHood.expandedProperty().addListener((o, was, now) ->
                context.preferences().putBoolean("underTheHood.expanded", now));
        // A split, so the details never squeeze the results; collapsing gives the room back.
        // At most 30%: the tabs here carry more above their content than Dig's do.
        SplitPane body = Splits.detailsBelow(tabs, underTheHood, 0.3);
        BorderPane.setMargin(body, new Insets(8, 0, 0, 0));
        setCenter(body);

        restoreSettings();
        wireUp();
        presetChanged();
        updateButtons();
    }

    // ---- layout -----------------------------------------------------------------------------

    private Node repositoryBar() {
        repositoryField.setValidator(text -> text.isBlank() ? Optional.of("Choose a folder") : Optional.empty());
        repositoryField.setPromptText(GitReport.REPOSITORY_PROMPT);
        Button browse = new Button("Browse…");
        browse.setOnAction(e -> browse());
        Button open = new Button("Open");
        open.setOnAction(e -> openRepository());
        repositoryField.setOnAction(e -> openRepository());
        explain.setVisible(explainPane != null);
        explain.setManaged(explainPane != null);
        context.ai().ifPresent(ai -> explain.setTooltip(new Tooltip("Have " + ai.name() + " explain the last output")));
        repositoryInfo.setStyle("-fx-opacity: 0.7;");

        HBox row = new HBox(6, label("Repository"), repositoryField, browse, open, explain);
        row.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(repositoryField, Priority.ALWAYS);
        fixWidth(browse, open, explain);

        VBox bar = new VBox(4);
        if (!gitAvailable) {
            Label missing = new Label(GitReport.MISSING_GIT);
            missing.setWrapText(true);
            missing.setStyle("-fx-text-fill: " + BAD + "; -fx-font-weight: bold;");
            bar.getChildren().add(missing);
        }
        bar.getChildren().addAll(row, repositoryInfo);
        return bar;
    }

    private Node commandsTab() {
        description.setStyle("-fx-opacity: 0.7;");
        output.setEditable(false);
        output.setStyle("-fx-font-family: monospace;");
        limit.setPrefWidth(90);
        limit.setEditable(true);
        value.setPrefColumnCount(18);

        GridPane form = new GridPane();
        form.setHgap(8);
        form.setVgap(6);
        HBox buttons = new HBox(8, run, stop);
        form.addRow(0, label("Command"), preset, valueLabel, value, label("Limit"), limit, buttons);
        GridPane.setHgrow(value, Priority.ALWAYS);
        form.add(description, 1, 1, 6, 1);
        valueLabel.setMinWidth(Region.USE_PREF_SIZE);
        fixWidth(preset, limit, run, stop);

        VBox top = new VBox(4, form, status);
        BorderPane tab = new BorderPane(output);
        tab.setTop(top);
        BorderPane.setMargin(output, new Insets(6, 0, 0, 0));
        tab.setPadding(new Insets(8, 4, 4, 4));
        return tab;
    }

    private Node graphTab() {
        graph.addOpenListener(commit -> {
            object.setText(commit.id());
            trail.setPath(Crumb.of(GitReport.shortId(commit.id(), 7), commit.id()));
            inspect(commit.id(), false);
        });
        allBranches.setTooltip(new Tooltip("Include every branch and tag, not just the current branch's history"));
        graphLimit.setTooltip(new Tooltip("How many commits to draw, newest first"));
        graphLimit.setPrefWidth(100);
        graphLimit.setEditable(true);
        refreshGraph.setTooltip(new Tooltip("Run git log again"));
        allBranches.setOnAction(e -> {
            updatePreview();
            loadGraph();
        });
        refreshGraph.setOnAction(e -> loadGraph());

        HBox form = new HBox(8, allBranches, label("Limit"), graphLimit, refreshGraph);
        form.setAlignment(Pos.CENTER_LEFT);
        fixWidth(allBranches, graphLimit, refreshGraph);
        VBox top = new VBox(4, form, graphStatus);
        BorderPane tab = new BorderPane(graph);
        tab.setTop(top);
        BorderPane.setMargin(graph, new Insets(6, 0, 0, 0));
        tab.setPadding(new Insets(8, 4, 4, 4));
        return tab;
    }

    private Node objectsTab() {
        object.setInputFilter(GitInput.objectFilter());
        object.setValidator(GitInput.objectValidator());
        object.setPromptText(GitReport.OBJECT_PROMPT);
        object.setOnAction(e -> inspectTyped());
        objectChoices.setTooltip(new Tooltip("Recent objects, HEAD shortcuts, branches, tags and commits from the graph"));
        objectChoices.setOnShowing(e -> refreshChoices());
        refreshChoices();
        objectHeader.setStyle("-fx-font-weight: bold;");
        objectText.setEditable(false);
        objectText.setStyle("-fx-font-family: monospace;");

        tree.getColumns().add(DTableView.column("Name", (GitObjects.TreeEntry e) ->
                e.type().equals("tree") ? e.name() + "/" : e.name()));
        tree.getColumns().add(DTableView.column("Type", GitObjects.TreeEntry::type));
        tree.getColumns().add(DTableView.column("Mode", GitObjects.TreeEntry::mode));
        tree.getColumns().add(DTableView.column("Object", GitObjects.TreeEntry::id));
        tree.setEmptyText("This tree is empty.");
        tree.setRowFactory(t -> {
            TableRow<GitObjects.TreeEntry> row = new TableRow<>();
            row.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2 && !row.isEmpty()) {
                    follow(row.getItem().name(), row.getItem().id());
                }
            });
            row.setTooltip(new Tooltip("Double-click an entry to inspect it"));
            return row;
        });
        objectContent.getChildren().addAll(objectText, tree);

        HBox form = new HBox(6, label("Object"), object, objectChoices, inspect);
        form.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(object, Priority.ALWAYS);
        fixWidth(objectChoices, inspect);

        trail.addCrumbListener(crumb -> inspect((String) crumb.value(), false));
        VBox head = new VBox(4, form, trail, objectHeader, links);
        BorderPane tab = new BorderPane(objectContent);
        tab.setTop(head);
        BorderPane.setMargin(objectContent, new Insets(6, 0, 0, 0));
        tab.setPadding(new Insets(8, 4, 4, 4));
        showMessage(GitReport.OBJECTS_INTRO);
        return tab;
    }

    /** Rebuilds the Object menu from recent objects, refs and the graph. */
    private void refreshChoices() {
        List<MenuItem> items = new ArrayList<>();
        for (ObjectChoice choice : ObjectChoice.build(recentObjects, refNames, graph.getCommits())) {
            Label spec = new Label(choice.label());
            Label about = new Label(choice.description());
            about.setStyle("-fx-opacity: 0.6;");
            CustomMenuItem item = new CustomMenuItem(new HBox(10, spec, about));
            item.setOnAction(e -> {
                object.setText(choice.spec());
                inspectTyped();
            });
            items.add(item);
        }
        objectChoices.getItems().setAll(items);
    }

    private void wireUp() {
        repositoryField.textProperty().addListener(o -> updatePreview());
        value.textProperty().addListener(o -> updatePreview());
        object.textProperty().addListener(o -> updatePreview());
        limit.valueProperty().addListener(o -> updatePreview());
        graphLimit.valueProperty().addListener(o -> updatePreview());
        preset.valueProperty().addListener(o -> presetChanged());
        run.setOnAction(e -> runPreset());
        value.setOnAction(e -> runPreset());
        stop.setOnAction(e -> cancel());
        inspect.setOnAction(e -> inspectTyped());
        explain.setOnAction(e -> explainLast());
    }

    private static Label label(String text) {
        Label label = new Label(text);
        label.setMinWidth(Region.USE_PREF_SIZE);
        return label;
    }

    /** In a narrow window the text fields give way, not the labels and buttons. */
    private static void fixWidth(Region... regions) {
        for (Region region : regions) {
            region.setMinWidth(Region.USE_PREF_SIZE);
        }
    }

    // ---- repository ---------------------------------------------------------------------------

    private void browse() {
        DirectoryChooser chooser = new DirectoryChooser();
        chooser.setTitle("Choose a folder in a git repository");
        File current = new File(repositoryField.getText().strip());
        if (current.isDirectory()) {
            chooser.setInitialDirectory(current);
        }
        File chosen = chooser.showDialog(getScene() == null ? null : getScene().getWindow());
        if (chosen != null) {
            repositoryField.setText(chosen.getPath());
            openRepository();
        }
    }

    /** Opens the repository containing the folder in the field. */
    void openRepository() {
        if (busy || !gitAvailable || !repositoryField.validateInput()) {
            return;
        }
        openRepository(true);
    }

    /**
     * @param complain whether a folder that isn't in a repository is an error
     *                 (when the user asked) or just a prompt (when opening by default)
     */
    private void openRepository(boolean complain) {
        Path folder = Path.of(repositoryField.getText().strip()).toAbsolutePath().normalize();
        if (!Files.isDirectory(folder)) {
            setRepositoryInfo(BAD, "That folder doesn't exist: " + folder);
            return;
        }
        execute(List.of(new Step(GitInfo.OPEN_ACTION, GitCommands.topLevel(folder))), outcomes -> {
            CommandRunner.Outcome top = outcomes.get(0);
            if (top.exitCode() != 0 || top.lines().isEmpty()) {
                repository = null;
                if (complain) {
                    setRepositoryInfo(BAD, GitReport.notARepository(top));
                } else {
                    repositoryField.setText("");
                    repositoryInfo.setStyle("-fx-opacity: 0.7;");
                    repositoryInfo.setText(GitReport.CHOOSE_REPOSITORY);
                }
                updatePreview();
                return;
            }
            Path root = Path.of(top.lines().get(0).strip());
            execute(List.of(new Step(GitInfo.OPEN_ACTION, GitCommands.currentBranch(root)),
                    new Step(GitInfo.OPEN_ACTION, GitCommands.refs(root, 200))), more -> {
                repository = root;
                refNames = more.size() > 1 && more.get(1).exitCode() == 0 ? more.get(1).lines() : List.of();
                repositoryField.setText(root.toString());
                Optional<String> branch = more.get(0).exitCode() == 0 && !more.get(0).lines().isEmpty()
                        ? Optional.of(more.get(0).lines().get(0)) : Optional.empty();
                setRepositoryInfo(GOOD, GitReport.opened(root, branch));
                context.preferences().put("repository", root.toString());
                updatePreview();
                updateButtons();
                loadGraphIfNeeded();
            });
        });
    }

    private void setRepositoryInfo(String colour, String text) {
        repositoryInfo.setStyle("-fx-text-fill: " + colour + ";");
        repositoryInfo.setText(text);
    }

    /**
     * The first time the plugin is shown, opens the remembered repository, or
     * else the one containing the folder the application started in.
     */
    void openDefaultRepository() {
        if (repository != null || busy || !gitAvailable) {
            return;
        }
        boolean remembered = !repositoryField.getText().isBlank();
        if (!remembered) {
            repositoryField.setText(System.getProperty("user.dir"));
        }
        openRepository(remembered);
    }

    // ---- commands tab -----------------------------------------------------------------------

    private void presetChanged() {
        GitPreset p = preset.getValue();
        description.setText(p.description());
        boolean needsValue = p.input() != GitPreset.Input.NONE;
        value.setDisable(!needsValue);
        valueLabel.setDisable(!needsValue);
        valueLabel.setText(p.input() == GitPreset.Input.PATH ? "Path" : "Revision");
        if (p.input() == GitPreset.Input.PATH) {
            value.setInputFilter(GitInput.pathFilter());
            value.setValidator(GitInput.pathValidator());
            value.setPromptText("a file, e.g. README.md");
        } else if (p.input() == GitPreset.Input.REVISION) {
            value.setInputFilter(GitInput.revisionFilter());
            value.setValidator(text -> text.isBlank() ? Optional.empty() : GitInput.revisionValidator().validate(text));
            value.setPromptText("HEAD");
        } else {
            value.setInputFilter(null);
            value.setValidator(null);
            value.setPromptText("not needed");
        }
        value.resetValidation();
        limit.setDisable(!p.usesLimit());
        updatePreview();
    }

    /** Runs the chosen preset. */
    void runPreset() {
        if (busy || !gitAvailable) {
            return;
        }
        if (repository == null) {
            setStatus(new GitReport.Status(GitReport.Tone.BAD, "Open a repository first."));
            return;
        }
        GitPreset p = preset.getValue();
        if (p.input() == GitPreset.Input.PATH && !value.validateInput()) {
            return;
        }
        List<String> command;
        try {
            command = p.command(repository, value.getText(), limit.getValue());
        } catch (IllegalArgumentException invalid) {
            value.validateInput();
            setStatus(new GitReport.Status(GitReport.Tone.BAD, invalid.getMessage()));
            return;
        }
        String display = GitReport.display(command);
        output.setText("$ " + display + "\n\n");
        setStatus(new GitReport.Status(GitReport.Tone.NEUTRAL, "Running…"));
        tabs.getSelectionModel().select(commandsTab);
        execute(List.of(new Step(GitInfo.RUN_ACTION, command, p.label(), output)), outcomes -> {
            CommandRunner.Outcome outcome = outcomes.get(0);
            lastOutput = new LastOutput(display, outcome.exitCode(), outcome.lines());
            GitReport.presetNote(p, outcome).ifPresent(output::appendText);
            output.positionCaret(0);
            output.setScrollTop(0);
            setStatus(GitReport.presetFinished(p, outcome));
        });
    }

    // ---- graph tab ----------------------------------------------------------------------------

    /** Draws the graph when its tab is showing and it doesn't already show the open repository. */
    private void loadGraphIfNeeded() {
        if (tabs.getSelectionModel().getSelectedItem() == graphTab && repository != null
                && !repository.equals(graphShows)) {
            loadGraph();
        }
    }

    /** Runs git log and draws the commit graph. */
    void loadGraph() {
        if (busy || !gitAvailable) {
            return;
        }
        if (repository == null) {
            setGraphStatus(new GitReport.Status(GitReport.Tone.BAD, "Open a repository first."));
            return;
        }
        int max = graphLimit.getValue();
        List<String> command = GitLog.command(repository, allBranches.isSelected(), max);
        Path repo = repository;
        setGraphStatus(new GitReport.Status(GitReport.Tone.NEUTRAL, "Reading the history…"));
        execute(List.of(new Step(GitInfo.GRAPH_ACTION, command, "Commit graph", null)), outcomes -> {
            CommandRunner.Outcome outcome = outcomes.get(0);
            graphShows = repo;
            List<GraphCommit> commits = outcome.cancelled() || outcome.exitCode() != 0 ? List.of()
                    : GitLog.parse(outcome.lines());
            setGraphStatus(GitReport.graphFinished(outcome, commits, max));
            if (outcome.cancelled()) {
                return;
            }
            graph.setCommits(commits);
            if (outcome.exitCode() == 0) {
                lastOutput = new LastOutput(GitReport.display(command), outcome.exitCode(), GitReport.describe(commits));
            }
        });
    }

    // ---- objects tab ------------------------------------------------------------------------

    /** Inspects an object followed from a tree entry or link, adding it to the trail. */
    private void follow(String label, String id) {
        trail.push(Crumb.of(label, id));
        inspect(id, false);
    }

    private void inspectTyped() {
        String spec = object.getText().strip();
        if (!spec.isEmpty()) {
            inspect(spec, true);
        }
    }

    /**
     * Shows one object: resolves it to an id, then asks git for its type, size
     * and content (four commands, each shown and audited).
     *
     * @param newTrail whether to start a new breadcrumb trail (when typed in)
     */
    void inspect(String spec, boolean newTrail) {
        if (busy || !gitAvailable) {
            return;
        }
        if (repository == null) {
            objectHeader.setText("Open a repository first.");
            return;
        }
        if (newTrail) {
            if (!object.validateInput()) {
                return;
            }
            trail.setPath(Crumb.of(spec, spec));
            context.preferences().put("object", spec);
            recentObjects.remove(spec);
            recentObjects.add(0, spec);
        }
        tabs.getSelectionModel().select(objectsTab);
        setObjectHeader(null, "Inspecting " + spec + "…");
        links.getChildren().clear();
        Path repo = repository;
        execute(List.of(
                new Step(GitInfo.INSPECT_ACTION, GitCommands.resolve(repo, spec)),
                new Step(GitInfo.INSPECT_ACTION, GitCommands.catFile(repo, "-t", spec)),
                new Step(GitInfo.INSPECT_ACTION, GitCommands.catFile(repo, "-s", spec))), first -> {
                    CommandRunner.Outcome resolved = first.get(0);
                    CommandRunner.Outcome type = first.get(1);
                    CommandRunner.Outcome size = first.get(2);
                    if (resolved.cancelled() || type.cancelled() || size.cancelled()) {
                        setObjectHeader(BAD, "Stopped.");
                        return;
                    }
                    if (resolved.exitCode() != 0 || type.exitCode() != 0) {
                        setObjectHeader(BAD, "No such object: " + spec + "  (" + GitReport.lastLine(type) + ")");
                        showMessage(String.join("\n", type.lines()));
                        return;
                    }
                    String id = resolved.lines().get(0).strip();
                    String kind = type.lines().get(0).strip();
                    long bytes = size.exitCode() == 0 ? Long.parseLong(size.lines().get(0).strip()) : -1;
                    setObjectHeader(null, GitReport.objectHeader(kind, id, bytes));
                    if (kind.equals("blob") && bytes > GitReport.LARGEST_BLOB_SHOWN) {
                        showMessage(GitReport.tooLarge(id, bytes));
                        return;
                    }
                    List<String> pretty = GitCommands.catFile(repo, "-p", id);
                    execute(List.of(new Step(GitInfo.INSPECT_ACTION, pretty)),
                            second -> show(kind, id, GitReport.display(pretty), second.get(0)));
                });
    }

    private void setObjectHeader(String colour, String text) {
        objectHeader.setStyle("-fx-font-weight: bold;" + (colour == null ? "" : " -fx-text-fill: " + colour + ";"));
        objectHeader.setText(text);
    }

    /** Prose in the object area: wrapped, and scrolled to the start. */
    private void showMessage(String text) {
        objectText.setWrapText(true);
        showText(text);
    }

    /** Object content (code, a commit): not wrapped, scrolled to the start. */
    private void showContent(List<String> lines) {
        objectText.setWrapText(false);
        showText(String.join("\n", lines));
    }

    private void showText(String text) {
        objectText.setText(text);
        objectText.positionCaret(0);
        objectText.setScrollTop(0);
        objectText.setVisible(true);
        tree.setVisible(false);
    }

    private void show(String kind, String id, String command, CommandRunner.Outcome content) {
        lastOutput = new LastOutput(command, content.exitCode(), content.lines());
        links.getChildren().clear();
        switch (kind) {
            case "tree" -> {
                tree.getSourceItems().setAll(GitObjects.parseTree(content.lines()));
                tree.packColumns(400);
                objectText.setVisible(false);
                tree.setVisible(true);
            }
            case "blob" -> {
                if (GitObjects.looksBinary(content.lines())) {
                    showMessage(GitReport.binary(id));
                    lastOutput = null;
                } else {
                    showContent(content.lines());
                }
            }
            default -> {   // commit or tag
                showContent(content.lines());
                for (GitObjects.Link link : GitObjects.parseLinks(content.lines())) {
                    Button go = new Button(link.kind() + " " + GitReport.shortId(link.id(), 10) + "…");
                    go.setTooltip(new Tooltip("Inspect this " + link.kind() + " (" + link.id() + ")"));
                    go.setOnAction(e -> follow(link.kind() + " " + GitReport.shortId(link.id(), 7), link.id()));
                    links.getChildren().add(go);
                }
            }
        }
        updateButtons();
        updatePreview();
    }

    // ---- running commands -------------------------------------------------------------------

    /**
     * One command to run: its audit action, and optionally a preset label and
     * an area to stream its output into.
     */
    private record Step(String action, List<String> command, String label, TextArea streamTo) {
        Step(String action, List<String> command) {
            this(action, command, null, null);
        }
    }

    /**
     * Runs steps in order off the JavaFX thread, then, back on it, audits each
     * and hands all outcomes to {@code then}. A cancelled step ends the run.
     */
    private void execute(List<Step> steps, Consumer<List<CommandRunner.Outcome>> then) {
        busy = true;
        updateButtons();
        Task<List<CommandRunner.Outcome>> task = new Task<>() {
            @Override
            protected List<CommandRunner.Outcome> call() throws Exception {
                List<CommandRunner.Outcome> outcomes = new ArrayList<>();
                for (Step step : steps) {
                    CommandRunner current = new CommandRunner();
                    runner = current;
                    TextArea target = step.streamTo();
                    CommandRunner.Outcome outcome = current.run(step.command(), GitCommands.ENVIRONMENT, line -> {
                        if (target != null) {
                            Platform.runLater(() -> target.appendText(line + "\n"));
                        }
                    });
                    outcomes.add(outcome);
                    if (outcome.cancelled()) {
                        break;
                    }
                }
                return outcomes;
            }
        };
        task.setOnSucceeded(e -> {
            finish();
            List<CommandRunner.Outcome> outcomes = task.getValue();
            for (int i = 0; i < outcomes.size(); i++) {
                Step step = steps.get(i);
                context.audit(step.action(), GitReport.auditDetails(step.command(), step.label(), outcomes.get(i)));
            }
            // A step cut short leaves fewer outcomes than steps; pad so callers can index safely.
            List<CommandRunner.Outcome> padded = new ArrayList<>(outcomes);
            while (padded.size() < steps.size()) {
                padded.add(new CommandRunner.Outcome(-1, 0, true, false, List.of()));
            }
            then.accept(padded);
            updateButtons();
        });
        task.setOnFailed(e -> {
            finish();
            setStatus(new GitReport.Status(GitReport.Tone.BAD, "Could not run git: " + task.getException().getMessage()));
            updateButtons();
        });
        Thread thread = new Thread(task, "dframework-git");
        thread.setDaemon(true);
        thread.start();
    }

    private void finish() {
        runner = null;
        busy = false;
    }

    void cancel() {
        CommandRunner current = runner;
        if (current != null) {
            current.cancel();
        }
        if (explainPane != null) {
            explainPane.cancel();
        }
    }

    // ---- AI explanation -----------------------------------------------------------------------

    void explainLast() {
        if (explainPane == null || explainPane.isRunning()) {
            return;
        }
        tabs.getSelectionModel().select(explainTab);
        if (lastOutput == null) {
            explainPane.showMessage("Run a command or inspect an object first, then ask for an explanation.");
            return;
        }
        try {
            explainPane.explain(lastOutput.command(),
                    GitExplainPrompt.build(lastOutput.command(), lastOutput.exitCode(), lastOutput.lines()));
        } catch (IllegalArgumentException tooLong) {
            explainPane.showMessage(tooLong.getMessage());
        }
    }

    boolean canExplain() {
        return explainPane != null;
    }

    // ---- state ------------------------------------------------------------------------------

    private void updateButtons() {
        boolean explaining = explainPane != null && explainPane.isRunning();
        run.setDisable(!gitAvailable || busy);
        inspect.setDisable(!gitAvailable || busy);
        refreshGraph.setDisable(!gitAvailable || busy);
        stop.setDisable(!busy && !explaining);
        explain.setDisable(lastOutput == null || busy || explaining);
    }

    /** The command the current tab would run, shown in "Under the hood". */
    String previewCommand() {
        Path repo = GitReport.previewRepository(repository, repositoryField.getText());
        Tab selected = tabs.getSelectionModel().getSelectedItem();
        if (selected == graphTab) {
            commandPane.setCaption(GitReport.GRAPH_CAPTION);
            return GitReport.display(GitLog.command(repo, allBranches.isSelected(), graphLimit.getValue()));
        }
        if (selected == objectsTab) {
            String spec = object.getText().strip();
            commandPane.setCaption(GitReport.INSPECT_CAPTION);
            return GitReport.display(GitCommands.catFile(repo, "-p", spec.isEmpty() ? "OBJECT" : spec));
        }
        commandPane.setCaption(GitReport.RUN_CAPTION);
        return GitReport.preview(preset.getValue(), repo, value.getText(), limit.getValue());
    }

    private void updatePreview() {
        commandPane.setCommand(previewCommand());
    }

    private void setStatus(GitReport.Status s) {
        style(status, s);
    }

    private void setGraphStatus(GitReport.Status s) {
        style(graphStatus, s);
    }

    private static void style(Label label, GitReport.Status s) {
        String colour = switch (s.tone()) {
            case NEUTRAL -> null;
            case GOOD -> GOOD;
            case BAD -> BAD;
        };
        label.setStyle(colour == null ? "" : "-fx-text-fill: " + colour + ";");
        label.setText(s.text());
    }

    private void restoreSettings() {
        Preferences p = context.preferences();
        repositoryField.setText(p.get("repository", ""));   // blank: openDefaultRepository asks git
        GitPreset chosen = GitPreset.STATUS;
        String presetName = p.get("preset", GitPreset.STATUS.name());
        for (GitPreset g : GitPreset.values()) {
            if (g.name().equals(presetName)) {
                chosen = g;
            }
        }
        preset.setValue(chosen);
        limit.getValueFactory().setValue(Math.max(1, Math.min(10_000, p.getInt("limit", 50))));
        object.setText(p.get("object", "HEAD"));
        allBranches.setSelected(p.getBoolean("graph.allBranches", true));
        graphLimit.getValueFactory().setValue(Math.max(1, Math.min(10_000, p.getInt("graph.limit", 500))));
        allBranches.selectedProperty().addListener((o, was, now) -> p.putBoolean("graph.allBranches", now));
        graphLimit.valueProperty().addListener((o, was, now) -> p.putInt("graph.limit", now));
        preset.valueProperty().addListener((o, was, now) -> p.put("preset", now.name()));
        limit.valueProperty().addListener((o, was, now) -> p.putInt("limit", now));
    }

    void focusFirstField() {
        Tab selected = tabs.getSelectionModel().getSelectedItem();
        Node target = repository == null ? repositoryField
                : selected == objectsTab ? object
                : selected == graphTab ? graph : value.isDisabled() ? preset : value;
        target.requestFocus();
    }

    void dispose() {
        cancel();
        commandPane.dispose();
    }

    void copyCommand() {
        commandPane.copyCommand();
    }

    void toggleUnderTheHood() {
        underTheHood.setExpanded(!underTheHood.isExpanded());
    }

    // ---- for tests ----------------------------------------------------------------------------

    boolean isBusy() {
        return busy;
    }

    Path repository() {
        return repository;
    }

    String statusText() {
        return status.getText();
    }

    String graphStatusText() {
        return graphStatus.getText();
    }

    String objectHeaderText() {
        return objectHeader.getText();
    }

    String outputText() {
        return output.getText();
    }

    String objectText() {
        return objectText.getText();
    }

    DCommitGraph graph() {
        return graph;
    }

    DTableView<GitObjects.TreeEntry> tree() {
        return tree;
    }

    boolean showsTree() {
        return tree.isVisible();
    }

    List<String> trailTexts() {
        return trail.getPath().stream().map(Crumb::text).toList();
    }

    List<Button> links() {
        return links.getChildren().stream().map(Button.class::cast).toList();
    }

    List<MenuItem> objectChoices() {
        refreshChoices();
        return List.copyOf(objectChoices.getItems());
    }

    void setRepositoryText(String text) {
        repositoryField.setText(text);
    }

    void choosePreset(GitPreset p, String v) {
        preset.setValue(p);
        value.setText(v);
    }

    void selectGraphTab() {
        tabs.getSelectionModel().select(graphTab);
    }
}
