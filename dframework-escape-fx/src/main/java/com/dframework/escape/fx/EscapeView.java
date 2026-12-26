package com.dframework.escape.fx;

import java.util.function.Consumer;

import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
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

import com.dframework.escape.EscapeBackground;
import com.dframework.escape.EscapeDrawings;
import com.dframework.escape.EscapeText;
import com.dframework.escape.Launch;
import com.dframework.escape.Planet;
import com.dframework.escape.EscapeSpeedInput;
import com.dframework.fx.field.DTextField;
import com.dframework.fx.theme.FxTheme;
import com.dframework.fx.theme.FxThemeManager;
import com.dframework.relativity.fx.BackgroundWindow;
import com.dframework.relativity.fx.FxDrawing;

/**
 * Escape Velocity's screen, for JavaFX: the same as Swing's. At the top the planet and the speed when the engines
 * stop, typed or dragged; under them the planet's escape velocity and what happens at that speed; then the
 * rocket's path and the graph of its height against time, and the formula, all on one screen with no scrolling.
 */
final class EscapeView extends BorderPane {

    /** The slider moves in steps of 10 metres a second, up to twice the planet's escape velocity. */
    static final int SLIDER_STEP = 10;

    private static final String ERROR_STYLE = "-fx-text-fill: #D9534F;";

    private final ComboBox<Planet> planet = new ComboBox<>();
    private final DTextField speedField = new DTextField("8");
    private final Slider slider = new Slider();
    private final Label escapeVelocity = new Label();
    private final Label verdict = new Label();
    private final Button toEscape = new Button(EscapeText.TO_ESCAPE_VELOCITY);
    private final Button howItWorks = new Button(EscapeBackground.BUTTON);
    private final FxDrawing path;
    private final FxDrawing graph;
    private final Consumer<FxTheme> themeListener = theme -> Platform.runLater(this::redraw);
    private BackgroundWindow background;

    private Launch at = new Launch(Planet.EARTH, 8_000);
    /** The launch shown, or null while what's typed isn't a speed. */
    private Launch showing = at;
    private boolean updating;

    EscapeView() {
        setPadding(new Insets(10, 12, 10, 12));

        Label intro = new Label(EscapeText.INTRO);
        intro.setWrapText(true);

        planet.getItems().setAll(Planet.values());
        planet.setValue(Planet.EARTH);
        planet.setAccessibleText(EscapeText.PLANET_LABEL);
        Label planetLabel = new Label(EscapeText.PLANET_LABEL + ":");
        planetLabel.setLabelFor(planet);
        planetLabel.setMinWidth(Label.USE_PREF_SIZE);
        Label speedLabel = new Label(EscapeText.SPEED_LABEL + ":");
        speedLabel.setLabelFor(speedField);
        speedLabel.setMinWidth(Label.USE_PREF_SIZE);
        speedField.setValidator(EscapeSpeedInput.validator());
        speedField.setPromptText(EscapeText.SPEED_PROMPT);
        speedField.setPrefColumnCount(6);
        speedField.setAccessibleText(EscapeText.SPEED_LABEL);
        speedField.setTooltip(new Tooltip(EscapeText.SPEED_HELP));
        HBox choices = new HBox(8, planetLabel, planet, spacer(10), speedLabel, speedField);
        choices.setAlignment(Pos.CENTER_LEFT);

        slider.setAccessibleText(EscapeText.SPEED_LABEL);
        slider.setTooltip(new Tooltip(EscapeText.SPEED_HELP));
        HBox.setHgrow(slider, Priority.ALWAYS);
        toEscape.setMinWidth(Button.USE_PREF_SIZE);
        toEscape.setTooltip(new Tooltip(EscapeText.TO_ESCAPE_VELOCITY_HELP));
        howItWorks.setMinWidth(Button.USE_PREF_SIZE);
        howItWorks.setTooltip(new Tooltip(EscapeBackground.TITLE + ", with the formula worked through"));
        HBox sliderRow = new HBox(8, slider, toEscape, howItWorks);
        sliderRow.setAlignment(Pos.CENTER_LEFT);

        escapeVelocity.setStyle("-fx-font-weight: bold; -fx-font-size: 1.15em;");
        escapeVelocity.setWrapText(true);
        verdict.setWrapText(true);

        VBox top = new VBox(6, intro, choices, sliderRow, escapeVelocity, verdict);
        top.setPadding(new Insets(0, 0, 8, 0));

        path = new FxDrawing((pen, w, h) -> EscapeDrawings.path(pen, w, h, at));
        graph = new FxDrawing((pen, w, h) -> EscapeDrawings.heightGraph(pen, w, h, at));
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

        Label formula = new Label(EscapeText.FORMULA);
        formula.setWrapText(true);
        formula.setOpacity(0.7);
        BorderPane.setMargin(formula, new Insets(8, 0, 0, 0));

        setTop(top);
        setCenter(pictures);
        setBottom(formula);

        speedField.textProperty().addListener((o, was, now) -> typed());
        slider.valueProperty().addListener((o, was, now) -> dragged());
        planet.valueProperty().addListener((o, was, now) -> chosePlanet());
        toEscape.setOnAction(e -> toEscapeVelocity());
        howItWorks.setOnAction(e -> showBackground());
        FxThemeManager.addThemeListener(themeListener);
        fitSlider();
        show(at);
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
        EscapeSpeedInput.Result result = EscapeSpeedInput.read(speedField.getText());
        if (result.isOk()) {
            Launch typed = result.launch(planet.getValue());
            moveSlider(typed.speed());
            show(typed);
        } else {
            showing = null;
            verdict.setStyle(ERROR_STYLE);
            verdict.setText(result.problem());
        }
    }

    private void dragged() {
        if (updating) {
            return;
        }
        Launch dragged = new Launch(planet.getValue(), Math.round(slider.getValue()) * (double) SLIDER_STEP);
        setField(dragged.speed());
        show(dragged);
    }

    /** A new planet keeps the speed, so the same speed can be tried against each. */
    private void chosePlanet() {
        fitSlider();
        Launch moved = new Launch(planet.getValue(), at.speed());
        if (showing != null) {
            show(moved);
        } else {
            at = moved;
            escapeVelocity.setText(EscapeText.escapeVelocity(planet.getValue()));
            redraw();
        }
    }

    /** The speed becomes exactly the planet's escape velocity. */
    void toEscapeVelocity() {
        Launch exactly = new Launch(planet.getValue(), planet.getValue().escapeVelocity());
        setField(exactly.speed());
        moveSlider(exactly.speed());
        show(exactly);
    }

    private void fitSlider() {
        updating = true;
        try {
            slider.setMin(0);
            slider.setMax(Math.round(2 * planet.getValue().escapeVelocity() / SLIDER_STEP));
            slider.setBlockIncrement(10);
        } finally {
            updating = false;
        }
        moveSlider(at.speed());
    }

    private void moveSlider(double speed) {
        updating = true;
        try {
            slider.setValue(Math.min(slider.getMax(), Math.round(speed / SLIDER_STEP)));
        } finally {
            updating = false;
        }
    }

    private void setField(double speed) {
        updating = true;
        try {
            speedField.setText(EscapeText.kilometresPerSecond(speed));
        } finally {
            updating = false;
        }
    }

    private void show(Launch launch) {
        at = launch;
        showing = launch;
        escapeVelocity.setText(EscapeText.escapeVelocity(launch.planet()));
        verdict.setStyle("");
        verdict.setText(EscapeText.verdict(launch));
        if (background != null && background.isShowing()) {
            background.show(EscapeBackground.sections(at));
        }
        redraw();
    }

    /** Opens How it works, or brings it to the front, for the planet and speed shown. */
    void showBackground() {
        if (background == null) {
            background = new BackgroundWindow(getScene() == null ? null : getScene().getWindow(), EscapeBackground.TITLE);
        }
        background.show(EscapeBackground.sections(at));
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

    Button toEscapeButton() {
        return toEscape;
    }

    Launch at() {
        return at;
    }

    ComboBox<Planet> planetBox() {
        return planet;
    }

    DTextField speedField() {
        return speedField;
    }

    Slider slider() {
        return slider;
    }

    String escapeVelocityText() {
        return escapeVelocity.getText();
    }

    String verdictText() {
        return verdict.getText();
    }

    /** Why what's typed isn't a speed, or empty if it is one. */
    String problemText() {
        return showing == null ? verdict.getText() : "";
    }
}
