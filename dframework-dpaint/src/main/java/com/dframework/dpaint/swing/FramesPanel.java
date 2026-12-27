package com.dframework.dpaint.swing;

import com.dframework.dpaint.Studio;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.util.function.IntConsumer;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.Timer;

/** An animation's frames: which one is seen, and playing them. It's only there when the picture is animated. */
final class FramesPanel extends JPanel {

    private static final long serialVersionUID = 1L;

    private final transient Studio studio;
    private final transient IntConsumer go;
    private final Timer timer;
    final JButton play = new JButton("Play");
    final JSlider slider = new JSlider();
    final JLabel which = new JLabel();
    private boolean setting;

    FramesPanel(Studio studio, IntConsumer go) {
        super(new BorderLayout(6, 0));
        this.studio = studio;
        this.go = go;
        setBorder(BorderFactory.createEmptyBorder(4, 8, 0, 4));
        timer = new Timer(100, e -> next());
        timer.setRepeats(false);
        JButton back = new JButton("\u25C0");
        back.setToolTipText("The frame before");
        back.getAccessibleContext().setAccessibleName("The frame before");
        back.addActionListener(e -> step(-1));
        JButton on = new JButton("\u25B6");
        on.setToolTipText("The next frame");
        on.getAccessibleContext().setAccessibleName("The next frame");
        on.addActionListener(e -> step(1));
        play.setToolTipText("Play the animation");
        play.addActionListener(e -> {
            if (isPlaying()) {
                stop();
            } else {
                play.setText("Stop");
                wait(studio.frame());
            }
        });
        slider.getAccessibleContext().setAccessibleName("Frame");
        slider.addChangeListener(e -> {
            if (!setting) {
                stop();
                go.accept(slider.getValue() - 1);
            }
        });
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEADING, 4, 0));
        buttons.add(back);
        buttons.add(play);
        buttons.add(on);
        add(buttons, BorderLayout.WEST);
        add(slider, BorderLayout.CENTER);
        add(which, BorderLayout.EAST);
        refresh();
    }

    private void step(int by) {
        stop();
        go.accept(studio.frame() + by);
    }

    private void wait(int frame) {
        timer.setInitialDelay(studio.picture().milliseconds(frame));
        timer.restart();
    }

    private void next() {
        if (!play.isShowing()) {
            stop();   // another Cartridge is being used
            return;
        }
        go.accept(studio.frame() + 1);
        wait(studio.frame());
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
        setVisible(frames > 1);
        setting = true;
        slider.setMinimum(1);
        slider.setMaximum(frames);
        slider.setValue(studio.frame() + 1);
        setting = false;
        which.setText("Frame " + (studio.frame() + 1) + " of " + frames);
    }
}
