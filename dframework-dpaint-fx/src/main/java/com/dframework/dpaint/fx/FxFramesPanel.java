package com.dframework.dpaint.fx;

import com.dframework.dpaint.Studio;
import java.util.function.IntConsumer;
import javafx.animation.PauseTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.util.Duration;

/** An animation's frames: which one is seen, and playing them. It's only there when the picture is animated. */
final class FxFramesPanel extends HBox {

    private final Studio studio;
    private final IntConsumer go;
    private final PauseTransition pause = new PauseTransition();
    final Button play = button("Play", "Play the animation");
    final Slider slider = new Slider(1, 2, 1);
    final Label which = new Label();
    private boolean playing;
    private boolean setting;

    FxFramesPanel(Studio studio, IntConsumer go) {
        super(4);
        this.studio = studio;
        this.go = go;
        setAlignment(Pos.CENTER_LEFT);
        setPadding(new Insets(4, 8, 0, 4));
        Button back = button("\u25C0", "The frame before");
        back.setAccessibleText("The frame before");
        back.setOnAction(e -> step(-1));
        Button on = button("\u25B6", "The next frame");
        on.setAccessibleText("The next frame");
        on.setOnAction(e -> step(1));
        play.setMinWidth(54);
        play.setOnAction(e -> {
            if (playing) {
                stop();
            } else {
                playing = true;
                play.setText("Stop");
                pause();
            }
        });
        pause.setOnFinished(e -> next());
        slider.setAccessibleText("Frame");
        slider.setBlockIncrement(1);
        slider.valueProperty().addListener((o, was, now) -> {
            int frame = (int) Math.round(now.doubleValue()) - 1;
            if (!setting && frame != studio.frame()) {
                stop();
                go.accept(frame);
            }
        });
        HBox.setHgrow(slider, Priority.ALWAYS);
        which.setMinWidth(Region.USE_PREF_SIZE);
        getChildren().addAll(back, play, on, slider, which);
        refresh();
    }

    private static Button button(String words, String hint) {
        Button button = new Button(words);
        button.setTooltip(new Tooltip(hint));
        button.setMinWidth(Region.USE_PREF_SIZE);
        button.setPadding(new Insets(5, 8, 5, 8));
        return button;
    }

    private void step(int by) {
        stop();
        go.accept(studio.frame() + by);
    }

    private void pause() {
        pause.setDuration(Duration.millis(studio.picture().milliseconds(studio.frame())));
        pause.playFromStart();
    }

    private void next() {
        for (Node node = this; node != null; node = node.getParent()) {
            if (!node.isVisible()) {
                stop();   // another Cartridge is being used
                return;
            }
        }
        if (getScene() == null || getScene().getWindow() == null) {
            stop();
            return;
        }
        go.accept(studio.frame() + 1);
        pause();
    }

    boolean isPlaying() {
        return playing;
    }

    void stop() {
        pause.stop();
        playing = false;
        play.setText("Play");
    }

    void refresh() {
        int frames = studio.picture().frames();
        setVisible(frames > 1);
        setManaged(frames > 1);
        setting = true;
        slider.setMax(Math.max(2, frames));
        if (Math.round(slider.getValue()) != studio.frame() + 1) {
            slider.setValue(studio.frame() + 1);
        }
        setting = false;
        which.setText("Frame " + (studio.frame() + 1) + " of " + frames);
    }
}
