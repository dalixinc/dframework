package com.dframework.relativity.swing;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.Timer;
import javax.swing.UIManager;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import com.dframework.relativity.Drawings;
import com.dframework.relativity.Pen;
import com.dframework.relativity.Relativity;
import com.dframework.relativity.RelativityBackground;
import com.dframework.relativity.RelativityText;
import com.dframework.relativity.SpeedInput;
import com.dframework.swing.field.DTextField;

/**
 * Special Relativity's screen, for Swing. At the top the speed, typed or dragged, with the Lorentz factor and the
 * speed in metres a second; under it the rocket at rest and moving, the two clocks, and the two graphs, all on one
 * screen with no scrolling.
 */
final class RelativityView extends JPanel {

    private static final long serialVersionUID = 1L;

    /** Where the slider stops: 0 to 0.999, in thousandths. Typing goes closer to 1. */
    static final int SLIDER_STEPS = 1000;

    private final DTextField speedField = new DTextField("0.8", 8);
    private final JSlider slider = new JSlider(0, SLIDER_STEPS - 1, 800);
    private final JLabel factor = new JLabel();
    private final WrappedText speed = new WrappedText(" ", Pen.Ink.TEXT);
    private final JButton restart = new JButton(RelativityText.RESTART_CLOCKS);
    private final JButton howItWorks = new JButton(RelativityBackground.BUTTON);
    private final Drawing length;
    private final Drawing clocks;
    private final Drawing lengthGraph;
    private final Drawing timeGraph;
    private final Timer tick;

    private transient Relativity at = new Relativity(0.8);
    private long clocksStarted = System.nanoTime();
    private double restSecondsWhenStopped;
    private boolean updating;
    private transient BackgroundWindow background;
    /** The speed typed, or null while what's typed isn't one. */
    private transient Relativity showing = at;

    RelativityView() {
        super(new BorderLayout(0, 8));
        setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));

        // The pane above already shows the name; this says what to do.
        WrappedText intro = new WrappedText(RelativityText.INTRO, Pen.Ink.TEXT);

        JLabel speedLabel = new JLabel(RelativityText.SPEED_LABEL + ":");
        speedLabel.setLabelFor(speedField);
        speedField.setValidator(SpeedInput.validator());
        speedField.setToolTipText(RelativityText.SPEED_HELP);
        speedField.putClientProperty("JTextField.placeholderText", RelativityText.SPEED_PROMPT);
        speedField.getAccessibleContext().setAccessibleName(RelativityText.SPEED_LABEL);
        slider.setToolTipText(RelativityText.SPEED_HELP);
        slider.getAccessibleContext().setAccessibleName(RelativityText.SPEED_LABEL);
        JPanel field = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        field.add(speedLabel);
        field.add(Box.createHorizontalStrut(6));
        field.add(speedField);
        JPanel speedRow = new JPanel(new BorderLayout(8, 0));
        field.add(Box.createHorizontalStrut(6));
        speedRow.add(field, BorderLayout.WEST);
        speedRow.add(slider, BorderLayout.CENTER);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        buttons.add(restart);
        buttons.add(howItWorks);
        howItWorks.setToolTipText(RelativityBackground.TITLE + ", with the equations and the Lorentz factor");
        speedRow.add(buttons, BorderLayout.EAST);

        factor.setFont(factor.getFont().deriveFont(Font.BOLD, factor.getFont().getSize2D() + 2));
        // The speed, or, while what's typed isn't one, why, on as many lines as it takes: the pictures keep the
        // last speed until it is one.
        JPanel numbers = new JPanel(new BorderLayout(14, 0));
        numbers.add(factor, BorderLayout.WEST);
        numbers.add(speed, BorderLayout.CENTER);

        JPanel top = new JPanel();
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        for (JComponent row : new JComponent[] {intro, speedRow, numbers}) {
            row.setAlignmentX(Component.LEFT_ALIGNMENT);
            top.add(row);
            top.add(Box.createVerticalStrut(4));
        }

        length = new Drawing((pen, w, h) -> Drawings.length(pen, w, h, at));
        clocks = new Drawing((pen, w, h) -> Drawings.clocks(pen, w, h, at, restSeconds()));
        lengthGraph = new Drawing((pen, w, h) -> Drawings.lengthGraph(pen, w, h, at));
        timeGraph = new Drawing((pen, w, h) -> Drawings.timeGraph(pen, w, h, at));
        JPanel pictures = new JPanel(new GridLayout(2, 2, 18, 12));
        pictures.add(length);
        pictures.add(clocks);
        pictures.add(lengthGraph);
        pictures.add(timeGraph);

        WrappedText note = new WrappedText(RelativityText.GRAPHS_NOTE, Pen.Ink.MUTED);

        add(top, BorderLayout.NORTH);
        add(pictures, BorderLayout.CENTER);
        add(note, BorderLayout.SOUTH);

        speedField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                typed();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                typed();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                typed();
            }
        });
        slider.addChangeListener(e -> dragged());
        restart.addActionListener(e -> restartClocks());
        howItWorks.addActionListener(e -> showBackground());
        tick = new Timer(40, e -> clocks.repaint());
        show(at);
    }

    private static Color errorColour() {
        Color colour = UIManager.getColor("Component.error.focusedBorderColor");
        return colour != null ? colour : new Color(0xD9534F);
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
                slider.setValue((int) Math.min(SLIDER_STEPS - 1, Math.round(typed.speed() * SLIDER_STEPS)));
            } finally {
                updating = false;
            }
            show(typed);
        } else {
            showing = null;
            speed.show(result.problem(), errorColour());
        }
    }

    private void dragged() {
        if (updating) {
            return;
        }
        Relativity dragged = new Relativity((double) slider.getValue() / SLIDER_STEPS);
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
        speed.show(RelativityText.speed(at), null);
        restartClocks();
        if (background != null && background.isVisible()) {
            background.show(at);
        }
        length.repaint();
        lengthGraph.repaint();
        timeGraph.repaint();
    }

    /**
     * Lays out, then again if a wrapped sentence's new width gave it more lines than its height holds, so no
     * sentence is ever cut short, whatever the font: the heights depend on the widths the first pass gave.
     */
    @Override
    public void doLayout() {
        for (int pass = 0; pass < 3; pass++) {
            super.doLayout();
            for (Component child : getComponents()) {
                layOutAll(child);
            }
            List<WrappedText> cut = wrapped(this).stream().filter(WrappedText::cutShort).toList();
            if (cut.isEmpty()) {
                return;
            }
            cut.forEach(WrappedText::invalidateUpwards);
        }
    }

    private static void layOutAll(Component c) {
        if (c instanceof Container container) {
            container.doLayout();
            for (Component child : container.getComponents()) {
                layOutAll(child);
            }
        }
    }

    private static List<WrappedText> wrapped(Component c) {
        List<WrappedText> found = new ArrayList<>();
        if (c instanceof WrappedText text) {
            found.add(text);
        } else if (c instanceof Container container) {
            for (Component child : container.getComponents()) {
                found.addAll(wrapped(child));
            }
        }
        return found;
    }

    /** Opens How it works, or brings it to the front, at the speed shown. */
    void showBackground() {
        if (background == null) {
            background = new BackgroundWindow(javax.swing.SwingUtilities.getWindowAncestor(this));
        }
        background.show(at);
        background.setVisible(true);
        background.toFront();
    }

    /** The How it works window, once opened. */
    BackgroundWindow background() {
        return background;
    }

    JButton howItWorksButton() {
        return howItWorks;
    }

    /** Closes How it works, if it's open, when the screen goes. */
    void closeBackground() {
        if (background != null) {
            background.dispose();
            background = null;
        }
    }

    void restartClocks() {
        clocksStarted = System.nanoTime();
        restSecondsWhenStopped = 0;
        clocks.repaint();
    }

    /** How long the clock at rest has run, in seconds. */
    double restSeconds() {
        return tick.isRunning() ? (System.nanoTime() - clocksStarted) / 1e9 : restSecondsWhenStopped;
    }

    /** The clocks run only while the screen is shown. */
    void startClocks() {
        if (!tick.isRunning()) {
            clocksStarted = System.nanoTime() - (long) (restSecondsWhenStopped * 1e9);
            tick.start();
        }
    }

    void stopClocks() {
        if (tick.isRunning()) {
            restSecondsWhenStopped = restSeconds();
            tick.stop();
        }
    }

    boolean clocksRunning() {
        return tick.isRunning();
    }

    Relativity at() {
        return at;
    }

    DTextField speedField() {
        return speedField;
    }

    JSlider slider() {
        return slider;
    }

    String factorText() {
        return factor.getText();
    }

    String speedText() {
        return speed.text();
    }

    /** Why what's typed isn't a speed, or empty if it is one. */
    String problemText() {
        return showing == null ? speed.text() : "";
    }
}
