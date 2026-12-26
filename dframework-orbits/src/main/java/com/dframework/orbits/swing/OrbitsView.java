package com.dframework.orbits.swing;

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

import com.dframework.escape.EscapeSpeedInput;
import com.dframework.escape.EscapeText;
import com.dframework.escape.Planet;
import com.dframework.orbits.Orbit;
import com.dframework.orbits.OrbitBackground;
import com.dframework.orbits.OrbitDrawings;
import com.dframework.orbits.OrbitHeightInput;
import com.dframework.orbits.OrbitText;
import com.dframework.relativity.Pen;
import com.dframework.relativity.swing.BackgroundWindow;
import com.dframework.relativity.swing.Drawing;
import com.dframework.relativity.swing.WrappedText;
import com.dframework.swing.field.DTextField;

/**
 * Orbits' screen, for Swing. At the top the planet, the height and the sideways speed when the engines stop, typed or
 * dragged; under them the circular orbital speed and escape velocity at that height, and which path the speed gives;
 * then the rocket's path round the planet and the graph of its height against time, and the formulas, all on one
 * screen with no scrolling.
 */
final class OrbitsView extends JPanel {

    private static final long serialVersionUID = 1L;

    /** The speed slider moves in steps of 10 metres a second, up to 1.6 times escape velocity at the height. */
    static final int SPEED_STEP = 10;

    /** The height slider moves in steps of 10 kilometres, up to twice the planet's radius. */
    static final int HEIGHT_STEP = 10_000;

    /** How far the speed slider goes, as a multiple of escape velocity. */
    static final double SPEED_RANGE = 1.6;

    private final JComboBox<Planet> planet = new JComboBox<>(Planet.values());
    private final DTextField heightField = new DTextField("400", 6);
    private final JSlider heightSlider = new JSlider();
    private final DTextField speedField = new DTextField("7", 6);
    private final JSlider speedSlider = new JSlider();
    private final JLabel speeds = new JLabel();
    private final WrappedText verdict = new WrappedText(" ", Pen.Ink.TEXT);
    private final JButton toCircular = new JButton(OrbitText.TO_CIRCULAR);
    private final JButton toEscape = new JButton(OrbitText.TO_ESCAPE);
    private final JButton howItWorks = new JButton(OrbitBackground.BUTTON);
    private final Drawing path;
    private final Drawing graph;

    private transient Orbit at = new Orbit(Planet.EARTH, 400_000, 7_000);
    /** Why what's typed isn't a height or a speed, or empty while both are. */
    private String problem = "";
    private boolean updating;
    private transient BackgroundWindow background;

    OrbitsView() {
        super(new BorderLayout(0, 8));
        setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));

        WrappedText intro = new WrappedText(OrbitText.INTRO, Pen.Ink.TEXT);

        JLabel planetLabel = new JLabel(OrbitText.PLANET_LABEL + ":");
        planetLabel.setLabelFor(planet);
        planet.getAccessibleContext().setAccessibleName(OrbitText.PLANET_LABEL);
        JLabel heightLabel = new JLabel(OrbitText.HEIGHT_LABEL + ":");
        heightLabel.setLabelFor(heightField);
        heightField.setValidator(OrbitHeightInput.validator());
        heightField.setToolTipText(OrbitText.HEIGHT_HELP);
        heightField.putClientProperty("JTextField.placeholderText", OrbitText.HEIGHT_PROMPT);
        heightField.getAccessibleContext().setAccessibleName(OrbitText.HEIGHT_LABEL);
        heightSlider.setToolTipText(OrbitText.HEIGHT_HELP);
        heightSlider.getAccessibleContext().setAccessibleName(OrbitText.HEIGHT_LABEL);
        JPanel heightRow = row(heightSlider, planetLabel, planet, Box.createHorizontalStrut(18), heightLabel,
                heightField);

        JLabel speedLabel = new JLabel(OrbitText.SPEED_LABEL + ":");
        speedLabel.setLabelFor(speedField);
        speedField.setValidator(EscapeSpeedInput.validator());
        speedField.setToolTipText(OrbitText.SPEED_HELP);
        speedField.putClientProperty("JTextField.placeholderText", OrbitText.SPEED_PROMPT);
        speedField.getAccessibleContext().setAccessibleName(OrbitText.SPEED_LABEL);
        speedSlider.setToolTipText(OrbitText.SPEED_HELP);
        speedSlider.getAccessibleContext().setAccessibleName(OrbitText.SPEED_LABEL);
        JPanel speedRow = row(speedSlider, speedLabel, speedField);

        toCircular.setToolTipText(OrbitText.TO_CIRCULAR_HELP);
        toEscape.setToolTipText(OrbitText.TO_ESCAPE_HELP);
        howItWorks.setToolTipText(OrbitBackground.TITLE + ", with the formulas worked through");
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        buttons.add(toCircular);
        buttons.add(Box.createHorizontalStrut(6));
        buttons.add(toEscape);
        buttons.add(Box.createHorizontalStrut(6));
        buttons.add(howItWorks);

        speeds.setFont(speeds.getFont().deriveFont(Font.BOLD, speeds.getFont().getSize2D() + 1));

        JPanel top = new JPanel();
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        for (JComponent row : new JComponent[] {intro, heightRow, speedRow, buttons, speeds, verdict}) {
            row.setAlignmentX(Component.LEFT_ALIGNMENT);
            top.add(row);
            top.add(Box.createVerticalStrut(4));
        }

        path = new Drawing((pen, w, h) -> OrbitDrawings.path(pen, w, h, at));
        graph = new Drawing((pen, w, h) -> OrbitDrawings.heightGraph(pen, w, h, at));
        JPanel pictures = new JPanel(new GridLayout(1, 2, 18, 0));
        pictures.add(path);
        pictures.add(graph);

        WrappedText formula = new WrappedText(OrbitText.FORMULA, Pen.Ink.MUTED);

        add(top, BorderLayout.NORTH);
        add(pictures, BorderLayout.CENTER);
        add(formula, BorderLayout.SOUTH);

        heightField.getDocument().addDocumentListener(onChange(this::typed));
        speedField.getDocument().addDocumentListener(onChange(this::typed));
        heightSlider.addChangeListener(e -> draggedHeight());
        speedSlider.addChangeListener(e -> draggedSpeed());
        planet.addActionListener(e -> chosePlanet());
        toCircular.addActionListener(e -> toCircularSpeed());
        toEscape.addActionListener(e -> toEscapeVelocity());
        howItWorks.addActionListener(e -> showBackground());
        fitSliders();
        show(at);
    }

    /** The labels and fields at the left, and the slider filling the rest. */
    private static JPanel row(JSlider slider, Component... left) {
        JPanel fields = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        for (int i = 0; i < left.length; i++) {
            fields.add(left[i]);
            if (left[i] instanceof JLabel) {
                fields.add(Box.createHorizontalStrut(6));
            }
        }
        JPanel row = new JPanel(new BorderLayout(10, 0));
        row.add(fields, BorderLayout.WEST);
        row.add(slider, BorderLayout.CENTER);
        return row;
    }

    private static DocumentListener onChange(Runnable change) {
        return new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                change.run();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                change.run();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                change.run();
            }
        };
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
        OrbitHeightInput.Result height = OrbitHeightInput.read(heightField.getText());
        EscapeSpeedInput.Result speed = EscapeSpeedInput.read(speedField.getText());
        if (height.isOk() && speed.isOk()) {
            Orbit typed = new Orbit(planet(), height.metres().orElseThrow(), speed.metresPerSecond().orElseThrow());
            problem = "";
            show(typed);
            fitSliders();
        } else {
            problem = height.isOk() ? speed.problem() : height.problem();
            verdict.show(problem, errorColour());
        }
    }

    private void draggedHeight() {
        if (updating) {
            return;
        }
        double height = (double) heightSlider.getValue() * HEIGHT_STEP;
        setText(heightField, OrbitText.kilometres(height));
        show(new Orbit(planet(), height, at.speed()));
        fitSpeedSlider();
    }

    private void draggedSpeed() {
        if (updating) {
            return;
        }
        Orbit dragged = at.withSpeed((double) speedSlider.getValue() * SPEED_STEP);
        setText(speedField, EscapeText.kilometresPerSecond(dragged.speed()));
        show(dragged);
    }

    /** A new planet keeps the height and speed, so the same can be tried against each. */
    private void chosePlanet() {
        Orbit moved = new Orbit(planet(), at.height(), at.speed());
        if (problem.isEmpty()) {
            show(moved);
        } else {
            at = moved;
            speeds.setText(OrbitText.speeds(at));
            repaintPictures();
        }
        fitSliders();
    }

    /** The speed becomes exactly the circular orbital speed at this height. */
    void toCircularSpeed() {
        setSpeed(at.circularSpeed());
    }

    /** The speed becomes exactly escape velocity at this height. */
    void toEscapeVelocity() {
        setSpeed(at.escapeVelocity());
    }

    private void setSpeed(double speed) {
        Orbit exactly = at.withSpeed(Math.min(Orbit.MAX_SPEED, speed));
        setText(speedField, EscapeText.kilometresPerSecond(exactly.speed()));
        OrbitHeightInput.Result height = OrbitHeightInput.read(heightField.getText());
        if (!height.isOk()) {
            setText(heightField, OrbitText.kilometres(exactly.height()));
        }
        problem = "";
        show(exactly);
        fitSliders();
    }

    private void fitSliders() {
        updating = true;
        try {
            heightSlider.setMinimum(0);
            heightSlider.setMaximum((int) Math.round(2 * planet().radius() / HEIGHT_STEP));
            heightSlider.setValue((int) Math.min(heightSlider.getMaximum(), Math.round(at.height() / HEIGHT_STEP)));
        } finally {
            updating = false;
        }
        fitSpeedSlider();
    }

    private void fitSpeedSlider() {
        updating = true;
        try {
            speedSlider.setMinimum(0);
            speedSlider.setMaximum((int) Math.round(SPEED_RANGE * at.escapeVelocity() / SPEED_STEP));
            speedSlider.setValue((int) Math.min(speedSlider.getMaximum(), Math.round(at.speed() / SPEED_STEP)));
        } finally {
            updating = false;
        }
    }

    private void setText(DTextField field, String text) {
        updating = true;
        try {
            field.setText(text);
        } finally {
            updating = false;
        }
    }

    private void show(Orbit orbit) {
        at = orbit;
        speeds.setText(OrbitText.speeds(orbit));
        verdict.show(OrbitText.verdict(orbit), null);
        if (background != null && background.isVisible()) {
            background.show(OrbitBackground.sections(at));
        }
        repaintPictures();
    }

    private void repaintPictures() {
        path.repaint();
        graph.repaint();
    }

    /** Opens How it works, or brings it to the front, for the planet, height and speed shown. */
    void showBackground() {
        if (background == null) {
            background = new BackgroundWindow(SwingUtilities.getWindowAncestor(this), OrbitBackground.TITLE);
        }
        background.show(OrbitBackground.sections(at));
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

    JButton toCircularButton() {
        return toCircular;
    }

    JButton toEscapeButton() {
        return toEscape;
    }

    Orbit at() {
        return at;
    }

    JComboBox<Planet> planetBox() {
        return planet;
    }

    DTextField heightField() {
        return heightField;
    }

    DTextField speedField() {
        return speedField;
    }

    JSlider heightSlider() {
        return heightSlider;
    }

    JSlider speedSlider() {
        return speedSlider;
    }

    String speedsText() {
        return speeds.getText();
    }

    String verdictText() {
        return verdict.text();
    }

    /** Why what's typed isn't a height or a speed, or empty if both are. */
    String problemText() {
        return problem;
    }
}
