package com.dframework.relativity.fx;

import java.util.function.Consumer;

import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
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
import javafx.util.Duration;

import com.dframework.fx.field.DTextField;
import com.dframework.fx.theme.FxTheme;
import com.dframework.fx.theme.FxThemeManager;
import com.dframework.relativity.Drawings;
import com.dframework.relativity.Relativity;
import com.dframework.relativity.RelativityBackground;
import com.dframework.relativity.RelativityText;
import com.dframework.relativity.SpeedInput;

/**
 * Special Relativity's screen, for JavaFX: the same as Swing's. At the top the speed, typed or dragged, with the
 * Lorentz factor and the speed in metres a second; under it the rocket at rest and moving, the two clocks, and the
 * two graphs, all on one screen with no scrolling.
 */
final class RelativityView extends BorderPane {

    /** Where the slider stops: 0 to 0.999, in thousandths. Typing goes closer to 1. */
    static final int SLIDER_STEPS = 1000;

    private static final String ERROR_STYLE = "-fx-text-fill: #D9534F;";

    private final DTextField speedField = new DTextField("0.8");
    private final Slider slider = new Slider(0, SLIDER_STEPS - 1, 800);
    private final Label factor = new Label();
    private final Label speed = new Label();
    private final Button restart = new Button(RelativityText.RESTART_CLOCKS);
    private final Button howItWorks = new Button(RelativityBackground.BUTTON);
    private BackgroundWindow background;
    private final FxDrawing length;
    private final FxDrawing clocks;
    private final FxDrawing lengthGraph;
    private final FxDrawing timeGraph;
    private final Timeline tick;
    private final Consumer<FxTheme> themeListener = theme -> Platform.runLater(this::redraw);

    private Relativity at = new Relativity(0.8);
    private Relativity showing = at;
    private long clocksStarted = System.nanoTime();
    private double restSecondsWhenStopped;
    private boolean updating;

    RelativityView() {
        setPadding(new Insets(10, 12, 10, 12));

        // The pane above already shows the name; this says what to do.
        Label intro = new Label(RelativityText.INTRO);
        intro.setWrapText(true);

        Label speedLabel = new Label(RelativityText.SPEED_LABEL + ":");
        speedLabel.setLabelFor(speedField);
        speedLabel.setMinWidth(Label.USE_PREF_SIZE);
        speedField.setValidator(SpeedInput.validator());
        speedField.setPromptText(RelativityText.SPEED_PROMPT);
        speedField.setPrefColumnCount(8);
        speedField.setAccessibleText(RelativityText.SPEED_LABEL);
        speedField.setTooltip(new Tooltip(RelativityText.SPEED_HELP));
        slider.setBlockIncrement(10);
        slider.setAccessibleText(RelativityText.SPEED_LABEL);
        slider.setTooltip(new Tooltip(RelativityText.SPEED_HELP));
        HBox.setHgrow(slider, Priority.ALWAYS);
        restart.setMinWidth(Button.USE_PREF_SIZE);
        howItWorks.setMinWidth(Button.USE_PREF_SIZE);
        howItWorks.setTooltip(new Tooltip(RelativityBackground.TITLE + ", with the equations and the Lorentz factor"));
        HBox speedRow = new HBox(8, speedLabel, speedField, slider, restart, howItWorks);
        speedRow.setAlignment(Pos.CENTER_LEFT);

        factor.setStyle("-fx-font-weight: bold; -fx-font-size: 1.15em;");
        factor.setMinWidth(Label.USE_PREF_SIZE);
        // The speed, or, while what's typed isn't one, why, on as many lines as it takes: the pictures keep the
        // last speed until it is one.
        speed.setWrapText(true);
        HBox numbers = new HBox(14, factor, speed);
        numbers.setAlignment(Pos.CENTER_LEFT);

        VBox top = new VBox(6, intro, speedRow, numbers);
        top.setPadding(new Insets(0, 0, 8, 0));

        length = new FxDrawing((pen, w, h) -> Drawings.length(pen, w, h, at));
        clocks = new FxDrawing((pen, w, h) -> Drawings.clocks(pen, w, h, at, restSeconds()));
        lengthGraph = new FxDrawing((pen, w, h) -> Drawings.lengthGraph(pen, w, h, at));
        timeGraph = new FxDrawing((pen, w, h) -> Drawings.timeGraph(pen, w, h, at));
        GridPane pictures = new GridPane();
        pictures.setHgap(18);
        pictures.setVgap(12);
        for (int i = 0; i < 2; i++) {
            ColumnConstraints column = new ColumnConstraints();
            column.setPercentWidth(50);
            pictures.getColumnConstraints().add(column);
            RowConstraints row = new RowConstraints();
            row.setPercentHeight(50);
            row.setVgrow(Priority.ALWAYS);
            pictures.getRowConstraints().add(row);
        }
        pictures.add(length, 0, 0);
        pictures.add(clocks, 1, 0);
        pictures.add(lengthGraph, 0, 1);
        pictures.add(timeGraph, 1, 1);

        Label note = new Label(RelativityText.GRAPHS_NOTE);
        note.setWrapText(true);
        note.setOpacity(0.7);
        BorderPane.setMargin(note, new Insets(8, 0, 0, 0));

        setTop(top);
        setCenter(pictures);
        setBottom(note);

        speedField.textProperty().addListener((o, was, now) -> typed());
        slider.valueProperty().addListener((o, was, now) -> dragged());
        restart.setOnAction(e -> restartClocks());
        howItWorks.setOnAction(e -> showBackground());
        tick = new Timeline(new KeyFrame(Duration.millis(40), e -> clocks.draw()));
        tick.setCycleCount(Animation.INDEFINITE);
        FxThemeManager.addThemeListener(themeListener);
        show(at);
    }

    private void redraw() {
        length.draw();
        clocks.draw();
        lengthGraph.draw();
        timeGraph.draw();
    }

    private void typed() {
        if (updating) {
            return;
        }
        SpeedInput.Result result = SpeedInput.read(speedField.getText());
        if (result.isOk()) {
            Relativity typed = result.relativity().orElseThrow();
            updating = true;
            try {
                slider.setValue(Math.min(SLIDER_STEPS - 1, Math.round(typed.speed() * SLIDER_STEPS)));
            } finally {
                updating = false;
            }
            show(typed);
        } else {
            showing = null;
            speed.setStyle(ERROR_STYLE);
            speed.setText(result.problem());
        }
    }

    private void dragged() {
        if (updating) {
            return;
        }
        Relativity dragged = new Relativity(Math.round(slider.getValue()) / (double) SLIDER_STEPS);
        updating = true;
        try {
            speedField.setText(RelativityText.fraction(dragged.speed()));
        } finally {
            updating = false;
        }
        show(dragged);
    }

    /** Shows everything at {@code relativity}'s speed, and starts the clocks again from 0. */
    private void show(Relativity relativity) {
        at = relativity;
        showing = relativity;
        factor.setText(RelativityText.lorentzFactor(at));
        speed.setStyle("");
        speed.setText(RelativityText.speed(at));
        restartClocks();
        if (background != null && background.isShowing()) {
            background.show(at);
        }
        length.draw();
        lengthGraph.draw();
        timeGraph.draw();
    }

    /** Opens How it works, or brings it to the front, at the speed shown. */
    void showBackground() {
        if (background == null) {
            background = new BackgroundWindow(getScene() == null ? null : getScene().getWindow());
        }
        background.show(at);
        background.open();
    }

    /** The How it works window, once opened. */
    BackgroundWindow background() {
        return background;
    }

    Button howItWorksButton() {
        return howItWorks;
    }

    void restartClocks() {
        clocksStarted = System.nanoTime();
        restSecondsWhenStopped = 0;
        clocks.draw();
    }

    private boolean running() {
        return tick.getStatus() == Animation.Status.RUNNING;
    }

    /** How long the clock at rest has run, in seconds. */
    double restSeconds() {
        return running() ? (System.nanoTime() - clocksStarted) / 1e9 : restSecondsWhenStopped;
    }

    /** The clocks run only while the screen is shown. */
    void startClocks() {
        if (!running()) {
            clocksStarted = System.nanoTime() - (long) (restSecondsWhenStopped * 1e9);
            tick.play();
        }
    }

    void stopClocks() {
        if (running()) {
            restSecondsWhenStopped = restSeconds();
            tick.stop();
        }
    }

    void dispose() {
        stopClocks();
        FxThemeManager.removeThemeListener(themeListener);
        if (background != null) {
            background.close();
            background = null;
        }
    }

    boolean clocksRunning() {
        return running();
    }

    Relativity at() {
        return at;
    }

    DTextField speedField() {
        return speedField;
    }

    Slider slider() {
        return slider;
    }

    String factorText() {
        return factor.getText();
    }

    String speedText() {
        return speed.getText();
    }

    /** Why what's typed isn't a speed, or empty if it is one. */
    String problemText() {
        return showing == null ? speed.getText() : "";
    }
}
