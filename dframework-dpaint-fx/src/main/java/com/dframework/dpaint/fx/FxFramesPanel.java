package com.dframework.dpaint.fx;

import com.dframework.dpaint.Player;
import com.dframework.dpaint.Studio;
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

/** An animation's frames: which one is seen, playing them, and adding, moving and deleting them. */
final class FxFramesPanel extends HBox {

    /** What the panel asks for. */
    interface Actions {
        /** Shows this frame. */
        void go(int frame);

        void add();

        void copy();

        /** Moves the frame that's seen this many places. */
        void move(int by);

        void remove();

        void time();
    }

    private final Studio studio;
    private final Actions actions;
    private final Player player;
    private final PauseTransition pause = new PauseTransition();
    final Button play = button("Play", "Play the animation", () -> { });
    final Slider slider = new Slider(1, 2, 1);
    final Label which = new Label();
    final Button earlier;
    final Button later;
    final Button time;
    private boolean playing;
    private boolean setting;

    FxFramesPanel(Studio studio, Actions actions) {
        super(4);
        this.studio = studio;
        this.actions = actions;
        player = new Player(studio);
        setAlignment(Pos.CENTER_LEFT);
        setPadding(new Insets(4, 8, 0, 4));
        Button back = button("\u25C0", "The frame before", () -> step(-1));
        Button on = button("\u25B6", "The next frame", () -> step(1));
        play.setAccessibleText(null);
        play.setMinWidth(54);
        play.setOnAction(e -> {
            if (playing) {
                stop();
            } else {
                playing = true;
                play.setText("Stop");
                show(player.start());
            }
        });
        pause.setOnFinished(e -> next());
        slider.setAccessibleText("Frame");
        slider.setBlockIncrement(1);
        slider.valueProperty().addListener((o, was, now) -> {
            int frame = (int) Math.round(now.doubleValue()) - 1;
            if (!setting && frame != studio.frame()) {
                stop();
                actions.go(frame);
            }
        });
        HBox.setHgrow(slider, Priority.ALWAYS);
        which.setMinWidth(Region.USE_PREF_SIZE);
        earlier = button("Earlier", "Move this frame one place earlier", () -> actions.move(-1));
        later = button("Later", "Move this frame one place later", () -> actions.move(1));
        time = button("Speed\u2026", "Set how long frames are shown, and how often it repeats", actions::time);
        getChildren().addAll(back, play, on, slider, which, button("Add", "Add an empty frame after this one", actions::add),
                button("Copy", "Add a copy of this frame after it", actions::copy), earlier, later,
                button("Delete", "Take this frame away", actions::remove), time);
        refresh();
    }

    private static Button button(String words, String hint, Runnable run) {
        Button button = new Button(words);
        button.setTooltip(new Tooltip(hint));
        button.setMinWidth(Region.USE_PREF_SIZE);
        button.setPadding(new Insets(5, 8, 5, 8));
        button.setAccessibleText(hint);
        button.setOnAction(e -> run.run());
        return button;
    }

    private void step(int by) {
        stop();
        actions.go(studio.frame() + by);
    }

    private void show(int frame) {
        if (frame != studio.frame()) {
            actions.go(frame);
        }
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
        int next = player.next();
        if (next < 0) {
            stop();   // it has been played as often as it says
        } else {
            show(next);
        }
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
        setting = true;
        slider.setMax(Math.max(2, frames));
        if (Math.round(slider.getValue()) != studio.frame() + 1) {
            slider.setValue(studio.frame() + 1);
        }
        setting = false;
        slider.setDisable(frames == 1);
        play.setDisable(frames == 1);
        earlier.setDisable(studio.frame() == 0);
        later.setDisable(studio.frame() == frames - 1);
        time.setDisable(!studio.picture().isAnimation());
        which.setText("Frame " + (studio.frame() + 1) + " of " + frames);
    }
}
