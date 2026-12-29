package com.dframework.dvisualiser.fx;

import com.dframework.dvisualiser.Graph;
import com.dframework.dvisualiser.Help;
import com.dframework.dvisualiser.Waves;
import com.dframework.kb.fx.FxHelpWindow;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.control.Spinner;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.util.Duration;

/** Sine waves added together, one at a time: what to add on the left, and their graph on the right. */
final class FxFourierView extends BorderPane {

    /** How long each sine wave is looked at before the next, while it's playing. */
    static final int STEP_MILLIS = 400;

    private final Waves waves;
    final ComboBox<Waves.Shape> shape = new ComboBox<>();
    final Slider slider;
    final Spinner<Integer> count;
    final Button play = new Button("Play");
    final CheckBox each = new CheckBox("Show each sine wave");
    final CheckBox target = new CheckBox("Show the shape they're making");
    final Label formula = FxEquationsView.words("");
    final Label note = FxEquationsView.words("");
    final Timeline timer = new Timeline(new KeyFrame(Duration.millis(STEP_MILLIS), e -> addOne()));
    private final FxGraphPane picture = new FxGraphPane(dark -> { });
    private boolean setting;
    Graph graph;

    FxFourierView(Waves waves) {
        this.waves = waves;
        slider = new Slider(1, Waves.MOST, waves.count());
        count = new Spinner<>(1, Waves.MOST, waves.count());
        count.setEditable(true);
        count.setPrefWidth(80);
        count.setMinWidth(80);
        shape.getItems().setAll(Waves.Shape.values());
        shape.setValue(waves.shape());
        shape.setMaxWidth(Double.MAX_VALUE);
        shape.setAccessibleText("Shape");
        slider.setAccessibleText("How many sine waves");
        slider.setBlockIncrement(1);
        count.setAccessibleText("How many sine waves");
        play.setTooltip(new Tooltip("Add the sine waves one at a time"));
        each.setSelected(waves.isEachShown());
        target.setSelected(waves.isTargetShown());
        timer.setCycleCount(Animation.INDEFINITE);

        shape.valueProperty().addListener((o, was, now) -> {
            waves.setShape(now);
            refresh();
        });
        slider.valueProperty().addListener((o, was, now) -> setCount((int) Math.round(now.doubleValue())));
        count.valueProperty().addListener((o, was, now) -> {
            if (now != null) {
                setCount(now);
            }
        });
        each.selectedProperty().addListener((o, was, now) -> {
            waves.setEachShown(now);
            refresh();
        });
        target.selectedProperty().addListener((o, was, now) -> {
            waves.setTargetShown(now);
            refresh();
        });
        play.setOnAction(e -> playOrStop());
        // It doesn't go on playing behind another screen.
        sceneProperty().addListener((o, was, now) -> {
            if (now == null) {
                stop();
            }
        });

        HBox many = new HBox(6, slider, count);
        many.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(slider, Priority.ALWAYS);
        Region space = new Region();
        HBox.setHgrow(space, Priority.ALWAYS);
        HBox head = new HBox(6, FxEquationsView.heading("Shape"), space, FxHelpWindow.button(Help.DECK));
        head.setAlignment(Pos.CENTER_LEFT);
        setCenter(FxEquationsView.besideGraph(FxEquationsView.scrolled(FxEquationsView.column(head,
                shape, FxEquationsView.heading("How many sine waves"), many, play, each, target,
                FxEquationsView.heading("The sum"), formula, FxEquationsView.heading("What to notice"), note)), picture));
        refresh();
    }

    /** Adds the sine waves one at a time, from the first if they're all there already, or stops. */
    void playOrStop() {
        if (timer.getStatus() == Animation.Status.RUNNING) {
            stop();
            return;
        }
        if (waves.count() == Waves.MOST) {
            setCount(1);
        }
        timer.play();
        play.setText("Stop");
    }

    void stop() {
        timer.stop();
        play.setText("Play");
    }

    private void addOne() {
        setCount(waves.count() + 1);
        if (waves.count() == Waves.MOST) {
            stop();
        }
    }

    private void setCount(int wanted) {
        if (setting) {
            return;
        }
        setting = true;
        waves.setCount(wanted);
        slider.setValue(waves.count());
        count.getValueFactory().setValue(waves.count());
        setting = false;
        refresh();
    }

    private void refresh() {
        graph = waves.graph();
        formula.setText(waves.formula());
        note.setText(waves.shape().note());
        picture.show(graph);
    }
}
