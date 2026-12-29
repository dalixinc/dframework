package com.dframework.dvisualiser.swing;

import com.dframework.dvisualiser.Graph;
import com.dframework.dvisualiser.Help;
import com.dframework.dvisualiser.Waves;
import com.dframework.kb.swing.HelpWindow;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.event.HierarchyEvent;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.SpinnerNumberModel;
import javax.swing.Timer;

/** Sine waves added together, one at a time: what to add on the left, and their graph on the right. */
final class FourierView extends JPanel {

    private static final long serialVersionUID = 1L;

    /** How long each sine wave is looked at before the next, while it's playing. */
    static final int STEP_MILLIS = 400;

    private final transient Waves waves;
    final JComboBox<Waves.Shape> shape = new JComboBox<>(Waves.Shape.values());
    final JSlider slider;
    final JSpinner count;
    final JButton play = new JButton("Play");
    final JCheckBox each = new JCheckBox("Show each sine wave");
    final JCheckBox target = new JCheckBox("Show the shape they're making");
    final JTextArea formula = EquationsView.words("");
    final JTextArea note = EquationsView.words("");
    final transient Timer timer = new Timer(STEP_MILLIS, e -> addOne());
    private final GraphPanel picture = new GraphPanel();
    private boolean setting;
    transient Graph graph;

    FourierView(Waves waves) {
        super(new BorderLayout());
        this.waves = waves;
        slider = new JSlider(1, Waves.MOST, waves.count());
        count = new JSpinner(new SpinnerNumberModel(waves.count(), 1, Waves.MOST, 1));
        shape.getAccessibleContext().setAccessibleName("Shape");
        slider.getAccessibleContext().setAccessibleName("How many sine waves");
        count.getAccessibleContext().setAccessibleName("How many sine waves");
        play.setToolTipText("Add the sine waves one at a time");
        each.setSelected(waves.isEachShown());
        target.setSelected(waves.isTargetShown());

        shape.addActionListener(e -> {
            waves.setShape((Waves.Shape) shape.getSelectedItem());
            refresh();
        });
        slider.addChangeListener(e -> setCount(slider.getValue()));
        count.addChangeListener(e -> setCount((Integer) count.getValue()));
        each.addActionListener(e -> {
            waves.setEachShown(each.isSelected());
            refresh();
        });
        target.addActionListener(e -> {
            waves.setTargetShown(target.isSelected());
            refresh();
        });
        play.addActionListener(e -> playOrStop());
        // It doesn't go on playing behind another screen.
        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0 && !isShowing()) {
                stop();
            }
        });

        JPanel many = new JPanel(new BorderLayout(6, 0));
        many.add(slider, BorderLayout.CENTER);
        many.add(count, BorderLayout.EAST);
        JPanel player = new JPanel(new FlowLayout(FlowLayout.LEADING, 0, 0));
        player.add(play);
        JPanel head = new JPanel(new BorderLayout());
        head.add(EquationsView.heading("Shape"), BorderLayout.CENTER);
        head.add(HelpWindow.button(Help.DECK), BorderLayout.EAST);
        add(EquationsView.besideGraph(new EquationsView.Column(head, shape,
                EquationsView.heading("How many sine waves"), many, player, each, target, EquationsView.heading("The sum"),
                formula, EquationsView.heading("What to notice"), note), picture), BorderLayout.CENTER);
        refresh();
    }

    /** Adds the sine waves one at a time, from the first if they're all there already, or stops. */
    void playOrStop() {
        if (timer.isRunning()) {
            stop();
            return;
        }
        if (waves.count() == Waves.MOST) {
            setCount(1);
        }
        timer.start();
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
        count.setValue(waves.count());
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
