package com.dframework.dpaint.swing;

import com.dframework.dpaint.Player;
import com.dframework.dpaint.Studio;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.Timer;

/** An animation's frames: which one is seen, playing them, and adding, moving and deleting them. */
final class FramesPanel extends JPanel {

    private static final long serialVersionUID = 1L;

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

    private final transient Studio studio;
    private final transient Actions actions;
    private final transient Player player;
    private final Timer timer;
    final JButton play = new JButton("Play");
    final JSlider slider = new JSlider();
    final JLabel which = new JLabel();
    final JButton earlier;
    final JButton later;
    final JButton time;
    private boolean setting;

    FramesPanel(Studio studio, Actions actions) {
        super(new BorderLayout(6, 0));
        this.studio = studio;
        this.actions = actions;
        player = new Player(studio);
        setBorder(BorderFactory.createEmptyBorder(4, 8, 0, 4));
        timer = new Timer(100, e -> next());
        timer.setRepeats(false);
        JButton back = button("\u25C0", "The frame before", () -> step(-1));
        JButton on = button("\u25B6", "The next frame", () -> step(1));
        play.setToolTipText("Play the animation");
        play.addActionListener(e -> {
            if (isPlaying()) {
                stop();
            } else {
                play.setText("Stop");
                show(player.start());
            }
        });
        slider.getAccessibleContext().setAccessibleName("Frame");
        slider.addChangeListener(e -> {
            if (!setting) {
                stop();
                actions.go(slider.getValue() - 1);
            }
        });
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEADING, 4, 0));
        buttons.add(back);
        buttons.add(play);
        buttons.add(on);
        add(buttons, BorderLayout.WEST);
        add(slider, BorderLayout.CENTER);
        earlier = button("Earlier", "Move this frame one place earlier", () -> actions.move(-1));
        later = button("Later", "Move this frame one place later", () -> actions.move(1));
        time = button("Speed\u2026", "Set how long frames are shown, and how often it repeats", actions::time);
        JPanel changes = new JPanel(new FlowLayout(FlowLayout.TRAILING, 4, 0));
        changes.add(which);
        changes.add(button("Add", "Add an empty frame after this one", actions::add));
        changes.add(button("Copy", "Add a copy of this frame after it", actions::copy));
        changes.add(earlier);
        changes.add(later);
        changes.add(button("Delete", "Take this frame away", actions::remove));
        changes.add(time);
        add(changes, BorderLayout.EAST);
        refresh();
    }

    private static JButton button(String words, String hint, Runnable run) {
        JButton button = new JButton(words);
        button.setToolTipText(hint);
        button.getAccessibleContext().setAccessibleName(hint);
        button.addActionListener(e -> run.run());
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
        timer.setInitialDelay(studio.picture().milliseconds(studio.frame()));
        timer.restart();
    }

    private void next() {
        if (!play.isShowing()) {
            stop();   // another Cartridge is being used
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
        return play.getText().equals("Stop");
    }

    void stop() {
        timer.stop();
        play.setText("Play");
    }

    void refresh() {
        int frames = studio.picture().frames();
        setting = true;
        slider.setMinimum(1);
        slider.setMaximum(frames);
        slider.setValue(studio.frame() + 1);
        setting = false;
        slider.setEnabled(frames > 1);
        play.setEnabled(frames > 1);
        earlier.setEnabled(studio.frame() > 0);
        later.setEnabled(studio.frame() < frames - 1);
        time.setEnabled(studio.picture().isAnimation());
        which.setText("Frame " + (studio.frame() + 1) + " of " + frames);
    }
}
