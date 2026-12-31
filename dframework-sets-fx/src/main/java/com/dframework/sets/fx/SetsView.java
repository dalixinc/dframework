package com.dframework.sets.fx;

import com.dframework.fx.field.DTextField;
import com.dframework.fx.theme.FxTheme;
import com.dframework.fx.theme.FxThemeManager;
import com.dframework.learning.Exercise;
import com.dframework.learning.Exercise.Level;
import com.dframework.relativity.RelativityBackground;
import com.dframework.relativity.fx.BackgroundWindow;
import com.dframework.relativity.fx.FxDrawing;
import com.dframework.sets.Board;
import com.dframework.sets.Board.Command;
import com.dframework.sets.Board.Key;
import com.dframework.sets.Board.Words;
import com.dframework.sets.SetsInfo;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.RowConstraints;
import javafx.scene.layout.VBox;

/** Sets and Numbers, on one screen, as Swing shows it. */
final class SetsView extends BorderPane {

    private static final Map<KeyCode, Key> KEYS = Map.of(KeyCode.LEFT, Key.LEFT, KeyCode.RIGHT, Key.RIGHT, KeyCode.UP, Key.UP, KeyCode.DOWN, Key.DOWN,
            KeyCode.SPACE, Key.MOVE, KeyCode.ENTER, Key.COLOUR);

    private final List<Board> boards = Board.all();
    private Board board = boards.get(0);

    private final List<ToggleButton> partButtons = new ArrayList<>();
    private final Button reset = new Button(say("reset"));
    private final Button howItWorks = new Button(RelativityBackground.BUTTON);
    private final Button back = new Button("\u2039 " + say("back"));
    private final Button next = new Button(say("next") + " \u203a");
    private final Label stepLabel = new Label();
    private final Map<Level, ToggleButton> levelButtons = new EnumMap<>(Level.class);
    private final Label answerLabel = new Label(say("answer") + ":");
    private final DTextField answer = new DTextField();
    private final Button check = new Button(say("check"));
    private final Label title = new Label();
    private final Label text = new Label();
    private final VBox words = new VBox(title, text);
    private final FxDrawing picture = new FxDrawing((pen, w, h) -> board.paint(pen, w, h));
    private final FxDrawing side = new FxDrawing((pen, w, h) -> board.paintSide(pen, w, h));
    private final HBox first = new HBox(6);
    private final HBox ideas = new HBox(6);
    private final HBox commands = new HBox(6);
    private final Label keys = new Label();
    private final Consumer<FxTheme> themeListener = theme -> Platform.runLater(this::redraw);

    private BackgroundWindow background;
    private boolean updating;

    SetsView() {
        setPadding(new Insets(10, 12, 10, 12));
        // Bigger than the rest of DFramework, so it can be read in a recording.
        title.setStyle("-fx-font-size: 1.375em; -fx-font-weight: bold;");
        for (Region each : List.of(text, picture, side)) {
            each.setStyle("-fx-font-size: 1.25em;");
        }
        title.setWrapText(true);
        text.setWrapText(true);
        keys.setWrapText(true);
        keys.setOpacity(0.75);

        setTop(top());
        setCenter(pictures());
        VBox foot = new VBox(6, commands, keys);
        foot.setPadding(new Insets(8, 0, 0, 0));
        setBottom(foot);
        listen();
        FxThemeManager.addThemeListener(themeListener);
        refresh();
    }

    private static String say(String name, Object... with) {
        return Board.WORDS.say(name, with);
    }

    // ---- laying out -------------------------------------------------------------------------

    private Node top() {
        first.setMinWidth(0);
        first.widthProperty().addListener((o, was, now) -> fitRows());
        first.setAlignment(Pos.CENTER_LEFT);
        for (int i = 0; i < boards.size(); i++) {
            int part = i;
            ToggleButton button = new ToggleButton(partName(i));
            button.setTooltip(new Tooltip(partName(i) + ". " + say("part help")));
            button.setAccessibleText(partName(i));
            button.setOnAction(e -> choose(part));
            partButtons.add(button);
            first.getChildren().add(whole(button));
        }
        Region space = new Region();
        HBox.setHgrow(space, Priority.ALWAYS);
        reset.setTooltip(new Tooltip(say("reset help")));
        first.getChildren().addAll(space, whole(reset), whole(howItWorks));

        ideas.setMinWidth(0);
        ideas.getChildren().addAll(whole(back), whole(stepLabel), whole(next));
        ideas.setAlignment(Pos.CENTER_LEFT);
        Label exercises = new Label(say("exercises") + ":");
        exercises.setPadding(new Insets(0, 0, 0, 14));
        ideas.getChildren().add(whole(exercises));
        for (Level level : Level.values()) {
            ToggleButton button = new ToggleButton(level.label());
            button.setTooltip(new Tooltip(say("exercise help")));
            button.setOnAction(e -> pick(level));
            levelButtons.put(level, button);
            ideas.getChildren().add(whole(button));
        }
        answer.setPrefColumnCount(8);
        answer.setMinWidth(60);
        answer.setAccessibleText(say("answer"));
        answerLabel.setLabelFor(answer);
        ideas.getChildren().addAll(whole(answerLabel), answer, whole(check));

        // As tall as the longest words at this width, so the picture never moves or changes size.
        Runnable fit = () -> words.setMinHeight(room(words.getWidth()));
        words.widthProperty().addListener((o, was, now) -> fit.run());
        title.fontProperty().addListener((o, was, now) -> fit.run());
        text.fontProperty().addListener((o, was, now) -> fit.run());

        VBox top = new VBox(8, first, ideas, words);
        top.setPadding(new Insets(0, 0, 8, 0));
        return top;
    }

    /** Never shortens what it says. */
    private String partName(int part) {
        return part + 1 + ". " + boards.get(part).title();
    }

    /** In a narrow window, the parts that aren't open are only their numbers, and the answer has no name in front of it. */
    private void fitRows() {
        double width = first.getWidth();
        if (width <= 0) {
            return;
        }
        for (int i = 0; i < partButtons.size(); i++) {
            partButtons.get(i).setText(partName(i));
        }
        if (needs(first) > width) {
            for (int i = 0; i < partButtons.size(); i++) {
                if (boards.get(i) != board) {
                    partButtons.get(i).setText(String.valueOf(i + 1));
                }
            }
        }
        show(answerLabel, answer.isVisible());
        if (needs(ideas) > width) {
            show(answerLabel, false);
        }
    }

    private static double needs(HBox row) {
        double needs = -row.getSpacing();
        for (Node each : row.getChildren()) {
            if (each.isManaged()) {
                each.applyCss();
                needs += row.getSpacing() + each.prefWidth(-1);
            }
        }
        return needs;
    }

    private static Region whole(Region region) {
        region.setMinWidth(Region.USE_PREF_SIZE);
        return region;
    }

    private double room(double width) {
        if (width <= 0) {
            return 0;
        }
        double most = 0;
        for (Board each : boards) {
            for (Words every : each.everyWords()) {
                title.setText(every.title());
                text.setText(every.text());
                most = Math.max(most, title.prefHeight(width) + text.prefHeight(width));
            }
        }
        showWords();
        double keysMost = 0;
        for (Board each : boards) {
            for (String line : each.everyKeys()) {
                keys.setText(line);
                keysMost = Math.max(keysMost, keys.prefHeight(width));
            }
        }
        keys.setText(board.keys());
        keys.setMinHeight(Math.ceil(keysMost));
        return Math.ceil(most) + 1;
    }

    private Node pictures() {
        GridPane both = new GridPane();
        both.setHgap(18);
        for (int percent : new int[] {62, 38}) {
            ColumnConstraints column = new ColumnConstraints();
            column.setPercentWidth(percent);
            both.getColumnConstraints().add(column);
        }
        RowConstraints row = new RowConstraints();
        row.setPercentHeight(100);
        row.setVgrow(Priority.ALWAYS);
        both.getRowConstraints().add(row);
        both.add(picture, 0, 0);
        both.add(side, 1, 0);
        picture.setFocusTraversable(true);
        picture.setMinHeight(100);
        side.setMinHeight(100);
        return both;
    }

    // ---- what they do -----------------------------------------------------------------------

    private void listen() {
        reset.setOnAction(e -> reset());
        howItWorks.setOnAction(e -> showBackground());
        back.setOnAction(e -> act(() -> board.back()));
        next.setOnAction(e -> nextIdea());
        check.setOnAction(e -> check());
        answer.setOnAction(e -> check());
        answer.textProperty().addListener((o, was, now) -> {
            if (!updating) {
                act(() -> board.practice().type(now));
            }
        });
        // The canvas doesn't fill its corners, so the whole panel takes the mouse.
        picture.setPickOnBounds(true);
        picture.setOnMousePressed(e -> {
            if (e.getButton() == MouseButton.PRIMARY) {
                picture.requestFocus();
                act(() -> board.press(e.getX(), e.getY()));
            }
        });
        picture.setOnMouseDragged(e -> {
            if (e.getButton() == MouseButton.PRIMARY) {
                board.drag(e.getX(), e.getY());
                picture.draw();
            }
        });
        picture.setOnMouseReleased(e -> {
            if (e.getButton() == MouseButton.PRIMARY) {
                act(() -> board.release(e.getX(), e.getY()));
            }
        });
        picture.setOnKeyPressed(e -> {
            Key key = KEYS.get(e.getCode());
            if (key != null) {
                act(() -> board.key(key));
                e.consume();
            }
        });
        picture.focusedProperty().addListener((o, was, now) -> {
            boards.forEach(each -> each.focus(now));
            picture.draw();
        });
    }

    private void act(Runnable what) {
        what.run();
        refresh();
    }

    void choose(int part) {
        act(() -> board = boards.get(part));
    }

    void nextPart() {
        choose((boards.indexOf(board) + 1) % boards.size());
    }

    void nextIdea() {
        act(() -> board.next());
    }

    void reset() {
        act(() -> board.reset());
    }

    void pick(Level level) {
        act(() -> board.pick(level));
        if (answer.isVisible()) {
            answer.requestFocus();
        }
    }

    void check() {
        act(() -> board.check());
    }

    private static void show(Node node, boolean shown) {
        node.setVisible(shown);
        node.setManaged(shown);
    }

    private void showWords() {
        title.setText(board.words().title());
        text.setText(board.words().text());
    }

    private void refresh() {
        updating = true;
        try {
            for (int i = 0; i < partButtons.size(); i++) {
                partButtons.get(i).setSelected(boards.get(i) == board);
            }
            Optional<Exercise> exercise = board.practice().now();
            levelButtons.forEach((level, button) -> button.setSelected(exercise.isPresent() && exercise.get().level() == level));
            back.setDisable(!board.canGoBack());
            next.setDisable(!board.canGoOn());
            stepLabel.setText(board.stepText());
            boolean number = exercise.isPresent() && exercise.get().typed();
            show(answer, number);
            show(check, exercise.isPresent());
            fitRows();
            if (!board.practice().typed().equals(answer.getText())) {
                answer.setText(board.practice().typed());
            }
            showWords();
            keys.setText(board.keys());
            picture.setAccessibleText(board.title() + ". " + board.keys());
            picture.setAccessibleHelp(board.describe());
            showCommands();
        } finally {
            updating = false;
        }
        redraw();
    }

    private void redraw() {
        picture.draw();
        side.draw();
    }

    /** Keeps the buttons there are if they're still the right ones, so the one that was pressed keeps the focus. */
    private void showCommands() {
        List<Command> now = board.commands();
        if (!now.stream().map(Command::label).toList().equals(commandButtons().stream().map(ButtonBase::getText).toList())) {
            commands.getChildren().clear();
            for (int i = 0; i < now.size(); i++) {
                int which = i;
                ToggleButton button = new ToggleButton(now.get(i).label());
                button.setTooltip(new Tooltip(now.get(i).help()));
                button.setOnAction(e -> act(() -> board.commands().get(which).run().run()));
                commands.getChildren().add(whole(button));
            }
        }
        for (int i = 0; i < now.size(); i++) {
            commandButtons().get(i).setSelected(now.get(i).on());
        }
    }

    void showBackground() {
        if (background == null) {
            background = new BackgroundWindow(getScene() == null ? null : getScene().getWindow(), SetsInfo.BACKGROUND_TITLE);
        }
        background.show(Board.background());
        background.open();
    }

    /** Closes How it works and stops following the theme, when the screen goes. */
    void dispose() {
        FxThemeManager.removeThemeListener(themeListener);
        if (background != null) {
            background.close();
            background = null;
        }
    }

    // ---- for the tests ----------------------------------------------------------------------

    Board board() {
        return board;
    }

    List<ToggleButton> commandButtons() {
        return commands.getChildren().stream().map(ToggleButton.class::cast).toList();
    }

    FxDrawing picture() {
        return picture;
    }

    FxDrawing side() {
        return side;
    }

    DTextField answer() {
        return answer;
    }

    String wordsText() {
        return title.getText() + "\n" + text.getText();
    }

    List<ToggleButton> partButtons() {
        return partButtons;
    }
}
