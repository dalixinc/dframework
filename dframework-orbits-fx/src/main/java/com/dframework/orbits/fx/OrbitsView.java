package com.dframework.orbits.fx;

import java.util.function.Consumer;

import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.RowConstraints;
import javafx.scene.layout.VBox;

import com.dframework.escape.EscapeSpeedInput;
import com.dframework.escape.EscapeText;
import com.dframework.escape.Planet;
import com.dframework.fx.field.DTextField;
import com.dframework.fx.theme.FxTheme;
import com.dframework.fx.theme.FxThemeManager;
import com.dframework.orbits.Orbit;
import com.dframework.orbits.OrbitBackground;
import com.dframework.orbits.OrbitDrawings;
import com.dframework.orbits.OrbitHeightInput;
import com.dframework.orbits.OrbitText;
import com.dframework.relativity.fx.BackgroundWindow;
import com.dframework.relativity.fx.FxDrawing;

/**
 * Orbits' screen, for JavaFX: the same as Swing's. At the top the planet, the height and the sideways speed when the
 * engines stop, typed or dragged; under them the circular orbital speed and escape velocity at that height, and which
 * path the speed gives; then the rocket's path round the planet and the graph of its height against time, and the
 * formulas, all on one screen with no scrolling.
 */
final class OrbitsView extends BorderPane {

    /** The speed slider moves in steps of 10 metres a second, up to 1.6 times escape velocity at the height. */
    static final int SPEED_STEP = 10;

    /** The height slider moves in steps of 10 kilometres, up to twice the planet's radius. */
    static final int HEIGHT_STEP = 10_000;

    /** How far the speed slider goes, as a multiple of escape velocity. */
    static final double SPEED_RANGE = 1.6;

    private static final String ERROR_STYLE = "-fx-text-fill: #D9534F;";

    private final ComboBox<Planet> planet = new ComboBox<>();
    private final DTextField heightField = new DTextField("400");
    private final Slider heightSlider = new Slider();
    private final DTextField speedField = new DTextField("7");
    private final Slider speedSlider = new Slider();
    private final Label speeds = new Label();
    private final Label verdict = new Label();
    private final Button toCircular = new Button(OrbitText.TO_CIRCULAR);
    private final Button toEscape = new Button(OrbitText.TO_ESCAPE);
    private final Button howItWorks = new Button(OrbitBackground.BUTTON);
    private final FxDrawing path;
    private final FxDrawing graph;
    private final Consumer<FxTheme> themeListener = theme -> Platform.runLater(this::redraw);
    private BackgroundWindow background;

    private Orbit at = new Orbit(Planet.EARTH, 400_000, 7_000);
    /** Why what's typed isn't a height or a speed, or empty while both are. */
    private String problem = "";
    private boolean updating;

    OrbitsView() {
        setPadding(new Insets(10, 12, 10, 12));

        Label intro = new Label(OrbitText.INTRO);
        intro.setWrapText(true);

        planet.getItems().setAll(Planet.values());
        planet.setValue(Planet.EARTH);
        planet.setAccessibleText(OrbitText.PLANET_LABEL);
        Label planetLabel = label(OrbitText.PLANET_LABEL, planet);
        Label heightLabel = label(OrbitText.HEIGHT_LABEL, heightField);
        heightField.setValidator(OrbitHeightInput.validator());
        heightField.setPromptText(OrbitText.HEIGHT_PROMPT);
        heightField.setPrefColumnCount(6);
        heightField.setAccessibleText(OrbitText.HEIGHT_LABEL);
        heightField.setTooltip(new Tooltip(OrbitText.HEIGHT_HELP));
        heightSlider.setAccessibleText(OrbitText.HEIGHT_LABEL);
        heightSlider.setTooltip(new Tooltip(OrbitText.HEIGHT_HELP));
        HBox.setHgrow(heightSlider, Priority.ALWAYS);
        HBox heightRow = new HBox(8, planetLabel, planet, spacer(10), heightLabel, heightField, heightSlider);
        heightRow.setAlignment(Pos.CENTER_LEFT);

        Label speedLabel = label(OrbitText.SPEED_LABEL, speedField);
        speedField.setValidator(EscapeSpeedInput.validator());
        speedField.setPromptText(OrbitText.SPEED_PROMPT);
        speedField.setPrefColumnCount(6);
        speedField.setAccessibleText(OrbitText.SPEED_LABEL);
        speedField.setTooltip(new Tooltip(OrbitText.SPEED_HELP));
        speedSlider.setAccessibleText(OrbitText.SPEED_LABEL);
        speedSlider.setTooltip(new Tooltip(OrbitText.SPEED_HELP));
        HBox.setHgrow(speedSlider, Priority.ALWAYS);
        HBox speedRow = new HBox(8, speedLabel, speedField, speedSlider);
        speedRow.setAlignment(Pos.CENTER_LEFT);

        for (Button button : new Button[] {toCircular, toEscape, howItWorks}) {
            button.setMinWidth(Button.USE_PREF_SIZE);
        }
        toCircular.setTooltip(new Tooltip(OrbitText.TO_CIRCULAR_HELP));
        toEscape.setTooltip(new Tooltip(OrbitText.TO_ESCAPE_HELP));
        howItWorks.setTooltip(new Tooltip(OrbitBackground.TITLE + ", with the formulas worked through"));
        HBox buttons = new HBox(6, toCircular, toEscape, howItWorks);
        buttons.setAlignment(Pos.CENTER_LEFT);

        speeds.setStyle("-fx-font-weight: bold; -fx-font-size: 1.1em;");
        speeds.setWrapText(true);
        verdict.setWrapText(true);

        VBox top = new VBox(6, intro, heightRow, speedRow, buttons, speeds, verdict);
        top.setPadding(new Insets(0, 0, 8, 0));

        path = new FxDrawing((pen, w, h) -> OrbitDrawings.path(pen, w, h, at));
        graph = new FxDrawing((pen, w, h) -> OrbitDrawings.heightGraph(pen, w, h, at));
        GridPane pictures = new GridPane();
        pictures.setHgap(18);
        for (int i = 0; i < 2; i++) {
            ColumnConstraints column = new ColumnConstraints();
            column.setPercentWidth(50);
            pictures.getColumnConstraints().add(column);
        }
        RowConstraints row = new RowConstraints();
        row.setPercentHeight(100);
        row.setVgrow(Priority.ALWAYS);
        pictures.getRowConstraints().add(row);
        pictures.add(path, 0, 0);
        pictures.add(graph, 1, 0);

        Label formula = new Label(OrbitText.FORMULA);
        formula.setWrapText(true);
        formula.setOpacity(0.7);
        BorderPane.setMargin(formula, new Insets(8, 0, 0, 0));

        setTop(top);
        setCenter(pictures);
        setBottom(formula);

        heightField.textProperty().addListener((o, was, now) -> typed());
        speedField.textProperty().addListener((o, was, now) -> typed());
        heightSlider.valueProperty().addListener((o, was, now) -> draggedHeight());
        speedSlider.valueProperty().addListener((o, was, now) -> draggedSpeed());
        planet.valueProperty().addListener((o, was, now) -> chosePlanet());
        toCircular.setOnAction(e -> toCircularSpeed());
        toEscape.setOnAction(e -> toEscapeVelocity());
        howItWorks.setOnAction(e -> showBackground());
        FxThemeManager.addThemeListener(themeListener);
        fitSliders();
        show(at);
    }

    private static Label label(String words, Node field) {
        Label label = new Label(words + ":");
        label.setLabelFor(field);
        label.setMinWidth(Label.USE_PREF_SIZE);
        return label;
    }

    private static Label spacer(double width) {
        Label spacer = new Label();
        spacer.setMinWidth(width);
        return spacer;
    }

    private void redraw() {
        path.draw();
        graph.draw();
    }

    private void typed() {
        if (updating) {
            return;
        }
        OrbitHeightInput.Result height = OrbitHeightInput.read(heightField.getText());
        EscapeSpeedInput.Result speed = EscapeSpeedInput.read(speedField.getText());
        if (height.isOk() && speed.isOk()) {
            problem = "";
            show(new Orbit(planet.getValue(), height.metres().orElseThrow(), speed.metresPerSecond().orElseThrow()));
            fitSliders();
        } else {
            problem = height.isOk() ? speed.problem() : height.problem();
            verdict.setStyle(ERROR_STYLE);
            verdict.setText(problem);
        }
    }

    private void draggedHeight() {
        if (updating) {
            return;
        }
        double height = Math.round(heightSlider.getValue()) * (double) HEIGHT_STEP;
        setText(heightField, OrbitText.kilometres(height));
        show(new Orbit(planet.getValue(), height, at.speed()));
        fitSpeedSlider();
    }

    private void draggedSpeed() {
        if (updating) {
            return;
        }
        Orbit dragged = at.withSpeed(Math.round(speedSlider.getValue()) * (double) SPEED_STEP);
        setText(speedField, EscapeText.kilometresPerSecond(dragged.speed()));
        show(dragged);
    }

    /** A new planet keeps the height and speed, so the same can be tried against each. */
    private void chosePlanet() {
        Orbit moved = new Orbit(planet.getValue(), at.height(), at.speed());
        if (problem.isEmpty()) {
            show(moved);
        } else {
            at = moved;
            speeds.setText(OrbitText.speeds(at));
            redraw();
        }
        fitSliders();
    }

    /** The speed becomes exactly the circular orbital speed at this height. */
    void toCircularSpeed() {
        setSpeed(at.circularSpeed());
    }

    /** The speed becomes exactly escape velocity at this height. */
    void toEscapeVelocity() {
        setSpeed(at.escapeVelocity());
    }

    private void setSpeed(double speed) {
        Orbit exactly = at.withSpeed(Math.min(Orbit.MAX_SPEED, speed));
        setText(speedField, EscapeText.kilometresPerSecond(exactly.speed()));
        if (!OrbitHeightInput.read(heightField.getText()).isOk()) {
            setText(heightField, OrbitText.kilometres(exactly.height()));
        }
        problem = "";
        show(exactly);
        fitSliders();
    }

    private void fitSliders() {
        updating = true;
        try {
            heightSlider.setMin(0);
            heightSlider.setMax(Math.round(2 * planet.getValue().radius() / HEIGHT_STEP));
            heightSlider.setBlockIncrement(10);
            heightSlider.setValue(Math.min(heightSlider.getMax(), Math.round(at.height() / HEIGHT_STEP)));
        } finally {
            updating = false;
        }
        fitSpeedSlider();
    }

    private void fitSpeedSlider() {
        updating = true;
        try {
            speedSlider.setMin(0);
            speedSlider.setMax(Math.round(SPEED_RANGE * at.escapeVelocity() / SPEED_STEP));
            speedSlider.setBlockIncrement(10);
            speedSlider.setValue(Math.min(speedSlider.getMax(), Math.round(at.speed() / SPEED_STEP)));
        } finally {
            updating = false;
        }
    }

    private void setText(DTextField field, String text) {
        updating = true;
        try {
            field.setText(text);
        } finally {
            updating = false;
        }
    }

    private void show(Orbit orbit) {
        at = orbit;
        speeds.setText(OrbitText.speeds(orbit));
        verdict.setStyle("");
        verdict.setText(OrbitText.verdict(orbit));
        if (background != null && background.isShowing()) {
            background.show(OrbitBackground.sections(at));
        }
        redraw();
    }

    /** Opens How it works, or brings it to the front, for the planet, height and speed shown. */
    void showBackground() {
        if (background == null) {
            background = new BackgroundWindow(getScene() == null ? null : getScene().getWindow(), OrbitBackground.TITLE);
        }
        background.show(OrbitBackground.sections(at));
        background.open();
    }

    void dispose() {
        FxThemeManager.removeThemeListener(themeListener);
        if (background != null) {
            background.close();
            background = null;
        }
    }

    BackgroundWindow background() {
        return background;
    }

    Button howItWorksButton() {
        return howItWorks;
    }

    Button toCircularButton() {
        return toCircular;
    }

    Button toEscapeButton() {
        return toEscape;
    }

    Orbit at() {
        return at;
    }

    ComboBox<Planet> planetBox() {
        return planet;
    }

    DTextField heightField() {
        return heightField;
    }

    DTextField speedField() {
        return speedField;
    }

    Slider heightSlider() {
        return heightSlider;
    }

    Slider speedSlider() {
        return speedSlider;
    }

    String speedsText() {
        return speeds.getText();
    }

    String verdictText() {
        return verdict.getText();
    }

    /** Why what's typed isn't a height or a speed, or empty if both are. */
    String problemText() {
        return problem;
    }
}
