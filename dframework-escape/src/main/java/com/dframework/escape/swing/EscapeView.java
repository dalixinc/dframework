package com.dframework.escape.swing;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import com.dframework.escape.EscapeBackground;
import com.dframework.escape.EscapeDrawings;
import com.dframework.escape.EscapeText;
import com.dframework.escape.Launch;
import com.dframework.escape.Planet;
import com.dframework.escape.EscapeSpeedInput;
import com.dframework.relativity.Pen;
import com.dframework.relativity.swing.BackgroundWindow;
import com.dframework.relativity.swing.Drawing;
import com.dframework.relativity.swing.WrappedText;
import com.dframework.swing.field.DTextField;

/**
 * Escape Velocity's screen, for Swing. At the top the planet and the speed when the engines stop, typed or
 * dragged; under them the planet's escape velocity and what happens at that speed; then the rocket's path and the
 * graph of its height against time, and the formula, all on one screen with no scrolling.
 */
final class EscapeView extends JPanel {

    private static final long serialVersionUID = 1L;

    /** The slider moves in steps of 10 metres a second, up to twice the planet's escape velocity. */
    static final int SLIDER_STEP = 10;

    private final JComboBox<Planet> planet = new JComboBox<>(Planet.values());
    private final DTextField speedField = new DTextField("8", 6);
    private final JSlider slider = new JSlider();
    private final JLabel escapeVelocity = new JLabel();
    private final WrappedText verdict = new WrappedText(" ", Pen.Ink.TEXT);
    private final JButton toEscape = new JButton(EscapeText.TO_ESCAPE_VELOCITY);
    private final JButton howItWorks = new JButton(EscapeBackground.BUTTON);
    private final Drawing path;
    private final Drawing graph;

    private transient Launch at = new Launch(Planet.EARTH, 8_000);
    /** The launch shown, or null while what's typed isn't a speed. */
    private transient Launch showing = at;
    private boolean updating;
    private transient BackgroundWindow background;

    EscapeView() {
        super(new BorderLayout(0, 8));
        setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));

        WrappedText intro = new WrappedText(EscapeText.INTRO, Pen.Ink.TEXT);

        JLabel planetLabel = new JLabel(EscapeText.PLANET_LABEL + ":");
        planetLabel.setLabelFor(planet);
        planet.getAccessibleContext().setAccessibleName(EscapeText.PLANET_LABEL);
        JLabel speedLabel = new JLabel(EscapeText.SPEED_LABEL + ":");
        speedLabel.setLabelFor(speedField);
        speedField.setValidator(EscapeSpeedInput.validator());
        speedField.setToolTipText(EscapeText.SPEED_HELP);
        speedField.putClientProperty("JTextField.placeholderText", EscapeText.SPEED_PROMPT);
        speedField.getAccessibleContext().setAccessibleName(EscapeText.SPEED_LABEL);
        JPanel choices = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        choices.add(planetLabel);
        choices.add(Box.createHorizontalStrut(6));
        choices.add(planet);
        choices.add(Box.createHorizontalStrut(18));
        choices.add(speedLabel);
        choices.add(Box.createHorizontalStrut(6));
        choices.add(speedField);

        slider.setToolTipText(EscapeText.SPEED_HELP);
        slider.getAccessibleContext().setAccessibleName(EscapeText.SPEED_LABEL);
        toEscape.setToolTipText(EscapeText.TO_ESCAPE_VELOCITY_HELP);
        howItWorks.setToolTipText(EscapeBackground.TITLE + ", with the formula worked through");
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        buttons.add(toEscape);
        buttons.add(howItWorks);
        JPanel sliderRow = new JPanel(new BorderLayout(8, 0));
        sliderRow.add(slider, BorderLayout.CENTER);
        sliderRow.add(buttons, BorderLayout.EAST);

        escapeVelocity.setFont(escapeVelocity.getFont().deriveFont(Font.BOLD, escapeVelocity.getFont().getSize2D() + 2));

        JPanel top = new JPanel();
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        for (JComponent row : new JComponent[] {intro, choices, sliderRow, escapeVelocity, verdict}) {
            row.setAlignmentX(Component.LEFT_ALIGNMENT);
            top.add(row);
            top.add(Box.createVerticalStrut(4));
        }

        path = new Drawing((pen, w, h) -> EscapeDrawings.path(pen, w, h, at));
        graph = new Drawing((pen, w, h) -> EscapeDrawings.heightGraph(pen, w, h, at));
        JPanel pictures = new JPanel(new GridLayout(1, 2, 18, 0));
        pictures.add(path);
        pictures.add(graph);

        WrappedText formula = new WrappedText(EscapeText.FORMULA, Pen.Ink.MUTED);

        add(top, BorderLayout.NORTH);
        add(pictures, BorderLayout.CENTER);
        add(formula, BorderLayout.SOUTH);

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
        planet.addActionListener(e -> chosePlanet());
        toEscape.addActionListener(e -> toEscapeVelocity());
        howItWorks.addActionListener(e -> showBackground());
        fitSlider();
        show(at);
    }

    @Override
    public void doLayout() {
        WrappedText.layOut(this, super::doLayout);
    }

    private static Color errorColour() {
        Color colour = UIManager.getColor("Component.error.focusedBorderColor");
        return colour != null ? colour : new Color(0xD9534F);
    }

    private Planet planet() {
        return (Planet) planet.getSelectedItem();
    }

    private void typed() {
        if (updating) {
            return;
        }
        EscapeSpeedInput.Result result = EscapeSpeedInput.read(speedField.getText());
        if (result.isOk()) {
            Launch typed = result.launch(planet());
            moveSlider(typed.speed());
            show(typed);
        } else {
            showing = null;
            verdict.show(result.problem(), errorColour());
        }
    }

    private void dragged() {
        if (updating) {
            return;
        }
        Launch dragged = new Launch(planet(), (double) slider.getValue() * SLIDER_STEP);
        setField(dragged.speed());
        show(dragged);
    }

    /** A new planet keeps the speed, so the same speed can be tried against each. */
    private void chosePlanet() {
        fitSlider();
        Launch moved = new Launch(planet(), at.speed());
        if (showing != null) {
            show(moved);
        } else {
            at = moved;
            escapeVelocity.setText(EscapeText.escapeVelocity(planet()));
            repaintPictures();
        }
    }

    /** The speed becomes exactly the planet's escape velocity. */
    void toEscapeVelocity() {
        Launch exactly = new Launch(planet(), planet().escapeVelocity());
        setField(exactly.speed());
        moveSlider(exactly.speed());
        show(exactly);
    }

    private void fitSlider() {
        updating = true;
        try {
            slider.setMinimum(0);
            slider.setMaximum((int) Math.round(2 * planet().escapeVelocity() / SLIDER_STEP));
        } finally {
            updating = false;
        }
        moveSlider(at.speed());
    }

    private void moveSlider(double speed) {
        updating = true;
        try {
            slider.setValue((int) Math.min(slider.getMaximum(), Math.round(speed / SLIDER_STEP)));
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
        verdict.show(EscapeText.verdict(launch), null);
        if (background != null && background.isVisible()) {
            background.show(EscapeBackground.sections(at));
        }
        repaintPictures();
    }

    private void repaintPictures() {
        path.repaint();
        graph.repaint();
    }

    /** Opens How it works, or brings it to the front, for the planet and speed shown. */
    void showBackground() {
        if (background == null) {
            background = new BackgroundWindow(SwingUtilities.getWindowAncestor(this), EscapeBackground.TITLE);
        }
        background.show(EscapeBackground.sections(at));
        background.setVisible(true);
        background.toFront();
    }

    /** Closes How it works, if it's open, when the screen goes. */
    void closeBackground() {
        if (background != null) {
            background.dispose();
            background = null;
        }
    }

    BackgroundWindow background() {
        return background;
    }

    JButton howItWorksButton() {
        return howItWorks;
    }

    JButton toEscapeButton() {
        return toEscape;
    }

    Launch at() {
        return at;
    }

    JComboBox<Planet> planetBox() {
        return planet;
    }

    DTextField speedField() {
        return speedField;
    }

    JSlider slider() {
        return slider;
    }

    String escapeVelocityText() {
        return escapeVelocity.getText();
    }

    String verdictText() {
        return verdict.text();
    }

    /** Why what's typed isn't a speed, or empty if it is one. */
    String problemText() {
        return showing == null ? verdict.text() : "";
    }
}
