package com.dframework.time.fx;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.SplitPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TitledPane;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

import com.dframework.fx.ai.FxExplainPane;
import com.dframework.fx.button.DToggleSwitch;
import com.dframework.fx.exec.FxCommandPane;
import com.dframework.fx.layout.Splits;
import com.dframework.fx.plugin.FxPluginContext;
import com.dframework.time.Lesson;
import com.dframework.time.Lessons;
import com.dframework.time.SnippetRunner;
import com.dframework.time.TimeExplainPrompt;
import com.dframework.time.TimeInfo;
import com.dframework.time.TimeReport;

/**
 * The Time in Java user interface for JavaFX: the era timeline, the list of
 * lessons, and the current lesson with its two examples, each compiled and
 * run live. It mirrors the Swing view; what it says and records comes from
 * {@link TimeReport}, so the two read and audit alike.
 */
final class TimeView extends BorderPane {

    private static final double PRESENTER_SCALE = 1.45;
    private static final double CODE_FONT_SIZE = 13;
    private static final KeyCombination RUN_BOTH =
            new KeyCodeCombination(KeyCode.ENTER, KeyCombination.SHORTCUT_DOWN, KeyCombination.SHIFT_DOWN);
    private static final String STYLESHEET = Objects.requireNonNull(
            TimeView.class.getResource("time-fx.css"), "time-fx.css").toExternalForm();

    private final FxPluginContext context;
    private final SnippetRunner runner = new SnippetRunner();
    private final List<Lesson> lessons = Lessons.all();
    private final boolean compilerAvailable = SnippetRunner.isAvailable();

    private final EraTimeline timeline = new EraTimeline();
    private final LessonList lessonList;
    private final Label eraLabel = new Label();
    private final Label title = new Label();
    private final Label story = new Label();
    private final SnippetPane before;
    private final SnippetPane after;
    private final Compare compare;
    private final Label takeaway = new Label();
    private final Button previous = new Button("◀  Previous");
    private final Button next = new Button("Next  ▶");
    private final Button runBoth = new Button("Run both");
    private final Label position = new Label();
    private final DToggleSwitch presenter = new DToggleSwitch("Presenter mode");
    private final Button explain = new Button("Explain with AI");
    private final VBox lessonPanel = new VBox(10);
    private final TabPane tabs = new TabPane();
    private final Tab explainTab;
    private final FxExplainPane explainPane;
    private final FxCommandPane commandPane;
    private final TitledPane underTheHood;

    private int index = -1;
    /** The code on each side of each lesson, as edited; absent means the original. */
    private final Map<String, String> edits = new HashMap<>();
    /** The last result on each side of each lesson. */
    private final Map<String, SnippetRunner.Result> results = new HashMap<>();
    private final boolean[] running = new boolean[2];
    private LastRun lastRun;

    private record LastRun(Lesson lesson, String heading, String code, SnippetRunner.Result result) {
    }

    TimeView(FxPluginContext context) {
        this.context = context;
        this.explainPane = context.ai()
                .map(ai -> new FxExplainPane(ai, context.auditLog(), context.plugin().id(), context.preferences()))
                .orElse(null);
        this.commandPane = new FxCommandPane(context.auditLog(), context.plugin().id(), TimeInfo.RUN_ACTION);
        getStylesheets().add(STYLESHEET);
        getStyleClass().add("d-time-view");
        setPadding(new Insets(4, 12, 12, 12));

        before = new SnippetPane(true, () -> run(0), () -> reset(0), () -> showWholeFile(0));
        after = new SnippetPane(false, () -> run(1), () -> reset(1), () -> showWholeFile(1));
        compare = new Compare(before, after);

        timeline.setOnChoose(this::goToEra);
        BorderPane.setMargin(timeline, new Insets(0, 0, 6, 0));
        setTop(timeline);

        lessonList = new LessonList(lessons, this::show);
        lessonList.setPrefWidth(232);
        BorderPane.setMargin(lessonList, new Insets(0, 6, 0, 0));
        setLeft(lessonList);

        ScrollPane lessonScroll = lessonScroll();
        Node main;
        if (explainPane != null) {
            tabs.getTabs().add(new Tab("Lesson", lessonScroll));
            explainTab = new Tab("AI explanation", explainPane);
            tabs.getTabs().add(explainTab);
            tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
            explainPane.runningProperty().addListener((o, was, now) -> updateButtons());
            main = tabs;
        } else {
            explainTab = null;
            main = lessonScroll;   // with no AI assistant there'd be one lonely tab
        }
        // Collapsed at first: in a talk the examples are the point. Opened once, it stays open.
        underTheHood = new TitledPane("Under the hood", commandPane);
        underTheHood.setExpanded(context.preferences().getBoolean("underTheHood.expanded", false));
        underTheHood.expandedProperty().addListener((o, was, now) ->
                context.preferences().putBoolean("underTheHood.expanded", now));
        commandPane.setCaption(TimeReport.COMMAND_CAPTION);
        commandPane.setCommand(javacCommand());
        SplitPane body = Splits.detailsBelow(main, underTheHood, 0.3);
        setCenter(body);

        bindKeys();
        presenter.setSelected(context.preferences().getBoolean("presenter", false));
        presenter.selectedProperty().addListener((o, was, now) -> {
            context.preferences().putBoolean("presenter", now);
            applyScale();
        });
        applyScale();
        int start = Math.max(0, Math.min(lessons.size() - 1, context.preferences().getInt("lesson", 0)));
        show(start);
        updateButtons();
    }

    // ---- layout -------------------------------------------------------------------------------

    private ScrollPane lessonScroll() {
        eraLabel.getStyleClass().add("d-lesson-era");
        title.getStyleClass().add("d-lesson-title");
        title.setWrapText(true);
        story.getStyleClass().add("d-lesson-story");
        story.setWrapText(true);
        story.setMinHeight(Region.USE_PREF_SIZE);
        takeaway.getStyleClass().add("d-takeaway");
        takeaway.setWrapText(true);
        takeaway.setMinHeight(Region.USE_PREF_SIZE);
        takeaway.setMaxWidth(Double.MAX_VALUE);
        position.getStyleClass().add("d-lesson-position");

        previous.setOnAction(e -> step(-1));
        next.setOnAction(e -> step(1));
        runBoth.setOnAction(e -> runBoth());
        runBoth.setTooltip(new Tooltip("Run the old way, then the new way (Ctrl+Shift+Enter)"));
        previous.setTooltip(new Tooltip("Previous lesson (Page Up)"));
        next.setTooltip(new Tooltip("Next lesson (Page Down)"));
        presenter.setTooltip(new Tooltip("Larger text, and the lesson list hidden, for a projector"));
        explain.setVisible(explainPane != null);
        explain.setManaged(explainPane != null);
        context.ai().ifPresent(ai -> explain.setTooltip(new Tooltip("Have " + ai.name()
                + " explain the last example run")));
        explain.setOnAction(e -> explainLast());

        HBox left = new HBox(6, previous, position, next);
        left.setAlignment(Pos.CENTER_LEFT);
        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        HBox nav = new HBox(6, left, gap, presenter, explain, runBoth);
        nav.setAlignment(Pos.CENTER_LEFT);
        for (Region r : List.of(previous, next, position, presenter, explain, runBoth)) {
            r.setMinWidth(Region.USE_PREF_SIZE);
        }

        VBox header = new VBox(4, eraLabel, title, story);
        VBox footer = new VBox(8, takeaway, nav);
        lessonPanel.getChildren().setAll(header, compare, footer);
        VBox.setVgrow(compare, Priority.ALWAYS);
        lessonPanel.setPadding(new Insets(8, 8, 6, 4));

        ScrollPane scroll = new ScrollPane(lessonPanel);
        // It fills the space it's given, but never squeezes the examples: in a small window it scrolls.
        scroll.setFitToWidth(true);
        scroll.setFitToHeight(true);
        scroll.getStyleClass().add("edge-to-edge");
        return scroll;
    }

    /**
     * The two examples, side by side when there's room (a projector), one
     * above the other when not. Its minimum height keeps each example usable.
     */
    private final class Compare extends Region {

        private static final double SIDE_BY_SIDE_WIDTH = 1050;
        private static final double EXAMPLE_HEIGHT = 250;

        private final SnippetPane first;
        private final SnippetPane second;

        Compare(SnippetPane first, SnippetPane second) {
            this.first = first;
            this.second = second;
            getChildren().addAll(first, second);
        }

        boolean sideBySide() {
            return getWidth() >= SIDE_BY_SIDE_WIDTH;
        }

        @Override
        protected double computeMinHeight(double width) {
            double w = width > 0 ? width : getWidth();
            return (w >= SIDE_BY_SIDE_WIDTH ? EXAMPLE_HEIGHT : 2 * EXAMPLE_HEIGHT + 10) * scale();
        }

        @Override
        protected double computePrefHeight(double width) {
            return computeMinHeight(width);
        }

        @Override
        protected double computeMinWidth(double height) {
            return 0;
        }

        @Override
        protected void layoutChildren() {
            double w = getWidth();
            double h = getHeight();
            if (sideBySide()) {
                double half = (w - 14) / 2;
                first.resizeRelocate(0, 0, half, h);
                second.resizeRelocate(half + 14, 0, w - half - 14, h);
            } else {
                double half = (h - 10) / 2;
                first.resizeRelocate(0, 0, w, half);
                second.resizeRelocate(0, half + 10, w, h - half - 10);
            }
        }
    }

    private void bindKeys() {
        // Page Up and Down always move between lessons, even from the code.
        addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == KeyCode.PAGE_DOWN) {
                step(1);
                e.consume();
            } else if (e.getCode() == KeyCode.PAGE_UP) {
                step(-1);
                e.consume();
            } else if (RUN_BOTH.match(e)) {
                runBoth();
                e.consume();
            }
        });
        // Left and right too, unless something with a caret wants them (they arrive here only if not).
        addEventHandler(KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == KeyCode.RIGHT) {
                step(1);
                e.consume();
            } else if (e.getCode() == KeyCode.LEFT) {
                step(-1);
                e.consume();
            }
        });
        before.codeView().editor().textProperty().addListener(o -> updateEdited());
        after.codeView().editor().textProperty().addListener(o -> updateEdited());
    }

    // ---- navigation ---------------------------------------------------------------------------

    private void step(int delta) {
        int target = index + delta;
        if (target >= 0 && target < lessons.size()) {
            show(target);
        }
    }

    private void goToEra(Lesson.Era era) {
        int first = TimeReport.firstOf(lessons, era);
        if (first >= 0) {
            show(first);
        }
    }

    private void show(int newIndex) {
        if (newIndex == index) {
            return;
        }
        saveEdits();
        index = newIndex;
        lessonList.select(index);
        Lesson lesson = lessons.get(index);
        context.preferences().putInt("lesson", index);

        timeline.setCurrent(lesson.era());
        eraLabel.setText(TimeReport.eraLine(lesson.era()));
        title.setText(TimeReport.title(index, lesson));
        story.setText(lesson.story());
        takeaway.setText("Takeaway: " + lesson.takeaway());
        position.setText(TimeReport.position(index, lessons.size()));
        before.show(lesson.before(), codeFor(index, 0));
        after.show(lesson.after(), codeFor(index, 1));
        showCachedResult(0, before);
        showCachedResult(1, after);
        updateEdited();
        updateButtons();
        if (explainTab != null) {
            tabs.getSelectionModel().select(0);
        }
    }

    private void showCachedResult(int side, SnippetPane pane) {
        SnippetRunner.Result cached = results.get(key(index, side));
        if (cached != null) {
            pane.showResult(cached);
        }
    }

    private void saveEdits() {
        if (index < 0) {
            return;
        }
        saveEdit(0, before.code());
        saveEdit(1, after.code());
    }

    private void saveEdit(int side, String code) {
        if (code.equals(original(index, side))) {
            edits.remove(key(index, side));
        } else {
            edits.put(key(index, side), code);
        }
    }

    private String codeFor(int lesson, int side) {
        return edits.getOrDefault(key(lesson, side), original(lesson, side));
    }

    private String original(int lesson, int side) {
        Lesson l = lessons.get(lesson);
        return side == 0 ? l.before().code() : l.after().code();
    }

    private static String key(int lesson, int side) {
        return lesson + "/" + side;
    }

    private void updateEdited() {
        if (index < 0) {
            return;
        }
        before.setEdited(!before.code().equals(original(index, 0)));
        after.setEdited(!after.code().equals(original(index, 1)));
    }

    private void reset(int side) {
        (side == 0 ? before : after).setCode(original(index, side));
        edits.remove(key(index, side));
        updateEdited();
    }

    // ---- running ------------------------------------------------------------------------------

    private void runBoth() {
        run(0, () -> run(1));
    }

    private void run(int side) {
        run(side, () -> { });
    }

    /** Compiles and runs one side in the background, shows and audits the result, then calls {@code then}. */
    private void run(int side, Runnable then) {
        if (running[side] || index < 0 || !compilerAvailable) {
            return;
        }
        SnippetPane pane = side == 0 ? before : after;
        Lesson lesson = lessons.get(index);
        Lesson.Snippet snippet = side == 0 ? lesson.before() : lesson.after();
        String code = pane.code();
        boolean edited = !code.equals(snippet.code());
        int lessonIndex = index;
        running[side] = true;
        pane.setRunning(true);
        updateButtons();
        Task<SnippetRunner.Result> task = new Task<>() {
            @Override
            protected SnippetRunner.Result call() {
                return runner.run(code);
            }
        };
        task.setOnSucceeded(e -> {
            finished(side, pane);
            SnippetRunner.Result result = task.getValue();
            results.put(key(lessonIndex, side), result);
            if (lessonIndex == index) {
                pane.showResult(result);
            }
            context.audit(TimeInfo.RUN_ACTION, TimeReport.auditDetails(lessonIndex, lesson, snippet, edited, result));
            lastRun = new LastRun(lesson, snippet.heading(), code, result);
            updateButtons();
            if (lessonIndex == index) {
                then.run();
            }
        });
        task.setOnFailed(e -> {
            finished(side, pane);
            pane.clearOutput();
            updateButtons();
        });
        Thread thread = new Thread(task, "time plugin run");
        thread.setDaemon(true);
        thread.start();
    }

    private void finished(int side, SnippetPane pane) {
        running[side] = false;
        pane.setRunning(false);
    }

    /** Compiles a trivial snippet in the background, so the first Run in front of an audience is quick. */
    void warmUp() {
        if (!compilerAvailable) {
            return;
        }
        Thread warm = new Thread(() -> runner.run("out.print(\"\");"), "time plugin warm-up");
        warm.setDaemon(true);
        warm.start();
    }

    private void showWholeFile(int side) {
        if (index < 0) {
            return;
        }
        Lesson lesson = lessons.get(index);
        String heading = side == 0 ? lesson.before().heading() : lesson.after().heading();
        TextArea text = new TextArea(TimeReport.wholeFile((side == 0 ? before : after).code(), javacCommand()));
        text.setEditable(false);
        text.setStyle("-fx-font-family: monospace; -fx-font-size: " + CODE_FONT_SIZE * scale() + "px;");
        text.setPrefSize(760 * scale(), 460 * scale());
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Whole file: " + heading);
        dialog.getDialogPane().setContent(text);
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        dialog.setResizable(true);
        Window owner = getScene() == null ? null : getScene().getWindow();
        if (owner != null) {
            dialog.initOwner(owner);
        }
        dialog.show();
    }

    /** The command a terminal user would type to do what the plugin does in memory. */
    String javacCommand() {
        return TimeReport.javacCommand(runner.classPath());
    }

    // ---- AI -----------------------------------------------------------------------------------

    void explainLast() {
        if (explainPane == null || explainPane.isRunning()) {
            return;
        }
        tabs.getSelectionModel().select(explainTab);
        if (lastRun == null) {
            explainPane.showMessage(TimeReport.RUN_FIRST);
            return;
        }
        try {
            explainPane.explain(lastRun.lesson().title() + " › " + lastRun.heading(),
                    TimeExplainPrompt.build(lastRun.lesson(), lastRun.heading(), lastRun.code(), lastRun.result()));
        } catch (IllegalArgumentException tooLong) {
            explainPane.showMessage(tooLong.getMessage());
        }
    }

    boolean canExplain() {
        return explainPane != null;
    }

    // ---- state --------------------------------------------------------------------------------

    private void updateButtons() {
        boolean explaining = explainPane != null && explainPane.isRunning();
        before.setRunEnabled(compilerAvailable && !running[0]);
        after.setRunEnabled(compilerAvailable && !running[1]);
        runBoth.setDisable(!compilerAvailable || running[0] || running[1]);
        previous.setDisable(index <= 0);
        next.setDisable(index >= lessons.size() - 1);
        explain.setDisable(lastRun == null || explaining);
        if (!compilerAvailable) {
            runBoth.setTooltip(new Tooltip(TimeReport.NO_COMPILER));
        }
    }

    private double scale() {
        return presenter.isSelected() ? PRESENTER_SCALE : 1;
    }

    /** Applies presenter mode: bigger text everywhere, and the lesson list hidden. */
    private void applyScale() {
        double scale = scale();
        String size = scale == 1 ? "" : "-fx-font-size: " + scale + "em;";
        lessonPanel.setStyle(size);
        timeline.setStyle(size);
        timeline.setScale(scale);
        before.setCodeFontSize(CODE_FONT_SIZE * scale);
        after.setCodeFontSize(CODE_FONT_SIZE * scale);
        lessonList.setVisible(!presenter.isSelected());
        lessonList.setManaged(!presenter.isSelected());
        compare.requestLayout();
    }

    void onShow() {
        next.requestFocus();
        if (index >= 0) {
            lessonList.scrollIntoView(index);
        }
    }

    void togglePresenterMode() {
        presenter.setSelected(!presenter.isSelected());   // the listener saves it and rescales
    }

    void nextLesson() {
        step(1);
    }

    void previousLesson() {
        step(-1);
    }

    void runBothExamples() {
        runBoth();
    }

    void toggleUnderTheHood() {
        underTheHood.setExpanded(!underTheHood.isExpanded());
    }

    void dispose() {
        if (explainPane != null) {
            explainPane.cancel();
        }
        commandPane.dispose();
    }

    // ---- for tests ----------------------------------------------------------------------------

    /** The lesson showing, counting from 0. */
    int currentIndex() {
        return index;
    }

    String titleText() {
        return title.getText();
    }

    SnippetPane before() {
        return before;
    }

    SnippetPane after() {
        return after;
    }

    boolean isRunning() {
        return running[0] || running[1];
    }

    boolean isListShowing() {
        return lessonList.isVisible();
    }

    EraTimeline timeline() {
        return timeline;
    }

    boolean isPresenting() {
        return presenter.isSelected();
    }
}
