package com.dframework.learning.fx;

import com.dframework.core.plugin.PluginServices;
import com.dframework.fx.field.DTextField;
import com.dframework.fx.theme.FxTheme;
import com.dframework.fx.theme.FxThemeManager;
import com.dframework.learning.Exercise;
import com.dframework.learning.Exercise.Level;
import com.dframework.learning.LessonBoard;
import com.dframework.learning.LessonBoard.Command;
import com.dframework.learning.LessonBoard.Key;
import com.dframework.learning.LessonBoard.Words;
import com.dframework.learning.LessonInfo;
import com.dframework.learning.SharedIdeas;
import com.dframework.learning.SharedIdeas.Idea;
import com.dframework.learning.SharedIdeas.Place;
import com.dframework.relativity.RelativityBackground;
import com.dframework.relativity.fx.BackgroundWindow;
import com.dframework.relativity.fx.FxDrawing;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Side;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.RowConstraints;
import javafx.scene.layout.VBox;

/** A lesson, on one screen, as Swing shows it. */
final class LessonView extends BorderPane {

    private static final Map<KeyCode, Key> KEYS = Map.of(KeyCode.LEFT, Key.LEFT, KeyCode.RIGHT, Key.RIGHT, KeyCode.UP, Key.UP, KeyCode.DOWN, Key.DOWN,
            KeyCode.SPACE, Key.MOVE, KeyCode.ENTER, Key.COLOUR);

    /** For buttons that wouldn't fit in their row otherwise. */
    private static final String LESS_ROOM = "-fx-padding: 4 6 4 6;";

    private final LessonInfo info;
    /** What opens the other lessons. */
    private final PluginServices services;
    private final List<LessonBoard> boards;
    private LessonBoard board;

    private final List<ToggleButton> partButtons = new ArrayList<>();
    private final Button reset = new Button();
    private final Button elsewhere = new Button();
    private final Button howItWorks = new Button(RelativityBackground.BUTTON);
    private final Button back = new Button();
    private final Button next = new Button();
    private final Label stepLabel = new Label();
    private final Map<Level, ToggleButton> levelButtons = new EnumMap<>(Level.class);
    private final Label answerLabel = new Label();
    private final DTextField answer = new DTextField();
    private final Button check = new Button();
    private final Label title = new Label();
    private final Label text = new Label();
    private final VBox words = new VBox(title, text);
    private final FxDrawing picture = new FxDrawing((pen, w, h) -> board.paint(pen, w, h));
    private final FxDrawing side = new FxDrawing((pen, w, h) -> board.paintSide(pen, w, h));
    private final HBox first = new HBox(6);
    private final HBox ideas = new HBox(6);
    private final FlowPane commands = new FlowPane(6, 4);
    /** Never shown: it finds how wide a button is. */
    private final ToggleButton measure = new ToggleButton();
    /** The buttons' own style: less roomy when they'd otherwise need a second row. */
    private String commandStyle = "";
    private final Label keys = new Label();
    private final Consumer<FxTheme> themeListener = theme -> Platform.runLater(this::redraw);

    private BackgroundWindow background;
    private boolean updating;
    /** Whether the buttons are being measured, which can change a font, and so ask for them to be measured again. */
    private boolean fitting;

    LessonView(LessonInfo info, PluginServices services) {
        this.info = info;
        this.services = services;
        boards = info.boards().get();
        board = boards.get(0);
        reset.setText(say("reset"));
        back.setText("\u2039 " + say("back"));
        next.setText(say("next") + " \u203a");
        answerLabel.setText(say("answer") + ":");
        check.setText(say("check"));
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
        measure.setManaged(false);
        measure.setVisible(false);
        commands.setMinWidth(0);
        commands.widthProperty().addListener((o, was, now) -> fitCommands());
        keys.fontProperty().addListener((o, was, now) -> fitCommands());
        VBox foot = new VBox(6, commands, keys, measure);
        foot.setPadding(new Insets(8, 0, 0, 0));
        setBottom(foot);
        listen();
        FxThemeManager.addThemeListener(themeListener);
        refresh();
    }

    private String say(String name, Object... with) {
        return info.words().say(name, with);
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
        elsewhere.setTooltip(new Tooltip(say("elsewhere help")));
        elsewhere.setAccessibleText(say("elsewhere"));
        first.getChildren().addAll(space, whole(elsewhere), whole(reset), whole(howItWorks));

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
        first.getChildren().forEach(each -> each.setStyle(""));
        elsewhere.setText(say("elsewhere"));
        show(elsewhere, !ideasElsewhere().isEmpty());
        if (needs(first) > width) {
            for (int i = 0; i < partButtons.size(); i++) {
                if (boards.get(i) != board) {
                    partButtons.get(i).setText(String.valueOf(i + 1));
                }
            }
        }
        if (needs(first) > width) {
            elsewhere.setText(say("elsewhere short"));
        }
        // And last, with less room round the words.
        if (needs(first) > width) {
            // Just as tall as the theme makes them, so that the picture stays where it is when another part is opened.
            Insets usual = reset.getPadding();
            String tighter = "-fx-padding: " + usual.getTop() + "px 6px " + usual.getBottom() + "px 6px;";
            first.getChildren().forEach(each -> each.setStyle(tighter));
        }
        show(answerLabel, answer.isVisible());
        if (needs(ideas) > width) {
            show(answerLabel, false);
        }
    }

    /**
     * Buttons under the picture can need a second row in a narrow window. The room for the longest set is always kept, whichever part is
     * open, so the picture never changes size.
     */
    private void fitCommands() {
        double width = commands.getWidth();
        if (width <= 0 || fitting) {
            return;
        }
        fitting = true;
        int rows = 1;
        for (String style : List.of("", LESS_ROOM)) {
            commandStyle = style;
            measure.setStyle(style);
            rows = commandRows(width);
            if (rows == 1) {
                break;
            }
        }
        commands.setMinHeight(rows * Math.ceil(measure.prefHeight(-1)) + (rows - 1) * commands.getVgap());
        commandButtons().forEach(each -> each.setStyle(commandStyle));
        fitting = false;
    }

    private int commandRows(double width) {
        int most = 1;
        for (LessonBoard each : boards) {
            for (List<String> labels : each.everyCommands()) {
                int rows = 1;
                double x = 0;
                for (String label : labels) {
                    measure.setText(label);
                    measure.applyCss();
                    double wide = Math.ceil(measure.prefWidth(-1));
                    if (x > 0 && x + commands.getHgap() + wide > width) {
                        rows++;
                        x = 0;
                    }
                    x += (x > 0 ? commands.getHgap() : 0) + wide;
                }
                most = Math.max(most, rows);
            }
        }
        return most;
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
        for (LessonBoard each : boards) {
            for (Words every : each.everyWords()) {
                title.setText(every.title());
                text.setText(every.text());
                most = Math.max(most, title.prefHeight(width) + text.prefHeight(width));
            }
        }
        showWords();
        double keysMost = 0;
        for (LessonBoard each : boards) {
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
        elsewhere.setOnAction(e -> sharedIdeas().show(elsewhere, Side.BOTTOM, 0, 0));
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

    /** Opens a part, from "Same idea elsewhere" in another lesson. */
    boolean goTo(String part) {
        for (int i = 0; i < boards.size(); i++) {
            if (String.valueOf(boards.get(i).part()).equals(part)) {
                choose(i);
                return true;
            }
        }
        return false;
    }

    private List<Idea> ideasElsewhere() {
        return SharedIdeas.all().from(info.id(), services::canOpen);
    }

    /** The ideas this lesson shares, each with the parts that have it. Choosing one goes there. */
    ContextMenu sharedIdeas() {
        ContextMenu menu = new ContextMenu();
        for (Idea idea : ideasElsewhere()) {
            if (!menu.getItems().isEmpty()) {
                menu.getItems().add(new SeparatorMenuItem());
            }
            Label name = new Label(idea.name());
            name.setStyle("-fx-font-weight: bold;");
            // A heading that can't be chosen, and isn't faded as a disabled item would be.
            SeparatorMenuItem heading = new SeparatorMenuItem();
            heading.setContent(name);
            menu.getItems().add(heading);
            for (Place place : idea.places()) {
                boolean here = place.is(info.id(), board.part());
                MenuItem item = new MenuItem(here ? say("here", place.label()) : place.label());
                item.setDisable(here);
                item.setOnAction(e -> go(place));
                menu.getItems().add(item);
            }
        }
        return menu;
    }

    private void go(Place place) {
        if (place.lesson().equals(info.id())) {
            goTo(String.valueOf(place.part()));
        } else {
            services.open(place.lesson(), Map.of(SharedIdeas.PART, String.valueOf(place.part())));
        }
    }

    /** Other lessons can come and go while this one is open, as Cartridges are turned on and off. */
    void shown() {
        show(elsewhere, !ideasElsewhere().isEmpty());
        fitRows();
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
                button.setStyle(commandStyle);
                commands.getChildren().add(whole(button));
            }
        }
        for (int i = 0; i < now.size(); i++) {
            commandButtons().get(i).setSelected(now.get(i).on());
        }
    }

    void showBackground() {
        if (background == null) {
            background = new BackgroundWindow(getScene() == null ? null : getScene().getWindow(), say("background title"));
        }
        background.show(info.background().get());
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

    LessonBoard board() {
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

    Button elsewhereButton() {
        return elsewhere;
    }

    List<ToggleButton> partButtons() {
        return partButtons;
    }
}
